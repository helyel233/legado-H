package io.legado.app.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpticalGlassPolicyTest {

    @Test
    fun eInk_disables_both_rim_and_tonal_sheen() {
        val rim = OpticalGlassPolicy.resolveRimSpec(glassActive = true, isDark = false, isEInk = true)
        assertFalse(rim.enabled)
        assertEquals(0f, rim.topLeftAlpha, 0.0001f)
        assertEquals(
            0f,
            OpticalGlassPolicy.resolveTonalSheenAlpha(isDark = true, glassActive = false, isEInk = true),
            0.0001f
        )
    }

    @Test
    fun glassActive_resolves_directional_rim_for_light_and_dark() {
        val lightRim = OpticalGlassPolicy.resolveRimSpec(glassActive = true, isDark = false, isEInk = false)
        assertTrue(lightRim.enabled)
        assertEquals(0.62f, lightRim.topLeftAlpha, 0.0001f)
        assertEquals(0.18f, lightRim.midAlpha, 0.0001f)
        assertEquals(0.08f, lightRim.bottomRightAlpha, 0.0001f)
        assertTrue(lightRim.topLeftAlpha > lightRim.midAlpha)
        assertTrue(lightRim.midAlpha > lightRim.bottomRightAlpha)

        val darkRim = OpticalGlassPolicy.resolveRimSpec(glassActive = true, isDark = true, isEInk = false)
        assertTrue(darkRim.enabled)
        assertEquals(0.28f, darkRim.topLeftAlpha, 0.0001f)
        assertTrue(darkRim.topLeftAlpha < lightRim.topLeftAlpha)
    }

    @Test
    fun tonalSheen_applies_only_to_dark_nonGlass_nonEInk_surfaces() {
        assertEquals(
            0.09f,
            OpticalGlassPolicy.resolveTonalSheenAlpha(isDark = true, glassActive = false, isEInk = false),
            0.0001f
        )
        assertEquals(
            0f,
            OpticalGlassPolicy.resolveTonalSheenAlpha(isDark = false, glassActive = false, isEInk = false),
            0.0001f
        )
        assertEquals(
            0f,
            OpticalGlassPolicy.resolveTonalSheenAlpha(isDark = true, glassActive = true, isEInk = false),
            0.0001f
        )
    }
}
