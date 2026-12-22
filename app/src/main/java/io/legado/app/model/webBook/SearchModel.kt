package io.legado.app.model.webBook

import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.SearchBook
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.book.search.PendingSlowSource
import io.legado.app.ui.book.search.SearchScope
import io.legado.app.utils.getPrefBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeout
import splitties.init.appCtx
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.min

class SearchModel(private val scope: CoroutineScope, private val callBack: CallBack) {
    private data class ActiveSourceSearch(
        val sourceUrl: String,
        val sourceName: String,
        val startTimeMs: Long,
        val job: Job
    )

    val threadCount = AppConfig.threadCount
    private var searchPool: ExecutorCoroutineDispatcher? = null
    private var mSearchId = 0L
    private var searchPage = 1
    private var searchKey: String = ""
    private var bookSourceParts = emptyList<BookSourcePart>()
    private var searchBooks = arrayListOf<SearchBook>()
    private var searchJob: Job? = null
    private var workingState = MutableStateFlow(true)
    private val activeSources = ConcurrentHashMap<String, ActiveSourceSearch>()
    private val skippedSourceUrls = ConcurrentHashMap.newKeySet<String>()


    private fun initSearchPool() {
        searchPool?.close()
        searchPool = Executors
            .newFixedThreadPool(min(threadCount, AppConst.MAX_THREAD)).asCoroutineDispatcher()
    }

    fun search(searchId: Long, key: String) {
        if (searchId != mSearchId) {
            if (key.isEmpty()) {
                return
            }
            searchKey = key
            if (mSearchId != 0L) {
                close()
            }
            searchBooks.clear()
            skippedSourceUrls.clear()
            bookSourceParts = callBack.getSearchScope().getBookSourceParts()
            if (bookSourceParts.isEmpty()) {
                callBack.onSearchCancel(NoStackTraceException("启用书源为空"))
                return
            }
            mSearchId = searchId
            searchPage = 1
            initSearchPool()
        } else {
            searchPage++
        }
        startSearch()
    }

