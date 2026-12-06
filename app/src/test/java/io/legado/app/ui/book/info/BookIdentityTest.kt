package io.legado.app.ui.book.info

import io.legado.app.data.entities.Book
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookIdentityTest {

    @Test
    fun matchesOnlyNonBlankEqualBookUrl() {
        val a = Book(bookUrl = "https://a.example/1", name = "Same", author = "Author")
        val sameUrl = Book(bookUrl = "https://a.example/1", name = "Other", author = "Other")
        val diffUrl = Book(bookUrl = "https://b.example/1", name = "Same", author = "Author")
        val blank1 = Book(bookUrl = "", name = "Same", author = "Author")
        val blank2 = Book(bookUrl = "   ", name = "Same", author = "Author")

        assertTrue(isSameBookIdentity(a, sameUrl))
        assertTrue(shouldCopyExistingProgress(a, sameUrl))
        assertFalse(isSameBookIdentity(a, diffUrl))
        assertFalse(shouldCopyExistingProgress(a, diffUrl))
        assertFalse(isSameBookIdentity(blank1, blank1))
        assertFalse(isSameBookIdentity(blank1, blank2))
        assertFalse(isSameBookIdentity(a, null))
    }
}
