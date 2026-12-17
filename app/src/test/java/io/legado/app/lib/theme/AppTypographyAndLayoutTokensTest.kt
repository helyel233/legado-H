package io.legado.app.lib.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import io.legado.app.ui.widget.compose.AppTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 纯 JVM 单测：锁住 [AppTypography] 9 档核心字号/行高/字体槽位契约与
 * [ResolvedLayoutTokens.fromDensityScale] 缩放钳位区间。
 */
class AppTypographyAndLayoutTokensTest {

    @Test
    fun appTypography_coreNineTiersMatchSpecAndMinimumLineHeightRatio() {
        val typography = AppTypography.create(
            bodyFamily = FontFamily.SansSerif,
            titleFamily = FontFamily.Serif
        )

        val coreNine = listOf(
            "labelSmall" to (typography.labelSmall to (11.sp to 15.sp)),
            "bodySmall" to (typography.bodySmall to (12.sp to 17.sp)),
            "labelMedium" to (typography.labelMedium to (13.sp to 18.sp)),
            "bodyMedium" to (typography.bodyMedium to (14.sp to 20.sp)),
            "titleSmall" to (typography.titleSmall to (15.sp to 21.sp)),
            "titleMedium" to (typography.titleMedium to (16.sp to 22.sp)),
            "titleLarge" to (typography.titleLarge to (18.sp to 24.sp)),
            "headlineSmall" to (typography.headlineSmall to (20.sp to 27.sp)),
            "headlineMedium" to (typography.headlineMedium to (24.sp to 32.sp))
        )

        coreNine.forEach { (name, pair) ->
            val (style, expected) = pair
            assertEquals("$name fontSize", expected.first, style.fontSize)
            assertEquals("$name lineHeight", expected.second, style.lineHeight)
            val ratio = style.lineHeight.value / style.fontSize.value
            assertTrue("$name lineHeight/fontSize=$ratio < 1.25", ratio >= 1.25f)
        }

        assertEquals(28.sp, typography.headlineLarge.fontSize)
        assertEquals(36.sp, typography.headlineLarge.lineHeight)
    }

    @Test
    fun appTypography_assignsTitleAndBodyFontFamilies() {
        val typography = AppTypography.create(
            bodyFamily = FontFamily.SansSerif,
            titleFamily = FontFamily.Serif
        )

        assertEquals(FontFamily.Serif, typography.headlineLarge.fontFamily)
        assertEquals(FontFamily.Serif, typography.headlineMedium.fontFamily)
        assertEquals(FontFamily.Serif, typography.headlineSmall.fontFamily)
        assertEquals(FontFamily.Serif, typography.titleLarge.fontFamily)

        assertEquals(FontFamily.SansSerif, typography.titleMedium.fontFamily)
        assertEquals(FontFamily.SansSerif, typography.titleSmall.fontFamily)
        assertEquals(FontFamily.SansSerif, typography.bodyMedium.fontFamily)
        assertEquals(FontFamily.SansSerif, typography.bodySmall.fontFamily)
        assertEquals(FontFamily.SansSerif, typography.labelMedium.fontFamily)
        assertEquals(FontFamily.SansSerif, typography.labelSmall.fontFamily)
    }

    @Test
    fun resolvedLayoutTokens_clampsDensityScaleToSupportedRange() {
        val belowMin = ResolvedLayoutTokens.fromDensityScale(0.5f)
        assertEquals(0.8f, belowMin.densityScale, 0.001f)
        assertEquals(12f * 0.8f, belowMin.pageHorizontalDp, 0.01f)
        assertEquals(16f * 0.8f, belowMin.detailHorizontalDp, 0.01f)

        val defaultScale = ResolvedLayoutTokens.fromDensityScale(1.0f)
        assertEquals(1.0f, defaultScale.densityScale, 0.001f)
        assertEquals(12f, defaultScale.pageHorizontalDp, 0.01f)
        assertEquals(16f, defaultScale.detailHorizontalDp, 0.01f)
        assertEquals(8f, defaultScale.cardGapDp, 0.01f)

        val aboveMax = ResolvedLayoutTokens.fromDensityScale(2.0f)
        assertEquals(1.3f, aboveMax.densityScale, 0.001f)
        assertEquals(12f * 1.3f, aboveMax.pageHorizontalDp, 0.01f)
        assertEquals(16f * 1.3f, aboveMax.detailHorizontalDp, 0.01f)
    }
}
