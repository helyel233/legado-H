package io.legado.app.ui.main.homepage

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.book.SearchBookOpenHelper
import io.legado.app.ui.book.explore.ExploreShowActivity
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.rss.article.RssSortActivity
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.observeEvent
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 聚合主页 Fragment：以模块为单位聚合展示多个书源/订阅源的发现内容。
 * 程序化原生 [TitleBar]（自动接入壁纸域玻璃）+ Compose [HomepageScreen] 内容层。
 * 支持两种布局：混合列表（单层 LazyColumn）与分源 Tab（HorizontalPager 按集分页）。
 */
class HomepageFragment : VMBaseFragment<HomepageViewModel>(0), HomepageScreenCallbacks {

    public override val viewModel by viewModels<HomepageViewModel>()

    private var titleBarView: TitleBar? = null
    private val autoSetupRunningState = mutableStateOf(false)
    private val gotoTopSignalState = mutableIntStateOf(0)
    private val surfaceRefreshEpochState = mutableIntStateOf(0)
    private val searchBarVisibleState = mutableStateOf(false)
    private val undoHiddenModuleState = mutableStateOf<Pair<String, String>?>(null)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        val titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            attachToActivity = false
            setTitle(R.string.homepage)
        }
        titleBarView = titleBar
        root.addView(
            titleBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        val composeView = ComposeView(ctx).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val uiState by viewModel.uiState.collectAsState()
                    HomepageScreen(
                        uiState = uiState,
                        autoSetupRunning = autoSetupRunningState.value,
                        gotoTopSignal = gotoTopSignalState.intValue,
                        surfaceRefreshEpoch = surfaceRefreshEpochState.intValue,
                        callbacks = this@HomepageFragment,
                        searchBarVisible = searchBarVisibleState.value,
                        undoHiddenModule = undoHiddenModuleState.value,
                    )
                }
            }
        }
        root.addView(
            composeView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
        return root
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        titleBarView?.let { setSupportToolbar(it.toolbar) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                syncPreloadMenuItem(state)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is HomepageEffect.ShowSnackbar ->
                        requireContext().toastOnUi(effect.message)
                }
            }
        }
    }

    override fun onDestroyView() {
        titleBarView = null
        super.onDestroyView()
    }

    private fun syncPreloadMenuItem(state: HomepageUiState) {
        val menu = supportToolbar?.menu ?: return
        menu.findItem(MENU_ID_PRELOAD)?.let {
            it.isVisible = state.layoutMode == 1
            it.isChecked = state.preloadMode == 1
        }
        menu.findItem(MENU_ID_HIDE_IN_SHELF)?.isChecked = state.hideInShelf
        menu.findItem(MENU_ID_CONTINUE_READING)?.isChecked = state.showContinueReading
    }

    override fun onResume() {
        super.onResume()
        // 兜底重读：UP_PAGE_LAYOUT 事件为主通道，这里保证漏订阅/进程切换后切回首页仍按最新布局
        if (viewModel.uiState.value.layoutMode != AppConfig.homepageLayoutMode) {
            viewModel.setLayoutMode(AppConfig.homepageLayoutMode)
        }
    }

    /**
     * 外观/主题/玻璃档位变更后刷新可见卡片表面的等价入口（spec §9 第 6 行）。
     * 递增版本号驱动 Compose 侧 [GlassSurfaceCard] 按新签名重判材质，签名未变时零开销。
     */
    fun refreshVisibleCardSurfaces() {
        surfaceRefreshEpochState.intValue += 1
    }

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        super.onCompatCreateOptionsMenu(menu)
        val state = viewModel.uiState.value
        menu.add(Menu.NONE, MENU_ID_SEARCH, 0, R.string.search).apply {
            setIcon(R.drawable.ic_search)
            setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
        menu.add(Menu.NONE, MENU_ID_MANAGE, 1, R.string.homepage_module_manage).apply {
            setIcon(R.drawable.ic_settings)
            setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
        menu.add(Menu.NONE, MENU_ID_SWITCH_LAYOUT, 2, R.string.homepage_switch_layout).apply {
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(Menu.NONE, MENU_ID_PRELOAD, 3, R.string.homepage_preload).apply {
            isCheckable = true
            isVisible = state.layoutMode == 1
            isChecked = state.preloadMode == 1
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(Menu.NONE, MENU_ID_HIDE_IN_SHELF, 4, R.string.homepage_hide_in_shelf).apply {
            isCheckable = true
            isChecked = state.hideInShelf
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(Menu.NONE, MENU_ID_CONTINUE_READING, 5, R.string.homepage_show_continue_reading).apply {
            isCheckable = true
            isChecked = state.showContinueReading
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(Menu.NONE, MENU_ID_CLEAR_CACHE, 6, R.string.homepage_clear_cache).apply {
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        menu.add(Menu.NONE, MENU_ID_REFRESH, 7, R.string.refresh).apply {
            setIcon(R.drawable.ic_refresh_black_24dp)
            setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
    }

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        super.onCompatOptionsItemSelected(item)
        when (item.itemId) {
            MENU_ID_SEARCH -> {
                val next = !searchBarVisibleState.value
                searchBarVisibleState.value = next
                if (!next) viewModel.setSearchQuery("")
            }
            MENU_ID_MANAGE -> showManageSheet()
            MENU_ID_REFRESH -> viewModel.onRefresh()
            MENU_ID_SWITCH_LAYOUT -> showSwitchLayoutMenu()
            MENU_ID_PRELOAD -> {
                val newMode = if (AppConfig.homepagePreload == 1) 0 else 1
                viewModel.setPreloadMode(newMode)
                item.isChecked = newMode == 1
            }
            MENU_ID_HIDE_IN_SHELF -> {
                val next = !AppConfig.homepageHideInShelf
                viewModel.setHideInShelf(next)
                item.isChecked = next
            }
            MENU_ID_CONTINUE_READING -> {
                val next = !AppConfig.homepageShowContinueReading
                viewModel.setShowContinueReading(next)
                item.isChecked = next
            }
            MENU_ID_CLEAR_CACHE -> viewModel.clearAllCacheAndRefresh()
        }
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.UP_PAGE_LAYOUT) {
            if (!isAdded || view == null) return@observeEvent
            viewModel.setLayoutMode(AppConfig.homepageLayoutMode)
            refreshVisibleCardSurfaces()
        }
    }

    private fun showSwitchLayoutMenu() {
        val current = AppConfig.homepageLayoutMode
        val options = listOf(
            getString(R.string.homepage_layout_mixed),
            getString(R.string.homepage_layout_source_tab),
        )
        showComposeChoiceListDialog(
            title = getString(R.string.homepage_switch_layout),
            labels = options,
            selectedIndex = current,
        ) { index ->
            if (index != current) {
                viewModel.setLayoutMode(index)
            }
        }
    }

    fun gotoTop() {
        gotoTopSignalState.intValue += 1
    }

    private fun showManageSheet() {
        HomepageModuleManageSheet().show(childFragmentManager, "homepageManage")
    }

    override fun onRefresh(targetSetUrl: String?) {
        viewModel.onRefresh(targetSetUrl)
    }

    override fun onVisibleModuleIdsChange(ids: Set<String>) {
        viewModel.updateVisibleModuleIds(ids)
    }

    override fun onSelectSourceTab(tabIndex: Int, setUrls: List<String>) {
        viewModel.updateCurrentTab(tabIndex, setUrls)
    }

    override fun onAutoSetupClick() {
        if (viewModel.isAutoAssembling()) {
            viewModel.cancelAutoAssembleStarterHomepage()
            return
        }
        autoSetupRunningState.value = true
        viewModel.autoAssembleStarterHomepage { result ->
            if (!isAdded) return@autoAssembleStarterHomepage
            autoSetupRunningState.value = false
            val msg = when (result.status) {
                AutoSetupStatus.ADDED ->
                    getString(R.string.homepage_auto_setup_done, result.addedCount)

                AutoSetupStatus.NO_SOURCES ->
                    getString(R.string.homepage_auto_setup_empty)

                AutoSetupStatus.NO_CATEGORIES ->
                    getString(R.string.homepage_auto_setup_no_categories)

                AutoSetupStatus.CANCELLED ->
                    getString(R.string.homepage_auto_setup_cancelled)
            }
            requireContext().toastOnUi(msg)
        }
    }

    override fun onOpenManageClick() {
        showManageSheet()
    }

    override fun onBookClick(book: SearchBook) {
        viewModel.onBookClick(book)
        SearchBookOpenHelper.open(requireContext(), book, false)
    }

    override fun onBookLongClick(book: SearchBook) {
        val labels = buildList {
            add(getString(R.string.homepage_add_to_shelf))
            add(getString(R.string.homepage_view_info))
            add(getString(R.string.homepage_search_this_book))
            if (book.author.isNotBlank()) add(getString(R.string.homepage_search_same_author))
        }
        showComposeChoiceListDialog(title = book.name, labels = labels) { index ->
            when (index) {
                0 -> viewModel.onAddToShelf(book)
                1 -> onBookClick(book)
                2 -> SearchActivity.start(requireContext(), book.name)
                3 -> SearchActivity.start(requireContext(), book.author)
            }
        }
    }

    override fun onModuleMoreClick(module: HomepageModuleUi) {
        showComposeChoiceListDialog(
            title = module.title,
            labels = listOf(
                getString(R.string.homepage_refresh_module),
                getString(R.string.homepage_edit_module),
                getString(R.string.homepage_hide_module),
            ),
        ) { index ->
            when (index) {
                0 -> viewModel.refreshSingleModule(module.globalId)
                1 -> openModuleEditDialog(module)
                2 -> {
                    viewModel.toggleModule(module.globalId, false)
                    undoHiddenModuleState.value = module.globalId to module.title
                }
            }
        }
    }

    private fun openModuleEditDialog(module: HomepageModuleUi) {
        val raw = viewModel.allModulesCache.value.find { it.id == module.globalId }
        val manage = viewModel.manageStateFlow.value.allJoinedModules.find { it.id == module.globalId }
        val sourceType = manage?.sourceType
            ?: if (module.customSetId?.startsWith("rss_") == true) "rss" else "book"
        val dialog = HomepageModuleEditDialog()
        dialog.arguments = Bundle().apply {
            putString("id", module.globalId)
            putString("sourceUrl", module.sourceUrl)
            putString("sourceName", manage?.sourceName ?: module.setName)
            putString("moduleKey", raw?.moduleKey ?: manage?.moduleKey ?: "")
            putString("title", module.title)
            putString("type", raw?.type ?: module.type.key)
            putString("url", raw?.url ?: module.exploreUrl)
            putString("args", raw?.args ?: manage?.args)
            putString("layoutConfig", raw?.layoutConfig ?: module.layoutConfig)
            putString("setId", module.customSetId)
            putString("sourceType", sourceType)
            putBoolean("isCreate", false)
        }
        dialog.show(childFragmentManager, "homepageModuleEdit")
    }

    override fun onRetryAllFailed(targetSetId: String?) {
        viewModel.retryAllFailedModules(targetSetId)
    }

    override fun onContinueReadingClick(book: Book) {
        requireContext().startActivityForBook(book)
    }

    override fun onSearchQueryChange(query: String) {
        viewModel.setSearchQuery(query)
    }

    override fun onGlobalSearchClick(query: String) {
        SearchActivity.start(requireContext(), query.trim().ifBlank { null })
    }

    override fun onUndoHideModule(moduleId: String) {
        viewModel.toggleModule(moduleId, true)
        undoHiddenModuleState.value = null
    }

    override fun onDismissUndoHideModule() {
        undoHiddenModuleState.value = null
    }

    override fun onModuleHeaderClick(module: HomepageModuleUi, exploreUrl: String?) {
        navigateToExplore(module.sourceUrl, exploreUrl ?: module.exploreUrl, module.title)
    }

    override fun onKindClick(module: HomepageModuleUi, kind: ExploreKind) {
        navigateToExplore(module.sourceUrl, kind.url, kind.title)
    }

    override fun onRetry(module: HomepageModuleUi) {
        viewModel.retryModule(module.globalId)
    }

    override fun onRetryRankingTab(module: HomepageModuleUi, tabIndex: Int) {
        viewModel.retryRankingTab(module.globalId, tabIndex)
    }

    override fun onLoadMore(module: HomepageModuleUi) {
        viewModel.loadMoreModule(module.globalId)
    }

    override fun onLoadMoreRankingTab(module: HomepageModuleUi, tabIndex: Int) {
        viewModel.loadMoreRankingTab(module.globalId, tabIndex)
    }

    override fun onSelectRankingTab(module: HomepageModuleUi, index: Int) {
        viewModel.selectRankingTab(module.globalId, index)
    }

    private fun navigateToExplore(sourceUrl: String, exploreUrl: String?, title: String?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val isRssSource = withContext(Dispatchers.IO) {
                appDb.rssSourceDao.has(sourceUrl)
            }
            if (!isAdded) return@launch
            val context = context ?: return@launch
            if (isRssSource) {
                RssSortActivity.start(context, exploreUrl, sourceUrl, key = title)
                return@launch
            }
            if (exploreUrl.isNullOrBlank()) return@launch
            startActivity<ExploreShowActivity> {
                putExtra("exploreName", title ?: "")
                putExtra("sourceUrl", sourceUrl)
                putExtra("exploreUrl", exploreUrl)
            }
        }
    }

    private companion object {
        const val MENU_ID_SEARCH = Menu.FIRST
        const val MENU_ID_MANAGE = Menu.FIRST + 1
        const val MENU_ID_SWITCH_LAYOUT = Menu.FIRST + 2
        const val MENU_ID_PRELOAD = Menu.FIRST + 3
        const val MENU_ID_HIDE_IN_SHELF = Menu.FIRST + 4
        const val MENU_ID_CONTINUE_READING = Menu.FIRST + 5
        const val MENU_ID_CLEAR_CACHE = Menu.FIRST + 6
        const val MENU_ID_REFRESH = Menu.FIRST + 7
    }
}
