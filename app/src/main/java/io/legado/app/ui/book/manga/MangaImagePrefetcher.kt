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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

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

    private val semaphore = Semaphore(concurrency)
    private val pending = LinkedHashSet<String>()
    private val lock = Any()
    private var worker: Job? = null

    /**
     * 预取给定位置区间内的图片，位置顺序即优先级（越靠前越先下）。
     *
     * 已在队列里的页不会重复入队；已落盘的页在出队时跳过。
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
        synchronized(lock) {
            urls.forEach { url ->
                if (pending.size < MAX_PENDING) {
                    pending.add(url)
                }
            }
        }
        restartWorkerIfNeeded(book, source)
    }

    /** 停止预取（退出阅读页、切书、改配置时调用） */
    fun clear() {
        worker?.cancel()
        worker = null
        synchronized(lock) { pending.clear() }
    }

    internal fun pendingCount(): Int = synchronized(lock) { pending.size }

    private fun restartWorkerIfNeeded(book: Book, source: BookSource?) {
        val current = worker
        if (current != null && current.isActive) {
            return
        }
        worker = scope.launch(dispatcher) { drain(book, source) }
    }

    private suspend fun drain(book: Book, source: BookSource?) {
        seedRatios(book)
        while (true) {
            val url = synchronized(lock) { pending.firstOrNull()?.also { pending.remove(it) } }
                ?: return
            if (isCached(book, url)) {
                continue
            }
            semaphore.withPermit { download(book, url, source) }
        }
    }

    /**
     * 已缓存但还没显示过的页面：从文件头读宽高，先把比例记下来。
     */
    private fun seedRatios(book: Book) {
        val urls = synchronized(lock) { pending.toList() }
        urls.forEach { url ->
            if (MangaRatios.get(url) != null) return@forEach
            seedRatioForUrl(book, url)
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
