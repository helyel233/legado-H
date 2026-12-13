package io.legado.app.ui.main.explore

import io.legado.app.data.entities.SearchBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverySuitePagingStateTest {

    @Test
    fun `deckSignature stays stable across targetIndex changes and reacts to displayLimit or type`() {
        val target = DiscoverySuiteWidgetTarget(sourceUrl = "https://s1", tagUrl = "https://s1/tag")
        val widget = DiscoverySuiteWidget(
            id = "w1",
            type = DiscoverySuiteWidgetType.RandomBooks.value,
            targets = listOf(target),
            displayLimit = 12
        )
        val deck = SuiteRandomDeck(signature = widget.deckSignature())
        deck.targetIndex = 5

        assertEquals(deck.signature, widget.deckSignature())
        assertNotEquals(widget.deckSignature(), widget.copy(displayLimit = 24).deckSignature())
        assertNotEquals(
            widget.deckSignature(),
            widget.copy(type = DiscoverySuiteWidgetType.HorizontalBooks.value).deckSignature()
        )
    }

    @Test
    fun `rankedPagingKey distinguishes targets with newline separator`() {
        val widget = DiscoverySuiteWidget(id = "w1", type = DiscoverySuiteWidgetType.RankedList.value)
        val t1 = DiscoverySuiteWidgetTarget(sourceUrl = "https://a", tagUrl = "b/c")
        val t2 = DiscoverySuiteWidgetTarget(sourceUrl = "https://ab", tagUrl = "/c")

        assertEquals(widget.rankedPagingKey(t1), widget.rankedPagingKey(t1))
        assertNotEquals(widget.rankedPagingKey(t1), widget.rankedPagingKey(t2))
        assertEquals("https://a\nb/c", t1.suiteDeckKey())
    }

    @Test
    fun `snapshotBookLimit matches all widget types`() {
        assertEquals(
            DISCOVERY_SUITE_SNAPSHOT_HORIZONTAL_LIMIT,
            DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.HorizontalBooks.value).snapshotBookLimit()
        )
        assertEquals(
            DISCOVERY_SUITE_SNAPSHOT_WATERFALL_LIMIT,
            DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.WaterfallBooks.value).snapshotBookLimit()
        )
        assertEquals(
            DISCOVERY_SUITE_SNAPSHOT_RANKED_TOTAL_LIMIT,
            DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.RankedList.value).snapshotBookLimit()
        )
        assertEquals(
            DISCOVERY_SUITE_SNAPSHOT_RANDOM_LIMIT,
            DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.RandomBooks.value).snapshotBookLimit()
        )
    }

    @Test
    fun `validRandomTargets filters blank entries and isSuiteButtonOnlyWidget identifies button types`() {
        val widget = DiscoverySuiteWidget(
            targets = listOf(
                DiscoverySuiteWidgetTarget(sourceUrl = "https://s1", tagUrl = "t1"),
                DiscoverySuiteWidgetTarget(sourceUrl = "   ", tagUrl = "t2"),
                DiscoverySuiteWidgetTarget(sourceUrl = "https://s2", tagUrl = "")
            )
        )
        assertEquals(1, widget.validRandomTargets().size)
        assertTrue(DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.TagBar.value).isSuiteButtonOnlyWidget())
        assertTrue(DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.RankButtons.value).isSuiteButtonOnlyWidget())
        assertFalse(DiscoverySuiteWidget(type = DiscoverySuiteWidgetType.RandomBooks.value).isSuiteButtonOnlyWidget())
    }

    @Test
    fun `suiteDeckKey falls back from bookUrl to author to name`() {
        val withUrl = SearchBook(bookUrl = "https://b/1", origin = "src", name = "N", author = "A")
        val withAuthor = SearchBook(bookUrl = "", origin = "src", name = "N", author = "A")
        val withNameOnly = SearchBook(bookUrl = "", origin = "src", name = "N", author = "")

        assertEquals("src|https://b/1", withUrl.suiteDeckKey())
        assertEquals("src|N|A", withAuthor.suiteDeckKey())
        assertEquals("src|N", withNameOnly.suiteDeckKey())
    }

    @Test
    fun `limitDiscoverText truncates cleanly including max below 2`() {
        assertEquals("abc", "abc".limitDiscoverText(5))
        assertEquals("ab...", "abcdef".limitDiscoverText(3))
        assertEquals("a...", "abcdef".limitDiscoverText(1))
    }
}
