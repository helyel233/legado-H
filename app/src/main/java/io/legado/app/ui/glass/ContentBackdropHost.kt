package io.legado.app.ui.glass

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.legado.app.help.UiPerfMetrics
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.dialogSurfaceColor
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.main.explore.ExploreGlassBackdrop
import io.legado.app.ui.main.explore.resolvedExploreGlassMode
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.stackBlurSoftware
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val CONTENT_BACKDROP_RAW_BLUR_SENTINEL = Int.MAX_VALUE

enum class BackdropCropGravity {
    BOTTOM,
    CENTER
}

interface ContentBackdropHost {
    fun captureContentBackdrop(
        gravity: BackdropCropGravity = BackdropCropGravity.BOTTOM,
        targetWidth: Int,
        targetHeight: Int,
        blurRadius: Int
    ): Bitmap?

    /** 仅捕获降采样未模糊原图，避免在主线程执行 CPU 软模糊。 */
    fun captureRawContentBackdrop(
        gravity: BackdropCropGravity = BackdropCropGravity.BOTTOM,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? = null

    fun contentGlassTintBaseColor(): Int
}

internal fun computeBackdropTranslateY(
    gravity: BackdropCropGravity,
    sampledHeight: Float,
    sourceHeight: Int
): Float = when (gravity) {
    BackdropCropGravity.BOTTOM -> sampledHeight - sourceHeight
    BackdropCropGravity.CENTER -> (sampledHeight - sourceHeight) / 2f
}

internal fun captureRawViewBackdrop(
    source: View,
    gravity: BackdropCropGravity,
    targetWidth: Int,
    targetHeight: Int
): Bitmap? {
    if (targetWidth <= 0 ||
        targetHeight <= 0 ||
        source.width <= 0 ||
        source.height <= 0
    ) {
        return null
    }
    val raw = runCatching {
        Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    }.getOrNull() ?: return null
    val scale = targetWidth.toFloat() / source.width
    val sampledHeight = targetHeight / scale
    val drawn = runCatching {
        val canvas = Canvas(raw)
        canvas.scale(scale, scale)
        canvas.translate(0f, computeBackdropTranslateY(gravity, sampledHeight, source.height))
        source.draw(canvas)
    }.isSuccess
    if (!drawn) {
        raw.recycle()
        return null
    }
    return raw
}

internal fun captureViewBackdrop(
    source: View,
    gravity: BackdropCropGravity,
    targetWidth: Int,
    targetHeight: Int,
    blurRadius: Int
): Bitmap? {
    if (blurRadius <= 0) return null
    val raw = captureRawViewBackdrop(source, gravity, targetWidth, targetHeight) ?: return null
    val blurred = runCatching { raw.stackBlurSoftware(blurRadius) }.getOrNull()
    raw.recycle()
    if (blurred == null || blurred === raw) return null
    return blurred
}

internal tailrec fun Context.findContentBackdropHost(): ContentBackdropHost? = when (this) {
    is ContentBackdropHost -> this
    is ContextWrapper -> {
        val base = baseContext
        if (base == null || base === this) null else base.findContentBackdropHost()
    }
    else -> null
}

/**
 * 非阻塞内容域毛玻璃句柄：
 * - 首帧不执行主线程 CPU `stackBlurSoftware`；
 * - API 33+ 直接以 GPU AGSL 模糊渲染原图，若首帧 AGSL 失败则经 `onLiquidFallback` 自动转后台软模糊；
 * - API < 33 先绘半透磨砂壳层，由调用方协程调用 [completeBlurIfNeeded] 在 `Dispatchers.Default` 完成软模糊并立即回填；
 * - [backdropVersion] 供 Compose `drawBehind` 订阅重绘，避免无 View 宿主的 Drawable 异步更新后不刷新。
 */
internal class ContentGlassBackdropHandle(
    val drawable: Drawable,
    val isFrosted: Boolean,
    private val glassDrawable: GlassLiquidBackdropDrawable?,
    rawBitmap: Bitmap?,
    private val blurRadius: Int,
    private val mode: ContentGlassPipelineMode
) {
    var backdropVersion by mutableIntStateOf(0)
        private set

    private val lifecycle = ContentGlassBlurLifecycle()
    private val bitmapLock = Any()

    @Volatile
    private var activeBitmap: Bitmap? = rawBitmap

    @Volatile
    private var pendingRaw: Bitmap? = rawBitmap

    @Volatile
    private var fallbackScope: CoroutineScope? = null

    fun attachFallbackScope(scope: CoroutineScope) {
        fallbackScope = scope
        if (lifecycle.attachScope()) {
            launchFallbackBlur(scope)
        }
    }

    internal fun triggerLiquidFallback() {
        val scope = fallbackScope
        if (lifecycle.requestFallback(hasScope = scope != null) && scope != null) {
            launchFallbackBlur(scope)
        }
    }

    private fun launchFallbackBlur(scope: CoroutineScope) {
        if (lifecycle.isDisposed()) return
        scope.launch {
            runAsyncSoftwareBlur(tag = "liquid_fallback")
        }
    }

    suspend fun completeBlurIfNeeded() {
        if (mode != ContentGlassPipelineMode.ASYNC_SOFTWARE_BLUR) return
        runAsyncSoftwareBlur(tag = "async_software")
    }

    private suspend fun runAsyncSoftwareBlur(tag: String) {
        val targetDrawable = glassDrawable ?: return
        val source = synchronized(bitmapLock) {
            val raw = pendingRaw ?: return
            if (raw.isRecycled || blurRadius <= 0) return
            if (!lifecycle.tryStartBlur()) return
            raw
        }

        val startNanos = System.nanoTime()
        val blurred = try {
            withContext(Dispatchers.Default) {
                if (lifecycle.isDisposed() || source.isRecycled) {
                    null
                } else {
                    runCatching { source.stackBlurSoftware(blurRadius) }.getOrNull()
                }
            }
        } catch (t: Throwable) {
            val shouldRecycleSource = synchronized(bitmapLock) {
                if (lifecycle.abortBlur()) {
                    pendingRaw = null
                    true
                } else {
                    false
                }
            }
            if (shouldRecycleSource && !source.isRecycled) source.recycle()
            throw t
        }
        val elapsedMs = (System.nanoTime() - startNanos).coerceAtLeast(0L) / 1_000_000.0

        withContext(Dispatchers.Main.immediate) {
            val recycleNow = ArrayList<Bitmap>(2)
            var updated = false
            synchronized(bitmapLock) {
                val hasValidBlurred = blurred != null && blurred !== source && !blurred.isRecycled
                when (lifecycle.finishBlur(hasValidBlurred)) {
                    BlurFinishAction.DISCARD_AND_RECYCLE_ALL -> {
                        pendingRaw = null
                        if (hasValidBlurred && blurred != null) {
                            recycleNow.add(blurred)
                        }
                        if (!source.isRecycled) {
                            recycleNow.add(source)
                        }
                    }
                    BlurFinishAction.COMMIT_BLURRED -> {
                        if (blurred != null) {
                            val previous = activeBitmap
                            activeBitmap = blurred
                            pendingRaw = null
                            updated = true
                            if (previous != null && previous !== blurred && !previous.isRecycled) {
                                recycleNow.add(previous)
                            }
                            if (source !== previous && source !== blurred && !source.isRecycled) {
                                recycleNow.add(source)
                            }
                        }
                    }
                    BlurFinishAction.KEEP_EXISTING -> Unit
                }
            }
            if (updated && blurred != null) {
                targetDrawable.updateBackdrop(blurred, preBlurred = true)
                backdropVersion += 1
                UiPerfMetrics.record(UiPerfMetrics.METRIC_CONTENT_GLASS_BUILD, elapsedMs, tag)
            }
            recycleNow.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    fun release() {
        val toRecycle = ArrayList<Bitmap>(2)
        val released = synchronized(bitmapLock) {
            val decision = lifecycle.release()
            if (!decision.firstRelease) return@synchronized false
            val bmp = activeBitmap
            val raw = pendingRaw
            activeBitmap = null
            if (decision.recyclePendingRawNow) {
                pendingRaw = null
                if (bmp != null && !bmp.isRecycled) toRecycle.add(bmp)
                if (raw != null && raw !== bmp && !raw.isRecycled) toRecycle.add(raw)
            } else {
                // 后台模糊正在读取 raw：由 worker 结束时回收 raw；此处只回收与 raw 不同的已提交位图。
                if (bmp != null && bmp !== raw && !bmp.isRecycled) toRecycle.add(bmp)
            }
            true
        }
        if (!released) return
        fallbackScope = null
        glassDrawable?.updateBackdrop(null, preBlurred = true)
        toRecycle.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
    }
}

internal fun prepareContentGlassBackdrop(
    context: Context,
    host: ContentBackdropHost? = context.findContentBackdropHost(),
    targetWidthPx: Int,
    targetHeightPx: Int,
    cornerRadiusPx: Float,
    corners: SurfaceCorners,
    gravity: BackdropCropGravity,
    strokeColor: Int = UiCorner.borderLineColor(context),
    strokeWidthPx: Int = context.resources.displayMetrics.density.toInt().coerceAtLeast(1),
    tintBaseColor: Int? = null,
    modeOverride: String? = null,
    includeClearShell: Boolean = true
): ContentGlassBackdropHandle? {
    val mode = modeOverride?.takeIf { it in GlassMaterialPreset.modes } ?: resolvedExploreGlassMode()
    val rawTintBase = tintBaseColor ?: host?.contentGlassTintBaseColor() ?: context.dialogSurfaceColor
    val tint = ColorUtils.blendColors(rawTintBase, context.dialogSurfaceColor, CONTENT_TINT_THEME_WEIGHT)
    if (mode == GlassMaterialPreset.CLEAR) {
        if (!includeClearShell || !GlassSurface.dialogClearAllowed(context, modeOverride)) return null
        return ContentGlassBackdropHandle(
            drawable = GlassMaterialPreset.createSolidShellDrawable(
                fillColor = GlassMaterialPreset.clearSurfaceColor(tint),
                borderColor = strokeColor,
                cornerRadiusPx = cornerRadiusPx,
                oval = false,
                strokeWidthPx = strokeWidthPx
            ),
            isFrosted = true,
            glassDrawable = null,
            rawBitmap = null,
            blurRadius = 0,
            mode = ContentGlassPipelineMode.SKIP
        )
    }
    if (!isContentGlassAllowed(context, modeOverride)) return null
    val resolvedHost = host ?: return null
    val metrics = context.resources.displayMetrics
    val targetWidth = (targetWidthPx / CONTENT_BACKDROP_DOWNSCALE).toInt().coerceAtLeast(1)
    val targetHeight = (targetHeightPx / CONTENT_BACKDROP_DOWNSCALE).toInt().coerceAtLeast(1)
    val params = GlassMaterialPreset.current(mode)
    val blurRadius = ExploreGlassBackdrop.exploreSoftwareBlurRadius(params.blurDp, metrics.density)
    val pipelineMode = ContentGlassPipelinePolicy.selectMode(
        sdkInt = Build.VERSION.SDK_INT,
        blurDp = params.blurDp,
        softwareBlurRadius = blurRadius
    )
    if (pipelineMode == ContentGlassPipelineMode.SKIP) return null

    val startNanos = System.nanoTime()
    val raw = resolvedHost.captureRawContentBackdrop(
        gravity = gravity,
        targetWidth = targetWidth,
        targetHeight = targetHeight
    ) ?: resolvedHost.captureContentBackdrop(
        gravity = gravity,
        targetWidth = targetWidth,
        targetHeight = targetHeight,
        blurRadius = CONTENT_BACKDROP_RAW_BLUR_SENTINEL
    ) ?: return null

    var handleRef: ContentGlassBackdropHandle? = null
    val gpuBlurSigmaPx = if (pipelineMode == ContentGlassPipelineMode.GPU_LIQUID) {
        ContentGlassPipelinePolicy.computeGpuBlurSigmaPx(params.blurDp, metrics.density)
    } else {
        0f
    }
    val drawable = GlassLiquidBackdropDrawable(
        context = context,
        backdrop = if (pipelineMode == ContentGlassPipelineMode.GPU_LIQUID) raw else null,
        material = params,
        density = metrics.density,
        cornerRadiusPx = cornerRadiusPx,
        corners = corners,
        strokeColor = strokeColor,
        strokeWidthPx = strokeWidthPx.toFloat(),
        tintColor = ColorUtils.withAlpha(tint, CONTENT_GLASS_TINT_ALPHA),
        surfaceRgb = glassFrostSurfaceRgb(lightBase = ColorUtils.isColorLight(tint)),
        shell = params.shell,
        blurSigmaPx = gpuBlurSigmaPx,
        backdropIsPreBlurred = pipelineMode != ContentGlassPipelineMode.GPU_LIQUID,
        onLiquidFallback = if (pipelineMode == ContentGlassPipelineMode.GPU_LIQUID) {
            { handleRef?.triggerLiquidFallback() }
        } else {
            null
        }
    )
    val handle = ContentGlassBackdropHandle(
        drawable = drawable,
        isFrosted = true,
        glassDrawable = drawable,
        rawBitmap = raw,
        blurRadius = blurRadius,
        mode = pipelineMode
    )
    handleRef = handle
    if (pipelineMode == ContentGlassPipelineMode.GPU_LIQUID) {
        val elapsedMs = (System.nanoTime() - startNanos).coerceAtLeast(0L) / 1_000_000.0
        UiPerfMetrics.record(UiPerfMetrics.METRIC_CONTENT_GLASS_BUILD, elapsedMs, "gpu_liquid")
    }
    return handle
}

internal const val CONTENT_BACKDROP_DOWNSCALE = 3f
internal const val CONTENT_GLASS_TINT_ALPHA = 0.74f
internal const val CONTENT_TINT_THEME_WEIGHT = 0.68f

internal fun isContentGlassAllowed(context: Context, modeOverride: String? = null): Boolean {
    val mode = modeOverride?.takeIf { it in GlassMaterialPreset.modes } ?: resolvedExploreGlassMode()
    return when (mode) {
        GlassMaterialPreset.SOLID, GlassMaterialPreset.CLEAR -> false
        else -> GlassSurface.isAvailable(GlassSamplingDomain.WALLPAPER, context, modeOverride)
    }
}


