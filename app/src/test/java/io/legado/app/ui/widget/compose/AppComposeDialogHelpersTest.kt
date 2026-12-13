package io.legado.app.ui.widget.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AppComposeDialogHelpersTest {

    @Test
    fun `updateAt updates target index and pads missing entries`() {
        assertEquals(listOf("a", "X", ""), listOf("a").updateAt(1, "X", size = 3))
        assertEquals(listOf("first", "b"), listOf("a", "b", "c").updateAt(0, "first", size = 2))
    }

    @Test
    fun `updateAt returns original list when index out of bounds`() {
        val original = listOf("a", "b")
        assertSame(original, original.updateAt(-1, "x", size = 2))
        assertSame(original, original.updateAt(2, "x", size = 2))
        assertSame(original, original.updateAt(0, "x", size = 0))
    }

    @Test
    fun `updateCheckedAt updates target index and pads with false`() {
        assertEquals(listOf(true, false, true), listOf(true).updateCheckedAt(2, true, size = 3))
        val original = listOf(true)
        assertSame(original, original.updateCheckedAt(-1, false, size = 1))
        assertSame(original, original.updateCheckedAt(1, false, size = 1))
    }

    @Test
    fun `toggleAt flips target index and pads missing entries with false before flipping`() {
        assertEquals(listOf(false, true, false), listOf(true).toggleAt(0, size = 3).toggleAt(1, size = 3))
        assertEquals(listOf(true, true), listOf(true, false).toggleAt(1, size = 2))
        val original = listOf(true)
        assertSame(original, original.toggleAt(-1, size = 2))
        assertSame(original, original.toggleAt(2, size = 2))
    }

    @Test
    fun `formatPickerValue formats integer and tenths decimal mode`() {
        assertEquals("12", formatPickerValue(12, decimalMode = false))
        assertEquals("0", formatPickerValue(0, decimalMode = false))
        assertEquals("1.2", formatPickerValue(12, decimalMode = true))
        assertEquals("-0.5", formatPickerValue(-5, decimalMode = true))
    }

    @Test
    fun `parsePickerValue parses integer and decimal inputs and rejects invalid values`() {
        assertEquals(42, parsePickerValue(" 42 ", decimalMode = false))
        assertNull(parsePickerValue("", decimalMode = false))
        assertNull(parsePickerValue("   ", decimalMode = false))
        assertNull(parsePickerValue("1.5", decimalMode = false))

        assertEquals(15, parsePickerValue(" 1.5 ", decimalMode = true))
        assertEquals(16, parsePickerValue("1.56", decimalMode = true))
        assertEquals(-5, parsePickerValue("-0.5", decimalMode = true))
        assertNull(parsePickerValue("NaN", decimalMode = true))
        assertNull(parsePickerValue("Infinity", decimalMode = true))
        assertNull(parsePickerValue("-Infinity", decimalMode = true))
        assertNull(parsePickerValue("abc", decimalMode = true))
    }
}
