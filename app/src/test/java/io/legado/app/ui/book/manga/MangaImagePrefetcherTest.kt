package io.legado.app.ui.book.manga

import io.legado.app.data.entities.Book
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections

class MangaImagePrefetcherTest {

    private fun testBook() = Book(bookUrl = "https://example.com/manga/1", name = "TestManga")

    @Test
    fun enqueueUrls_deduplicatesSkipsCachedAndRespectsOrder() = runBlocking {
        val downloaded = Collections.synchronizedList(mutableListOf<String>())
        val cached = setOf("https://img/2.jpg")
        val prefetcher = MangaImagePrefetcher(
            scope = this,
            concurrency = 1,
            dispatcher = Dispatchers.Unconfined,
            isCached = { _, url -> url in cached },
            seedRatioForUrl = { _, _ -> },
            downloader = { _, url, _ -> downloaded.add(url) }
        )

        prefetcher.enqueueUrls(
            testBook(),
            null,
            listOf("https://img/1.jpg", "https://img/2.jpg", "https://img/1.jpg", "https://img/3.jpg")
        )

        assertEquals(listOf("https://img/1.jpg", "https://img/3.jpg"), downloaded)
        assertEquals(0, prefetcher.pendingCount())
    }

    @Test
    fun enqueueUrls_doesNotCancelInFlightDownloadAndEnforcesMaxPendingCap() = runBlocking {
        val startedFirst = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val downloaded = Collections.synchronizedList(mutableListOf<String>())
        val prefetcher = MangaImagePrefetcher(
            scope = this,
            concurrency = 1,
            dispatcher = Dispatchers.Default,
            isCached = { _, _ -> false },
            seedRatioForUrl = { _, _ -> },
            downloader = { _, url, _ ->
                if (url == "https://img/0.jpg") {
                    startedFirst.complete(Unit)
                    releaseFirst.await()
                }
                downloaded.add(url)
            }
        )

        prefetcher.enqueueUrls(testBook(), null, listOf("https://img/0.jpg"))
        startedFirst.await()

        val burst = (1..40).map { "https://img/$it.jpg" }
        prefetcher.enqueueUrls(testBook(), null, burst)
        assertEquals(MangaImagePrefetcher.MAX_PENDING, prefetcher.pendingCount())

        releaseFirst.complete(Unit)
        repeat(100) {
            if (downloaded.size >= 1 + MangaImagePrefetcher.MAX_PENDING) return@repeat
            delay(10)
        }

        assertEquals(1 + MangaImagePrefetcher.MAX_PENDING, downloaded.size)
        assertEquals("https://img/0.jpg", downloaded.first())
    }

    @Test
    fun clear_cancelsWorkerAndEmptiesPendingQueue() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val prefetcher = MangaImagePrefetcher(
            scope = this,
            concurrency = 1,
            dispatcher = Dispatchers.Default,
            isCached = { _, _ -> false },
            seedRatioForUrl = { _, _ -> },
            downloader = { _, _, _ ->
                started.complete(Unit)
                gate.await()
            }
        )

        prefetcher.enqueueUrls(testBook(), null, listOf("https://img/1.jpg", "https://img/2.jpg", "https://img/3.jpg"))
        started.await()
        assertTrue(prefetcher.pendingCount() >= 1)

        prefetcher.clear()
        assertEquals(0, prefetcher.pendingCount())
    }
}
