package io.legado.app.ui.book.source.manage

import io.legado.app.data.entities.BookSourcePart
import org.junit.Assert.assertEquals
import org.junit.Test

class BookSourceDuplicateFilterTest {

    @Test
    fun sameDomainSourcesWithDifferentNamesAreNotPreselectedAsRedundant() {
        val sources = listOf(
            BookSourcePart(
                bookSourceUrl = "https://api.example.com/search",
                bookSourceName = "Catalog A"
            ),
            BookSourcePart(
                bookSourceUrl = "https://reader.example.com/book",
                bookSourceName = "Catalog B"
            )
        )

        val result = BookSourceDuplicateFilter.analyze(
            sources = sources,
            hostOf = { "example.com" },
            hostHeaderFormatter = { host, count -> "$host ($count)" },
            nameHeaderFormatter = { name, count -> "$name ($count)" }
        )

        assertEquals(2, result.orderedSources.size)
        assertEquals(emptySet<String>(), result.redundantUrls)
    }

    @Test
    fun sameDomainSourcesWithSameNameMarkLowerPriorityCopiesRedundant() {
        val sources = listOf(
            BookSourcePart(
                bookSourceUrl = "https://www.example.com",
                bookSourceName = "Example",
                enabled = true,
                lastUpdateTime = 200L
            ),
            BookSourcePart(
                bookSourceUrl = "https://m.example.com",
                bookSourceName = " example ",
                enabled = true,
                lastUpdateTime = 100L
            ),
            BookSourcePart(
                bookSourceUrl = "https://other.example.com",
                bookSourceName = "Different",
                enabled = true,
                lastUpdateTime = 300L
            )
        )

        val result = BookSourceDuplicateFilter.analyze(
            sources = sources,
            hostOf = { "example.com" },
            hostHeaderFormatter = { host, count -> "$host ($count)" },
            nameHeaderFormatter = { name, count -> "$name ($count)" }
        )

        assertEquals(3, result.orderedSources.size)
        assertEquals(setOf("https://m.example.com"), result.redundantUrls)
    }
}
