package io.legado.app.ui.book.read

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import io.legado.app.ui.glass.GlassPanelRect
import io.legado.app.ui.glass.OpticalGlassPolicy
import io.legado.app.ui.glass.opticalGlassRim
import io.legado.app.ui.widget.compose.AppElevationTokens
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 阅读器悬浮光学玻璃胶囊几何规格（纯值对象）。
 */
data class ReadCapsuleLayoutSpec(
    val floating: Boolean,
    val horizontalInsetDp: Float,
    val verticalLiftDp: Float,
    val cornerRadiusDp: Float,
)

/**
 * 阅读器悬浮胶囊与排版实时预览策略（纯 JVM，无 Android 框架依赖）。
 */
object ReadFloatingChromePolicy {

    /**
     * 解析阅读器菜单胶囊布局规格：
     * - E-Ink 或开关关闭时强制退回贴边标准形态（零内边距、零抬升）。
     * - 开启时窄屏（<340dp）取 8dp 水平内边距，标准屏取 12dp，底部抬升 8dp，圆角不低于 18dp。
     */
    fun resolveCapsuleSpec(
        floatingEnabled: Boolean,
        isEInk: Boolean,
        compactWidthDp: Float,
        defaultPanelRadiusDp: Float,
    ): ReadCapsuleLayoutSpec {
        val safeRadius = defaultPanelRadiusDp.coerceAtLeast(0f)
        if (isEInk || !floatingEnabled) {
            return ReadCapsuleLayoutSpec(
                floating = false,
                horizontalInsetDp = 0f,
                verticalLiftDp = 0f,
                cornerRadiusDp = safeRadius
            )
        }
        return ReadCapsuleLayoutSpec(
            floating = true,
            horizontalInsetDp = if (compactWidthDp < 340f) 8f else 12f,
            verticalLiftDp = 8f,
            cornerRadiusDp = safeRadius.coerceAtLeast(18f)
        )
    }

    /**
     * 对悬浮胶囊玻璃矩形应用安全内缩并钳制在宿主边界 `[0, hostWidthPx] x [0, hostHeightPx]` 内，
     * 确保绝不产生负宽高。
     */
    internal fun resolveCapsuleGlassRect(
        hostWidthPx: Int,
        hostHeightPx: Int,
        leftPx: Int,
        topPx: Int,
        rightPx: Int,
        bottomPx: Int,
        insetPx: Int,
    ): GlassPanelRect {
        val safeW = hostWidthPx.coerceAtLeast(0)
        val safeH = hostHeightPx.coerceAtLeast(0)
        val safeInset = insetPx.coerceAtLeast(0)
        val clampedLeft = (leftPx + safeInset).coerceIn(0, safeW)
        val clampedRight = (rightPx - safeInset).coerceIn(clampedLeft, safeW)
        val clampedTop = (topPx + safeInset).coerceIn(0, safeH)
        val clampedBottom = (bottomPx - safeInset).coerceIn(clampedTop, safeH)
        return GlassPanelRect(
            left = clampedLeft,
            top = clampedTop,
            right = clampedRight,
            bottom = clampedBottom
        )
    }

    /**
     * 排版滑块实时预览透明度：
     * - E-Ink 模式、无活跃拖动或当前滑块自身返回 1f；
     * - 其余非活跃控件降至 0.08f 露出底层正文实时排版变化。
     */
    fun resolveLivePeekAlpha(
        activeMetricKey: String?,
        tileKey: String,
        isEInk: Boolean,
    ): Float {
        if (isEInk || activeMetricKey == null || activeMetricKey == tileKey) return 1f
        return 0.08f
    }
}

/**
 * 阅读器菜单悬浮光学胶囊容器：
 * 与底层 [ReadMenuGlassHelper] 1:1 共用圆角与填充让渡规则，玻璃激活时叠加光学高光边缘并抑制重复实线边框。
 */
@Composable
internal fun ReadMenuFloatingCapsuleContainer(
    spec: ReadCapsuleLayoutSpec,
    glassYielded: Boolean,
    isEInk: Boolean,
    isDark: Boolean,
    surfaceColor: Color,
    contentColor: Color,
    strokeColor: Color,
    fallbackShape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = if (spec.floating) RoundedCornerShape(spec.cornerRadiusDp.dp) else fallbackShape
    val useOpticalRim = spec.floating && !isEInk && glassYielded
    val rimSpec = OpticalGlassPolicy.resolveRimSpec(
        glassActive = useOpticalRim,
        isDark = isDark,
        isEInk = isEInk
    )
    val rimStroke = AppStrokeTokens.current(AppStrokeTokens.Standard)
    val border = if (rimSpec.enabled) {
        null
    } else {
        BorderStroke(rimStroke, strokeColor)
    }
    val elevation = AppElevationTokens.resolve(
        tier = if (spec.floating) AppElevationTokens.Floating else AppElevationTokens.Card,
        suppressed = isEInk || glassYielded
    )
    Surface(
        modifier = modifier.opticalGlassRim(
            shape = shape,
            tintColor = strokeColor,
            spec = rimSpec,
            strokeWidth = rimStroke
        ),
        shape = shape,
        border = border,
        color = surfaceColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = elevation,
        content = content
    )
}
