package io.legado.app.ui.book.manga

import android.graphics.BitmapFactory
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadManga
import io.legado.app.ui.book.manga.entities.MangaPage
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 漫画图片预取器。
 *
 * 取代 Glide 的 RecyclerViewPreloader：直接走 [ImageProvider.cacheImage] 写入书籍图片缓存，
 * 与阅读页 [io.legado.app.help.glide.OkHttpStreamFetcher] 共用同一份文件，避免同一张图下载两次。
 * 用队列而不是每次滚动取消重来，防止滚动帧回调把进行中的下载反复掐断。
 */
class MangaImagePrefetcher(
    private val scope: CoroutineScope,
    private val concurrency: Int = 2,
    private val dispatcher: CoroutineDispatcher = IO,
    private val isCached: (Book, String) -> Boolean = { book, url ->
        BookHelp.getImage(book, url).length() > 0
    },
    private val seedRatioForUrl: (Book, String) -> Unit = { book, url ->
        seedRatioFromDisk(book, url)
    },
    private val downloader: suspend (Book, String, BookSource?) -> Unit = { book, url, source ->
        ImageProvider.cacheImage(book, url, source)
    },
) {

    private val maxWorkers = concurrency.coerceAtLeast(1)
    private val pending = LinkedHashSet<String>()
    private val inFlight = HashSet<String>()
    private val workers = HashSet<Job>()
    private val lock = Any()
    private var activeWorkers = 0
    private var generation = 0

    /**
     * 预取给定位置区间内的图片，位置顺序即优先级（越靠前越先下）。
     *
     * 已在队列或下载中的页不会重复入队；已落盘的页在出队时补记比例并跳过下载。
     */
    fun prefetch(items: List<Any>, positions: IntProgression) {
        val book = ReadManga.book ?: return
        if (book.isLocal) return
        val urls = positions.mapNotNull { pos ->
            (items.getOrNull(pos) as? MangaPage)?.mImageUrl
        }
        enqueueUrls(book, ReadManga.bookSource, urls)
    }

    internal fun enqueueUrls(book: Book, source: BookSource?, urls: List<String>) {
        if (urls.isEmpty()) return
        val (gen, toSpawn) = synchronized(lock) {
            urls.forEach { url ->
                if (url !in inFlight && pending.size < MAX_PENDING) {
                    pending.add(url)
                }
            }
            val needed = minOf(maxWorkers - activeWorkers, pending.size).coerceAtLeast(0)
            activeWorkers += needed
            generation to needed
        }
        repeat(toSpawn) {
            val released = AtomicBoolean(false)
            val job = scope.launch(dispatcher) { drain(book, source, gen, released) }
            val cancelNow = synchronized(lock) {
                if (gen != generation) {
                    true
                } else {
                    if (job.isActive) workers.add(job)
                    false
                }
            }
            if (cancelNow) {
                job.cancel()
            }
            job.invokeOnCompletion {
                releaseWorkerSlot(gen, released)
                synchronized(lock) { workers.remove(job) }
            }
        }
    }

    /** 停止预取（退出阅读页、切书、改配置时调用） */
    fun clear() {
        val toCancel = synchronized(lock) {
            generation++
            activeWorkers = 0
            pending.clear()
            inFlight.clear()
            workers.toList().also { workers.clear() }
        }
        toCancel.forEach { it.cancel() }
    }

    internal fun pendingCount(): Int = synchronized(lock) { pending.size }

    private fun releaseWorkerSlot(gen: Int, released: AtomicBoolean) {
        if (released.compareAndSet(false, true)) {
            synchronized(lock) {
                if (gen == generation) {
                    activeWorkers = (activeWorkers - 1).coerceAtLeast(0)
                }
            }
        }
    }

    private suspend fun drain(
        book: Book,
        source: BookSource?,
        gen: Int,
        released: AtomicBoolean,
    ) {
        while (true) {
            // 取任务与空队退出在同一把锁内完成，避免与 enqueueUrls 交错饿死队列
            val url = synchronized(lock) {
                if (gen != generation) return@synchronized null
                val next = pending.firstOrNull()
                if (next == null) {
                    if (released.compareAndSet(false, true)) {
                        activeWorkers = (activeWorkers - 1).coerceAtLeast(0)
                    }
                    null
                } else {
                    pending.remove(next)
                    inFlight.add(next)
                    next
                }
            } ?: return
            try {
                if (isCached(book, url)) {
                    if (MangaRatios.get(url) == null) {
                        seedRatioForUrl(book, url)
                    }
                } else {
                    download(book, url, source)
                }
            } finally {
                synchronized(lock) {
                    if (gen == generation) {
                        inFlight.remove(url)
                    }
                }
            }
        }
    }

    private suspend fun download(book: Book, url: String, source: BookSource?) {
        try {
            downloader(book, url, source)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printOnDebug()
        }
    }

    companion object {
        /** 待预取队列上限，防止一路滑到底把整章都排进来 */
        internal const val MAX_PENDING = 24

        private fun seedRatioFromDisk(book: Book, url: String) {
            val file = BookHelp.getImage(book, url)
            if (file.length() <= 0) return
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
            MangaRatios.put(url, book.bookUrl, options.outWidth, options.outHeight)
        }
    }
}
