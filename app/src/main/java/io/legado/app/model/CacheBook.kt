package io.legado.app.model

import android.content.Context
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.constant.IntentAction
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.ConcurrentException
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.CacheManifestHelper
import io.legado.app.help.book.ChapterFetchCoordinator
import io.legado.app.help.book.ChapterFetchKey
import io.legado.app.help.cache.CacheBodyWorkerRegistry
import io.legado.app.help.cache.CacheWorkerLease
import io.legado.app.help.book.library.LibraryCloudSync
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.CompositeCoroutine
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.webBook.WebBook
import io.legado.app.service.CacheBookService
import io.legado.app.ui.common.UiErrorMapper
import io.legado.app.utils.onEachParallel
import io.legado.app.utils.postEvent
import io.legado.app.utils.startService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import io.legado.app.R
import splitties.init.appCtx

object CacheBook {

    val cacheBookMap = ConcurrentHashMap<String, CacheBookModel>()

    private val workingState = MutableStateFlow(true)
    private val mutex = Mutex()

    /**
     * 该章节当前是否正在下载（阅读页预取下一章时用来避免重复抓取）
     */
    fun isDownloading(chapter: BookChapter): Boolean {
        val model = cacheBookMap[chapter.bookUrl] ?: return false
        return model.isDownloading(chapter.index)
    }

    @Synchronized
    fun getOrCreate(bookUrl: String): CacheBookModel? {
        val book = appDb.bookDao.getBook(bookUrl) ?: return null
        val bookSource = appDb.bookSourceDao.getBookSource(book.origin) ?: return null
        updateBookSource(bookSource)
        var cacheBook = cacheBookMap[bookUrl]
        if (cacheBook != null) {
            //存在时更新,书源可能会变化,必须更新
            cacheBook.bookSource = bookSource
            cacheBook.book = book
            return cacheBook
        }
        cacheBook = CacheBookModel(bookSource, book)
        cacheBookMap[bookUrl] = cacheBook
        return cacheBook
    }

    @Synchronized
    fun getOrCreate(bookSource: BookSource, book: Book): CacheBookModel {
        updateBookSource(bookSource)
        var cacheBook = cacheBookMap[book.bookUrl]
        if (cacheBook != null) {
            //存在时更新,书源可能会变化,必须更新
            cacheBook.bookSource = bookSource
            cacheBook.book = book
            return cacheBook
        }
        cacheBook = CacheBookModel(bookSource, book)
        cacheBookMap[book.bookUrl] = cacheBook
        return cacheBook
    }

    private fun updateBookSource(newBookSource: BookSource) {
        cacheBookMap.forEach {
            val model = it.value
            if (model.bookSource.bookSourceUrl == newBookSource.bookSourceUrl) {
                model.bookSource = newBookSource
            }
        }
    }

    internal fun start(
        context: Context,
        book: Book,
        start: Int,
        end: Int,
        coordinatorSessionId: String? = null,
        coordinatorTaskId: String? = null,
        coordinatorGeneration: Long? = null,
    ) {
        if (!book.isLocal) {
            context.startService<CacheBookService> {
                action = IntentAction.start
                putExtra("bookUrl", book.bookUrl)
                putExtra("start", start)
                putExtra("end", end)
                coordinatorSessionId?.let { putExtra("coordinatorSessionId", it) }
                coordinatorTaskId?.let { putExtra("coordinatorTaskId", it) }
                coordinatorGeneration?.let { putExtra("coordinatorGeneration", it) }
            }
        }
    }

    /** Stop one coordinator-owned book without touching other cache books. */
    fun stop(bookUrl: String) {
        cacheBookMap[bookUrl]?.let { model ->
            model.stop()
            cacheBookMap.remove(bookUrl, model)
        }
    }

    internal fun hasActiveBook(bookUrl: String): Boolean {
        return cacheBookMap[bookUrl]?.isRun() == true
    }

