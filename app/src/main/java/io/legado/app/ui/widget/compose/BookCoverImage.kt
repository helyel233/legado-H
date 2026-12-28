package io.legado.app.ui.widget.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF as AndroidRectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import io.legado.app.constant.AppPattern
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.CoverDisplayResolver
import io.legado.app.help.CoverMemoryCache
import io.legado.app.help.CoverThumbnailCache
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.help.config.CoverCollectionManager.isRealCoverPath
import io.legado.app.help.glide.HtmlCoverRenderer
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.lib.theme.fallbackCoverStrokeColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.model.BookCover
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.textHeight
import io.legado.app.utils.toStringArray
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val BOOK_COVER_ASPECT_RATIO = 0.75f
private const val COVER_THUMB_WIDTH = 240
private const val COVER_THUMB_HEIGHT = 320

/** 单次封面请求超时；超时视为挂起，按失败处理 */
private const val COVER_LOAD_TIMEOUT_MS = 12_000L

/** 最多尝试次数（含首次） */
private const val COVER_LOAD_ATTEMPTS = 2

/** 相邻两次尝试的间隔 */
private const val COVER_LOAD_RETRY_DELAY_MS = 1500L

private var cachedDefaultDrawable: Drawable? = null
private var cachedDefaultBitmap: Bitmap? = null
private val COVER_STYLE_SHAPES: Map<CoverImageView.CoverStyle, RoundedCornerShape> =
    CoverImageView.CoverStyle.entries.associateWith { RoundedCornerShape(it.radiusDp.dp) }

@Composable
fun BookCoverImage(
    book: Book,
    modifier: Modifier = Modifier,
    style: CoverImageView.CoverStyle = CoverImageView.CoverStyle.LIST,
    loadOnlyWifi: Boolean = AppConfig.loadCoverOnlyWifi,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    preferThumb: Boolean = true,
    fillBounds: Boolean = false,
    appearanceVersion: Int = 0,
    onBoundsChanged: ((Rect) -> Unit)? = null
) {
    val display = remember(
        book.bookUrl,
        book.getDisplayCover(),
        book.name,
        book.author,
        book.origin,
        AppConfig.useDefaultCover,
        CoverCollectionManager.selectionKey()
    ) {
        CoverDisplayResolver.resolve(book)
    }
    BookCoverImage(
        path = display.path,
        name = display.name,
        author = display.author,
        sourceOrigin = display.sourceOrigin,
        modifier = modifier,
        style = style,
        loadOnlyWifi = loadOnlyWifi,
        fragment = fragment,
        lifecycle = lifecycle,
        preferThumb = preferThumb,
        forcePath = display.forcePath,
        allowNameOverlay = display.allowNameOverlay,
        fillBounds = fillBounds,
        appearanceVersion = appearanceVersion,
        onBoundsChanged = onBoundsChanged
    )
}

@Composable
fun BookCoverImage(
    book: SearchBook,
    modifier: Modifier = Modifier,
    style: CoverImageView.CoverStyle = CoverImageView.CoverStyle.LIST,
    loadOnlyWifi: Boolean = AppConfig.loadCoverOnlyWifi,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    preferThumb: Boolean = true,
    fillBounds: Boolean = false,
    appearanceVersion: Int = 0,
    onBoundsChanged: ((Rect) -> Unit)? = null
) {
    val display = remember(
        book.bookUrl,
        book.coverUrl,
        book.name,
        book.author,
        book.origin,
        AppConfig.useDefaultCover,
        CoverCollectionManager.selectionKey()
    ) {
        CoverDisplayResolver.resolve(book)
    }
    BookCoverImage(
        path = display.path,
        name = display.name,
        author = display.author,
        sourceOrigin = display.sourceOrigin,
        modifier = modifier,
        style = style,
        loadOnlyWifi = loadOnlyWifi,
        fragment = fragment,
        lifecycle = lifecycle,
        preferThumb = preferThumb,
        forcePath = display.forcePath,
        allowNameOverlay = display.allowNameOverlay,
        fillBounds = fillBounds,
        appearanceVersion = appearanceVersion,
        onBoundsChanged = onBoundsChanged
    )
}

