package io.legado.app.ui.widget.compose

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
