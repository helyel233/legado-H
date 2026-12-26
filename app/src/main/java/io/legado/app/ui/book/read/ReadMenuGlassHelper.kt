package io.legado.app.ui.book.read

import android.content.Context
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.ui.glass.GlassPanelRect
import io.legado.app.ui.glass.applyLiquidGlassSpec
import io.legado.app.ui.glass.contentLiquidGlassSpec
import io.legado.app.ui.glass.glassPanelRect
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.main.explore.ExploreGlassBackdrop
import io.legado.app.ui.widget.StableLiquidGlassView
import io.legado.app.utils.dpToPx

/**
 * 阅读器顶栏与底栏液态玻璃宿主助手。
 *
 * 负责管理 [topGlass] / [bottomGlass] 两个 [StableLiquidGlassView] 的绑定、解绑、
 * 几何同步（含悬浮胶囊 1:1 圆角与内边距协调）及 `onLayout` 复位，从 `ReadMenu.kt` 抽离以降低耦合与行数。
 */
internal class ReadMenuGlassHelper(
    private val context: Context,
) {
    private val bottomGlass = StableLiquidGlassView(context).apply {
        visibility = View.GONE
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private val topGlass = StableLiquidGlassView(context).apply {
        visibility = View.GONE
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    var bottomGlassActive by mutableStateOf(false)
        private set

    var bottomGlassGeometried by mutableStateOf(false)
        private set

    var topGlassActive by mutableStateOf(false)
        private set

    var topGlassGeometried by mutableStateOf(false)
        private set

    var glassTintAlpha: Float = 0f
        private set

    private var bottomGlassRefractionPx: Float = 0f
    private var bottomGlassRect: GlassPanelRect? = null
    private var topGlassRect: GlassPanelRect? = null
    private var lastTopGlassCornerRadiusPx: Float = -1f
    private var lastBottomGlassCornerRadiusPx: Float = -1f

    fun attachTo(host: FrameLayout) {
        host.addView(topGlass, FrameLayout.LayoutParams(0, 0))
        host.addView(bottomGlass, FrameLayout.LayoutParams(0, 0))
    }

    fun refresh(
        source: ViewGroup?,
        directReader: Boolean,
        glassMode: String,
    ) {
        val validSource = source
            ?.takeIf { !directReader && it.isShown && it.width > 0 && it.height > 0 }
        val spec = contentLiquidGlassSpec(
            params = GlassMaterialPreset.current(glassMode),
            density = context.resources.displayMetrics.density,
            sdkInt = Build.VERSION.SDK_INT,
            sourceAvailable = validSource != null,
            isLowRam = ExploreGlassBackdrop.isLowRamDevice(context),
            isEInk = AppConfig.isEInkMode
        )
        if (spec == null || validSource == null) {
            hide()
            return
        }
        bottomGlassActive = true
        glassTintAlpha = spec.tintAlpha
        bottomGlassRefractionPx = spec.refractionHeightPx
        val bottomRadius = if (lastBottomGlassCornerRadiusPx >= 0f) {
            lastBottomGlassCornerRadiusPx
        } else {
            UiCorner.panelRadius(context)
        }
        bottomGlass.setCornerRadius(bottomRadius)
        lastBottomGlassCornerRadiusPx = bottomRadius
        bottomGlass.applyLiquidGlassSpec(spec)
        bottomGlass.bind(validSource)
        bottomGlass.visibility = View.VISIBLE
        applyRect(bottomGlass, bottomGlassRect)

        topGlassActive = true
        topGlass.applyLiquidGlassSpec(spec)
        if (lastTopGlassCornerRadiusPx >= 0f) {
            topGlass.setCornerRadius(lastTopGlassCornerRadiusPx)
        }
        topGlass.bind(validSource)
        topGlass.visibility = View.VISIBLE
        applyRect(topGlass, topGlassRect)
    }

    fun hide() {
        bottomGlass.bind(null)
        bottomGlass.visibility = View.GONE
        bottomGlassRect = null
        bottomGlassGeometried = false
        bottomGlassActive = false
        glassTintAlpha = 0f
        bottomGlassRefractionPx = 0f
        lastBottomGlassCornerRadiusPx = -1f

        topGlass.bind(null)
        topGlass.visibility = View.GONE
        topGlassRect = null
        topGlassGeometried = false
        topGlassActive = false
        lastTopGlassCornerRadiusPx = -1f
    }

    fun updateBottomGeometry(
        host: View,
        windowLeft: Float,
        windowTop: Float,
        width: Int,
        height: Int,
        floatingCapsule: Boolean,
        capsuleCornerRadiusPx: Float,
    ) {
        if (!bottomGlassActive || width <= 0 || height <= 0) return
        val location = IntArray(2)
        host.getLocationInWindow(location)
        val cornerRadiusPx = if (floatingCapsule) {
            capsuleCornerRadiusPx
        } else {
            UiCorner.panelRadius(context)
        }
        val rawRect = glassPanelRect(
            panelLeft = windowLeft - location[0],
            panelTop = windowTop - location[1],
            panelWidth = width.toFloat(),
            panelHeight = height.toFloat(),
            cornerRadiusPx = cornerRadiusPx,
            bottomEdgeZonePx = if (floatingCapsule) 0f else bottomGlassRefractionPx + 8f.dpToPx(),
            extendBottom = !floatingCapsule
        )
        bottomGlassRect = if (floatingCapsule && rawRect != null && host.width > 0 && host.height > 0) {
            ReadFloatingChromePolicy.resolveCapsuleGlassRect(
                hostWidthPx = host.width,
                hostHeightPx = host.height,
                leftPx = rawRect.left,
                topPx = rawRect.top,
                rightPx = rawRect.right,
                bottomPx = rawRect.bottom,
                insetPx = 0
            )
        } else {
            rawRect
        }
        applyRect(bottomGlass, bottomGlassRect)
        if (cornerRadiusPx != lastBottomGlassCornerRadiusPx) {
            lastBottomGlassCornerRadiusPx = cornerRadiusPx
            bottomGlass.setCornerRadius(cornerRadiusPx)
        }
        if (bottomGlassRect != null) bottomGlassGeometried = true
    }

    fun updateTopGeometry(
        host: View,
        windowLeft: Float,
        windowTop: Float,
        width: Int,
        height: Int,
        topCornerRadiusPx: Float,
    ) {
        if (!topGlassActive || width <= 0 || height <= 0) return
        val location = IntArray(2)
        host.getLocationInWindow(location)
        val rawRect = glassPanelRect(
            panelLeft = windowLeft - location[0],
            panelTop = windowTop - location[1],
            panelWidth = width.toFloat(),
            panelHeight = height.toFloat(),
            cornerRadiusPx = topCornerRadiusPx,
            extendBottom = false
        )
        topGlassRect = if (topCornerRadiusPx > 0f && rawRect != null && host.width > 0 && host.height > 0) {
            ReadFloatingChromePolicy.resolveCapsuleGlassRect(
                hostWidthPx = host.width,
                hostHeightPx = host.height,
                leftPx = rawRect.left,
                topPx = rawRect.top,
                rightPx = rawRect.right,
                bottomPx = rawRect.bottom,
                insetPx = 0
            )
        } else {
            rawRect
        }
        applyRect(topGlass, topGlassRect)
        if (topCornerRadiusPx != lastTopGlassCornerRadiusPx) {
            lastTopGlassCornerRadiusPx = topCornerRadiusPx
            topGlass.setCornerRadius(topCornerRadiusPx)
        }
        if (topGlassRect != null) topGlassGeometried = true
    }

    fun relayoutIfNeeded() {
        applyRect(bottomGlass, bottomGlassRect)
        applyRect(topGlass, topGlassRect)
    }

    private fun applyRect(glassView: StableLiquidGlassView, rect: GlassPanelRect?) {
        val target = rect ?: return
        val width = target.right - target.left
        val height = target.bottom - target.top
        if (width <= 0 || height <= 0) return
        val params = glassView.layoutParams
        if (params.width != width || params.height != height) {
            params.width = width
            params.height = height
            glassView.layoutParams = params
        }
        if (glassView.measuredWidth != width || glassView.measuredHeight != height) {
            glassView.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            )
        }
        glassView.layout(target.left, target.top, target.right, target.bottom)
    }
}
