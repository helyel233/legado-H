package io.legado.app.ui.main.explore

import io.legado.app.data.entities.SearchBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverySuiteSnapshotStoreTest {

    private fun sampleSnapshot(id: String, signature: String = "sig-$id"): DiscoverySuitePageSnapshot {
        val book = SearchBook(
            bookUrl = "https://example.com/$id",
            origin = "https://example.com/src",
            name = "Book $id"
        )
        return DiscoverySuitePageSnapshot(
            suiteId = id,
            signature = signature,
            widgetBooks = mapOf("w1" to listOf(book)),
            rankedWidgetBooks = emptyMap(),
            widgetSignatures = mapOf("w1" to "wsig")
        )
    }

    @Test
    fun `lru store retains only two most recent suites and checks signature`() {
        val s1 = sampleSnapshot("suite-1")
        val s2 = sampleSnapshot("suite-2")
        val s3 = sampleSnapshot("suite-3")

        DiscoverySuitePageSnapshotStore.put(s1)
        DiscoverySuitePageSnapshotStore.put(s2)
        assertSame(s2, DiscoverySuitePageSnapshotStore.get("suite-2", "sig-suite-2"))
        assertNull(DiscoverySuitePageSnapshotStore.get("suite-2", "wrong-sig"))

        DiscoverySuitePageSnapshotStore.put(s3)
        assertNull(DiscoverySuitePageSnapshotStore.get("suite-1", "sig-suite-1"))
        assertSame(s2, DiscoverySuitePageSnapshotStore.get("suite-2", "sig-suite-2"))
        assertSame(s3, DiscoverySuitePageSnapshotStore.get("suite-3", "sig-suite-3"))
    }

    @Test
    fun `blank suiteId is ignored`() {
        val blank = sampleSnapshot("   ", signature = "sig-blank")
        DiscoverySuitePageSnapshotStore.put(blank)
        assertNull(DiscoverySuitePageSnapshotStore.get("   ", "sig-blank"))
    }

    @Test
    fun `compactForCache drops uncompactable widgets from widgetSignatures`() {
        val okBook = SearchBook(
            bookUrl = "https://example.com/ok",
            origin = "https://example.com/src",
            name = "OK"
        )
        val oversizedBook = SearchBook(
            bookUrl = "https://example.com/bad",
            origin = "https://example.com/src",
            variable = "v".repeat(20_000)
        )
        val snapshot = DiscoverySuitePageSnapshot(
            suiteId = "suite-compact",
            signature = "sig",
            widgetBooks = mapOf(
                "w-ok" to listOf(okBook),
                "w-bad" to listOf(oversizedBook)
            ),
            rankedWidgetBooks = emptyMap(),
            widgetSignatures = mapOf("w-ok" to "s1", "w-bad" to "s2")
        )

        val compacted = snapshot.compactForCache()
        assertTrue(compacted.hasBooks())
        assertEquals(setOf("w-ok"), compacted.widgetBooks.keys)
        assertEquals(setOf("w-ok"), compacted.widgetSignatures.keys)

        val emptyCompacted = snapshot.copy(
            widgetBooks = mapOf("w-bad" to listOf(oversizedBook)),
            widgetSignatures = mapOf("w-bad" to "s2")
        ).compactForCache()
        assertFalse(emptyCompacted.hasBooks())
        assertTrue(emptyCompacted.widgetSignatures.isEmpty())
    }

    @Test
    fun `launchLatest invalidates previous save version`() {
        var firstVersion = -1L
        var secondVersion = -1L
        DiscoveryCacheWriteScope.launchLatest { version -> firstVersion = version }
        DiscoveryCacheWriteScope.launchLatest { version -> secondVersion = version }
        // launchLatest increments suiteSaveVersion synchronously under @Synchronized.
        val probeBefore = System.nanoTime()
        while (secondVersion < 0L && System.nanoTime() - probeBefore < 500_000_000L) {
            Thread.sleep(5)
        }
        assertTrue(secondVersion > 0L)
        assertFalse(DiscoveryCacheWriteScope.isLatest(secondVersion - 1L))
        assertTrue(DiscoveryCacheWriteScope.isLatest(secondVersion))
        if (firstVersion > 0L) {
            assertFalse(DiscoveryCacheWriteScope.isLatest(firstVersion))
        }
    }
}