    fun close() {
        cacheBookMap.forEach { it.value.stop() }
        cacheBookMap.clear()
        successDownloadSet.clear()
        errorDownloadMap.clear()
    }

    fun setWorkingState(value: Boolean) {
        workingState.value = value
    }

    suspend fun startProcessJob(context: CoroutineContext) = mutex.withLock {
        setWorkingState(true)
        flow {
            while (currentCoroutineContext().isActive && cacheBookMap.isNotEmpty()) {
                var emitted = false

                cacheBookMap.forEach { (_, model) ->
                    if (!model.isLoading()) {
                        emit(model)
                        emitted = true
                    }
                    workingState.first { it }
                }

                if (!emitted) {
                    delay(1000)
                }
            }
        }.onStart {
            postEvent(EventBus.UP_DOWNLOAD_STATE, "")
        }.onEachParallel(AppConfig.threadCount) {
            coroutineScope {
                it.download(this, context)
            }
        }.onCompletion {
            postEvent(EventBus.UP_DOWNLOAD_STATE, "")
        }.collect()
    }


    val isRun: Boolean
        get() {
            cacheBookMap.forEach {
                if (it.value.isRun()) {
                    return true
                }
            }
            return false
        }

    /**
     * 全局集合：不同 CacheBookModel 实例的 @Synchronized 锁互不排斥，
     * 用普通 LinkedHashSet/HashMap 会出现并发 add 破坏桶链（Java 8 下 get/size 可能死循环），
     * 因此这里必须用并发集合。
     */
    val successDownloadSet: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val errorDownloadMap: MutableMap<String, Int> = ConcurrentHashMap()

    class CacheBookModel(var bookSource: BookSource, var book: Book) {

        private val waitDownloadSet = linkedSetOf<Int>()
        private val onDownloadSet = linkedSetOf<Int>()
        private val readerRequests = hashMapOf<Int, ReaderRequest>()
        private val tasks = CompositeCoroutine()
        private var isStopped = false
        private var waitingRetry = false
        private var coordinatorLease: CacheWorkerLease? = null
        private var isLoading = false

        val waitCount get() = waitDownloadSet.size
        val onDownloadCount get() = onDownloadSet.size

        init {
            postEvent(EventBus.UP_DOWNLOAD, book.bookUrl)
        }

        @Synchronized
        fun isRun(): Boolean {
            return waitDownloadSet.isNotEmpty() || onDownloadSet.isNotEmpty() || isLoading
        }

        /**
         * 该章节当前是否正在下载（避免重复抓取同一章）
         */
        @Synchronized
        fun isDownloading(index: Int): Boolean {
            return onDownloadSet.contains(index)
        }

        @Synchronized
        fun isStop(): Boolean {
            return isStopped || (!isRun() && !waitingRetry)
        }

        @Synchronized
        fun isLoading(): Boolean {
            return isLoading
        }

        @Synchronized
        fun setLoading() {
            isLoading = true
        }

        @Synchronized
        fun stop() {
            coordinatorLease?.let {
                CacheBodyWorkerRegistry.onWorkerFinished(it, "cache book stopped")
                coordinatorLease = null
            }
            waitDownloadSet.clear()
            tasks.clear()
            val canceledReaderRequests = readerRequests.toMap()
            readerRequests.clear()
            canceledReaderRequests.forEach { (index, request) ->
                ReadBook.cancelContentLoad(index, request.generation)
            }
            isStopped = true
            isLoading = false
            postEvent(EventBus.UP_DOWNLOAD, book.bookUrl)
        }

        @Synchronized
        internal fun addDownload(
            start: Int,
            end: Int,
            executionLease: CacheWorkerLease? = null,
        ) {
            coordinatorLease = executionLease
            isStopped = false
            for (i in start..end) {
                if (!onDownloadSet.contains(i)) {
                    waitDownloadSet.add(i)
                }
            }
            cacheBookMap[book.bookUrl] = this
            isLoading = false
            postEvent(EventBus.UP_DOWNLOAD, book.bookUrl)
        }

