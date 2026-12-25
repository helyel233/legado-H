package io.legado.app.ui.main.bookshelf.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class BookCoverCraftPolicyTest {

    @Test
    fun computeReadProgressFraction_handlesEdgeCases() {
        assertNull(BookCoverCraftPolicy.computeReadProgressFraction(0, 0))
        assertNull(BookCoverCraftPolicy.computeReadProgressFraction(5, -1))
        assertEquals(0.01f, BookCoverCraftPolicy.computeReadProgressFraction(0, 100)!!, 0.0001f)
        assertEquals(1f, BookCoverCraftPolicy.computeReadProgressFraction(99, 100)!!, 0.0001f)
        assertEquals(1f, BookCoverCraftPolicy.computeReadProgressFraction(150, 100)!!, 0.0001f)
        assertEquals(0f, BookCoverCraftPolicy.computeReadProgressFraction(-1, 100)!!, 0.0001f)
    }

    @Test
    fun sanitizeAmbientGlowArgb_fallsBackOnNullPureWhitePureBlackAndGray() {
        val fallback = 0xFF3366CC.toInt()
        val fromNull = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(null, fallback, isDark = false)
        val fromWhite = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(0xFFFFFFFF.toInt(), fallback, isDark = false)
        val fromBlack = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(0xFF000000.toInt(), fallback, isDark = false)
        val fromGray = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(0xFF808080.toInt(), fallback, isDark = false)

        assertEquals(fromNull, fromWhite)
        assertEquals(fromNull, fromBlack)
        assertEquals(fromNull, fromGray)
        assertNotEquals(0xFFFFFFFF.toInt(), fromWhite)
        assertNotEquals(0xFF000000.toInt(), fromBlack)
    }

    @Test
    fun sanitizeAmbientGlowArgb_clampsFluorescentSaturationAndLuminance() {
        val fallback = 0xFF3366CC.toInt()
        val neonGreen = 0xFF00FF00.toInt()

        val lightSanitized = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(neonGreen, fallback, isDark = false)
        val darkSanitized = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(neonGreen, fallback, isDark = true)

        val (_, lightS, lightL) = toHsl(lightSanitized)
        val (_, darkS, darkL) = toHsl(darkSanitized)

        assertTrue("Light saturation should be clamped <= 0.54, was $lightS", lightS <= 0.54f)
        assertTrue("Light luminance should be in [0.40, 0.70], was $lightL", lightL in 0.40f..0.70f)
        assertTrue("Dark saturation should be clamped <= 0.58, was $darkS", darkS <= 0.58f)
        assertTrue("Dark luminance should be in [0.26, 0.54], was $darkL", darkL in 0.26f..0.54f)
    }

    @Test
    fun sanitizeAmbientGlowArgb_grayFallbackStaysNeutral() {
        val black = 0xFF000000.toInt()
        val gray = 0xFF444444.toInt()
        val midGray = 0xFF808080.toInt()

        // 评审修复 #5：黑白/灰阶主题强调色回退时不得被钳出 0° 红色相（R == G == B）
        val cases = listOf(
            "null+black light" to BookCoverCraftPolicy.sanitizeAmbientGlowArgb(null, black, isDark = false),
            "null+gray light" to BookCoverCraftPolicy.sanitizeAmbientGlowArgb(null, gray, isDark = false),
            "white+black dark" to BookCoverCraftPolicy.sanitizeAmbientGlowArgb(0xFFFFFFFF.toInt(), black, isDark = true),
            "gray+gray dark" to BookCoverCraftPolicy.sanitizeAmbientGlowArgb(midGray, gray, isDark = true)
        )
        cases.forEach { (label, argb) ->
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            assertEquals("$label: expected neutral gray, got argb=${Integer.toHexString(argb)}", r, g)
            assertEquals("$label: expected neutral gray, got argb=${Integer.toHexString(argb)}", g, b)
        }
    }

    @Test
    fun sanitizeAmbientGlowArgb_keepsChromaForColoredFallback() {
        val fallback = 0xFF3366CC.toInt()
        val sanitized = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(null, fallback, isDark = false)
        val r = (sanitized ushr 16) and 0xFF
        val g = (sanitized ushr 8) and 0xFF
        val b = sanitized and 0xFF
        // 有色强调色仍应保持色相（蓝 > 红），只有灰阶才走中性灰分支
        assertTrue("colored fallback should stay bluish, got #${Integer.toHexString(sanitized)}", b > r)
        assertNotEquals(r, b)
    }

    private fun toHsl(argb: Int): Triple<Float, Float, Float> {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        return Triple(0f, s, l)
    }
}
