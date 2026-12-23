package io.legado.app.ui.rss.article

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import io.legado.app.data.entities.RssStar
import io.legado.app.help.source.sortUrls
import io.legado.app.help.webView.WebViewPool
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.rss.RssSortTabKey
import io.legado.app.ui.rss.RssTabIdRegistry
import io.legado.app.ui.rss.RssTabItem
import io.legado.app.ui.rss.buildRssSortTabItems
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.dialog.VariableDialog
import io.legado.app.utils.GSONStrict
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.isJsonObject
import io.legado.app.utils.share
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class RssSortActivity : VMBaseActivity<ViewBinding, RssSortViewModel>(),
    VariableDialog.Callback {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<RssSortViewModel>()

    private val tabIdRegistry = RssTabIdRegistry<RssSortTabKey>()
    private var sortUrls: List<Pair<String, String>>? = null
    private val sortList = mutableListOf<Pair<String, String>>()
    private var upFragmentsJob: Job? = null
    private var shouldFocusSearch = false
    private var pureSearch by mutableStateOf(false)
    private var pendingRestorePosition: Int? = null

    private var rssSourceState by mutableStateOf<RssSource?>(null)
    private var sourceNameState by mutableStateOf("")
    private var tabsState by mutableStateOf<List<RssTabItem>>(emptyList())
    private var searchKeyState by mutableStateOf<String?>(null)
    private var articleStyleState by mutableIntStateOf(0)
    private var isStarredState by mutableStateOf(false)
    private var searchBarVisible by mutableStateOf(false)
    private var searchDraft by mutableStateOf("")
    private var currentTabIndex by mutableIntStateOf(0)
    private var refreshSignal by mutableIntStateOf(0)
    private var currentTabArticles: List<RssArticle> = emptyList()

    private val editSourceResult = registerForActivityResult(
        StartActivityContract(RssSourceEditActivity::class.java)
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.initData(intent) {
                sortUrls = null
                tabIdRegistry.invalidateAll()
                upFragments()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shouldFocusSearch = intent.getBooleanExtra("focusSearch", false)
        pureSearch = intent.getBooleanExtra("pureSearch", false)
        viewModel.initData(intent) {
            upFragments()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        shouldFocusSearch = intent.getBooleanExtra("focusSearch", false)
        pureSearch = intent.getBooleanExtra("pureSearch", false)

        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                RssSortScreen(
                    source = rssSourceState,
                    sourceName = sourceNameState,
                    tabs = tabsState,
                    searchKey = searchKeyState,
                    pureSearch = pureSearch,
                    articleStyle = articleStyleState,
                    isStarred = isStarredState,
                    searchBarVisible = searchBarVisible,
                    searchDraft = searchDraft,
                    currentTabIndex = currentTabIndex,
                    refreshSignal = refreshSignal,
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                    onTabIndexChanged = { currentTabIndex = it },
                    onSearchIconClick = {
                        if (!rssSourceState?.searchUrl.isNullOrBlank()) {
                            searchBarVisible = !searchBarVisible
                        }
                    },
                    onSearchDraftChange = { searchDraft = it },
                    onSubmitSearch = { query ->
                        val source = viewModel.rssSource ?: return@RssSortScreen
                        searchBarVisible = false
                        start(
                            context = this@RssSortActivity,
                            sortUrl = null,
                            sourceUrl = source.sourceUrl,
                            key = query,
                            pureSearch = pureSearch
                        )
                    },
                    onShareSource = {
                        viewModel.rssSource?.sourceUrl?.let { url ->
                            share(url)
                        } ?: toastOnUi(R.string.null_url)
                    },
                    onToggleFavorite = ::favoriteCurrentSource,
                    onLogin = {
                        startActivity<SourceLoginActivity> {
                            putExtra("type", "rssSource")
                            putExtra("key", viewModel.rssSource?.sourceUrl)
                        }
                    },
                    onRefreshSort = {
                        sortUrls = null
                        viewModel.clearSortCache {
                            upFragments(triggerRefresh = true)
                        }
                    },
                    onSetVariable = ::setSourceVariable,
                    onEditSource = {
                        viewModel.rssSource?.let { source ->
                            editSourceResult.launch {
                                putExtra("sourceUrl", source.sourceUrl)
                            }
                        }
                    },
                    onSwitchLayout = {
                        viewModel.switchLayout()
                        articleStyleState = viewModel.articleStyle ?: 0
                        tabIdRegistry.invalidateAll()
                        upFragments()
                        toastOnUi(
                            getString(
                                R.string.rss_article_style_toast,
                                (viewModel.articleStyle ?: 0) + 1
                            )
                        )
                    },
                    onReadRecord = {
                        showDialogFragment(ReadRecordDialog(viewModel.rssSource?.sourceUrl))
                    },
                    onMarkAllRead = ::confirmMarkAllRead,
                    onToggleArticleRead = { article ->
                        viewModel.toggleArticleRead(article) { read ->
                            toastOnUi(
                                getString(
                                    if (read) R.string.rss_marked_read else R.string.rss_marked_unread
                                )
                            )
                        }
                    },
                    onCachedArticlesChanged = { currentTabArticles = it },
                    onClearArticles = ::confirmClearArticles,
                    onOpenArticle = { article ->
                        ReadRss.readRss(this@RssSortActivity, article, viewModel.rssSource)
                    }
                )
            }
        }

        viewModel.initData(intent) {
            upFragments()
        }

        onBackPressedDispatcher.addCallback(this) {
            if (pureSearch) {
                finish()
                return@addCallback
            }
            if (searchBarVisible) {
                searchBarVisible = false
                return@addCallback
            }
            if (viewModel.searchKey != null) {
                viewModel.searchKey = null
                searchKeyState = null
                upFragments()
                return@addCallback
            }
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_CURRENT_POSITION, currentTabIndex)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val position = savedInstanceState.getInt(STATE_CURRENT_POSITION, 0)
        if (tabsState.isNotEmpty()) {
            currentTabIndex = position.coerceIn(0, tabsState.lastIndex)
        } else {
            pendingRestorePosition = position
        }
    }

    override fun onPause() {
        WebViewPool.scheduleDestroyScope(WebViewPool.Scope.RSS)
        super.onPause()
    }

    override fun onDestroy() {
        WebViewPool.destroyScope(WebViewPool.Scope.RSS)
        super.onDestroy()
    }

    private fun confirmMarkAllRead() {
        val articles = currentTabArticles
        if (articles.isEmpty()) {
            toastOnUi(R.string.empty)
            return
        }
        val unreadCount = articles.count { !it.read }
        if (unreadCount == 0) {
            toastOnUi(R.string.rss_mark_all_read_none)
            return
        }
        showComposeConfirmDialog(
            title = getString(R.string.rss_mark_all_read),
            message = getString(R.string.rss_mark_all_read_confirm, unreadCount),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = {
                viewModel.markAllRead(articles) {
                    toastOnUi(getString(R.string.rss_mark_all_read_done, unreadCount))
                }
            }
        )
    }

    private fun confirmClearArticles() {
        viewModel.url ?: return
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n<" +
                (viewModel.rssSource?.sourceName ?: "") + ">" +
                getString(R.string.rss_article_cache),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                viewModel.clearArticles()
                toastOnUi(getString(R.string.rss_article_cache_cleared))
            }
        )
    }

    private fun upFragments(triggerRefresh: Boolean = false) {
        upFragmentsJob?.cancel()
        upFragmentsJob = lifecycleScope.launch {
            val source = viewModel.rssSource ?: return@launch
            rssSourceState = source
            sourceNameState = viewModel.sourceName.orEmpty()
            articleStyleState = viewModel.articleStyle ?: 0
            searchKeyState = viewModel.searchKey
            if (shouldFocusSearch && !source.searchUrl.isNullOrBlank()) {
                shouldFocusSearch = false
                searchBarVisible = true
            }
            refreshFavoriteMenuState(source.sourceUrl)

            if (viewModel.searchKey != null) {
                sortList.apply {
                    val name = "搜索"
                    val url = source.searchUrl ?: return@apply
                    clear()
                    add(Pair(name, url))
                }
                upFragmentsView(triggerRefresh)
                return@launch
            }
            if (pureSearch) {
                sortList.clear()
                upFragmentsView(triggerRefresh)
                return@launch
            }
            viewModel.sortUrl?.takeIf { it.isNotBlank() }?.let { url ->
                val urls: List<Pair<String, String>> = try {
                    if (url.isJsonObject()) {
                        GSONStrict.fromJsonObject<Map<String, String>>(url)
                            .getOrThrow()
                            .map { Pair(it.key, it.value) }
                    } else {
                        listOf(Pair("", url))
                    }
                } catch (_: Exception) {
                    listOf(Pair("", url))
                }
                sortList.apply {
                    clear()
                    addAll(urls)
                }
                upFragmentsView(triggerRefresh)
                return@launch
            }
            if (sortUrls == null) {
                sortUrls = source.sortUrls()
            }
            sortUrls?.let { urls ->
                sortList.apply {
                    clear()
                    addAll(urls)
                }
                upFragmentsView(triggerRefresh)
                return@launch
            }
        }
    }

    private fun upFragmentsView(triggerRefresh: Boolean = false) {
        val tabs = buildRssSortTabItems(sortList, viewModel.searchKey, tabIdRegistry)
        tabsState = tabs
        if (tabs.isEmpty()) {
            pendingRestorePosition = null
            currentTabIndex = 0
        } else {
            val restorePos = pendingRestorePosition
            if (restorePos != null) {
                pendingRestorePosition = null
                currentTabIndex = restorePos.coerceIn(0, tabs.lastIndex)
            } else {
                currentTabIndex = currentTabIndex.coerceIn(0, tabs.lastIndex)
            }
        }
        if (triggerRefresh) {
            refreshSignal++
        }
    }

    private fun setSourceVariable() {
        lifecycleScope.launch {
            val source = viewModel.rssSource
            if (source == null) {
                toastOnUi(appCtx.getString(R.string.ui_main_source_not_found))
                return@launch
            }
            val comment =
                source.getDisplayVariableComment(appCtx.getString(R.string.ui_main_source_variables_can_be_read))
            val variable = withContext(Dispatchers.IO) { source.getVariable() }
            showDialogFragment(
                VariableDialog(
                    getString(R.string.set_source_variable),
                    source.getKey(),
                    variable,
                    comment
                )
            )
        }
    }

    private fun favoriteCurrentSource() {
        val source = viewModel.rssSource ?: return
        val sourceUrl = source.sourceUrl
        lifecycleScope.launch(Dispatchers.IO) {
            val added = if (appDb.rssStarDao.get(sourceUrl, sourceUrl) != null) {
                appDb.rssStarDao.delete(sourceUrl, sourceUrl)
                false
            } else {
                appDb.rssStarDao.insert(
                    RssStar(
                        origin = sourceUrl,
                        sort = "",
                        title = source.sourceName,
                        starTime = System.currentTimeMillis(),
                        link = sourceUrl,
                        type = 0
                    )
                )
                true
            }
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                toastOnUi(if (added) R.string.in_favorites else R.string.out_favorites)
                refreshFavoriteMenuState(sourceUrl)
            }
        }
    }

    private fun refreshFavoriteMenuState(sourceUrl: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val starred = appDb.rssStarDao.get(sourceUrl, sourceUrl) != null
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                isStarredState = starred
            }
        }
    }

    override fun setVariable(key: String, variable: String?) {
        viewModel.rssSource?.setVariable(variable)
    }

    companion object {
        private const val STATE_CURRENT_POSITION = "CURRENT_POSITION"

        fun start(
            context: Context,
            sortUrl: String?,
            sourceUrl: String,
            key: String? = null,
            focusSearch: Boolean = false,
            pureSearch: Boolean = false
        ) {
            context.startActivity<RssSortActivity> {
                putExtra("sortUrl", sortUrl)
                putExtra("sourceUrl", sourceUrl)
                putExtra("key", key)
                putExtra("focusSearch", focusSearch)
                putExtra("pureSearch", pureSearch)
            }
        }
    }
}
