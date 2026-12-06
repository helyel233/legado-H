package io.legado.app.ui.book.read.page.provider

import org.junit.Assert.assertEquals
import org.junit.Test

class ZhLineBreaksTest {

    @Test
    fun singleWordWiderThanLineAdvancesWithoutLooping() {
        val words = listOf("superlongword", "后")
        val widths = listOf(120f, 20f)
        val result = computeZhLineBreaks(
            words = words,
            widths = widths,
            width = 100,
            cnCharWidth = 20f,
            indentSize = 0
        )

        assertEquals(2, result.lineCount)
        assertEquals(0, result.lineStart[0])
        assertEquals("superlongword".length, result.lineStart[1])
        assertEquals("superlongword后".length, result.lineStart[2])
        assertEquals(120f, result.lineWidth[0], 0.01f)
        assertEquals(20f, result.lineWidth[1], 0.01f)
    }

    @Test
    fun multiCharIndentAllowsBreakingAtFirstBodyWordAfterIndent() {
        val words = listOf("  ", "甲", "乙", "。", "。")
        val widths = listOf(40f, 20f, 10f, 10f, 10f)
        val result = computeZhLineBreaks(
            words = words,
            widths = widths,
            width = 85,
            cnCharWidth = 20f,
            indentSize = 2
        )

        assertEquals(2, result.lineCount)
        assertEquals(0, result.lineStart[0])
        assertEquals(3, result.lineStart[1])
        assertEquals(6, result.lineStart[2])
        assertEquals(60f, result.lineWidth[0], 0.01f)
        assertEquals(30f, result.lineWidth[1], 0.01f)
    }
}
