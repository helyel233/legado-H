package io.legado.app.ui.book.explore

import android.app.Application
import android.content.Intent
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.legado.app.BuildConfig
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.webView.WebViewPool
import io.legado.app.model.SharedJsScope
import io.legado.app.model.webBook.WebBook
import io.legado.app.utils.SearchBookMergeUtils
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.stackTraceStr
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapLatest
import java.util.concurrent.ConcurrentHashMap


@OptIn(ExperimentalCoroutinesApi::class)
class ExploreShowViewModel(application: Application) : BaseViewModel(application) {
    val bookshelf: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val upAdapterLiveData = MutableLiveData<String>()
    val booksData = MutableLiveData<List<SearchBook>>()
    val addBooksData = MutableLiveData<List<SearchBook>>()
    val errorLiveData = MutableLiveData<String>()
    val errorTopLiveData = MutableLiveData<String>()
    val pageLiveData = MutableLiveData<Int>()
    private var bookSource: BookSource? = null
    private var exploreUrl: String? = null
    private var page = 1
    private var books = emptyList<SearchBook>()
    private var requestVersion = 0

    init {
        execute {
            appDb.bookDao.flowShelfIdentities().mapLatest { books ->
                val keys = arrayListOf<String>()
                books.filterNot { it.isNotShelf }
                    .forEach {
                        keys.add("${it.name}-${it.author}")
                        keys.add(it.name)
                        keys.add(it.bookUrl)
                    }
                keys
            }.catch {
                AppLog.put("发现列表界面获取书籍数据失败\n${it.localizedMessage}", it)
            }.collect {
                bookshelf.clear()
                bookshelf.addAll(it)
                upAdapterLiveData.postValue("isInBookshelf")
            }
        }.onError {
            AppLog.put("加载书架数据失败", it)
        }
    }

    fun initData(intent: Intent) {
        execute {
            val sourceUrl = intent.getStringExtra("sourceUrl")
            exploreUrl = intent.getStringExtra("exploreUrl")
            if (bookSource == null && sourceUrl != null) {
                bookSource = appDb.bookSourceDao.getBookSource(sourceUrl)
            }
            bookSource?.let { SharedJsScope.prefetch(it.jsLib, it.getNetworkDnsScope()) }
            restoreFromCache()
            explore()
        }
    }

    /**
     * 恢复上次浏览快照：先展示缓存内容让页面立即有数据，
     * 网络加载从快照记录的下一页续拉，成功后覆盖合并。
     */
    private fun restoreFromCache() {
        val source = bookSource ?: return
        val url = exploreUrl ?: return
        val snapshot = ExploreShowCache.read(source.bookSourceUrl, url) ?: return
        if (snapshot.books.isEmpty()) return
        books = snapshot.books
        page = snapshot.page
        booksData.postValue(books)
        //对用户而言"当前页"是快照里最后加载的一页
        pageLiveData.postValue((snapshot.page - 1).coerceAtLeast(1))
    }

    private fun saveSnapshotToCache() {
        val source = bookSource ?: return
        val url = exploreUrl ?: return
        if (books.isEmpty()) return
        ExploreShowCache.write(source.bookSourceUrl, url, ExploreShowCache.Snapshot(page, books))
    }

    /**
     * 上滑触发的增量更新
     */
    fun explore(page: Int) {
        val source = bookSource
        val url = exploreUrl
        if (source == null || url == null) return
        val version = requestVersion
        WebBook.exploreBook(
            viewModelScope,
            source,
            url,
            page,
            webViewPoolScope = WebViewPool.Scope.DISCOVERY
        )
            .timeout(if (BuildConfig.DEBUG) 0L else 60000L)
            .onSuccess(IO) { searchBooks ->
                if (version != requestVersion) return@onSuccess //跳页后的过期结果丢弃
                books = SearchBookMergeUtils.prependReplacing(books, searchBooks)
                addBooksData.postValue(books)
                appDb.searchBookDao.insert(*searchBooks.toTypedArray())
                pageLiveData.postValue(page)
                saveSnapshotToCache()
            }.onError {
                if (version != requestVersion) return@onError
                it.printOnDebug()
                errorTopLiveData.postValue(it.stackTraceStr)
            }
    }
    fun skipPage(page: Int) {
        if (page > 0) {
            //作废所有在途请求的结果，避免旧页返回后覆盖/污染目标页数据
            requestVersion += 1
            books = emptyList()
            this.page = page
        }
    }

    fun explore() {
        val source = bookSource
        val url = exploreUrl
        if (source == null || url == null) return
        val version = requestVersion
        WebBook.exploreBook(
            viewModelScope,
            source,
            url,
            page,
            webViewPoolScope = WebViewPool.Scope.DISCOVERY
        )
            .timeout(if (BuildConfig.DEBUG) 0L else 60000L)
            .onSuccess(IO) { searchBooks ->
                if (version != requestVersion) return@onSuccess //跳页后的过期结果丢弃
                books = SearchBookMergeUtils.appendReplacing(books, searchBooks)
                booksData.postValue(books)
                appDb.searchBookDao.insert(*searchBooks.toTypedArray())
                pageLiveData.postValue(page)
                page++
                saveSnapshotToCache()
            }.onError {
                if (version != requestVersion) return@onError
                it.printOnDebug()
                errorLiveData.postValue(it.stackTraceStr)
            }
    }

    fun isInBookShelf(book: SearchBook): Boolean {
        val name = book.name
        val author = book.author
        val bookUrl = book.bookUrl
        val key = if (author.isNotBlank()) "$name-$author" else name
        return bookshelf.contains(key) || bookshelf.contains(bookUrl)
    }

    fun sourceTypeHint(): Int? {
        return bookSource?.bookSourceType
    }

    override fun onCleared() {
        WebViewPool.destroyScope(WebViewPool.Scope.DISCOVERY)
        super.onCleared()
    }

}
