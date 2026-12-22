package io.legado.app.ui.book.searchContent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentSearchFilterTest {

    @Test
    fun validateRegex_checksSyntax() {
        assertNull(ContentSearchFilter.validateRegex("foo\\d+", useRegex = true))
        assertNull(ContentSearchFilter.validateRegex("[unclosed", useRegex = false))
        assertNotNull(ContentSearchFilter.validateRegex("[unclosed", useRegex = true))
    }

    @Test
    fun matchPositions_handlesLiteralRegexAndInvalidRegex() {
        val literal = ContentSearchFilter.matchPositions(
            content = "Hello hello",
            query = "hello",
            options = ContentSearchOptions(useRegex = false, ignoreCase = true)
        )
        assertEquals(listOf(0..4, 6..10), literal)

        val regex = ContentSearchFilter.matchPositions(
            content = "a1 b22 c",
            query = "[a-z]\\d+",
            options = ContentSearchOptions(useRegex = true, ignoreCase = false)
        )
        assertEquals(listOf(0..1, 3..5), regex)

        val invalid = ContentSearchFilter.matchPositions(
            content = "abc",
            query = "[unclosed",
            options = ContentSearchOptions(useRegex = true)
        )
        assertTrue(invalid.isEmpty())
    }
}
