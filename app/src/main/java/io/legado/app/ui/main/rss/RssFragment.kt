package io.legado.app.ui.main.rss

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import io.legado.app.ui.widget.compose.AppSegmentedTabBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.data.entities.RssStar
import io.legado.app.help.config.AppConfig
import io.legado.app.help.source.sortUrls
import io.legado.app.help.webView.WebViewPool
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.glass.wallpaperGlassSignature
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.rss.article.ReadRecordDialog
import io.legado.app.ui.rss.article.RssArticleFeedPane
import io.legado.app.ui.rss.article.RssSearchActivity
import io.legado.app.ui.rss.favorites.RssFavoritesActivity
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.ui.rss.read.ReadRssActivity
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.rss.source.manage.RssSourceActivity
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.ui.widget.RoundedTagBarView
import io.legado.app.ui.widget.SourceSelectDialog
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.shouldEnableTopBarBackdrop
import io.legado.app.utils.applyStatusBarPadding
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChange
import io.legado.app.utils.navigationBarHeight
import io.legado.app.utils.observeEvent
import io.legado.app.utils.openUrl
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.share
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 订阅页。
 *
 * 视图全部程序化构建：`contentComposeView` 承载经典宫格与现代文章流，
 * 现代模式的 `MainTopBarView` 与它**互为兄弟节点**（液态玻璃必须采样兄弟子树，
 * 传祖先会 RenderNode 重入录制 → hwui abort），Web 网页源用独立的原生容器托管 WebView。
 */
class RssFragment : VMBaseFragment<RssViewModel>(0) {

    override val viewModel by viewModels<RssViewModel>()

    private lateinit var contentComposeView: ComposeView
    private lateinit var webContainer: FrameLayout
    private lateinit var modernTopBar: MainTopBarView