        @Synchronized
        private fun onSuccess(chapter: BookChapter) {
            onDownloadSet.remove(chapter.index)
            successDownloadSet.add(chapter.primaryStr())
            errorDownloadMap.remove(chapter.primaryStr())
            coordinatorLease?.let {
                CacheBodyWorkerRegistry.onChapterSuccess(it, chapter.index)
            }
        }

        @Synchronized
        private fun onPreError(chapter: BookChapter, error: Throwable) {
            waitingRetry = true
            if (error !is ConcurrentException) {
                // 原子自增，避免多本书的失败计数互相覆盖
                errorDownloadMap.merge(chapter.primaryStr(), 1) { old, add -> old + add }
            }
            onDownloadSet.remove(chapter.index)
        }

        @Synchronized
        private fun onPostError(chapter: BookChapter, error: Throwable) {
            //重试3次
            if ((errorDownloadMap[chapter.primaryStr()] ?: 0) < 3 && !isStopped) {
                waitDownloadSet.add(chapter.index)
            } else {
                coordinatorLease?.let {
                    CacheBodyWorkerRegistry.onChapterFailed(
                        it, chapter.index, error.localizedMessage
                    )
                }
                AppLog.put(
                    "下载${book.name}-${chapter.title}失败\n${error.localizedMessage}",
                    error
                )
            }
            waitingRetry = false
        }

        @Synchronized
        private fun onError(chapter: BookChapter, error: Throwable) {
            onPreError(chapter, error)
            onPostError(chapter, error)
        }

        @Synchronized
        private fun onCancel(index: Int) {
            onDownloadSet.remove(index)
            if (!isStopped) waitDownloadSet.add(index)
        }

        @Synchronized
        private fun onFinally() {
            if (waitDownloadSet.isEmpty() && onDownloadSet.isEmpty()) {
                kotlin.runCatching {
                    CacheManifestHelper.write(
                        book,
                        appDb.bookChapterDao.getChapterList(book.bookUrl)
                    ) { chapter -> BookHelp.hasContent(book, chapter) }
                }
                cacheBookMap.remove(book.bookUrl)
            }
            postEvent(EventBus.UP_DOWNLOAD, book.bookUrl)
        }

        /**
         * 从待下载列表内取第一条下载
         */
        @Synchronized
        fun download(scope: CoroutineScope, context: CoroutineContext) {
            val chapterIndex = waitDownloadSet.firstOrNull()
            if (chapterIndex == null) {
                if (!isLoading && onDownloadSet.isEmpty()) {
                    cacheBookMap.remove(book.bookUrl)
                }
                return
            }
            if (onDownloadSet.contains(chapterIndex)) {
                waitDownloadSet.remove(chapterIndex)
                return
            }
            val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex) ?: let {
                waitDownloadSet.remove(chapterIndex)
                return
            }
            if (chapter.isVolume) {
                /** 修正下载计数 */
                postEvent(EventBus.SAVE_CONTENT, Pair(book, chapter))
                waitDownloadSet.remove(chapterIndex)
                return
            }
            waitDownloadSet.remove(chapterIndex)
            onDownloadSet.add(chapterIndex)
            if (BookHelp.hasContent(book, chapter)) {
                // 正文已在本地：只补齐缺失的图片即可。
                // 原先这里还额外做一次「读全文 + 逐图解码」的重量级检查，
                // 缓存整本书时那才是主要开销。
                Coroutine.async(scope, context, executeContext = context) {
                    BookHelp.getContent(book, chapter)?.let {
                        BookHelp.saveImages(bookSource, book, chapter, it, 1)
                    }
                }.onSuccess {
                    onSuccess(chapter)
                }.onError {
                    onPreError(chapter, it)
                    //出现错误等待一秒后重新加入待下载列表
                    delay(1000)
                    onPostError(chapter, it)
                }.onCancel {
                    onCancel(chapterIndex)
                }.onFinally {
                    onFinally()
                }.let {
                    tasks.add(it)
                }
                return
            }
            Coroutine.async(
                scope,
                context,
                start = CoroutineStart.LAZY,
                executeContext = context
            ) {
                fetchChapterContent(chapter)
            }.onSuccess { content ->
                onSuccess(chapter)
                downloadFinish(chapter, content)
            }.onError {
                onPreError(chapter, it)
                //出现错误等待一秒后重新加入待下载列表
                delay(1000)
                onPostError(chapter, it)
                downloadFinish(chapter, appCtx.getString(R.string.misc_failed_load_content_n_3, UiErrorMapper.messageFor(it).text))
            }.onCancel {
                onCancel(chapterIndex)
                downloadFinish(chapter, "download canceled", canceled = true)
            }.onFinally {
                onFinally()
            }.apply {
                tasks.add(this)
            }.start()
        }

