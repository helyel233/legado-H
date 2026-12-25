package io.legado.app.ui.book.read

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAloudAtmospherePolicyTest {

    @Test
    fun deriveFluidPalette_withCover_generatesHarmoniousHslShiftedColors() {
        val cover = 0xFF2B6CB0.toInt()
        val accent = 0xFF8A4B08.toInt()
        val primary = 0xFF4A5568.toInt()

        val withCover = ReadAloudAtmospherePolicy.deriveFluidPalette(
            coverArgb = cover,
            accentArgb = accent,
            primaryArgb = primary,
            isDark = true
        )
        val fallback = ReadAloudAtmospherePolicy.deriveFluidPalette(
            coverArgb = null,
            accentArgb = accent,
            primaryArgb = primary,
            isDark = true
        )

        assertNotEquals(fallback.fluidAArgb, withCover.fluidAArgb)
        assertNotEquals(withCover.fluidAArgb, withCover.fluidBArgb)
        assertNotEquals(withCover.fluidAArgb, withCover.fluidCArgb)
        assertNotEquals(withCover.fluidBArgb, withCover.fluidCArgb)
    }

    @Test
    fun deriveFluidPalette_nullOrExtremeCover_fallsBackSafely() {
        val accent = 0xFF336699.toInt()
        val primary = 0xFF225544.toInt()

        val fallback = ReadAloudAtmospherePolicy.deriveFluidPalette(null, accent, primary, isDark = false)
        val fromWhite = ReadAloudAtmospherePolicy.deriveFluidPalette(0xFFFFFFFF.toInt(), accent, primary, isDark = false)
        val fromBlack = ReadAloudAtmospherePolicy.deriveFluidPalette(0xFF000000.toInt(), accent, primary, isDark = false)

        assertEquals(fallback.fluidAArgb, fromWhite.fluidAArgb)
        assertEquals(fallback.fluidAArgb, fromBlack.fluidAArgb)
    }

    @Test
    fun deriveFluidPalette_neutralGray_preservesNeutralWithoutRedHue() {
        val neutralGray = 0xFF808080.toInt()
        val palette = ReadAloudAtmospherePolicy.deriveFluidPalette(
            coverArgb = null,
            accentArgb = neutralGray,
            primaryArgb = neutralGray,
            isDark = true
        )
        fun assertGray(argb: Int) {
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            assertEquals(r, g)
            assertEquals(g, b)
        }
        assertGray(palette.fluidAArgb)
        assertGray(palette.fluidBArgb)
        assertGray(palette.fluidCArgb)
    }

    @Test
    fun lyricFocusForDistance_matchesHierarchyAndEInkFallback() {
        val current = ReadAloudAtmospherePolicy.lyricFocusForDistance(0, isEInk = false)
        assertEquals(1f, current.alpha, 0.001f)
        assertEquals(1.03f, current.scale, 0.001f)

        val adjacent = ReadAloudAtmospherePolicy.lyricFocusForDistance(1, isEInk = false)
        assertEquals(0.52f, adjacent.alpha, 0.001f)
        assertEquals(0.98f, adjacent.scale, 0.001f)

        val negativeAdjacent = ReadAloudAtmospherePolicy.lyricFocusForDistance(-1, isEInk = false)
        assertEquals(adjacent, negativeAdjacent)

        val far = ReadAloudAtmospherePolicy.lyricFocusForDistance(2, isEInk = false)
        assertEquals(0.30f, far.alpha, 0.001f)
        assertEquals(0.96f, far.scale, 0.001f)

        val eInkCurrent = ReadAloudAtmospherePolicy.lyricFocusForDistance(0, isEInk = true)
        assertEquals(1f, eInkCurrent.alpha, 0.001f)
        assertEquals(1f, eInkCurrent.scale, 0.001f)

        val eInkOther = ReadAloudAtmospherePolicy.lyricFocusForDistance(3, isEInk = true)
        assertEquals(0.72f, eInkOther.alpha, 0.001f)
        assertEquals(1f, eInkOther.scale, 0.001f)
    }

    @Test
    fun shouldTickOnParagraphChange_guardsInitAndSameParagraph() {
        assertTrue(ReadAloudAtmospherePolicy.shouldTickOnParagraphChange(3, 4))
        assertFalse(ReadAloudAtmospherePolicy.shouldTickOnParagraphChange(3, 3))
        assertFalse(ReadAloudAtmospherePolicy.shouldTickOnParagraphChange(-1, 0))
        assertFalse(ReadAloudAtmospherePolicy.shouldTickOnParagraphChange(2, -1))
    }
}
