package io.legado.app.ui.widget.compose

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.lib.theme.SurfaceHierarchyDerivation

/**
 * Shared dialog width tiers. Content type chooses the tier while every dialog in that tier
 * keeps the same phone width and tablet cap.
 */
enum class AppDialogSize(
    val widthFraction: Float,
    val maxWidthDp: Int
) {
    Confirm(widthFraction = 0.92f, maxWidthDp = 620),
    Form(widthFraction = 0.94f, maxWidthDp = 660),
    Management(widthFraction = 0.96f, maxWidthDp = 700),
    Wide(widthFraction = 0.98f, maxWidthDp = 760)
}

object AppListSpacing {
    val Compact = 6.dp
    val Normal = 8.dp
    val Section = 12.dp
}

/**
 * 全 App 统一空间度量与控件高度三档契约（与颜色/圆角/玻璃 Token 并列）。
 */
object AppLayoutTokens {
    val PageHorizontal = 12.dp
    val DetailHorizontal = 16.dp
    val SectionTitleOutsideHorizontal = 4.dp
    val SectionGap = 12.dp
    val CardGap = 8.dp
    val GridGap = 10.dp

    val CardPaddingHorizontal = 14.dp
    val CardPaddingVertical = 10.dp
    val RowPaddingHorizontal = 16.dp
    val RowPaddingVertical = 10.dp
    val RowMinHeight = 56.dp
    val TextMetaSpacing = 3.dp

    val ControlHeightCompact = 32.dp
    val ControlHeightRegular = 44.dp
    val ControlHeightProminent = 48.dp

    fun pageContentPadding(
        top: Dp = 0.dp,
        bottom: Dp = 24.dp,
        horizontal: Dp = PageHorizontal
    ): PaddingValues = PaddingValues(
        start = horizontal,
        top = top,
        end = horizontal,
        bottom = bottom
    )

    fun concentricCardHorizontalPadding(
        panelRadiusDp: Dp,
        base: Dp = CardPaddingHorizontal
    ): Dp = SurfaceHierarchyDerivation.resolveConcentricCardPaddingDp(
        panelRadiusDp = panelRadiusDp.value,
        basePaddingDp = base.value
    ).dp

    @Composable
    @ReadOnlyComposable
    fun currentDetailHorizontal(): Dp = LocalLayoutTokens.current.detailHorizontalDp.dp

    @Composable
    @ReadOnlyComposable
    fun currentPageHorizontal(): Dp = LocalLayoutTokens.current.pageHorizontalDp.dp

    @Composable
    @ReadOnlyComposable
    fun currentCardGap(): Dp = LocalLayoutTokens.current.cardGapDp.dp

    @Composable
    @ReadOnlyComposable
    fun currentSectionGap(): Dp = LocalLayoutTokens.current.sectionGapDp.dp

    @Composable
    @ReadOnlyComposable
    fun currentCardPaddingHorizontal(): Dp =
        (CardPaddingHorizontal.value * LocalLayoutTokens.current.densityScale).dp

    @Composable
    @ReadOnlyComposable
    fun currentCardPaddingVertical(): Dp =
        (CardPaddingVertical.value * LocalLayoutTokens.current.densityScale).dp

    @Composable
    @ReadOnlyComposable
    fun currentPageContentPadding(
        top: Dp = 0.dp,
        bottom: Dp = 24.dp
    ): PaddingValues = pageContentPadding(
        top = top,
        bottom = bottom,
        horizontal = currentPageHorizontal()
    )
}

/**
 * 全 App 统一描边宽度三档契约（与颜色/圆角/间距/阴影 Token 并列）。
 * 墨水屏模式下低于 [Standard] 的微描边自动抬升至 [Standard]，保障高对比轮廓清晰可见。
 */
object AppStrokeTokens {
    /** 分割线、次级微描边（收敛原 0.5 / 0.6dp） */
    val Hairline: Dp = 0.5.dp
    /** 卡片、输入框、弹窗、顶底栏标准描边（收敛原 0.75 / 0.8 / 1dp） */
    val Standard: Dp = 1.dp
    /** 选中态、焦点态、强强调边框（收敛原 1.2 / 1.5 / 2dp） */
    val Emphasis: Dp = 1.5.dp

    /** 墨水屏下强制 >= Standard */
    fun resolve(tier: Dp, isEInk: Boolean = false): Dp =
        if (isEInk && tier < Standard) Standard else tier

    @Composable
    @ReadOnlyComposable
    fun current(tier: Dp = Standard): Dp =
        resolve(tier = tier, isEInk = LocalLegadoTokens.current?.env?.isEInk == true)
}

/**
 * 全 App 统一立体阴影四档契约（与颜色/圆角/间距 Token 并列）。
 * 保留偏立体卡片投影风格，同时收敛零散硬编码 dp 值。
 */