        suspend fun downloadAwait(chapter: BookChapter, failOnError: Boolean = false): String {
            synchronized(this) {
                onDownloadSet.add(chapter.index)
                waitDownloadSet.remove(chapter.index)
            }
            try {
                LibraryCloudSync.tryActiveCloud(book, chapter)?.let { content ->
                    BookHelp.saveText(book, chapter, content)
                    onSuccess(chapter)
                    ReadBook.downloadedChapters.add(chapter.index)
                    ReadBook.downloadFailChapters.remove(chapter.index)
                    return content
                }
                val content = fetchChapterContent(chapter)
                AppLog.put("chapter content fetched: ${book.name} #${chapter.index}, length=${content.length}")
                onSuccess(chapter)
                ReadBook.downloadedChapters.add(chapter.index)
                ReadBook.downloadFailChapters.remove(chapter.index)
                return content
            } catch (e: Exception) {
                if (e is CancellationException) {
                    // 取消必须向上抛：继续走云回退会把「用户停止」当下载失败处理
                    //（计入 3 次重试预算、在已取消的协程里继续做网络请求）
                    onCancel(chapter.index)
                    throw e
                }
                LibraryCloudSync.tryCloudFallback(book, chapter)?.let { content ->
                    BookHelp.saveText(book, chapter, content)
                    onSuccess(chapter)
                    ReadBook.downloadedChapters.add(chapter.index)
                    ReadBook.downloadFailChapters.remove(chapter.index)
                    return content
                }
                onError(chapter, e)
                ReadBook.downloadFailChapters.merge(chapter.index, 1, Int::plus)
                if (failOnError) throw e
                return appCtx.getString(R.string.misc_failed_load_content_n_4, UiErrorMapper.messageFor(e).text)
            } finally {
                postEvent(EventBus.UP_DOWNLOAD, book.bookUrl)
            }
        }

        @Synchronized
        fun download(
            scope: CoroutineScope,
            chapter: BookChapter,
            semaphore: Semaphore?,
            resetPageOffset: Boolean = false,
            requestGeneration: Long? = null,
            upContent: Boolean = true,
            success: (() -> Unit)? = null
        ) {
            if (requestGeneration != null) {
                readerRequests[chapter.index] = ReaderRequest(
                    generation = requestGeneration,
                    resetPageOffset = resetPageOffset,
                    upContent = upContent,
                    success = success
                )
            }
            if (onDownloadSet.contains(chapter.index)) {
                return
            }
            onDownloadSet.add(chapter.index)
            waitDownloadSet.remove(chapter.index)
            if (LibraryCloudSync.isCloudReadingActive(book)) {
                Coroutine.async(scope, IO, executeContext = IO, semaphore = semaphore) {
                    LibraryCloudSync.tryActiveCloud(book, chapter)
                }.onSuccess { content ->
                    if (content != null) {
                        BookHelp.saveText(book, chapter, content)
                        onSuccess(chapter)
                        ReadBook.downloadedChapters.add(chapter.index)
                        ReadBook.downloadFailChapters.remove(chapter.index)
                        downloadFinish(chapter, content, resetPageOffset)
                    } else {
                        downloadFromSource(scope, chapter, semaphore, resetPageOffset)
                    }
                }.onError {
                    downloadFromSource(scope, chapter, semaphore, resetPageOffset)
                }.onCancel {
                    onCancel(chapter.index)
                    downloadFinish(chapter, "download canceled", resetPageOffset, canceled = true)
                }.start()
                return
            }
            downloadFromSource(scope, chapter, semaphore, resetPageOffset)
        }

