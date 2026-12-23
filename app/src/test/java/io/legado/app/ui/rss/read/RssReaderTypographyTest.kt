package io.legado.app.ui.rss.read

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RssReaderTypographyTest {

    @Test
    fun clampEnforcesBounds() {
        val low = RssReaderTypography.clamp(
            RssTypographyConfig(fontScalePercent = 10, lineHeightTenths = 1, paddingHorizontalPx = -10)
        )
        assertEquals(RssReaderTypography.MIN_FONT_PERCENT, low.fontScalePercent)
        assertEquals(RssReaderTypography.MIN_LINE_HEIGHT_TENTHS, low.lineHeightTenths)
        assertEquals(RssReaderTypography.MIN_PADDING_PX, low.paddingHorizontalPx)

        val high = RssReaderTypography.clamp(
            RssTypographyConfig(fontScalePercent = 999, lineHeightTenths = 99, paddingHorizontalPx = 99)
        )
        assertEquals(RssReaderTypography.MAX_FONT_PERCENT, high.fontScalePercent)
        assertEquals(RssReaderTypography.MAX_LINE_HEIGHT_TENTHS, high.lineHeightTenths)
        assertEquals(RssReaderTypography.MAX_PADDING_PX, high.paddingHorizontalPx)
    }

    @Test
    fun buildCssAndLiveUpdateJsContainExpectedValues() {
        val cfg = RssTypographyConfig(fontScalePercent = 120, lineHeightTenths = 18, paddingHorizontalPx = 20)
        val css = RssReaderTypography.buildCss(cfg)
        assertTrue(css.contains("font-size:120% !important;"))
        assertTrue(css.contains("line-height:1.8 !important;"))
        assertTrue(css.contains("padding-left:20px !important;"))
        val js = RssReaderTypography.buildLiveUpdateJs(cfg)
        assertTrue(js.contains("legado-rss-typo"))
        assertTrue(js.contains("el.textContent="))
    }
}