object AppElevationTokens {
    /** 轻量微投影：开关/滑块 thumb、紧凑内嵌控件（收敛原 1–3dp） */
    val Subtle: Dp = 2.dp
    /** 卡片投影：普通立体卡片、次要按钮、列表项（收敛原 4–6dp） */
    val Card: Dp = 4.dp
    /** 悬浮投影：浮动面板、主操作按钮、选中态突出控件（收敛原 7–10dp） */
    val Floating: Dp = 8.dp
    /** 顶层浮层投影：弹窗壳、气泡菜单、抽屉卡片、悬浮球、焦点大头像（收敛原 12–18dp） */
    val Overlay: Dp = 14.dp

    /** 液态玻璃让位态或墨水屏态统一归零，实体态保留对应立体档位 */
    fun resolve(tier: Dp, suppressed: Boolean = false): Dp =
        if (suppressed) 0.dp else tier
}

/**
 * 全 App 统一动效时长与缓动契约（与空间/阴影/排版 Token 并列）。
 * 收口零散硬编码 tween 时长，并通过 [durationMs] / [tweenSpec] / [currentTween] 统一兜底墨水屏 0ms 红线。
 */
object AppMotionTokens {
    /** 微交互 / 图标 / 淡出 / 紧凑反馈（收敛原 70–140ms） */
    const val FastMs: Int = 120
    /** 标准控件 / 面板展开 / 主题切色 / 弹出菜单（收敛原 150–190ms） */
    const val NormalMs: Int = 180
    /** 较大面板滑入 / 抽屉 / 预览弹层（收敛原 220–280ms） */
    const val PanelMs: Int = 240
    /** 强调转场 / 全屏入场 / 卡片切页（收敛原 300–420ms） */
    const val EmphasisMs: Int = 320
    /** 搜索定位高亮淡出（刻意慢退，供视觉追踪定位项） */
    const val HighlightFadeMs: Int = 700

    /** 标准进出缓动 */
    val StandardEasing: Easing = FastOutSlowInEasing
    /** 入场减速缓动（抽屉 / 浮层展开） */
    val EnterEasing: Easing = LinearOutSlowInEasing
    /** 退场加速缓动（抽屉 / 浮层收起） */
    val ExitEasing: Easing = FastOutLinearInEasing
    /** 强调减速曲线（预览弹层 / 卡片切入） */
    val EmphasizedEasing: Easing = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.00f)

    /** 墨水屏或显式关闭动效时统一归零 */
    fun durationMs(tierMs: Int, disabled: Boolean = false): Int =
        if (disabled) 0 else tierMs.coerceAtLeast(0)

    /** 构建带墨水屏 0ms 兜底的统一 TweenSpec（纯 Kotlin，可用于 transitionSpec / 协程） */
    fun <T> tweenSpec(
        tierMs: Int = NormalMs,
        easing: Easing = StandardEasing,
        disabled: Boolean = false
    ): TweenSpec<T> = tween(durationMillis = durationMs(tierMs, disabled), easing = easing)

    /** 组合期读取当前主题 E-Ink 状态，返回兜底 0ms 的 TweenSpec */
    @Composable
    @ReadOnlyComposable
    fun <T> currentTween(
        tierMs: Int = NormalMs,
        easing: Easing = StandardEasing,
        disabled: Boolean = false
    ): TweenSpec<T> {
        val isEInk = LocalLegadoTokens.current?.env?.isEInk == true
        return tweenSpec(tierMs = tierMs, easing = easing, disabled = disabled || isEInk)
    }
}

/**
 * 全 App 统一中文紧凑排版阶梯（唯一字号真源，核心 9 档均满足 lineHeight >= 1.25x fontSize）。
 */
object AppTypography {
    fun create(bodyFamily: FontFamily, titleFamily: FontFamily): Typography = Typography(
        displayLarge = TextStyle(fontFamily = titleFamily, fontSize = 36.sp, lineHeight = 44.sp),
        displayMedium = TextStyle(fontFamily = titleFamily, fontSize = 32.sp, lineHeight = 40.sp),
        displaySmall = TextStyle(fontFamily = titleFamily, fontSize = 28.sp, lineHeight = 36.sp),
        headlineLarge = TextStyle(fontFamily = titleFamily, fontSize = 28.sp, lineHeight = 36.sp),
        headlineMedium = TextStyle(fontFamily = titleFamily, fontSize = 24.sp, lineHeight = 32.sp),
        headlineSmall = TextStyle(fontFamily = titleFamily, fontSize = 20.sp, lineHeight = 27.sp),
        titleLarge = TextStyle(fontFamily = titleFamily, fontSize = 18.sp, lineHeight = 24.sp),
        titleMedium = TextStyle(fontFamily = bodyFamily, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = bodyFamily, fontSize = 15.sp, lineHeight = 21.sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontSize = 15.sp, lineHeight = 21.sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = bodyFamily, fontSize = 14.sp, lineHeight = 19.sp),
        labelMedium = TextStyle(fontFamily = bodyFamily, fontSize = 13.sp, lineHeight = 18.sp),
        labelSmall = TextStyle(fontFamily = bodyFamily, fontSize = 11.sp, lineHeight = 15.sp)
    )
}
