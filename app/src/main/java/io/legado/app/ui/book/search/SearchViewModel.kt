package io.legado.app.ui.book.search

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.constant.AppPattern
import io.legado.app.data.appDb
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.SearchKeyword
import io.legado.app.help.config.AppConfig
import io.legado.app.model.webBook.SearchModel
import io.legado.app.ui.video.VideoBookPreloader
import io.legado.app.utils.ConflateLiveData
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import io.legado.app.R

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(application: Application) : BaseViewModel(application) {
    val handler = Handler(Looper.getMainLooper())
    val bookshelf: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val upAdapterLiveData = MutableLiveData<String>()
    var searchBookLiveData = ConflateLiveData<List<SearchBook>>(1000)
    val searchScope: SearchScope = SearchScope(AppConfig.searchScope)
    var searchFinishLiveData = MutableLiveData<Boolean>()
    var isSearchLiveData = MutableLiveData<Boolean>()
    var searchKey: String = ""
    var hasMore = true
    private var searchID = 0L
    private var slowMonitorJob: Job? = null
    private val _pendingSlowSources = MutableStateFlow<List<PendingSlowSource>>(emptyList())
    val pendingSlowSources = _pendingSlowSources.asStateFlow()
    private val _sourceGroupsByUrl = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val sourceGroupsByUrl = _sourceGroupsByUrl.asStateFlow()
    private val _availableSourceGroups = MutableStateFlow<List<String>>(emptyList())
    val availableSourceGroups = _availableSourceGroups.asStateFlow()
    private val searchModel = SearchModel(viewModelScope, object : SearchModel.CallBack {

        override fun getSearchScope(): SearchScope {
            return searchScope
        }

        override fun onSearchStart() {
            isSearchLiveData.postValue(true)
            startSlowSourceMonitor()
        }

        override fun onSearchSuccess(searchBooks: List<SearchBook>) {
            VideoBookPreloader.preloadSearchBooks(viewModelScope, searchBooks)
            searchBookLiveData.postValue(searchBooks)
        }

        override fun onSearchFinish(isEmpty: Boolean, hasMore: Boolean) {
            stopSlowSourceMonitor()
            this@SearchViewModel.hasMore = hasMore
            isSearchLiveData.postValue(false)
            searchFinishLiveData.postValue(isEmpty)
        }

        override fun onSearchCancel(exception: Throwable?) {
            stopSlowSourceMonitor()
            isSearchLiveData.postValue(false)
            exception?.let {
                context.toastOnUi(it.localizedMessage)
            }
        }

    })

    init {
        execute {
            val parts = appDb.bookSourceDao.allEnabledPart
            val map = HashMap<String, Set<String>>(parts.size)
            val allGroups = linkedSetOf<String>()
            for (part in parts) {
                val groups = part.bookSourceGroup
                    ?.splitNotBlank(AppPattern.splitGroupRegex)
                    ?.toSet()
                    .orEmpty()
                if (groups.isNotEmpty()) {
                    map[part.bookSourceUrl] = groups
                    allGroups.addAll(groups)
                }
            }
            _sourceGroupsByUrl.value = map
            _availableSourceGroups.value = allGroups.toList()
        }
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
                AppLog.put("搜索界面获取书籍列表失败\n${it.localizedMessage}", it)
            }.collect {
                bookshelf.clear()
                bookshelf.addAll(it)
                upAdapterLiveData.postValue("isInBookshelf")
            }
        }.onError {
            AppLog.put("加载书架数据失败", it)
        }
    }

    fun isInBookShelf(book: SearchBook): Boolean {
        val name = book.name
        val author = book.author
        val bookUrl = book.bookUrl
        val key = if (author.isNotBlank()) "$name-$author" else name
        return bookshelf.contains(key) || bookshelf.contains(bookUrl)
    }

    /**
     * 开始搜索
     */
    fun search(key: String) {
        execute {
            if (key.isNotEmpty()) {
                searchModel.cancelSearch()
                searchID = System.currentTimeMillis()
                searchBookLiveData.postValue(emptyList())
                searchKey = key
                hasMore = true
            }
            if (searchKey.isEmpty()) {
                return@execute
            }
            searchModel.search(searchID, searchKey)
        }
    }

    /**
     * 停止搜索
     */
    fun stop() {
        searchModel.cancelSearch()
    }

    fun pause() {
        searchModel.pause()
    }

    fun resume() {
        searchModel.resume()
    }

    /**
     * 保存搜索关键字
     */
    fun saveSearchKey(key: String) {
        execute {
            appDb.searchKeywordDao.get(key)?.let {
                it.usage += 1
                it.lastUseTime = System.currentTimeMillis()
                appDb.searchKeywordDao.update(it)
            } ?: appDb.searchKeywordDao.insert(SearchKeyword(key, 1))
        }
    }

    /**
     * 清楚搜索关键字
     */
    fun clearHistory() {
        execute {
            appDb.searchKeywordDao.deleteAll()
        }
    }

    fun deleteHistory(searchKeyword: SearchKeyword) {
        execute {
            appDb.searchKeywordDao.delete(searchKeyword)
        }
    }

    private fun startSlowSourceMonitor() {
        slowMonitorJob?.cancel()
        _pendingSlowSources.value = emptyList()
        slowMonitorJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _pendingSlowSources.value = searchModel.getPendingSlowSources(3000L)
            }
        }
    }

    private fun stopSlowSourceMonitor() {
        slowMonitorJob?.cancel()
        slowMonitorJob = null
        _pendingSlowSources.value = emptyList()
    }

    fun skipSource(sourceUrl: String) {
        searchModel.skipSource(sourceUrl)
        _pendingSlowSources.value = searchModel.getPendingSlowSources(3000L)
    }

    fun skipAllSlowSources() {
        _pendingSlowSources.value.forEach { searchModel.skipSource(it.sourceUrl) }
        _pendingSlowSources.value = searchModel.getPendingSlowSources(3000L)
    }

    fun disableSource(sourceUrl: String) {
        searchModel.skipSource(sourceUrl)
        _pendingSlowSources.value = searchModel.getPendingSlowSources(3000L)
        execute {
            appDb.bookSourceDao.enable(sourceUrl, false)
        }.onSuccess {
            context.toastOnUi(R.string.search_slow_source_disabled)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSlowSourceMonitor()
        searchModel.close()
    }

}
