package io.legado.app.ui.book.manga

import io.legado.app.data.entities.Book
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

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

    @Test
    fun enqueueUrls_runsUpToConcurrencyDownloadsInParallelAndDeduplicatesInFlight() = runBlocking {
        val startedFirst = CompletableDeferred<Unit>()
        val startedSecond = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val inFlightNow = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val downloaded = Collections.synchronizedList(mutableListOf<String>())
        val prefetcher = MangaImagePrefetcher(
            scope = this,
            concurrency = 2,
            dispatcher = Dispatchers.Default,
            isCached = { _, _ -> false },
            seedRatioForUrl = { _, _ -> },
            downloader = { _, url, _ ->
                val cur = inFlightNow.incrementAndGet()
                maxInFlight.accumulateAndGet(cur, ::maxOf)
                try {
                    if (url == "https://img/1.jpg") {
                        startedFirst.complete(Unit)
                        release.await()
                    } else if (url == "https://img/2.jpg") {
                        startedSecond.complete(Unit)
                        release.await()
                    }
                    downloaded.add(url)
                } finally {
                    inFlightNow.decrementAndGet()
                }
            }
        )

        prefetcher.enqueueUrls(
            testBook(),
            null,
            listOf("https://img/1.jpg", "https://img/2.jpg", "https://img/3.jpg")
        )
        withTimeout(3_000) {
            startedFirst.await()
            startedSecond.await()
        }

        // 正在下载的 URL 不应重新入队，仅保留尚未出队的 3.jpg
        prefetcher.enqueueUrls(
            testBook(),
            null,
            listOf("https://img/1.jpg", "https://img/2.jpg", "https://img/3.jpg")
        )
        assertEquals(1, prefetcher.pendingCount())

        release.complete(Unit)
        repeat(300) {
            if (downloaded.size >= 3) return@repeat
            delay(10)
        }

        assertEquals(2, maxInFlight.get())
        assertEquals(
            setOf("https://img/1.jpg", "https://img/2.jpg", "https://img/3.jpg"),
            downloaded.toSet()
        )
        assertEquals(0, prefetcher.pendingCount())
    }

    @Test
    fun enqueueUrls_respawnsWorkerAfterDrainingPreviousBatch() = runBlocking {
        val downloaded = Collections.synchronizedList(mutableListOf<String>())
        val prefetcher = MangaImagePrefetcher(
            scope = this,
            concurrency = 2,
            dispatcher = Dispatchers.Default,
            isCached = { _, _ -> false },
            seedRatioForUrl = { _, _ -> },
            downloader = { _, url, _ -> downloaded.add(url) }
        )

        prefetcher.enqueueUrls(testBook(), null, listOf("https://img/a.jpg"))
        repeat(300) {
            if (downloaded.size >= 1) return@repeat
            delay(10)
        }
        assertEquals(listOf("https://img/a.jpg"), downloaded)

        prefetcher.enqueueUrls(testBook(), null, listOf("https://img/b.jpg"))
        repeat(300) {
            if (downloaded.size >= 2) return@repeat
            delay(10)
        }
        assertEquals(listOf("https://img/a.jpg", "https://img/b.jpg"), downloaded)
        assertEquals(0, prefetcher.pendingCount())
    }
}
