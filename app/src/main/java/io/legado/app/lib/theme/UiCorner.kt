package io.legado.app.lib.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.pkg.WallpaperScaleMode
import io.legado.app.help.config.pkg.WallpaperTransform
import io.legado.app.help.config.pkg.drawTransformedBitmap
import io.legado.app.lib.theme.UiCorner
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import splitties.init.appCtx
import java.io.File

object UiCorner {

    /** 评论快照等轻量操作按钮的软选择背景（legadoC 移植简化版）。 */
    fun softActionSelector(defaultColor: Int, pressedColor: Int, radius: Float): android.graphics.drawable.StateListDrawable {
        val border = runCatching { borderLineColor(appCtx) }.getOrNull()
        if (border != null) {
            return actionStrokeSelector(defaultColor, pressedColor, radius, 1.dpToPx(), border)
        }
        fun rounded(color: Int): android.graphics.drawable.GradientDrawable {
            return android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = radius
                setColor(color)
            }
        }
        return android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), rounded(pressedColor))
            addState(intArrayOf(android.R.attr.state_selected), rounded(pressedColor))
            addState(intArrayOf(), rounded(defaultColor))
        }
    }

    fun themeSurfaceCardColor(context: android.content.Context): Int {
        return androidx.core.content.ContextCompat.getColor(context, R.color.background_card)
    }

    fun themeSurfaceMutedColor(context: android.content.Context): Int {
        return androidx.core.content.ContextCompat.getColor(context, R.color.background_menu)
    }

    /** legado-H 简化版：无弹窗透明度配置，恒为不透明 */
    fun dialogSurfaceAlpha(): Float = 1f

    /** legado-H 简化版：书架合集拼贴封面不做透明处理 */
    fun bookshelfCoverAlpha(): Float = 1f

    fun bookshelfCoverSurfaceColor(color: Int): Int = color

    private var panelBitmapKey: String? = null
    private var panelBitmap: Bitmap? = null

    fun scale(): Float {
        return AppConfig.uiCornerScale.coerceIn(0f, 3f)
    }

    fun panelRadius(context: Context): Float {
        return context.resources.getDimension(R.dimen.ui_panel_radius) * scale()
    }

    fun actionRadius(context: Context): Float {
        return SurfaceHierarchyDerivation.computeActionRadiusPx(
            panelBasePx = context.resources.getDimension(R.dimen.ui_panel_radius),
            scale = scale(),
            density = context.resources.displayMetrics.density
        )
    }

    fun scaledDp(value: Float): Float {
        return value.dpToPx() * scale()
    }

    fun searchRadius(value: Float): Float {
        return if (AppConfig.uiCornerSearchFollow) {
            scaledDp(value)
        } else {
            value.dpToPx()
        }
    }

    fun replyRadius(value: Float): Float {
        return if (AppConfig.uiCornerReplyFollow) {
            scaledDp(value)
        } else {
            value.dpToPx()
        }
    }

    fun effectMode(): String = "solid"

    fun layoutAlpha(): Float {
        return AppConfig.uiLayoutAlpha.coerceIn(0, 100) / 100f
    }

    fun surfaceColor(color: Int, pressed: Boolean = false): Int {
        val alpha = (layoutAlpha() + if (pressed) 0.08f else 0f).coerceIn(0f, 1f)
        return ColorUtils.setAlphaComponent(color, (alpha * 255).toInt())
    }

    fun effectStrokeColor(color: Int): Int {
        val base = if (ColorUtils.calculateLuminance(color) > 0.5) Color.BLACK else Color.WHITE
        val alpha = 0.10f
        return ColorUtils.setAlphaComponent(base, (alpha.coerceIn(0f, 0.5f) * 255).toInt())
    }

    private fun roundedColor(color: Int, radius: Float, pressed: Boolean, transparent: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(if (transparent) surfaceColor(color, pressed) else color)
        }
    }

    fun rounded(color: Int, radius: Float): GradientDrawable {
        return roundedColor(color, radius, false, true)
    }

    fun opaqueRounded(color: Int, radius: Float): GradientDrawable {
        return roundedColor(color, radius, false, false)
    }

    fun panelRounded(context: Context, color: Int, radius: Float): Drawable {
        val border = panelBorderColor(context)
        val base = if (border != null) {
            roundedStroke(color, radius, 1.dpToPx(), border)
        } else {
            rounded(color, radius)
        }
        val image = panelImageDrawable(context, radius)
        if (image == null) {
            return base
        }
        if (border == null) {
            return LayerDrawable(arrayOf(base, image))
        }
        return LayerDrawable(
            arrayOf(
                base,
                image,
                strokeOnly(radius, 1.dpToPx(), border)
            )
        )
    }

    fun panelRoundedStroke(
        context: Context,
        color: Int,
        radius: Float,
        strokeWidth: Int,
        strokeColor: Int
    ): Drawable {
        val border = applyPanelBorderAlpha(context, strokeColor)
        val base = roundedStroke(color, radius, strokeWidth, border)
        val image = panelImageDrawable(context, radius) ?: return base
        return LayerDrawable(arrayOf(base, image, strokeOnly(radius, strokeWidth, border)))
    }

    fun panelInsetStrokeDrawable(
        context: Context,
        color: Int,
        radius: Float
    ): Drawable {
        return PanelInsetStrokeDrawable(
            color = surfaceColor(color),
            radius = radius,
            panelImage = panelImageDrawable(context, radius),
            strokeColor = panelBorderColor(context)
        )
    }

    fun panelImageDrawable(
        context: Context,
        radius: Float,
        alphaMultiplier: Float = 1f
    ): Drawable? {
        val path = context.getPrefString(
            if (AppConfig.isNightTheme) PreferKey.panelBgImageN else PreferKey.panelBgImage
        )
        val bitmap = loadPanelBitmap(path) ?: return null
        val mode = context.getPrefString(
            if (AppConfig.isNightTheme) PreferKey.panelBgScaleTypeN else PreferKey.panelBgScaleType
        ) ?: ThemeConfig.PANEL_BG_CROP
        val transform = WallpaperTransform.decode(
            context.getPrefString(
                if (AppConfig.isNightTheme) PreferKey.panelBgTransformN else PreferKey.panelBgTransform
            )
        ) ?: WallpaperTransform.fromLegacyPanelScaleType(mode)
        return RoundedBitmapDrawable(
            bitmap = bitmap,
            radius = radius,
            fitInside = transform.mode == WallpaperScaleMode.FIT,
            alphaMultiplier = alphaMultiplier,
            transform = transform
        )
    }

    fun warmPanelBitmap(context: Context = appCtx) {
        val path = context.getPrefString(
            if (AppConfig.isNightTheme) PreferKey.panelBgImageN else PreferKey.panelBgImage
        )
        loadPanelBitmap(path)
    }

    fun roundedStroke(color: Int, radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
        return rounded(color, radius).apply {
            setStroke(strokeWidth, strokeColor)
        }
    }

    fun strokeOnly(radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.TRANSPARENT)
            setStroke(strokeWidth, strokeColor)
        }
    }

    fun opaqueRoundedStroke(color: Int, radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
        return opaqueRounded(color, radius).apply {
            setStroke(strokeWidth, strokeColor)
        }
    }

    fun actionSelector(defaultColor: Int, pressedColor: Int, radius: Float): StateListDrawable {
        // 所有走通用 action 背景的按钮 / 栏位统一取主题包「边框线色」描边。
        // 单测等无 Application 环境取不到 appCtx 时回退到无描边旧行为，不影响纯函数测试。
        val border = runCatching { borderLineColor(appCtx) }.getOrNull()
        if (border != null) {
            return actionStrokeSelector(defaultColor, pressedColor, radius, 1.dpToPx(), border)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), roundedColor(pressedColor, radius, true, false))
            addState(intArrayOf(android.R.attr.state_selected), roundedColor(pressedColor, radius, true, false))
            addState(intArrayOf(), opaqueRounded(defaultColor, radius))
        }
    }

    fun actionStrokeSelector(
        defaultColor: Int,
        pressedColor: Int,
        radius: Float,
        strokeWidth: Int,
        strokeColor: Int
    ): StateListDrawable {
        return StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed),
                roundedColor(pressedColor, radius, true, false).apply {
                    setStroke(strokeWidth, strokeColor)
                }
            )
            addState(
                intArrayOf(android.R.attr.state_selected),
                roundedColor(pressedColor, radius, true, false).apply {
                    setStroke(strokeWidth, strokeColor)
                }
            )
            addState(intArrayOf(), opaqueRoundedStroke(defaultColor, radius, strokeWidth, strokeColor))
        }
    }

    fun loadPanelBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank() || path.startsWith("http", ignoreCase = true)) {
            panelBitmapKey = null
            panelBitmap = null
            return null
        }
        val file = File(path)
        if (!file.exists()) {
            panelBitmapKey = null
            panelBitmap = null
            return null
        }
        val key = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
        panelBitmap?.takeIf { panelBitmapKey == key && !it.isRecycled }?.let { return it }
        return kotlin.runCatching {
            BitmapUtils.decodeBitmap(file.absolutePath, 1080, 1080)
        }.getOrNull()?.also {
            panelBitmapKey = key
            panelBitmap = it
        }
    }

    /**
     * 边框线色的唯一读取入口：
     * - 墨水屏：强制返回纯黑 `#FF000000` 1dp 实线；
     * - 主题包自定义 HEX（`panelBorderColor` / `panelBorderColorN`）或旧版 `glassStrokeColor`：
     *   按用户选择的颜色与 `panelBorderAlpha` 渲染；
     * - 未自定义（默认跟随）：不再回落 100% 不透明强调色，而是通过
     *   [SurfaceHierarchyDerivation.deriveDefaultBorderLineColor] 派生 8.5%~12.5% 柔和同系微边，
     *   若用户主动调低 `panelBorderAlpha` 则按比例缩放。
     */
    fun borderLineColor(
        context: Context,
        borderAlphaPercent: Int = panelBorderAlpha(context)
    ): Int {
        if (AppConfig.isEInkMode) {
            return Color.BLACK
        }
        val clampedAlphaPercent = borderAlphaPercent.coerceIn(0, 100)
        val key = if (AppConfig.isNightTheme) PreferKey.panelBorderColorN else PreferKey.panelBorderColor
        val custom = context.getPrefString(key)?.takeIf { it.isNotBlank() }
            ?.let { runCatching { it.toColorInt() }.getOrNull() }
        val legacy = context.getPrefString(PreferKey.glassStrokeColor)?.toIntOrNull()
        val explicit = custom ?: legacy
        if (explicit != null) {
            val alpha = (clampedAlphaPercent * 255 / 100).coerceIn(0, 255)
            return ColorUtils.setAlphaComponent(explicit, alpha)
        }
        val baseBorder = SurfaceHierarchyDerivation.deriveDefaultBorderLineColor(
            surfaceArgb = context.themeCardColorOrDefault(),
            accentArgb = ThemeStore.accentColor(context),
            isNight = AppConfig.isNightTheme,
            isEInk = false
        )
        val userAlphaFactor = clampedAlphaPercent / 100f
        val finalAlpha = (Color.alpha(baseBorder) * userAlphaFactor).toInt().coerceIn(0, 255)
        return ColorUtils.setAlphaComponent(baseBorder, finalAlpha)
    }

    /**
     * 兼容旧调用点：现在边框线色恒有值（跟随强调色是默认档），因此本函数不再返回 null。
     * 保留 Int? 签名是为了不动 40+ 个 `if (border != null)` 的调用处。
     */
    fun panelBorderColor(
        context: Context,
        borderAlphaPercent: Int = panelBorderAlpha(context)
    ): Int? = borderLineColor(context, borderAlphaPercent)

    fun panelBorderAlpha(context: Context): Int {
        val key = if (AppConfig.isNightTheme) PreferKey.panelBorderAlphaN else PreferKey.panelBorderAlpha
        return context.getPrefInt(key, 100).coerceIn(0, 100)
    }

    private fun applyPanelBorderAlpha(context: Context, color: Int): Int {
        val alpha = panelBorderAlpha(context) * 255 / 100
        return ColorUtils.setAlphaComponent(color, alpha.coerceIn(0, 255))
    }

    class RoundedBitmapDrawable(
        private val bitmap: Bitmap,
        private val radius: Float,
        private val fitInside: Boolean,
        alphaMultiplier: Float = 1f,
        private val transform: WallpaperTransform = if (fitInside) {
            WallpaperTransform(mode = WallpaperScaleMode.FIT)
        } else {
            WallpaperTransform.DEFAULT
        }
    ) : Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (layoutAlpha() * alphaMultiplier.coerceIn(1f, 4f) * 255).toInt().coerceIn(0, 255)
        }
        private val tileShader by lazy(LazyThreadSafetyMode.NONE) {
            if (transform.mode == WallpaperScaleMode.TILE && !bitmap.isRecycled) {
                BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            } else {
                null
            }
        }
        private val rect = RectF()
        private val path = Path()

        override fun draw(canvas: Canvas) {
            val bounds = bounds
            if (bounds.isEmpty || bitmap.isRecycled) return
            rect.set(bounds)
            val clampedRadius = radius.coerceIn(0f, minOf(rect.width(), rect.height()) / 2f)
            path.reset()
            path.addRoundRect(rect, clampedRadius, clampedRadius, Path.Direction.CW)
            val saveCount = canvas.save()
            canvas.clipPath(path)
            drawTransformedBitmap(
                canvas = canvas,
                bitmap = bitmap,
                bounds = rect,
                transform = transform,
                paint = paint,
                tileShader = tileShader
            )
            canvas.restoreToCount(saveCount)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class PanelInsetStrokeDrawable(
        color: Int,
        private val radius: Float,
        private val panelImage: Drawable?,
        strokeColor: Int?
    ) : Drawable() {

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        private val strokePaint = strokeColor?.let {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                this.color = it
            }
        }
        private val rect = RectF()
        private val strokeRect = RectF()

        override fun draw(canvas: Canvas) {
            val bounds = bounds
            if (bounds.isEmpty) return
            rect.set(bounds)
            val clampedRadius = radius.coerceIn(0f, minOf(rect.width(), rect.height()) / 2f)
            canvas.drawRoundRect(rect, clampedRadius, clampedRadius, fillPaint)
            panelImage?.let {
                it.bounds = bounds
                it.draw(canvas)
            }
            strokePaint?.let { paint ->
                val strokeInset = paint.strokeWidth / 2f
                val strokeRadius = (clampedRadius - strokeInset).coerceAtLeast(0f)
                strokeRect.set(
                    rect.left + strokeInset,
                    rect.top + strokeInset,
                    (rect.right - strokeInset).coerceAtLeast(rect.left + strokeInset),
                    (rect.bottom - strokeInset).coerceAtLeast(rect.top + strokeInset)
                )
                canvas.drawRoundRect(strokeRect, strokeRadius, strokeRadius, paint)
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            strokePaint?.alpha = alpha
            panelImage?.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            strokePaint?.colorFilter = colorFilter
            panelImage?.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