        private suspend fun fetchChapterContent(chapter: BookChapter): String {
            return ChapterFetchCoordinator.fetchOrJoin(
                ChapterFetchKey(book.bookUrl, chapter.url, chapter.index)
            ) {
                WebBook.getContentAwait(bookSource, book, chapter)
            }
        }

        private fun downloadFromSource(
            scope: CoroutineScope,
            chapter: BookChapter,
            semaphore: Semaphore?,
            resetPageOffset: Boolean = false
        ) {
            Coroutine.async(
                scope,
                IO,
                start = CoroutineStart.LAZY,
                executeContext = IO,
                semaphore = semaphore
            ) {
                fetchChapterContent(chapter)
            }.onSuccess { content ->
                AppLog.put("chapter content fetched: ${book.name} #${chapter.index}, length=${content.length}")
                onSuccess(chapter)
                ReadBook.downloadedChapters.add(chapter.index)
                ReadBook.downloadFailChapters.remove(chapter.index)
                downloadFinish(chapter, content, resetPageOffset)
            }.onError {
                AppLog.put("chapter content fetch failed: ${book.name} #${chapter.index}\n${it.localizedMessage}", it)
                val sourceError = it
                val cloudContent = LibraryCloudSync.tryCloudFallback(book, chapter)
                if (cloudContent != null) {
                    BookHelp.saveText(book, chapter, cloudContent)
                    onSuccess(chapter)
                    ReadBook.downloadedChapters.add(chapter.index)
                    ReadBook.downloadFailChapters.remove(chapter.index)
                    downloadFinish(chapter, cloudContent, resetPageOffset)
                } else {
                    onError(chapter, sourceError)
                    ReadBook.downloadFailChapters.merge(chapter.index, 1, Int::plus)
                    downloadFinish(chapter, appCtx.getString(R.string.misc_failed_load_content_n_5, UiErrorMapper.messageFor(sourceError).text), resetPageOffset)
                }
            }.onCancel {
                onCancel(chapter.index)
                downloadFinish(chapter, "download canceled", resetPageOffset, true)
            }.onFinally {
                postEvent(EventBus.UP_DOWNLOAD, book.bookUrl)
            }.start()
        }

        private fun downloadFinish(
            chapter: BookChapter,
            content: String,
            resetPageOffset: Boolean = false,
            canceled: Boolean = false,
            requestGeneration: Long? = null
        ) {
            val readerRequest = takeReaderRequest(chapter.index)
            val generation = readerRequest?.generation ?: requestGeneration
            val shouldResetPageOffset = readerRequest?.resetPageOffset ?: resetPageOffset
            val shouldUpdateContent = readerRequest?.upContent ?: true
            if (ReadBook.book?.bookUrl == book.bookUrl) {
                ReadBook.contentLoadFinish(
                    book, chapter, content,
                    upContent = shouldUpdateContent,
                    resetPageOffset = shouldResetPageOffset,
                    canceled = canceled,
                    requestGeneration = generation,
                    success = readerRequest?.success
                )
            }
        }

        @Synchronized
        private fun takeReaderRequest(chapterIndex: Int): ReaderRequest? =
            if (onDownloadSet.contains(chapterIndex)) null else readerRequests.remove(chapterIndex)

        private data class ReaderRequest(
            val generation: Long,
            val resetPageOffset: Boolean,
            val upContent: Boolean,
            val success: (() -> Unit)?
        )

    }

}