@Composable
fun BookCoverImage(
    path: String?,
    name: String?,
    author: String?,
    sourceOrigin: String?,
    modifier: Modifier = Modifier,
    style: CoverImageView.CoverStyle = CoverImageView.CoverStyle.LIST,
    loadOnlyWifi: Boolean = AppConfig.loadCoverOnlyWifi,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    preferThumb: Boolean = true,
    forcePath: Boolean = false,
    allowNameOverlay: Boolean? = null,
    fillBounds: Boolean = false,
    appearanceVersion: Int = 0,
    onBoundsChanged: ((Rect) -> Unit)? = null
) {
    val context = LocalContext.current
    @Suppress("UNUSED_VARIABLE")
    val observedAppearanceVersion = appearanceVersion
    val defaultBitmap = rememberDefaultCoverBitmap()
    val cleanName = remember(name) { name?.replace(AppPattern.bdRegex, "")?.trim() }
    val cleanAuthor = remember(author) { author?.replace(AppPattern.bdRegex, "")?.trim() }
    val useThumb = preferThumb && !AppConfig.loadCoverHighQuality
    val hasRealCover = remember(path) { path.isRealCoverPath() }
    // HTML 模板封面：无真实封面地址时用用户配置的 HTML 模板生成，模板自带书名作者，不叠加书名
    val htmlCover = path.isNullOrBlank() && HtmlCoverRenderer.isApplicable(cleanName)
    val drawNameOverlay = !htmlCover && (allowNameOverlay
        ?: ((AppConfig.useDefaultCover && !forcePath) || !hasRealCover))
    val thumbKey = remember(sourceOrigin, path, cleanName, cleanAuthor) {
        "$sourceOrigin|$path|$cleanName|$cleanAuthor"
    }
    val loadKey = coverLoadKey(
        path = path,
        cleanName = cleanName,
        cleanAuthor = cleanAuthor,
        sourceOrigin = sourceOrigin,
        loadOnlyWifi = loadOnlyWifi,
        useThumb = useThumb,
        forcePath = forcePath,
        allowNameOverlay = allowNameOverlay
    )
    var bitmap by remember(loadKey, defaultBitmap) {
        // 组合重启（tab 切回/视图重建）时先用进程缓存里自己持有的封面位图做初值，
        // 避免整屏封面先闪默认封面再异步加载回来（打开书架页的毫秒级刷新观感）
        mutableStateOf(CoverMemoryCache.get(loadKey) ?: defaultBitmap)
    }

    LaunchedEffect(loadKey, context, fragment, lifecycle) {
        CoverMemoryCache.get(loadKey)?.let {
            bitmap = it
            return@LaunchedEffect
        }
        bitmap = defaultBitmap
        if (AppConfig.useDefaultCover && !forcePath) return@LaunchedEffect
        if (htmlCover) {
            bitmap = HtmlCoverRenderer.load(cleanName.orEmpty(), cleanAuthor) ?: defaultBitmap
            return@LaunchedEffect
        }
        var thumbFile: java.io.File? = null
        if (useThumb) {
            val cachedThumb = CoverThumbnailCache.peekExisting(thumbKey)
            if (cachedThumb != null || !CoverThumbnailCache.isKnownMissing(thumbKey)) {
                val decoded = withContext(Dispatchers.IO) {
                    val resolved = cachedThumb ?: CoverThumbnailCache.existingOnIo(context, thumbKey)
                    thumbFile = resolved
                    if (resolved == null) {
                        null
                    } else {
                        val own = decodeCoverThumbFile(resolved)
                        if (own == null && !resolved.exists()) {
                            CoverThumbnailCache.invalidateKey(thumbKey)
                            thumbFile = null
                        }
                        own
                    }
                }
                if (decoded != null) {
                    CoverMemoryCache.put(loadKey, decoded)
                    bitmap = decoded
                    return@LaunchedEffect
                }
            }
        }
        var loaded: Bitmap? = null
        for (attempt in 0 until COVER_LOAD_ATTEMPTS) {
            val bmp = withTimeoutOrNull(COVER_LOAD_TIMEOUT_MS) {
                loadCoverBitmapOnce(
                    context, path, sourceOrigin, loadOnlyWifi,
                    useThumb, thumbFile, fragment, lifecycle
                )
            }
            if (bmp != null) {
                loaded = bmp
                bitmap = bmp
                if (useThumb && thumbFile == null) {
                    CoverThumbnailCache.saveAsync(
                        context,
                        thumbKey,
                        BitmapDrawable(context.resources, bmp)
                    )
                    // Glide 位图可能被其 BitmapPool 回收复用，拷贝一份自己持有的进缓存，
                    // 下次组合重启即可无缝续显，不再闪默认封面
                    withContext(Dispatchers.IO) {
                        runCatching {
                            bmp.takeIf { !it.isRecycled }
                                ?.copy(Bitmap.Config.ARGB_8888, false)
                        }.getOrNull().let { CoverMemoryCache.put(loadKey, it) }
                    }
                }
                break
            }
            if (attempt < COVER_LOAD_ATTEMPTS - 1) delay(COVER_LOAD_RETRY_DELAY_MS)
        }
        if (loaded == null) bitmap = defaultBitmap
    }

    val currentOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val themeSignature = LocalLegadoTokens.current?.paletteSignature ?: rememberThemeUiPalette().signature
    val coverShadowEnabled = remember(themeSignature) { AppConfig.bookCoverShadow }
    val shape = COVER_STYLE_SHAPES[style] ?: RoundedCornerShape(style.radiusDp.dp)
    val frameModifier = modifier
        .then(if (fillBounds) Modifier else Modifier.aspectRatio(BOOK_COVER_ASPECT_RATIO))
        .then(
            if (currentOnBoundsChanged != null) {
                Modifier.onGloballyPositioned { coordinates ->
                    currentOnBoundsChanged?.invoke(coordinates.boundsInRoot())
                }
            } else {
                Modifier
            }
        )
        .coverOuterShadow(style, coverShadowEnabled)
        .clip(shape)

    val activeBitmap = bitmap.takeIf { !it.isRecycled } ?: defaultBitmap
    val imageBitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() }
    Box(modifier = frameModifier) {
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        if (drawNameOverlay && BookCover.drawBookName && !cleanName.isNullOrBlank()) {
            BookCoverNameOverlay(
                name = cleanName,
                author = cleanAuthor,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

private fun Modifier.coverOuterShadow(
    style: CoverImageView.CoverStyle,
    enabled: Boolean
): Modifier {
    if (!enabled || style.elevationDp <= 0f) return this
    return drawWithCache {
        val radius = style.radiusDp.dp.toPx()
        val blurRadius = maxOf(1f, style.elevationDp.dp.toPx() * 1.35f)
        val spread = blurRadius * 2.5f
        val shadowAlpha = (0.10f + style.elevationDp * 0.018f).coerceIn(0.12f, 0.22f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((shadowAlpha * 255).roundToInt(), 0, 0, 0)
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val coverRect = AndroidRectF(0f, 0f, size.width, size.height)
        val layerRect = AndroidRectF(-spread, -spread, size.width + spread, size.height + spread)
        onDrawBehind {
            drawContext.canvas.nativeCanvas.apply {
                val saveCount = saveLayer(layerRect, null)
                drawRoundRect(coverRect, radius, radius, shadowPaint)
                drawRoundRect(coverRect, radius, radius, clearPaint)
                restoreToCount(saveCount)
            }
        }
    }
}

@Composable
private fun BookCoverNameOverlay(
    name: String,
    author: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val themeSignature = rememberThemeUiPalette().signature
    val strokeColor = remember(context, themeSignature) { context.fallbackCoverStrokeColor }
    val nameColor = remember(context, themeSignature) { context.titleTextColor }
    val authorColor = remember(context, themeSignature) { context.secondaryTextColor }
    Canvas(modifier = modifier) {
        val viewWidth = size.width
        val viewHeight = size.height
        if (viewWidth <= 0f || viewHeight <= 0f) return@Canvas
        var startX = viewWidth * 0.2f
        var startY = viewHeight * 0.2f
        val namePaint = TextPaint().apply {
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        name.toStringArray().let { chars ->
            var line = 0
            namePaint.textSize = viewWidth / 7f
            namePaint.strokeWidth = namePaint.textSize / 6f
            chars.forEachIndexed { index, char ->
                namePaint.color = strokeColor
                namePaint.style = Paint.Style.STROKE
                drawContext.canvas.nativeCanvas.drawText(char, startX, startY, namePaint)
                namePaint.color = nameColor
                namePaint.style = Paint.Style.FILL
                drawContext.canvas.nativeCanvas.drawText(char, startX, startY, namePaint)
                startY += namePaint.textHeight
                if (startY > viewHeight * 0.9f) {
                    if (chars.size - index - 1 == 1) {
                        startY -= namePaint.textHeight / 5f
                        namePaint.textSize = viewWidth / 9f
                        return@forEachIndexed
                    }
                    startX += namePaint.textSize
                    line++
                    namePaint.textSize = viewWidth / 10f
                    startY = viewHeight * 0.2f + namePaint.textHeight * line
                } else if (startY > viewHeight * 0.8f && chars.size - index - 1 > 2) {
                    startX += namePaint.textSize
                    line++
                    namePaint.textSize = viewWidth / 10f
                    startY = viewHeight * 0.2f + namePaint.textHeight * line
                }
            }
        }
        if (!BookCover.drawBookAuthor) return@Canvas
        val authorPaint = TextPaint(namePaint).apply {
            typeface = Typeface.DEFAULT
        }
        author?.toStringArray()?.let { chars ->
            authorPaint.textSize = viewWidth / 10f
            authorPaint.strokeWidth = authorPaint.textSize / 5f
            startX = viewWidth * 0.8f
            startY = viewHeight * 0.95f - chars.size * authorPaint.textHeight
            startY = maxOf(startY, viewHeight * 0.3f)
            chars.forEach { char ->
                authorPaint.color = strokeColor
                authorPaint.style = Paint.Style.STROKE
                drawContext.canvas.nativeCanvas.drawText(char, startX, startY, authorPaint)
                authorPaint.color = authorColor
                authorPaint.style = Paint.Style.FILL
                drawContext.canvas.nativeCanvas.drawText(char, startX, startY, authorPaint)
                startY += authorPaint.textHeight
                if (startY > viewHeight * 0.95f) {
                    return@let
                }
            }
        }
    }
}

@Composable
private fun rememberDefaultCoverBitmap(): Bitmap {
    val drawable = BookCover.defaultDrawable
    return remember(drawable) {
        defaultCoverBitmap(drawable)
    }
}

private fun defaultCoverBitmap(drawable: Drawable): Bitmap {
    cachedDefaultBitmap?.takeIf {
        cachedDefaultDrawable === drawable && !it.isRecycled
    }?.let {
        return it
    }
    return drawable.toBitmap(width = COVER_THUMB_WIDTH, height = COVER_THUMB_HEIGHT).also {
        cachedDefaultDrawable = drawable
        cachedDefaultBitmap = it
    }
}

/**
 * 封面内存缓存 key。
 *
 * **必须与 BookCoverImage 内部用的 key 完全一致**，否则封面预热写进去的位图
 * 首屏命中不了（表现为"预热点用没有"）。
 *
 * key 里每一项都不是凑数的，改任何一项都会让旧缓存全部失效：
 * - path / cleanName / cleanAuthor / sourceOrigin：同一本书不同封面、不同书名的区分
 * - useDefaultCover / loadCoverHighQuality：用户改了这两个开关，封面形态就变了
 * - CoverCollectionManager.selectionKey()：封面集选中的那一个变了，封面就换人
 * - useThumb / forcePath / allowNameOverlay：决定走缩略图还是原图、要不要书名覆盖
 * - identityHashCode(BookCover.defaultDrawable)：默认封面 drawable 换了实例（主题切换）
 */
internal fun coverLoadKey(
    path: String?,
    cleanName: String?,
    cleanAuthor: String?,
    sourceOrigin: String?,
    loadOnlyWifi: Boolean,
    useThumb: Boolean,
    forcePath: Boolean,
    allowNameOverlay: Boolean?
): String {
    return listOf(
        path.orEmpty(),
        cleanName.orEmpty(),
        cleanAuthor.orEmpty(),
        sourceOrigin.orEmpty(),
        loadOnlyWifi.toString(),
        AppConfig.useDefaultCover.toString(),
        AppConfig.loadCoverHighQuality.toString(),
        CoverCollectionManager.selectionKey(),
        useThumb.toString(),
        forcePath.toString(),
        allowNameOverlay.toString(),
        System.identityHashCode(BookCover.defaultDrawable).toString()
    ).joinToString("|")
}

/**
 * 自己解码封面缩略图文件（CoverThumbnailCache 落盘的 240x320 文件）：
 * 位图归本模块所有，可安全进进程缓存；Glide 经 BitmapPool 回收复用的位图则不能缓存。
 */
internal fun decodeCoverThumbFile(file: java.io.File): Bitmap? {
    if (!file.isFile || file.length() <= 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > COVER_THUMB_WIDTH * 2 &&
        bounds.outHeight / sampleSize > COVER_THUMB_HEIGHT * 2
    ) {
        sampleSize *= 2
    }
    return runCatching {
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        )
    }.getOrNull()
}

private fun Drawable?.toCoverBitmap(fallback: Bitmap): Bitmap {
    val drawable = this ?: return fallback
    return (drawable as? BitmapDrawable)?.bitmap?.takeIf { !it.isRecycled }
        ?: runCatching {
            drawable.toBitmap(width = COVER_THUMB_WIDTH, height = COVER_THUMB_HEIGHT)
        }.getOrDefault(fallback)
}

/**
 * 单次封面请求，移植自 Max 版 loadCoverDrawableOnce：
 * 以挂起方式等待 Glide 结果，失败返回 null，配合外部 [withTimeoutOrNull]
 * 覆盖「请求一直无回调」的挂起场景，实现失败/挂起后有界重试。
 */
private suspend fun loadCoverBitmapOnce(
    context: Context,
    path: String?,
    sourceOrigin: String?,
    loadOnlyWifi: Boolean,
    useThumb: Boolean,
    thumbFile: java.io.File?,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
): Bitmap? = suspendCancellableCoroutine { cont ->
    // 先在协程存活时取到 RequestManager：取消回调里 Activity 可能已 destroy，
    // 那时再 Glide.with(context) 会抛 "You cannot start a load for a destroyed activity"
    val requestManager = Glide.with(context)
    val target = object : CustomTarget<Bitmap>() {
        override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
            when {
                cont.isActive && !resource.isRecycled -> cont.resume(resource, null)
                cont.isActive -> cont.resume(null, null)
            }
        }

        override fun onLoadCleared(placeholder: Drawable?) = Unit

        override fun onLoadFailed(errorDrawable: Drawable?) {
            if (cont.isActive) cont.resume(null, null)
        }
    }
    cont.invokeOnCancellation {
        runCatching { requestManager.clear(target) }
    }
    var options = RequestOptions()
        .format(DecodeFormat.PREFER_ARGB_8888)
        .disallowHardwareConfig()
        .set(OkHttpModelLoader.loadOnlyWifiOption, loadOnlyWifi)
    if (sourceOrigin != null) {
        options = options.set(OkHttpModelLoader.sourceOriginOption, sourceOrigin)
    }
    val builder = when {
        thumbFile != null -> ImageLoader.loadBitmap(context, thumbFile.absolutePath)
        fragment != null && lifecycle != null -> runCatching {
            ImageLoader.loadBitmap(fragment, lifecycle, path)
        }.getOrElse {
            ImageLoader.loadBitmap(context, path)
        }
        else -> ImageLoader.loadBitmap(context, path)
    }
    builder
        .apply(options)
        .let { if (thumbFile == null) it.placeholder(BookCover.defaultDrawable) else it }
        .error(BookCover.defaultDrawable)
        .priority(if (useThumb) Priority.HIGH else Priority.NORMAL)
        // 高清模式保持 SIZE_ORIGINAL：改成按屏幕尺寸 override 会让小尺寸封面被 Glide
        // 放大到屏幕分辨率解码（低分辨率封面很常见），内存占用反而成倍增加
        .override(
            if (useThumb) COVER_THUMB_WIDTH else Target.SIZE_ORIGINAL,
            if (useThumb) COVER_THUMB_HEIGHT else Target.SIZE_ORIGINAL
        )
        .centerCrop()
        .into(target)
}
