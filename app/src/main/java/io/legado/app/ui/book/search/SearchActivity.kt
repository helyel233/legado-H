package io.legado.app.ui.book.search

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.SearchKeyword
import io.legado.app.help.book.isVideo
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.SearchBookOpenHelper
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class SearchActivity : VMBaseActivity<ViewBinding, SearchViewModel>(),
    SearchScopeDialog.Callback {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<SearchViewModel>()

    private val searchResults = mutableStateListOf<SearchBook>()
    private val bookshelfTick = mutableIntStateOf(0)
    private val resultScrollToTopSignal = mutableIntStateOf(0)
    // 本轮搜索是否已结束：用于结果列表的空态展示（区分"还没搜"与"搜完没结果"）
    private val searchFinished = mutableStateOf(false)
    // 与 searchFinished 不等价：初始均 false 且加载更多时 isSearching 为 true，不可合并
    private val isSearching = mutableStateOf(false)
    private val canResumeSearch = mutableStateOf(false)
    private val bookshelfHintBooks = mutableStateListOf<Book>()
    private val historyKeywords = mutableStateListOf<SearchKeyword>()
    private val enabledGroups = mutableStateListOf<String>()
    private val queryText = mutableStateOf("")
    private val showInputHelp = mutableStateOf(true)
    private val autoFocusSignal = mutableIntStateOf(0)
    private val clearFocusSignal = mutableIntStateOf(0)
    private val searchScopeState = mutableStateOf("")

    private var historyFlowJob: Job? = null
    private var booksFlowJob: Job? = null
    private var hasSearchFocus = false
    private var isManualStopSearch = false

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        searchScopeState.value = viewModel.searchScope.toString()
        initCompose()
        initData()
        receiptIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiptIntent(intent)
    }

    private fun initCompose() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
            val currentScope = searchScopeState.value
            val pendingSlowSources by viewModel.pendingSlowSources.collectAsState()
            val availableSourceGroups by viewModel.availableSourceGroups.collectAsState()
            val sourceGroupsByUrl by viewModel.sourceGroupsByUrl.collectAsState()
            val isSingleSourceScope = currentScope.contains("::")
            val selectedScopeGroups = if (isSingleSourceScope) {
                emptySet()
            } else {
                currentScope.splitNotBlank(",").toSet()
            }
            SearchScreen(
                query = queryText.value,
                onQueryChange = ::updateQueryDraft,
                onSubmitSearch = ::submitSearch,
                onBack = ::finish,
                menuActionsProvider = ::buildSearchMenuActions,
                showInputHelp = showInputHelp.value,
                onSearchFocusChanged = ::onSearchFocusChanged,
                autoFocusSignal = autoFocusSignal.intValue,
                clearFocusSignal = clearFocusSignal.intValue,
                isSearching = isSearching.value,
                canResumeSearch = canResumeSearch.value,
                onStartStopClick = ::onStartStopClick,
                enabledGroups = enabledGroups,
                selectedScopeGroups = selectedScopeGroups,
                isSingleSourceScope = isSingleSourceScope,
                onSelectGroupScope = { group -> viewModel.searchScope.update(group) },
                bookshelfHintBooks = bookshelfHintBooks,
                historyKeywords = historyKeywords,
                onHistoryBookClick = ::showBookInfo,
                onHistoryClick = ::searchHistory,
                onHistoryDelete = ::deleteHistory,
                onClearHistory = ::alertClearHistory,
                searchResults = searchResults,
                hasMore = viewModel.hasMore,
                scrollToTopSignal = resultScrollToTopSignal.intValue,
                bookshelfTick = bookshelfTick.intValue,
                searchFinished = searchFinished.value,
                isInBookshelf = ::isInBookshelf,
                lifecycle = lifecycle,
                onResultBookClick = ::showBookInfo,
                onLoadMore = ::scrollToBottom,
                availableSourceGroups = availableSourceGroups,
                sourceGroupsByUrl = sourceGroupsByUrl,
                pendingSlowSources = pendingSlowSources,
                onSkipSource = viewModel::skipSource,
                onDisableSource = viewModel::disableSource,
                onSkipAllSlowSources = viewModel::skipAllSlowSources
            )
        }
            }
    }

    private fun buildSearchMenuActions(): List<AppManagementMenuAction> {
        return buildList {
            add(
                AppManagementMenuAction(
                    text = getString(R.string.precision_search),
                    checked = getPrefBoolean(PreferKey.precisionSearch),
                    onClick = {
                        putPrefBoolean(
                            PreferKey.precisionSearch,
                            !getPrefBoolean(PreferKey.precisionSearch)
                        )
                        queryText.value.trim().takeIf { it.isNotEmpty() }?.let {
                            submitSearch(it)
                        }
                    }
                )
            )
            add(
                AppManagementMenuAction(
                    text = getString(R.string.book_source_manage),
                    onClick = { startActivity<BookSourceActivity>() }
                )
            )
            add(
                AppManagementMenuAction(
                    text = getString(R.string.groups_or_source),
                    onClick = ::alertSearchScope
                )
            )
            val searchScopeNames = viewModel.searchScope.displayNames
            val isSingleSource = viewModel.searchScope.isSource() && searchScopeNames.isNotEmpty()
            val matchedGroups = enabledGroups.filter { searchScopeNames.contains(it) }
            val hasValidScope = isSingleSource || matchedGroups.isNotEmpty()
            if (!hasValidScope && searchScopeNames.isNotEmpty()) {
                viewModel.searchScope.update("")
            }
            if (isSingleSource) {
                val singleName = searchScopeNames.first()
                add(
                    AppManagementMenuAction(
                        text = singleName,
                        checked = true,
                        onClick = { viewModel.searchScope.remove(singleName) }
                    )
                )
            }
            add(
                AppManagementMenuAction(
                    text = getString(R.string.all_source),
                    checked = !hasValidScope,
                    onClick = { viewModel.searchScope.update("") }
                )
            )
            enabledGroups.forEach { group ->
                val selected = !isSingleSource && searchScopeNames.contains(group)
                add(
                    AppManagementMenuAction(
                        text = group,
                        checked = selected,
                        onClick = {
                            if (selected) {
                                viewModel.searchScope.remove(group)
                            } else {
                                viewModel.searchScope.update(group)
                            }
                        }
                    )
                )
            }
            add(
                AppManagementMenuAction(
                    text = getString(R.string.log),
                    onClick = { showDialogFragment(AppLogDialog()) }
                )
            )
        }
    }

    private fun updateQueryDraft(newText: String) {
        queryText.value = newText
        viewModel.stop()
        searchFinished.value = false
        canResumeSearch.value = false
        upHistory(newText.trim())
        if (newText.isBlank() || hasSearchFocus) {
            showInputHelp.value = true
        }
    }

    private fun submitSearch(rawKey: String) {
        val searchKey = rawKey.trim()
        queryText.value = rawKey
        clearFocusSignal.intValue++
        if (searchKey.isEmpty()) return
        isManualStopSearch = false
        searchFinished.value = false
        isSearching.value = true
        canResumeSearch.value = false
        viewModel.saveSearchKey(searchKey)
        viewModel.searchKey = ""
        viewModel.search(searchKey)
        showInputHelp.value = false
    }

    private fun onSearchFocusChanged(hasFocus: Boolean) {
        hasSearchFocus = hasFocus
        if (isSearching.value || (!hasFocus && (searchResults.isNotEmpty() || searchFinished.value) && queryText.value.isNotBlank())) {
            showInputHelp.value = false
        } else {
            upHistory(queryText.value.trim())
            showInputHelp.value = true
        }
    }

    private fun onStartStopClick() {
        if (isSearching.value || viewModel.isSearchLiveData.value == true) {
            isManualStopSearch = true
            viewModel.stop()
            isSearching.value = false
            canResumeSearch.value = false
        } else {
            viewModel.search("")
        }
    }

    private fun initData() {
        viewModel.searchScope.stateLiveData.observe(this) {
            searchScopeState.value = viewModel.searchScope.toString()
        }
        viewModel.isSearchLiveData.observe(this) {
            if (it) {
                startSearch()
            } else {
                searchFinally()
            }
        }
        viewModel.searchBookLiveData.observe(this) {
            // 新搜索会以更短的列表重置(流式追加则只增长)，据此判断是否需要回到顶部。
            val isFreshSearch = it.size < searchResults.size ||
                (it.isNotEmpty() && searchResults.isNotEmpty() && it.first().bookUrl != searchResults.first().bookUrl)
            searchResults.clear()
            searchResults.addAll(it)
            if (isFreshSearch) {
                resultScrollToTopSignal.intValue++
            }
        }
        lifecycleScope.launch {
            appDb.bookSourceDao.flowEnabledGroups().collect {
                enabledGroups.clear()
                enabledGroups.addAll(it)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.resume()
                try {
                    awaitCancellation()
                } finally {
                    viewModel.pause()
                }
            }
        }
    }

    /**
     * 处理传入数据
     */
    private fun receiptIntent(intent: Intent? = null) {
        val searchScope = intent?.getStringExtra("searchScope")
        searchScope?.let {
            viewModel.searchScope.update(searchScope, postValue = false, save = false)
            searchScopeState.value = viewModel.searchScope.toString()
        }
        val key = intent?.getStringExtra("key")
        if (key.isNullOrBlank()) {
            showInputHelp.value = true
            upHistory(queryText.value.trim())
            autoFocusSignal.intValue++
        } else {
            submitSearch(key)
        }
    }

    /**
     * 滚动到底部事件
     */
    private fun scrollToBottom() {
        if (isManualStopSearch) {
            return
        }
        if (viewModel.isSearchLiveData.value == false
            && viewModel.searchKey.isNotEmpty()
            && viewModel.hasMore
        ) {
            viewModel.search("")
        }
    }

    /**
     * 更新搜索历史
     */
    private fun upHistory(key: String? = null) {
        booksFlowJob?.cancel()
        booksFlowJob = lifecycleScope.launch {
            if (key.isNullOrBlank()) {
                bookshelfHintBooks.clear()
            } else {
                appDb.bookDao.flowSearchDisplayInfos(key).conflate().collect { displayInfos ->
                    val books = displayInfos.map { it.toBook() }
                    bookshelfHintBooks.clear()
                    bookshelfHintBooks.addAll(books)
                }
            }
        }
        historyFlowJob?.cancel()
        historyFlowJob = lifecycleScope.launch {
            when {
                key.isNullOrBlank() -> appDb.searchKeywordDao.flowByTime()
                else -> appDb.searchKeywordDao.flowSearch(key)
            }.catch {
                AppLog.put("搜索界面获取搜索历史数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect {
                historyKeywords.clear()
                historyKeywords.addAll(it)
            }
        }
    }

    /**
     * 开始搜索
     */
    private fun startSearch() {
        searchFinished.value = false
        isSearching.value = true
        canResumeSearch.value = false
    }

    /**
     * 搜索结束
     */
    private fun searchFinally() {
        searchFinished.value = true
        isSearching.value = false
        canResumeSearch.value = !isManualStopSearch && viewModel.hasMore
    }

    override fun observeLiveBus() {
        viewModel.upAdapterLiveData.observe(this) {
            // 书架状态等变化：触发结果项重算 isInBookshelf。
            bookshelfTick.intValue++
        }
        viewModel.searchFinishLiveData.observe(this) { isEmpty ->
            if (!isEmpty || viewModel.searchScope.isAll()) return@observe
            val precisionSearch = appCtx.getPrefBoolean(PreferKey.precisionSearch)
            val displayScope = viewModel.searchScope.display
            showComposeConfirmDialog(
                title = appCtx.getString(R.string.ui_book_no_search_results),
                message = if (precisionSearch) {
                    appCtx.getString(R.string.ui_book_no_results_group_disable_precise, displayScope)
                } else {
                    appCtx.getString(R.string.ui_book_no_results_group_switch_all, displayScope)
                },
                positiveText = getString(R.string.yes),
                negativeText = getString(R.string.no),
                onPositive = {
                    if (precisionSearch) {
                        appCtx.putPrefBoolean(PreferKey.precisionSearch, false)
                    } else {
                        viewModel.searchScope.update("")
                    }
                    viewModel.searchKey = ""
                    viewModel.search(queryText.value.trim())
                }
            )
        }
    }

    /**
     * 显示书籍详情
     */
    private fun showBookInfo(book: SearchBook) {
        lifecycleScope.launch {
            val isVideo = withContext(IO) {
                SearchBookOpenHelper.isVideoResult(
                    book,
                    viewModel.searchScope.getSingleBookSourcePart()?.bookSourceType
                )
            }
            if (isVideo) {
                SearchBookOpenHelper.open(this@SearchActivity, book, true)
            } else {
                SearchBookOpenHelper.open(this@SearchActivity, book, false)
            }
        }
    }

    /**
     * 是否已经加入书架
     */
    private fun isInBookshelf(book: SearchBook): Boolean {
        return viewModel.isInBookShelf(book)
    }

    /**
     * 显示书籍详情
     */
    private fun showBookInfo(book: Book) {
        if (book.isVideo) {
            startActivityForBook(book)
            return
        }
        BookInfoNavigator.open(this, book)
    }

    /**
     * 点击历史关键字
     */
    private fun searchHistory(key: String) {
        lifecycleScope.launch {
            when {
                queryText.value == key -> submitSearch(key)
                withContext(IO) { appDb.bookDao.findByName(key).isEmpty() } -> submitSearch(key)
                else -> updateQueryDraft(key)
            }
        }
    }

    /**
     * 删除搜索记录
     */
    private fun deleteHistory(searchKeyword: SearchKeyword) {
        viewModel.deleteHistory(searchKeyword)
    }

    override fun onSearchScopeOk(searchScope: SearchScope) {
        viewModel.searchScope.update(searchScope.toString())
    }

    private fun alertSearchScope() {
        showDialogFragment<SearchScopeDialog>()
    }

    private fun alertClearHistory() {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_clear_search_history),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                viewModel.clearHistory()
            }
        )
    }

    override fun finish() {
        if (hasSearchFocus && searchResults.isNotEmpty() && queryText.value.isNotBlank()) {
            clearFocusSignal.intValue++
            return
        }
        super.finish()
    }

    companion object {

        fun start(context: Context, key: String?, searchScope: String? = null) {
            context.startActivity<SearchActivity> {
                putExtra("key", key)
                putExtra("searchScope", searchScope)
            }
        }

        fun start(context: Context, source: BookSource, key: String? = null) {
            context.startActivity<SearchActivity> {
                putExtra("key", key)
                putExtra("searchScope", SearchScope(source).toString())
            }
        }

        fun start(context: Context, source: BookSourcePart, key: String? = null) {
            context.startActivity<SearchActivity> {
                putExtra("key", key)
                putExtra("searchScope", SearchScope(source).toString())
            }
        }

    }
}