    private fun startSearch() {
        val precision = appCtx.getPrefBoolean(PreferKey.precisionSearch)
        var hasMore = false
        val maxConcurrency = threadCount.coerceAtLeast(1)
        searchJob = scope.launch(searchPool!!) {
            try {
                callBack.onSearchStart()
                coroutineScope {
                    val searchScope = this
                    val semaphore = Semaphore(maxConcurrency)
                    val mergeMutex = Mutex()
                    val childJobs = ArrayList<Job>(bookSourceParts.size)
                    for (bs in bookSourceParts) {
                        workingState.first { it }
                        ensureActive()
                        val source = bs.getBookSource() ?: continue
                        val url = source.bookSourceUrl
                        if (url in skippedSourceUrls) continue
                        semaphore.acquire()
                        if (url in skippedSourceUrls) {
                            semaphore.release()
                            continue
                        }
                        val job = launch {
                            val currentJob = coroutineContext[Job]!!
                            val entry = ActiveSourceSearch(
                                sourceUrl = url,
                                sourceName = source.bookSourceName,
                                startTimeMs = System.currentTimeMillis(),
                                job = currentJob
                            )
                            try {
                                activeSources[url] = entry
                                if (url in skippedSourceUrls) return@launch
                                val items = withTimeout(30000L) {
                                    WebBook.searchBookAwait(
                                        source, searchKey, searchPage,
                                        filter = { name, author, kind ->
                                            !precision || name.contains(searchKey) ||
                                                author.contains(searchKey) ||
                                                kind?.contains(searchKey) == true
                                        }
                                    )
                                }
                                if (url in skippedSourceUrls) return@launch
                                for (book in items) {
                                    book.releaseHtmlData()
                                }
                                if (items.isNotEmpty()) {
                                    appDb.searchBookDao.insert(*items.toTypedArray())
                                }
                                mergeMutex.lock()
                                try {
                                    if (url in skippedSourceUrls) return@launch
                                    hasMore = hasMore || items.isNotEmpty()
                                    mergeItems(items, precision)
                                    currentCoroutineContext().ensureActive()
                                    callBack.onSearchSuccess(searchBooks)
                                } finally {
                                    mergeMutex.unlock()
                                }
                            } catch (e: CancellationException) {
                                if (!searchScope.isActive) throw e
                            } catch (_: Throwable) {
                                // 单源异常不阻断其他源搜索，与原 mapParallelSafe 语义一致
                            } finally {
                                activeSources.remove(url, entry)
                                semaphore.release()
                            }
                        }
                        childJobs.add(job)
                    }
                    childJobs.joinAll()
                }
                if (isActive) {
                    callBack.onSearchFinish(searchBooks.isEmpty(), hasMore)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.put("书源搜索出错\n${e.localizedMessage}", e)
                callBack.onSearchCancel(e)
            }
        }
    }

    fun getPendingSlowSources(thresholdMs: Long = 3000L): List<PendingSlowSource> {
        val now = System.currentTimeMillis()
        return activeSources.values
            .mapNotNull { entry ->
                val elapsed = now - entry.startTimeMs
                if (elapsed >= thresholdMs) {
                    PendingSlowSource(entry.sourceUrl, entry.sourceName, elapsed)
                } else {
                    null
                }
            }
            .sortedByDescending { it.elapsedMs }
    }

    fun skipSource(sourceUrl: String) {
        skippedSourceUrls.add(sourceUrl)
        activeSources.remove(sourceUrl)?.job?.cancel()
    }

    private suspend fun mergeItems(newDataS: List<SearchBook>, precision: Boolean) {
        if (newDataS.isNotEmpty()) {
            val copyData = ArrayList(searchBooks)
            val equalData = arrayListOf<SearchBook>()
            val containsData = arrayListOf<SearchBook>()
            val tagsData = arrayListOf<SearchBook>()
            val otherData = arrayListOf<SearchBook>()
            copyData.forEach {
                currentCoroutineContext().ensureActive()
                if (it.name == searchKey || it.author == searchKey) {
                    equalData.add(it)
                } else if (it.kind?.contains(searchKey) == true) {
                    tagsData.add(it)
                } else if (it.name.contains(searchKey) || it.author.contains(searchKey)) {
                    containsData.add(it)
                } else {
                    otherData.add(it)
                }
            }
            newDataS.forEach { nBook ->
                currentCoroutineContext().ensureActive()
                if (nBook.name == searchKey || nBook.author == searchKey) {
                    var hasSame = false
                    equalData.forEach { pBook ->
                        currentCoroutineContext().ensureActive()
                        if (pBook.name == nBook.name && pBook.author == nBook.author) {
                            pBook.addOrigin(nBook.origin)
                            hasSame = true
                        }
                    }
                    if (!hasSame) {
                        equalData.add(nBook)
                    }
                } else if (nBook.kind?.contains(searchKey) == true) {
                    var hasSame = false
                    tagsData.forEach { pBook ->
                        currentCoroutineContext().ensureActive()
                        if (pBook.name == nBook.name && pBook.author == nBook.author) {
                            pBook.addOrigin(nBook.origin)
                            hasSame = true
                        }
                    }
                    if (!hasSame) {
                        tagsData.add(nBook)
                    }
                } else if (nBook.name.contains(searchKey) || nBook.author.contains(searchKey)) {
                    var hasSame = false
                    containsData.forEach { pBook ->
                        currentCoroutineContext().ensureActive()
                        if (pBook.name == nBook.name && pBook.author == nBook.author) {
                            pBook.addOrigin(nBook.origin)
                            hasSame = true
                        }
                    }
                    if (!hasSame) {
                        containsData.add(nBook)
                    }
                } else if (!precision) {
                    var hasSame = false
                    otherData.forEach { pBook ->
                        currentCoroutineContext().ensureActive()
                        if (pBook.name == nBook.name && pBook.author == nBook.author) {
                            pBook.addOrigin(nBook.origin)
                            hasSame = true
                        }
                    }
                    if (!hasSame) {
                        otherData.add(nBook)
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            equalData.sortByDescending { it.origins.size }
            equalData.addAll(tagsData.sortedByDescending { it.origins.size })
            equalData.addAll(containsData.sortedByDescending { it.origins.size })
            if (!precision) {
                equalData.addAll(otherData)
            }
            currentCoroutineContext().ensureActive()
            searchBooks = equalData
        }
    }

    fun pause() {
        workingState.value = false
    }

    fun resume() {
        workingState.value = true
    }

    fun cancelSearch() {
        close()
        callBack.onSearchCancel()
    }

    fun close() {
        activeSources.values.forEach { it.job.cancel() }
        activeSources.clear()
        searchJob?.cancel()
        searchPool?.close()
        searchPool = null
        mSearchId = 0L
    }

    interface CallBack {
        fun getSearchScope(): SearchScope
        fun onSearchStart()
        fun onSearchSuccess(searchBooks: List<SearchBook>)
        fun onSearchFinish(isEmpty: Boolean, hasMore: Boolean)
        fun onSearchCancel(exception: Throwable? = null)
    }

}