    private var groupsFlowJob: Job? = null
    private var rssFlowJob: Job? = null
    private val groups = linkedSetOf<String>()
    private var rssWebView: WebView? = null
    private var selectedRssSource: RssSource? = null
    private val rssSources = mutableListOf<RssSource>()
    private val currentSorts = mutableListOf<Pair<String, String>>()
    private var selectedTagIndex = 0
    private var currentSearchKey: String? = null
    private var usingModernRss by mutableStateOf(false)
    private var webSourceVersion = 0L
    private var lastRenderedWebSourceUrl: String? = null
    private var rssTopOverlaySpace = 0
    private var lastRssGlassSignature = ""
    private var appliedRssSourceLayout = -1
    private val modernRssLayoutChangeListener =
        View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateModernRssTopBarOverlay()
        }

    // Compose 侧状态
    private var classicSearchQuery by mutableStateOf("")
    private var classicSources by mutableStateOf<List<RssSource>>(emptyList())
    private var classicRefreshing by mutableStateOf(false)
    private var classicEmpty by mutableStateOf(false)
    private var classicColumns by mutableIntStateOf(1)
    private var classicScrollSignal by mutableIntStateOf(0)
    private var modernLoading by mutableStateOf(false)
    private var modernEmpty by mutableStateOf(false)
    private var feedSource by mutableStateOf<RssSource?>(null)
    private var feedSort by mutableStateOf<Pair<String, String>?>(null)
    private var feedRefreshSignal by mutableIntStateOf(0)
    private var feedScrollSignal by mutableIntStateOf(0)
    private var feedTopPadding by mutableStateOf(0.dp)
    private var feedBottomPadding by mutableStateOf(0.dp)
    private var unreadCountsState by mutableStateOf<Map<String, Int>>(emptyMap())
    private var classicTabIndex by mutableIntStateOf(0)
    private var modernAggregateMode by mutableStateOf(false)

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val root = FrameLayout(ctx)
        contentComposeView = ComposeView(ctx).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent { RssContent() }
        }
        root.addView(
            contentComposeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        webContainer = FrameLayout(ctx).apply { isGone = true }
        root.addView(
            webContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        modernTopBar = MainTopBarView(ctx).apply { isVisible = false }
        root.addView(
            modernTopBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP
            )
        )
        return root
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        applyWebContainerBottomPadding()
        // 初始值必须与 refreshRowGlassOnConfigChange 的比较口径完全一致
        // （wallpaperGlassSignature）：初始化记 configSignature 而比较算含壁纸位的签名，
        // 无背景图档下两者恒定不等 → 每次 onResume 都全量重绑
        lastRssGlassSignature = wallpaperGlassSignature(requireContext())
        initGroupData()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                appDb.rssArticleDao.flowUnreadCountByOrigin()
                    .flowOn(IO)
                    .conflate()
                    .catch { }
                    .collect { list ->
                        unreadCountsState = list.associate { it.origin to it.unreadCount }
                    }
            }
        }
        applyRssMode()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                onRssResumed()
            }
        }
    }

    private fun onRssResumed() {
        if (usingModernRss != AppConfig.modernRssPage) {
            applyRssMode()
        }
        // 兜底重读：UP_PAGE_LAYOUT 事件为主通道，这里保证漏订阅/进程切换后切回订阅页仍按最新列数
        if (!usingModernRss) {
            applyRssSourceLayout()
        }
        refreshRowGlassOnConfigChange()
    }

    override fun onPause() {
        super.onPause()
        WebViewPool.scheduleDestroyScope(WebViewPool.Scope.RSS)
    }

    override fun onDestroyView() {
        groupsFlowJob?.cancel()
        groupsFlowJob = null
        rssFlowJob?.cancel()
        rssFlowJob = null
        rssWebView?.let { webView ->
            webContainer.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        rssWebView = null
        WebViewPool.destroyScope(WebViewPool.Scope.RSS)
        super.onDestroyView()
    }

    private fun applyRssMode() {
        usingModernRss = AppConfig.modernRssPage
        modernTopBar.isVisible = usingModernRss
        modernTopBar.showTags(false)
        webContainer.isGone = true
        modernLoading = false
        modernEmpty = false
        if (usingModernRss) {
            initModernRssView()
            observeRssSources()
        } else {
            initClassicView()
            observeClassicRssSources()
        }
        scheduleModernRssTopBarOverlayUpdate()
    }

    /**
     * 经典订阅页「分组」菜单：与书架 / 发现页同一套 Compose 选择列表。
     * 点击行为与旧子菜单逐值一致：`group:${title}` 交给搜索栏。
     */
    private fun showGroupsMenu() {
        if (usingModernRss) return
        if (groups.isEmpty()) return
        val groupList = groups.toList()
        showComposeActionListDialog(
            title = getString(R.string.menu_action_group),
            labels = groupList
        ) { index ->
            val group = groupList.getOrNull(index) ?: return@showComposeActionListDialog
            classicSearchQuery = "group:$group"
            observeClassicRssSources(classicSearchQuery)
        }
    }

    private fun initClassicView() {
        // 经典布局顶栏在列表上方、背后没有内容；从现代布局切过来时顶栏整体 GONE，
        // 这里显式解绑玻璃层，避免它继续挂在 GONE 子树里持有采样源。
        modernTopBar.setBackdropBlur(null)
        classicColumns = AppConfig.rssSourceLayout.coerceIn(1, 3)
        appliedRssSourceLayout = classicColumns
        feedSource = null
        feedSort = null
        observeClassicRssSources(classicSearchQuery)
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        // 「页面布局」设置页改了订阅列数后，这里按新值重排，避免切回来仍是旧列数
        observeEvent<String>(EventBus.UP_PAGE_LAYOUT) {
            if (!isAdded || view == null) return@observeEvent
            if (!usingModernRss) applyRssSourceLayout()
        }
    }

    private fun applyRssSourceLayout(force: Boolean = false) {
        val columns = AppConfig.rssSourceLayout.coerceIn(1, 3)
        if (!force && appliedRssSourceLayout == columns) return
        appliedRssSourceLayout = columns
        classicColumns = columns
    }

    /**
     * 玻璃档位 / 强度 / 描边等设置改完返回订阅页时刷新一次。
     *
     * 迁到 Compose 后卡片材质由 `rememberAppManagementPalette()` 跟随配置重组，
     * 不再需要整表重绑，这里只保留签名记录：签名必须用 [wallpaperGlassSignature]
     * （含壁纸可用性），否则关背景图后签名不变 → 不重算。
     */
    private fun refreshRowGlassOnConfigChange() {
        val signature = wallpaperGlassSignature(requireContext())
        if (signature == lastRssGlassSignature) return
        lastRssGlassSignature = signature
    }

    private fun initModernRssView() {
        modernTopBar.setMode(MainTopBarView.Mode.RSS)
        modernTopBar.titleText.applyUiTitleTypeface(requireContext())
        modernTopBar.applyStatusBarPadding(withInitialPadding = true)
        modernTopBar.doOnLayout { updateModernRssTopBarOverlay() }
        updateModernRssTopBarOverlay()
        modernTopBar.removeOnLayoutChangeListener(modernRssLayoutChangeListener)
        modernTopBar.addOnLayoutChangeListener(modernRssLayoutChangeListener)
        modernTopBar.post(::updateRssSourceNameWidth)
        modernTopBar.moreButton.setOnClickListener { showModernRssMoreMenu() }
        modernTopBar.titleSelect.setOnClickListener { showSourceSelector() }
        modernTopBar.primaryBar.setOnTagClickListener { index ->
            if (index == 0) {
                enterModernAggregateMode()
                return@setOnTagClickListener
            }
            val source = rssSources.getOrNull(index - 1) ?: return@setOnTagClickListener
            if (source.canRenderInModernPage()) selectSource(source, reload = true) else openRssLegacy(source)
        }
        modernTopBar.searchEntry.setOnClickListener { openRssSearch() }
        modernTopBar.loginButton.setOnClickListener {
            selectedRssSource?.let(::openRssLogin)
        }
        modernTopBar.starButton.setOnClickListener { favoriteCurrentSource() }
        modernTopBar.starButton.setOnLongClickListener {
            startActivity<RssFavoritesActivity>()
            true
        }
        modernTopBar.shareButton.setOnClickListener {
            selectedRssSource?.sourceUrl?.let { url ->
                context?.share(url)
            } ?: toastOnUi(R.string.null_url)
        }
        // 未进入具体源前先隐藏收藏/分享，待 selectSource 选中源后再显示
        modernTopBar.shareButton.isVisible = false
        modernTopBar.starButton.isVisible = false
        modernTopBar.refreshButton.setOnClickListener {
            refreshCurrentRssContent(forceWebRefresh = true)
        }
        modernTopBar.searchButton.setOnClickListener { openRssSearch() }
        modernTopBar.tagsBar.setOnTagClickListener { index ->
            val targetIndex = validRssSortIndex(index) ?: return@setOnTagClickListener
            if (targetIndex == selectedTagIndex) return@setOnTagClickListener
            selectedTagIndex = targetIndex
            modernTopBar.tagsBar.setSelectedIndex(targetIndex)
            renderCurrentSort()
        }
        modernTopBar.setOnHeightChangedListener { updateModernRssTopBarOverlay() }
    }

    /**
     * 现代模式下的「更多」菜单（现代模式没有平台 optionsMenu）。
     */
    private fun showModernRssMoreMenu() {
        val items = mutableListOf<Pair<String, () -> Unit>>(
            getString(R.string.rss_refresh_all) to { viewModel.refreshAllEnabled(rssSources) },
            getString(R.string.rss_source_manage) to { startActivity<RssSourceActivity>() },
            getString(R.string.favorite) to { startActivity<RssFavoritesActivity>() },
            getString(R.string.history) to { showDialogFragment<ReadRecordDialog>() }
        )
        // 只有当前源是「规则文章列表」时才有文章样式可言（网页态源没有列表）
        if (selectedRssSource?.ruleArticles?.isNotBlank() == true) {
            items.add(getString(R.string.switch_rss_article_style) to { switchArticleStyle() })
        }
        items.add(getString(R.string.switch_classic_rss) to { switchToClassicRss() })
        showComposeActionListDialog(
            title = getString(R.string.menu),
            labels = items.map { it.first }
        ) { index ->
            items.getOrNull(index)?.second?.invoke()
        }
    }

    /** 切换当前源的文章排版样式（5 种循环）。 */
    private fun switchArticleStyle() {
        val source = selectedRssSource ?: return
        val next = (source.articleStyle + 1) % 5
        val updated = source.copy(articleStyle = next)
        selectedRssSource = updated
        feedSource = updated
        lifecycleScope.launch(IO) {
            appDb.rssSourceDao.update(updated)
        }
        toastOnUi(getString(R.string.rss_article_style_toast, next + 1))
        renderCurrentSort()
    }

    /** 切回经典布局：经典模式才有源宫格列数、文章样式切换等完整入口 */
    private fun switchToClassicRss() {
        requireContext().putPrefBoolean(PreferKey.modernRssPage, false)
        applyRssMode()
        toastOnUi(getString(R.string.switch_classic_rss_toast))
    }

    private fun updateModernRssTopBarOverlay() {
        if (!usingModernRss || view == null) return
        val topSpace = modernTopBar.height
        rssTopOverlaySpace = topSpace
        rssWebView?.let { webView -> applyModernRssWebViewTopSpace(webView) }
        updateRssFeedPadding()
        // 订阅页顶栏与书架 / 发现页同一条液态管线：采样源只能取 top_bar 的兄弟子树
        // contentComposeView。传祖先（根 FrameLayout）会 RenderNode 重入录制 → hwui abort。
        // Web 渲染模式下正文由 WebView 独立绘制、录不进兄弟子树，视为无源保持实底。
        modernTopBar.setBackdropBlur(
            if (shouldEnableTopBarBackdrop(
                    overlayContent = modernTopBar.isOverlayMode(),
                    sdkInt = Build.VERSION.SDK_INT,
                    sourceAvailable = !webContainer.isVisible
                )
            ) {
                contentComposeView
            } else {
                null
            }
        )
        modernTopBar.bringToFront()
    }

    private fun scheduleModernRssTopBarOverlayUpdate() {
        if (!usingModernRss || view == null) return
        modernTopBar.post { updateModernRssTopBarOverlay() }
    }

    private fun updateRssSourceNameWidth() {
        val rowWidth = modernTopBar.width
        if (rowWidth <= 0) return
        val actionsWidth = listOf(
            modernTopBar.searchButton,
            modernTopBar.starButton,
            modernTopBar.refreshButton,
            modernTopBar.loginButton
        ).filter { it.isVisible }.sumOf { it.measuredWidth.takeIf { width -> width > 0 } ?: it.layoutParams.width }
        val spacing = 36.dpToPx()
        val maxWidth = (rowWidth - actionsWidth - spacing).coerceIn(96.dpToPx(), 190.dpToPx())
        modernTopBar.titleText.maxWidth = maxWidth
    }

    private fun initGroupData() {
        groupsFlowJob?.cancel()
        groupsFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            appDb.rssSourceDao.flowEnabledGroups().catch {
                AppLog.put("订阅页面获取分组数据失败\n${it.localizedMessage}", it)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).conflate().collect {
                groups.clear()
                groups.addAll(it)
            }
        }
    }

    private fun observeClassicRssSources(searchKey: String? = currentSearchKey) {
        currentSearchKey = searchKey
        rssFlowJob?.cancel()
        rssFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> appDb.rssSourceDao.flowEnabled()
                searchKey.startsWith("group:") ->
                    appDb.rssSourceDao.flowEnabledByGroup(searchKey.substringAfter("group:"))

                else -> appDb.rssSourceDao.flowEnabled(searchKey)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).conflate().catch {
                AppLog.put("订阅页面更新数据出错\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                classicSources = it
                classicRefreshing = false
                classicEmpty = it.isEmpty()
            }
        }
    }

    private fun observeRssSources(searchKey: String? = currentSearchKey) {
        currentSearchKey = searchKey
        rssFlowJob?.cancel()
        rssFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> appDb.rssSourceDao.flowEnabled()
                searchKey.startsWith("group:") ->
                    appDb.rssSourceDao.flowEnabledByGroup(searchKey.substringAfter("group:"))

                else -> appDb.rssSourceDao.flowEnabled(searchKey)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).conflate().catch {
                AppLog.put("订阅页面更新数据出错\n${it.localizedMessage}", it)
            }.flowOn(IO).collect { sources ->
                rssSources.clear()
                rssSources.addAll(sources)
                renderRssSourceSelector()
                if (modernAggregateMode) {
                    return@collect
                }
                val keep = selectedRssSource?.sourceUrl?.let { key ->
                    sources.firstOrNull { it.sourceUrl == key && it.canRenderInModernPage() }
                }
                val remembered = if (keep == null && searchKey.isNullOrEmpty()) {
                    AppConfig.modernRssSourceUrl?.let { key ->
                        sources.firstOrNull { it.sourceUrl == key && it.canRenderInModernPage() }
                    }
                } else {
                    null
                }
                when {
                    keep != null -> selectSource(keep, reload = false)
                    remembered != null -> selectSource(remembered, reload = true)
                    sources.any { it.canRenderInModernPage() } ->
                        selectSource(sources.first { it.canRenderInModernPage() }, reload = true)

                    else -> renderEmptyState()
                }
            }
        }
    }

    private fun enterModernAggregateMode() {
        modernAggregateMode = true
        feedSource = null
        feedSort = null
        webContainer.isGone = true
        modernEmpty = false
        modernLoading = false
        modernTopBar.showTags(false)
        modernTopBar.setTitle(getString(R.string.rss_tab_all_latest))
        modernTopBar.setSearchEntryVisible(false)
        modernTopBar.loginButton.isVisible = false
        modernTopBar.searchButton.isVisible = false
        modernTopBar.starButton.isVisible = false
        modernTopBar.shareButton.isVisible = false
        modernTopBar.refreshButton.isVisible = true
        renderRssSourceSelector()
        modernTopBar.post(::updateRssSourceNameWidth)
        scheduleModernRssTopBarOverlayUpdate()
    }

    private fun selectSource(source: RssSource, reload: Boolean) {
        modernAggregateMode = false
        val changed = selectedRssSource?.sourceUrl != source.sourceUrl
        selectedRssSource = source
        AppConfig.modernRssSourceUrl = source.sourceUrl
        val hasSearch = !source.searchUrl.isNullOrBlank()
        modernTopBar.setSearchEntryVisible(hasSearch)
        modernTopBar.setTitle(
            if (modernTopBar.isRegularStyle() && hasSearch) getString(R.string.rss) else source.sourceName
        )
        modernTopBar.setSearchHint(source.sourceName)
        modernTopBar.loginButton.isVisible = !source.loginUrl.isNullOrBlank()
        modernTopBar.searchButton.isVisible = hasSearch && !modernTopBar.isRegularStyle()
        modernTopBar.searchEntry.isEnabled = hasSearch
        modernTopBar.searchEntry.alpha = if (hasSearch) 1f else 0.58f
        modernTopBar.refreshButton.isVisible = source.ruleArticles.isNullOrBlank()
        modernTopBar.starButton.isVisible = true
        modernTopBar.shareButton.isVisible = true
        updateStarButtonIcon()
        renderRssSourceSelector()
        modernTopBar.post(::updateRssSourceNameWidth)
        scheduleModernRssTopBarOverlayUpdate()
        if (changed) {
            selectedTagIndex = 0
        }
        if (changed || reload) {
            viewLifecycleOwner.lifecycleScope.launch {
                presentSource(source)
            }
        }
    }

    private suspend fun presentSource(source: RssSource) {
        modernLoading = true
        if (!source.canRenderInModernPage()) {
            modernLoading = false
            renderEmptyState()
            return
        }
        modernEmpty = false

        if (source.ruleArticles.isNullOrBlank()) {
            currentSorts.clear()
            modernTopBar.showTags(false)
            scheduleModernRssTopBarOverlayUpdate()
            renderWebSource(source)
            return
        }

        val sorts = kotlin.runCatching { source.sortUrls() }
            .getOrElse {
                AppLog.put("订阅页面加载分类失败\n${it.localizedMessage}")
                listOf(Pair("", source.sourceUrl))
            }.ifEmpty {
                listOf(Pair("", source.sourceUrl))
            }
        currentSorts.clear()
        currentSorts.addAll(sorts.filter { it.first.isNotBlank() }.ifEmpty { sorts })
        selectedTagIndex = validRssSortIndex(selectedTagIndex)
            ?: currentSorts.indexOfFirst { it.second.isNotBlank() }.takeIf { it >= 0 }
            ?: 0
        val visibleTags = currentSorts.filter { it.first.isNotBlank() }
        if (visibleTags.size > 1 || (currentSorts.size == 1 && currentSorts.first().first.isNotBlank())) {
            modernTopBar.showTags(true)
            modernTopBar.tagsBar.submitItems(
                currentSorts.map {
                    RoundedTagBarView.Item(it.first, if (it.second.isBlank()) 0.55f else 1f)
                },
                selectedTagIndex.coerceIn(0, currentSorts.lastIndex)
            )
        } else {
            modernTopBar.showTags(false)
        }
        scheduleModernRssTopBarOverlayUpdate()
        renderCurrentSort()
    }

    private fun renderCurrentSort() {
        val source = selectedRssSource ?: return
        if (currentSorts.isEmpty()) {
            modernLoading = false
            renderEmptyState()
            return
        }
        selectedTagIndex = selectedTagIndex.coerceIn(0, currentSorts.lastIndex)
        selectedTagIndex = validRssSortIndex(selectedTagIndex) ?: return
        modernTopBar.tagsBar.setSelectedIndex(selectedTagIndex, smooth = false)
        val sort = currentSorts[selectedTagIndex]
        webContainer.isGone = true
        modernLoading = false
        modernEmpty = false
        feedSource = source
        feedSort = sort
        scheduleModernRssTopBarOverlayUpdate()
    }

    private fun updateRssFeedPadding() {
        feedTopPadding = rssTopOverlaySpace.dpToPxDp()
        feedBottomPadding = (
            resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height) +
                resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding) +
                5.dpToPx()
            ).dpToPxDp()
    }

    private fun Int.dpToPxDp(): Dp = (this / resources.displayMetrics.density).dp

    @SuppressLint("SetJavaScriptEnabled")
    private fun renderWebSource(source: RssSource) {
        if (!source.canRenderInModernPage()) {
            renderEmptyState()
            return
        }
        webSourceVersion += 1
        val currentVersion = webSourceVersion
        feedSource = null
        feedSort = null
        modernLoading = false
        webContainer.visible()
        val webView = rssWebView ?: WebView(requireContext()).also { created ->
            created.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            created.overScrollMode = View.OVER_SCROLL_NEVER
            created.settings.javaScriptEnabled = true
            created.settings.domStorageEnabled = true
            created.settings.cacheMode = WebSettings.LOAD_DEFAULT
            created.settings.loadsImagesAutomatically = true
            created.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            created.webViewClient = WebViewClient()
            created.webChromeClient = WebChromeClient()
            webContainer.addView(created)
            rssWebView = created
        }
        applyModernRssWebViewTopSpace(webView)
        // 内容容器已切到 WebView：它不再是合法采样源，重算顶栏玻璃（回落实底）
        scheduleModernRssTopBarOverlayUpdate()
        webView.settings.javaScriptEnabled = source.enableJs
        webView.settings.loadWithOverviewMode = true
        webView.settings.useWideViewPort = true
        webView.stopLoading()
        if (lastRenderedWebSourceUrl != source.sourceUrl) {
            webView.clearHistory()
            webView.loadUrl("about:blank")
        }
        viewModel.launchRssWithHtml(source, {
            //回调运行在 viewModelScope 上，视图销毁后仍可能触发，需自行防护
            if (view == null || !isAdded || rssWebView == null) {
                return@launchRssWithHtml
            }
            if (currentVersion != webSourceVersion ||
                selectedRssSource?.sourceUrl != source.sourceUrl
            ) {
                return@launchRssWithHtml
            }
            modernLoading = false
            lastRenderedWebSourceUrl = source.sourceUrl
            rssWebView?.loadUrl(source.sourceUrl)
        }) { html ->
            if (view == null || !isAdded || rssWebView == null) {
                return@launchRssWithHtml
            }
            if (currentVersion != webSourceVersion ||
                selectedRssSource?.sourceUrl != source.sourceUrl
            ) {
                return@launchRssWithHtml
            }
            modernLoading = false
            lastRenderedWebSourceUrl = source.sourceUrl
            rssWebView?.loadDataWithBaseURL(
                source.sourceUrl,
                html,
                "text/html",
                "utf-8",
                source.sourceUrl
            )
        }
    }

    private fun refreshCurrentRssContent(forceWebRefresh: Boolean = false) {
        if (!usingModernRss) {
            observeClassicRssSources(classicSearchQuery)
            return
        }
        if (modernAggregateMode) {
            viewModel.refreshAllEnabled(rssSources)
            return
        }
        selectedRssSource?.let { source ->
            if (source.ruleArticles.isNullOrBlank()) {
                if (forceWebRefresh) {
                    lastRenderedWebSourceUrl = null
                }
                renderWebSource(source)
            } else {
                if (feedSource != null) {
                    feedRefreshSignal += 1
                } else {
                    viewLifecycleOwner.lifecycleScope.launch { presentSource(source) }
                }
            }
        }
    }

    private fun renderEmptyState() {
        selectedRssSource = null
        currentSorts.clear()
        feedSource = null
        feedSort = null
        modernLoading = false
        modernTopBar.setTitle(getString(R.string.rss))
        modernTopBar.setSearchHint(getString(R.string.rss_search_hint))
        modernTopBar.setSearchEntryVisible(false)
        renderRssSourceSelector()
        modernTopBar.loginButton.isGone = true
        modernTopBar.searchButton.isGone = true
        modernTopBar.refreshButton.isGone = true
        modernTopBar.starButton.isVisible = false
        modernTopBar.shareButton.isVisible = false
        modernTopBar.showTags(false)
        webContainer.isGone = true
        modernEmpty = true
        // 容器全部收起后采样源状态已变（例如从 Web 渲染退回空态），重算顶栏玻璃
        scheduleModernRssTopBarOverlayUpdate()
    }

    private fun applyWebContainerBottomPadding() {
        val initialPadding = webContainer.paddingBottom
        val webBottomSpace =
            resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding) +
                resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height) +
                5.dpToPx()
        webContainer.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            view.setPadding(
                view.paddingLeft,
                view.paddingTop,
                view.paddingRight,
                initialPadding + windowInsets.navigationBarHeight + webBottomSpace
            )
            windowInsets
        }
    }

    private fun showSourceSelector() {
        if (rssSources.isEmpty()) return
        SourceSelectDialog.show(
            context = requireContext(),
            title = getString(R.string.rss),
            items = rssSources,
            selectedKey = selectedRssSource?.sourceUrl,
            displayName = { it.getDisplayNameGroup() },
            searchTexts = { listOfNotNull(it.sourceName, it.sourceUrl, it.sourceGroup) },
            itemKey = { it.sourceUrl }
        ) {
            if (it.canRenderInModernPage()) {
                selectSource(it, reload = true)
            } else {
                openRssLegacy(it)
            }
        }
    }

    private fun applyModernRssWebViewTopSpace(webView: WebView) {
        webView.clipToPadding = true
        webView.setPadding(
            webView.paddingLeft,
            rssTopOverlaySpace,
            webView.paddingRight,
            webView.paddingBottom
        )
    }

    private fun validRssSortIndex(index: Int): Int? {
        if (index !in currentSorts.indices) return null
        if (currentSorts[index].second.isNotBlank()) return index
        for (next in index + 1 until currentSorts.size) {
            if (currentSorts[next].second.isNotBlank()) return next
        }
        for (previous in index - 1 downTo 0) {
            if (currentSorts[previous].second.isNotBlank()) return previous
        }
        return null
    }

    private fun renderRssSourceSelector() {
        val selectedIdx = if (modernAggregateMode) 0 else rssSources.indexOfFirst { it.sourceUrl == selectedRssSource?.sourceUrl }.let { if (it >= 0) it + 1 else 0 }
        modernTopBar.setPrimaryItems(
            listOf(RoundedTagBarView.Item(getString(R.string.rss_tab_all_latest))) + rssSources.map { RoundedTagBarView.Item(it.sourceName) },
            selectedIdx
        )
    }

    private fun openRssSearch() {
        val source = selectedRssSource ?: return
        if (source.searchUrl.isNullOrBlank()) return
        RssSearchActivity.start(requireContext(), source.sourceUrl)
    }

    private fun openRssLogin(rssSource: RssSource) {
        startActivity<SourceLoginActivity> {
            putExtra("type", "rssSource")
            putExtra("key", rssSource.sourceUrl)
        }
    }

    private fun openRss(rssSource: RssSource) {
        openRssLegacy(rssSource)
    }

    private fun openRssLegacy(rssSource: RssSource) {
        if (rssSource.singleUrl) {
            viewModel.getSingleUrl(rssSource) { url ->
                if (url.startsWith("http", true)) {
                    ReadRssActivity.start(
                        requireContext(),
                        true,
                        rssSource.sourceUrl,
                        rssSource.sourceName,
                        url
                    )
                } else {
                    context?.openUrl(url)
                }
            }
        } else {
            viewModel.launchRssWithHtml(rssSource, {
                startActivity<io.legado.app.ui.rss.article.RssSortActivity> {
                    putExtra("sourceUrl", rssSource.sourceUrl)
                }
            }) { html ->
                ReadRssActivity.start(
                    requireContext(),
                    true,
                    rssSource.sourceUrl,
                    rssSource.sourceName,
                    startHtml = html
                )
            }
        }
    }

    private fun RssSource.canRenderInModernPage(): Boolean = !singleUrl

    private fun toTop(rssSource: RssSource) {
        viewModel.topSource(rssSource)
    }

    private fun login(rssSource: RssSource) {
        openRssLogin(rssSource)
    }

    private fun edit(rssSource: RssSource) {
        startActivity<RssSourceEditActivity> {
            putExtra("sourceUrl", rssSource.sourceUrl)
        }
    }

    private fun del(rssSource: RssSource) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + rssSource.sourceName,
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = { viewModel.del(rssSource) }
        )
    }

    private fun disable(rssSource: RssSource) {
        viewModel.disable(rssSource)
    }

    /** 经典宫格的源操作菜单（对齐历史 RssAdapter 长按菜单项与文案）。 */
    private fun showClassicSourceMenu(source: RssSource) {
        val actions = buildList {
            add(getString(R.string.edit) to { edit(source) })
            add(getString(R.string.to_top) to { toTop(source) })
            if (!source.loginUrl.isNullOrBlank()) add(getString(R.string.login) to { login(source) })
            if (source.enabled) add(getString(R.string.disable_source) to { disable(source) })
            add(getString(R.string.delete) to { del(source) })
        }
        showComposeActionListDialog(
            title = source.sourceName,
            labels = actions.map { it.first }
        ) { index ->
            actions.getOrNull(index)?.second?.invoke()
        }
    }

    private fun favoriteCurrentSource() {
        val source = selectedRssSource ?: return
        val sourceUrl = source.sourceUrl
        lifecycleScope.launch(IO) {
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
            launch(kotlinx.coroutines.Dispatchers.Main) {
                modernTopBar.starButton.setImageResource(
                    if (added) R.drawable.ic_star else R.drawable.ic_star_border
                )
            }
        }
    }

    private fun updateStarButtonIcon() {
        val source = selectedRssSource ?: return
        lifecycleScope.launch(IO) {
            val starred = appDb.rssStarDao.get(source.sourceUrl, source.sourceUrl) != null
            launch(kotlinx.coroutines.Dispatchers.Main) {
                modernTopBar.starButton.setImageResource(
                    if (starred) R.drawable.ic_star else R.drawable.ic_star_border
                )
            }
        }
    }

    fun gotoTop() {
        if (usingModernRss) {
            if (feedSource != null || modernAggregateMode) {
                feedScrollSignal += 1
                return
            }
            rssWebView?.scrollTo(0, 0)
            return
        }
        classicScrollSignal += 1
    }

    // ---------------------------------------------------------------- Compose 内容层

    @Composable
    private fun RssContent() {
        LegadoComposeTheme {
            if (usingModernRss) ModernContent() else ClassicContent()
        }
    }

    @Composable
    private fun ClassicContent() {
        Column(modifier = Modifier.fillMaxSize()) {
            AppComposeTopBar(
                title = stringResource(R.string.rss),
                searchQuery = classicSearchQuery,
                searchHint = stringResource(R.string.rss),
                onSearchChange = { query ->
                    classicSearchQuery = query
                    observeClassicRssSources(query)
                },
                actions = listOf(
                    AppManagementAction(
                        text = stringResource(R.string.rss_refresh_all),
                        iconRes = R.drawable.ic_refresh_black_24dp,
                        onClick = { if (viewModel.batchRefreshState.value.running) viewModel.cancelRefreshAll() else viewModel.refreshAllEnabled(classicSources) }
                    ),
                    AppManagementAction(
                        text = stringResource(R.string.menu_action_group),
                        iconRes = R.drawable.ic_groups,
                        onClick = ::showGroupsMenu
                    ),
                    AppManagementAction(
                        text = stringResource(R.string.more_menu),
                        iconRes = R.drawable.ic_more_vert,
                        menuActions = {
                            listOf(
                                AppManagementMenuAction(
                                    text = getString(R.string.switchLayout),
                                    onClick = ::switchClassicColumns
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.favorite),
                                    onClick = { startActivity<RssFavoritesActivity>() }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.setting),
                                    onClick = { startActivity<RssSourceActivity>() }
                                ),
                                AppManagementMenuAction(
                                    text = getString(R.string.history),
                                    onClick = { showDialogFragment<ReadRecordDialog>() }
                                )
                            )
                        }
                    )
                )
            )
            val batchState by viewModel.batchRefreshState.collectAsState()
            val palette = rememberAppManagementPalette()
            AppSegmentedTabBar(
                tabs = listOf(stringResource(R.string.rss_tab_sources), stringResource(R.string.rss_tab_latest)),
                selectedIndex = classicTabIndex,
                onSelected = { classicTabIndex = it },
                palette = palette.miuix,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            if (classicTabIndex == 1) {
                RssAggregateFeedPane(classicSources.associate { it.sourceUrl to it.sourceName }, batchState, palette, { viewModel.refreshAllEnabled(classicSources) }, viewModel::cancelRefreshAll, { a -> ReadRss.readRss(this@RssFragment, a, classicSources.firstOrNull { it.sourceUrl == a.origin }) }, { a -> viewModel.toggleArticleRead(a) }, scrollToTopSignal = classicScrollSignal)
            } else RssClassicScreen(
                sources = classicSources,
                columns = classicColumns,
                refreshing = classicRefreshing,
                emptyVisible = classicEmpty,
                scrollToTopSignal = classicScrollSignal,
                fragment = this@RssFragment,
                lifecycle = viewLifecycleOwner.lifecycle,
                onRefresh = { classicRefreshing = true; observeClassicRssSources(classicSearchQuery) },
                onOpenSource = ::openRss,
                onSourceMenu = ::showClassicSourceMenu,
                unreadCounts = unreadCountsState
            )
        }
    }

    private fun switchClassicColumns() {
        val next = AppConfig.rssSourceLayout % 3 + 1
        AppConfig.rssSourceLayout = next
        applyRssSourceLayout(force = true)
        toastOnUi(getString(R.string.rss_layout_column_toast, next))
    }

    @Composable
    private fun ModernContent() {
        val source = feedSource
        val sort = feedSort
        val palette = rememberAppManagementPalette()
        val batchState by viewModel.batchRefreshState.collectAsState()
        when {
            modernAggregateMode -> RssAggregateFeedPane(rssSources.associate { it.sourceUrl to it.sourceName }, batchState, palette, { viewModel.refreshAllEnabled(rssSources) }, viewModel::cancelRefreshAll, { a -> ReadRss.readRss(this, a, rssSources.firstOrNull { it.sourceUrl == a.origin }) }, { a -> viewModel.toggleArticleRead(a) }, topContentPadding = feedTopPadding, bottomContentPadding = feedBottomPadding, scrollToTopSignal = feedScrollSignal)
            source != null && sort != null -> RssArticleFeedPane(
                source = source,
                sortName = sort.first,
                sortUrl = sort.second,
                searchKey = null,
                articleStyle = source.articleStyle,
                isActivePage = true,
                refreshSignal = feedRefreshSignal,
                palette = palette,
                onOpenArticle = { article -> ReadRss.readRss(this, article, source) },
                modifier = Modifier.fillMaxSize(),
                topContentPadding = feedTopPadding,
                bottomContentPadding = feedBottomPadding,
                scrollToTopSignal = feedScrollSignal
            )

            modernLoading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                io.legado.app.ui.widget.compose.ListLoadingIndicator(
                    accentColor = MaterialTheme.colorScheme.primary
                )
            }

            modernEmpty -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.rss_source_empty),
                    color = palette.settings.secondaryText
                )
            }
        }
    }
}
