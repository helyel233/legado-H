package io.legado.app.ui.main.rss

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.appcompat.widget.SearchView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.core.view.doOnLayout
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.commit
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
import io.legado.app.databinding.FragmentRssBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.source.sortUrls
import io.legado.app.help.webView.WebViewPool
import io.legado.app.lib.theme.accentColor
import io.legado.app.ui.rss.article.RssArticleFeedPane
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.wallpaperGlassSignature
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.rss.article.ReadRecordDialog
import io.legado.app.ui.rss.article.RssSearchActivity
import io.legado.app.ui.rss.article.RssSortViewModel
import io.legado.app.ui.rss.favorites.RssFavoritesActivity
import io.legado.app.ui.rss.read.ReadRssActivity
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.rss.source.manage.RssSourceActivity
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.ui.widget.applyGlassDomain
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.shouldEnableTopBarBackdrop
import io.legado.app.utils.applyMainBottomBarPadding
import io.legado.app.utils.applyStatusBarPadding
import io.legado.app.utils.applyTint
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChange
import io.legado.app.utils.gone
import io.legado.app.utils.observeEvent
import io.legado.app.utils.openUrl
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.share
import io.legado.app.utils.navigationBarHeight
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.visible
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.ui.widget.SourceSelectDialog
import io.legado.app.ui.widget.RoundedTagBarView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 订阅页面
 */
class RssFragment : VMBaseFragment<RssViewModel>(R.layout.fragment_rss) {

    private val binding by viewBinding(FragmentRssBinding::bind)
    override val viewModel by viewModels<RssViewModel>()
    private val sortHostViewModel by viewModels<RssSortViewModel>()
    private val searchView: SearchView by lazy {
        binding.titleBar.findViewById(R.id.search_view)
    }

    private var groupsFlowJob: Job? = null
    private var rssFlowJob: Job? = null
    private val groups = linkedSetOf<String>()
    /** 经典订阅页「分组」自绘菜单（ModernActionPopup）的句柄，切模式 / 销毁视图时收起。 */
    private var groupsMenuPopup: ModernActionPopup.Handle? = null
    private var rssWebView: WebView? = null
    private var rssFeedView: ComposeView? = null
    private var feedSource by mutableStateOf<RssSource?>(null)
    private var feedSort by mutableStateOf<Pair<String, String>?>(null)
    private var feedRefreshSignal by mutableIntStateOf(0)
    private var feedScrollSignal by mutableIntStateOf(0)
    private var feedTopPadding by mutableStateOf(0.dp)
    private var feedBottomPadding by mutableStateOf(0.dp)
    private var classicView: ComposeView? = null
    private var classicSources by mutableStateOf<List<RssSource>>(emptyList())
    private var classicRefreshing by mutableStateOf(false)
    private var classicEmpty by mutableStateOf(false)
    private var classicColumns by mutableIntStateOf(1)
    private var classicScrollSignal by mutableIntStateOf(0)
    private var selectedRssSource: RssSource? = null
    private val rssSources = mutableListOf<RssSource>()
    private val currentSorts = mutableListOf<Pair<String, String>>()
    private var selectedTagIndex = 0
    private var currentSearchKey: String? = null
    private var usingModernRss = false
    private var webSourceVersion = 0L
    private var lastRenderedWebSourceUrl: String? = null
    private var rssTopOverlaySpace = 0
    private var lastRssGlassSignature = ""
    private var appliedRssSourceLayout = -1
    private val modernRssLayoutChangeListener =
        View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateRssSourceNameWidth()
        }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        setSupportToolbar(binding.titleBar.toolbar)
        binding.titleBar.applyStatusBarPadding(withInitialPadding = true)
        applyWebContainerBottomPadding()
        // 初始值必须与 refreshRowGlassOnConfigChange 的比较口径完全一致
        // （wallpaperGlassSignature）：初始化记 configSignature 而比较算含壁纸位的签名，
        // 无背景图档下两者恒定不等 → 每次 onResume 都全量重绑，把「漏重绑」换成「白重绑」
        lastRssGlassSignature = wallpaperGlassSignature(requireContext())
        initSearchView()
        initGroupData()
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

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        menuInflater.inflate(R.menu.main_rss, menu)
        // 经典订阅页的分组列表在点击时经 onCompatOptionsItemSelected 拦截后用
        // ModernActionPopup 渲染（见 showGroupsMenu），不再往平台子菜单里塞——
        // 平台子菜单没有行底色块与描边，与发现页同源的「右上菜单选项无背景色框」。
        menu.findItem(R.id.menu_rss_star)?.isVisible = !usingModernRss
        menu.findItem(R.id.menu_rss_config)?.isVisible = !usingModernRss
        menu.findItem(R.id.menu_layout_switch)?.isVisible = !usingModernRss
    }

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        super.onCompatOptionsItemSelected(item)
        when (item.itemId) {
            R.id.menu_read_record -> showDialogFragment<ReadRecordDialog>()
            R.id.menu_rss_config -> startActivity<RssSourceActivity>()
            R.id.menu_rss_star -> startActivity<RssFavoritesActivity>()
            R.id.menu_layout_switch -> {
                val next = AppConfig.rssSourceLayout % 3 + 1
                AppConfig.rssSourceLayout = next
                applyRssSourceLayout()
                toastOnUi(getString(R.string.rss_layout_column_toast, next))
            }
            R.id.menu_group -> if (!usingModernRss) showGroupsMenu()
        }
    }

    override fun onPause() {
        super.onPause()
        searchView.clearFocus()
        WebViewPool.scheduleDestroyScope(WebViewPool.Scope.RSS)
    }

    override fun onDestroyView() {
        groupsFlowJob?.cancel()
        groupsFlowJob = null
        groupsMenuPopup?.dismiss()
        groupsMenuPopup = null
        rssFlowJob?.cancel()
        rssFlowJob = null
        rssWebView?.let { webView ->
            binding.rssWebContainer.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        rssWebView = null
        binding.rssFragmentContainer.removeAllViews()
        rssFeedView = null
        WebViewPool.destroyScope(WebViewPool.Scope.RSS)
        super.onDestroyView()
    }

    private fun applyRssMode() {
        usingModernRss = AppConfig.modernRssPage
        binding.titleBar.isGone = usingModernRss
        binding.topBar.isVisible = usingModernRss
        binding.topBar.showTags(false)
        binding.rssFragmentContainer.isGone = true
        binding.rssWebContainer.isGone = true
        binding.recyclerView.isGone = usingModernRss
        binding.pbRssLoading.gone()
        binding.tvEmptyMsg.gone()
        if (usingModernRss) {
            initModernRssView()
            observeRssSources()
        } else {
            initClassicRecycler()
            observeClassicRssSources()
            ViewCompat.requestApplyInsets(binding.titleBar)
        }
        activity?.invalidateOptionsMenu()
    }

    /**
     * 经典订阅页「分组」菜单：ModernActionPopup 渲染（与书架 / 发现页同一实现与同一套
     * 行样式——半透明行底 + 描边 + 玻璃域判定）。
     *
     * ## 为什么弃用平台子菜单（与发现页同源的遗留点）
     *
     * 旧实现把分组写进 `menu_group` 的 `SubMenu` 由平台渲染，行本身没有底色块与描边；
     * QA 回归确认这正是用户「部分页面右上角菜单选项无背景色框」反馈里的另外几个页面。
     * 点击行为与旧子菜单逐值一致：`group:${title}` 交给 searchView（setQuery 带提交，
     * 与旧路径同一条查询链）。
     */
    private fun showGroupsMenu() {
        if (usingModernRss) return
        if (groups.isEmpty()) return
        // 锚点按菜单项 id 精确匹配：本页工具栏有 5 个动作项，不能按 touchables 顺序猜
        val anchor = ModernActionPopup.findToolbarItemAnchor(
            binding.titleBar.toolbar, R.id.menu_group
        ) ?: binding.titleBar.toolbar
        val actions = groups.map { group ->
            ModernActionPopup.Action(title = group) {
                searchView.setQuery("group:$group", true)
            }
        }
        groupsMenuPopup = ModernActionPopup.show(
            anchor,
            actions,
            groupsMenuPopup
        )
    }

    private fun initSearchView() {
        // 经典布局的搜索栏在透明 TitleBar 内容区里，背后是主题壁纸
        searchView.applyGlassDomain(GlassSamplingDomain.WALLPAPER)
        searchView.applyTint(primaryTextColor)
        searchView.isSubmitButtonEnabled = true
        searchView.queryHint = getString(R.string.rss)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false

            override fun onQueryTextChange(newText: String?): Boolean {
                if (usingModernRss) {
                    observeRssSources(newText)
                } else {
                    observeClassicRssSources(newText)
                }
                return false
            }
        })
    }

    private fun initClassicRecycler() {
        // 经典布局顶栏在列表上方、背后没有内容；从现代布局切过来时顶栏整体 GONE，
        // 这里显式解绑玻璃层，避免它继续挂在 GONE 子树里持有采样源。
        binding.topBar.setBackdropBlur(null)
        binding.recyclerView.gone()
        classicColumns = AppConfig.rssSourceLayout.coerceIn(1, 3)
        binding.swipeRefreshLayout.isEnabled = false
        val host = binding.flRssContent
        val view = classicView ?: ComposeView(requireContext()).also { created ->
            created.setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            created.setContent {
                LegadoComposeTheme {
                    RssClassicScreen(
                        sources = classicSources,
                        columns = classicColumns,
                        refreshing = classicRefreshing,
                        emptyVisible = classicEmpty,
                        scrollToTopSignal = classicScrollSignal,
                        fragment = this@RssFragment,
                        lifecycle = viewLifecycleOwner.lifecycle,
                        onRefresh = { observeClassicRssSources(currentSearchKey) },
                        onOpenSource = { openRss(it) },
                        onSourceMenu = ::showClassicSourceMenu
                    )
                }
            }
            host.addView(
                created,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            classicView = created
        }
        view.visible()
        observeClassicRssSources(currentSearchKey)
    }

    /** 经典宫格的源操作菜单（原来是 RssAdapter.CallBack 的点击项）。 */
    private fun showClassicSourceMenu(source: RssSource) {
        val actions = listOf(
            getString(R.string.edit) to { edit(source) },
            getString(R.string.selection_to_top) to { toTop(source) },
        ) + listOfNotNull(
            if (!source.loginUrl.isNullOrBlank()) {
                getString(R.string.login) to { login(source) }
            } else null,
            if (source.enabled) {
                getString(R.string.disable) to { disable(source) }
            } else null,
            getString(R.string.draw) to { del(source) }
        )
        showComposeActionListDialog(
            title = source.sourceName,
            labels = actions.map { it.first }
        ) { index ->
            actions.getOrNull(index)?.second?.invoke()
        }
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        // 「页面布局」设置页改了订阅列数后，这里按新值重排，避免切回来仍是旧列数
        observeEvent<String>(EventBus.UP_PAGE_LAYOUT) {
            if (!isAdded || view == null) return@observeEvent
            applyRssSourceLayout()
        }
    }

    private fun applyRssSourceLayout(force: Boolean = false) {
        val columns = AppConfig.rssSourceLayout.coerceIn(1, 3)
        if (!force && appliedRssSourceLayout == columns) return
        appliedRssSourceLayout = columns
        classicColumns = columns
        classicView?.visible()
    }

    /**
     * 玻璃档位 / 强度 / 描边等设置改完返回订阅页时重绑卡片背景。
     *
     * 卡片 drawable 在 `RssAdapter.convert` 里按当时的配置创建，设置页是独立 Activity，
     * 返回时 RecyclerView 不会自己重绑；与发现页同一条兜底：重绑签名变了就整表重绑一次。
     *
     * 签名必须用 [wallpaperGlassSignature]（观感 + 壁纸此刻是否可用），不能用
     * `GlassSurface.configSignature`：后者不含背景图开关，关背景图后签名不变 →
     * 不重绑 → 已挂载的订阅行停在玻璃上，要等被滚动复用才回退。
     */
    /**
     * 玻璃档位 / 强度 / 描边等设置改完返回订阅页时刷新一次。
     *
     * 迁到 Compose 后卡片材质由 `rememberAppManagementPalette()` 跟随配置重组，
     * 不再需要 `notifyDataSetChanged` 整表重绑，这里只保留签名记录：
     * 签名必须用 [wallpaperGlassSignature]（含壁纸可用性），否则关背景图后不重算。
     */
    private fun refreshRowGlassOnConfigChange() {
        val signature = wallpaperGlassSignature(requireContext())
        if (signature == lastRssGlassSignature) return
        lastRssGlassSignature = signature
    }

    private fun initModernRssView() {
        binding.topBar.setMode(io.legado.app.ui.widget.MainTopBarView.Mode.RSS)
        binding.topBar.titleText.applyUiTitleTypeface(requireContext())
        binding.topBar.applyStatusBarPadding(withInitialPadding = true)
        binding.topBar.doOnLayout {
            updateModernRssTopBarOverlay()
        }
        binding.swipeRefreshLayout.setColorSchemeColors(accentColor)
        updateModernRssTopBarOverlay()
        binding.swipeRefreshLayout.setOnChildScrollUpCallback { _, _ ->
            currentRssScrollTarget()?.canScrollVertically(-1) == true
        }
        binding.topBar.removeOnLayoutChangeListener(modernRssLayoutChangeListener)
        binding.topBar.addOnLayoutChangeListener(modernRssLayoutChangeListener)
        binding.topBar.post(::updateRssSourceNameWidth)
        binding.swipeRefreshLayout.setOnRefreshListener {
            refreshCurrentRssContent()
        }
        binding.topBar.moreButton.setOnClickListener {
            showModernRssMoreMenu()
        }
        binding.topBar.titleSelect.setOnClickListener {
            showSourceSelector()
        }
        binding.topBar.primaryBar.setOnTagClickListener { index ->
            val source = rssSources.getOrNull(index) ?: return@setOnTagClickListener
            if (source.canRenderInModernPage()) {
                selectSource(source, reload = true)
            } else {
                openRssLegacy(source)
            }
        }
        binding.topBar.searchEntry.setOnClickListener {
            openRssSearch()
        }
        binding.topBar.loginButton.setOnClickListener {
            selectedRssSource?.let(::openRssLogin)
        }
        binding.topBar.starButton.setOnClickListener {
            favoriteCurrentSource()
        }
        binding.topBar.starButton.setOnLongClickListener {
            startActivity<RssFavoritesActivity>()
            true
        }
        binding.topBar.shareButton.setOnClickListener {
            selectedRssSource?.sourceUrl?.let { url ->
                context?.share(url)
            } ?: toastOnUi(R.string.null_url)
        }
        // 未进入具体源前先隐藏收藏/分享，待 selectSource 选中源后再显示
        binding.topBar.shareButton.isVisible = false
        binding.topBar.starButton.isVisible = false
        binding.topBar.refreshButton.setOnClickListener {
            refreshCurrentRssContent(forceWebRefresh = true)
        }
        binding.topBar.searchButton.setOnClickListener {
            openRssSearch()
        }
        binding.topBar.tagsBar.setOnTagClickListener { index ->
            val targetIndex = validRssSortIndex(index) ?: return@setOnTagClickListener
            if (targetIndex == selectedTagIndex) return@setOnTagClickListener
            selectedTagIndex = targetIndex
            binding.topBar.tagsBar.setSelectedIndex(targetIndex)
            renderCurrentSort()
        }
        binding.topBar.setOnHeightChangedListener {
            updateModernRssTopBarOverlay()
        }
    }

    /**
     * 现代模式下的「更多」菜单。
     *
     * 现代模式没有传统 optionsMenu（经典模式的菜单项在现代模式下全部隐藏），
     * 导致「订阅源管理」「我的收藏」这些入口在默认界面里找不到——收藏甚至只藏在
     * 长按星标里。这里补一个显式入口，并给出回到经典布局的退路。
     */
    private fun showModernRssMoreMenu() {
        // 标签与动作绑在一起分发，避免按索引对位时插入条件项后错位
        val items = mutableListOf<Pair<String, () -> Unit>>(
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

    /**
     * 切换当前源的文章排版样式（5 种循环）。
     *
     * 内嵌的文章列表读的是本 Fragment 的 RssSortViewModel（与经典模式同一套
     * articleStyle 数据源），重建内嵌 Fragment 即生效。
     */
    private fun switchArticleStyle() {
        val source = selectedRssSource ?: return
        val next = (source.articleStyle + 1) % 5
        val updated = source.copy(articleStyle = next)
        selectedRssSource = updated
        sortHostViewModel.rssSource = updated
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
        val topSpace = binding.topBar.height
        rssTopOverlaySpace = topSpace
        binding.recyclerView.clipToPadding = true
        binding.recyclerView.setPadding(
            binding.recyclerView.paddingLeft,
            topSpace,
            binding.recyclerView.paddingRight,
            binding.recyclerView.paddingBottom
        )
        rssWebView?.let { webView ->
            applyModernRssWebViewTopSpace(webView)
        }
        if (rssFeedView != null) {
            updateRssFeedPadding()
        }
        binding.swipeRefreshLayout.setProgressViewOffset(
            true,
            (topSpace - 28.dpToPx()).coerceAtLeast(0),
            topSpace + 56.dpToPx()
        )
        // 订阅页顶栏与书架 / 发现页同一条液态管线：采样源只能取 top_bar 的兄弟子树
        // fl_rss_content（两者同在 SwipeRefreshLayout 内的 FrameLayout 下）。传祖先
        // （swipe_refresh_layout 等）会 RenderNode 重入录制 → hwui abort（1.25.8 同类），
        // setBackdropBlur 内还有同一份守卫兜底。
        // Web 渲染模式下正文由 WebView 独立绘制、录不进父容器，视为无源保持实底。
        binding.topBar.setBackdropBlur(
            if (shouldEnableTopBarBackdrop(
                    overlayContent = binding.topBar.isOverlayMode(),
                    sdkInt = Build.VERSION.SDK_INT,
                    sourceAvailable = !binding.rssWebContainer.isVisible
                )
            ) {
                binding.flRssContent
            } else {
                null
            }
        )
        binding.topBar.bringToFront()
    }

    private fun scheduleModernRssTopBarOverlayUpdate() {
        if (!usingModernRss || view == null) return
        binding.topBar.post {
            updateModernRssTopBarOverlay()
        }
    }

    private fun updateRssSourceNameWidth() {
        val rowWidth = binding.topBar.width
        if (rowWidth <= 0) return
        val actionsWidth = listOf(
            binding.topBar.searchButton,
            binding.topBar.starButton,
            binding.topBar.refreshButton,
            binding.topBar.loginButton
        ).filter { it.isVisible }.sumOf { it.measuredWidth.takeIf { width -> width > 0 } ?: it.layoutParams.width }
        val spacing = 36.dpToPx()
        val maxWidth = (rowWidth - actionsWidth - spacing).coerceIn(96.dpToPx(), 190.dpToPx())
        binding.topBar.titleText.maxWidth = maxWidth
    }

    private fun currentRssScrollTarget(): View? {
        return when {
            usingModernRss && binding.rssWebContainer.isVisible -> rssWebView
            else -> binding.recyclerView
        }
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
                // 分组列表由 showGroupsMenu() 在点击时即时读取，
                // 这里不再需要同步任何平台子菜单（已移除）。
            }
        }
    }

    private fun observeClassicRssSources(searchKey: String? = currentSearchKey) {
        currentSearchKey = searchKey
        rssFlowJob?.cancel()
        rssFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> appDb.rssSourceDao.flowEnabled()
                searchKey.startsWith("group:") -> appDb.rssSourceDao.flowEnabledByGroup(searchKey.substringAfter("group:"))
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
                classicView?.visible()
            }
        }
    }

    private fun observeRssSources(searchKey: String? = currentSearchKey) {
        currentSearchKey = searchKey
        rssFlowJob?.cancel()
        rssFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> appDb.rssSourceDao.flowEnabled()
                searchKey.startsWith("group:") -> appDb.rssSourceDao.flowEnabledByGroup(searchKey.substringAfter("group:"))
                else -> appDb.rssSourceDao.flowEnabled(searchKey)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).conflate().catch {
                AppLog.put("订阅页面更新数据出错\n${it.localizedMessage}", it)
            }.flowOn(IO).collect { sources ->
                binding.swipeRefreshLayout.isRefreshing = false
                rssSources.clear()
                rssSources.addAll(sources)
                renderRssSourceSelector()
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

    private fun selectSource(source: RssSource, reload: Boolean) {
        val changed = selectedRssSource?.sourceUrl != source.sourceUrl
        selectedRssSource = source
        AppConfig.modernRssSourceUrl = source.sourceUrl
        val hasSearch = !source.searchUrl.isNullOrBlank()
        binding.topBar.setSearchEntryVisible(hasSearch)
        binding.topBar.setTitle(if (binding.topBar.isRegularStyle() && hasSearch) getString(R.string.rss) else source.sourceName)
        binding.topBar.setSearchHint(source.sourceName)
        binding.topBar.loginButton.isVisible = !source.loginUrl.isNullOrBlank()
        binding.topBar.searchButton.isVisible = hasSearch && !binding.topBar.isRegularStyle()
        binding.topBar.searchEntry.isEnabled = hasSearch
        binding.topBar.searchEntry.alpha = if (hasSearch) 1f else 0.58f
        binding.topBar.refreshButton.isVisible = source.ruleArticles.isNullOrBlank()
        binding.topBar.starButton.isVisible = true
        binding.topBar.shareButton.isVisible = true
        updateStarButtonIcon()
        renderRssSourceSelector()
        binding.topBar.post(::updateRssSourceNameWidth)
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
        if (binding.swipeRefreshLayout.isRefreshing) {
            binding.pbRssLoading.gone()
        } else {
            binding.pbRssLoading.visible()
        }
        if (!source.canRenderInModernPage()) {
            binding.pbRssLoading.gone()
            renderEmptyState()
            return
        }
        binding.tvEmptyMsg.gone()
        sortHostViewModel.url = source.sourceUrl
        sortHostViewModel.rssSource = source
        sortHostViewModel.sourceName = source.sourceName
        sortHostViewModel.searchKey = null

        if (source.ruleArticles.isNullOrBlank()) {
            currentSorts.clear()
            binding.topBar.showTags(false)
            scheduleModernRssTopBarOverlayUpdate()
            renderWebSource(source)
            return
        }

        val sorts = kotlin.runCatching { source.sortUrls() }
            .getOrElse {
                AppLog.put("订阅页面加载分类失败\n${it.localizedMessage}", it)
                listOf(Pair("", source.sourceUrl))
            }.ifEmpty {
                listOf(Pair("", source.sourceUrl))
            }
        currentSorts.clear()
        currentSorts.addAll(sorts.filter { it.first.isNotBlank() }.ifEmpty { sorts })
        selectedTagIndex = validRssSortIndex(selectedTagIndex) ?: currentSorts.indexOfFirst { it.second.isNotBlank() }
            .takeIf { it >= 0 }
            ?: 0
        val visibleTags = currentSorts.filter { it.first.isNotBlank() }
        if (visibleTags.size > 1 || (currentSorts.size == 1 && currentSorts.first().first.isNotBlank())) {
            binding.topBar.showTags(true)
            binding.topBar.tagsBar.submitItems(
                currentSorts.map {
                    io.legado.app.ui.widget.RoundedTagBarView.Item(
                        it.first,
                        if (it.second.isBlank()) 0.55f else 1f
                    )
                },
                selectedTagIndex.coerceIn(0, currentSorts.lastIndex)
            )
        } else {
            binding.topBar.showTags(false)
        }
        scheduleModernRssTopBarOverlayUpdate()
        renderCurrentSort()
    }

    private fun renderCurrentSort() {
        val source = selectedRssSource ?: return
        if (currentSorts.isEmpty()) {
            binding.pbRssLoading.gone()
            renderEmptyState()
            return
        }
        // 下拉刷新交给 RssArticleFeedPane 内置 PullToRefreshBox，关闭外层 SwipeRefreshLayout 避免向下滚动时上滑误触发刷新
        binding.swipeRefreshLayout.isRefreshing = false
        binding.swipeRefreshLayout.isEnabled = false
        selectedTagIndex = selectedTagIndex.coerceIn(0, currentSorts.lastIndex)
        selectedTagIndex = validRssSortIndex(selectedTagIndex) ?: return
        binding.topBar.tagsBar.setSelectedIndex(selectedTagIndex, smooth = false)
        val sort = currentSorts[selectedTagIndex]
        binding.recyclerView.gone()
        binding.rssWebContainer.gone()
        binding.rssFragmentContainer.visible()
        binding.pbRssLoading.gone()
        feedSource = source
        feedSort = sort
        mountRssFeedPane()
        scheduleModernRssTopBarOverlayUpdate()
    }

    /**
     * 把文章流面板挂进 `rss_fragment_container`。
     *
     * 原实现用子 Fragment（RssArticlesFragment + 7 个 Adapter + 8 个 item 布局），
     * 这里直接复用 RssSortScreen 的 RssArticleFeedPane —— 它已是 internal，
     * 同模块可见，不需要搬文件即可在独立分类页与本页之间共享同一套卡片渲染。
     */
    private fun mountRssFeedPane() {
        if (view == null) return
        if (rssFeedView == null) {
            val created = ComposeView(requireContext()).apply {
                setViewCompositionStrategy(
                    ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
                )
                setContent {
                    LegadoComposeTheme {
                        val source = feedSource
                        val sort = feedSort
                        if (source != null && sort != null) {
                            RssArticleFeedPane(
                                source = source,
                                sortName = sort.first,
                                sortUrl = sort.second,
                                searchKey = null,
                                articleStyle = source.articleStyle,
                                isActivePage = true,
                                refreshSignal = feedRefreshSignal,
                                palette = rememberAppManagementPalette(),
                                onOpenArticle = { article ->
                                    ReadRss.readRss(this@RssFragment, article, source)
                                },
                                modifier = Modifier.fillMaxSize(),
                                topContentPadding = feedTopPadding,
                                bottomContentPadding = feedBottomPadding,
                                scrollToTopSignal = feedScrollSignal
                            )
                        }
                    }
                }
            }
            binding.rssFragmentContainer.addView(
                created,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            rssFeedView = created
        }
        updateRssFeedPadding()
    }

    /** 文章流不吃 SwipeRefreshLayout 的容器 padding，留白要交给面板自己的 contentPadding。 */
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
        binding.swipeRefreshLayout.isRefreshing = false
        binding.swipeRefreshLayout.isEnabled = false
        binding.recyclerView.gone()
        binding.rssFragmentContainer.gone()
        binding.rssWebContainer.visible()
        val webView = rssWebView ?: WebView(requireContext()).also { created ->
            created.layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
            created.overScrollMode = View.OVER_SCROLL_NEVER
            created.settings.javaScriptEnabled = true
            created.settings.domStorageEnabled = true
            created.settings.cacheMode = WebSettings.LOAD_DEFAULT
            created.settings.loadsImagesAutomatically = true
            created.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            created.webViewClient = WebViewClient()
            created.webChromeClient = WebChromeClient()
            binding.rssWebContainer.addView(created)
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
            if (currentVersion != webSourceVersion || selectedRssSource?.sourceUrl != source.sourceUrl) {
                return@launchRssWithHtml
            }
            binding.pbRssLoading.gone()
            binding.swipeRefreshLayout.isRefreshing = false
            lastRenderedWebSourceUrl = source.sourceUrl
            rssWebView?.loadUrl(source.sourceUrl)
        }) { html ->
            if (view == null || !isAdded || rssWebView == null) {
                return@launchRssWithHtml
            }
            if (currentVersion != webSourceVersion || selectedRssSource?.sourceUrl != source.sourceUrl) {
                return@launchRssWithHtml
            }
            binding.pbRssLoading.gone()
            binding.swipeRefreshLayout.isRefreshing = false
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
            observeClassicRssSources(searchView.query?.toString())
            return
        }
        selectedRssSource?.let { source ->
            if (source.ruleArticles.isNullOrBlank()) {
                if (forceWebRefresh) {
                    lastRenderedWebSourceUrl = null
                }
                renderWebSource(source)
            } else {
                if (binding.rssFragmentContainer.isVisible && rssFeedView != null) {
                    feedRefreshSignal += 1
                    binding.swipeRefreshLayout.isRefreshing = false
                } else {
                    viewLifecycleOwner.lifecycleScope.launch {
                        presentSource(source)
                        binding.swipeRefreshLayout.isRefreshing = false
                    }
                }
            }
        } ?: run {
            binding.swipeRefreshLayout.isRefreshing = false
        }
    }

    private fun renderEmptyState() {
        selectedRssSource = null
        currentSorts.clear()
        binding.topBar.setTitle(getString(R.string.rss))
        binding.topBar.setSearchHint(getString(R.string.rss_search_hint))
        binding.topBar.setSearchEntryVisible(false)
        renderRssSourceSelector()
        binding.topBar.loginButton.gone()
        binding.topBar.searchButton.gone()
        binding.topBar.refreshButton.gone()
        binding.topBar.starButton.isVisible = false
        binding.topBar.shareButton.isVisible = false
        binding.swipeRefreshLayout.isEnabled = true
        binding.topBar.showTags(false)
        binding.recyclerView.gone()
        binding.rssFragmentContainer.gone()
        binding.rssWebContainer.gone()
        binding.pbRssLoading.gone()
        binding.tvEmptyMsg.visible()
        // 容器全部收起后采样源状态已变（例如从 Web 渲染退回空态），重算顶栏玻璃
        scheduleModernRssTopBarOverlayUpdate()
    }

    private fun applyWebContainerBottomPadding() {
        val initialPadding = binding.rssWebContainer.paddingBottom
        val webBottomSpace =
            resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding) +
                resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height) +
                5.dpToPx()
        binding.rssWebContainer.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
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
            searchTexts = {
                listOfNotNull(it.sourceName, it.sourceUrl, it.sourceGroup)
            },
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
        binding.topBar.setPrimaryItems(
            rssSources.map { RoundedTagBarView.Item(it.sourceName) },
            rssSources.indexOfFirst { it.sourceUrl == selectedRssSource?.sourceUrl }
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

    private fun RssSource.canRenderInModernPage(): Boolean {
        return !singleUrl
    }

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
            onPositive = {
                viewModel.del(rssSource)
            }
        )
    }

    private fun disable(rssSource: RssSource) {
        viewModel.disable(rssSource)
    }

    /**
     * 现代 RSS 模式下收藏/取消收藏当前浏览的订阅源
     */
    private fun favoriteCurrentSource() {
        val source = selectedRssSource ?: return
        val ctx = context ?: return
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
            launch(Dispatchers.Main) {
                binding.topBar.starButton.setImageResource(
                    if (added) R.drawable.ic_star else R.drawable.ic_star_border
                )
                ctx.toastOnUi(if (added) R.string.in_favorites else R.string.out_favorites)
            }
        }
    }

    /** 按收藏库状态刷新收藏按钮图标 */
    private fun updateStarButtonIcon() {
        val source = selectedRssSource ?: return
        val sourceUrl = source.sourceUrl
        viewLifecycleOwner.lifecycleScope.launch(IO) {
            val starred = appDb.rssStarDao.get(sourceUrl, sourceUrl) != null
            launch(Dispatchers.Main) {
                if (selectedRssSource?.sourceUrl == sourceUrl) {
                    binding.topBar.starButton.setImageResource(
                        if (starred) R.drawable.ic_star else R.drawable.ic_star_border
                    )
                }
            }
        }
    }

    fun gotoTop() {
        if (binding.rssFragmentContainer.isVisible && rssFeedView != null) {
            // Compose 网格/列表的滚动状态归面板所有，用信号让它自己回到顶部
            feedScrollSignal += 1
            return
        }
        if (!usingModernRss && classicView != null) {
            classicScrollSignal += 1
            return
        }
        val target = when {
            binding.rssWebContainer.isVisible -> rssWebView
            else -> binding.recyclerView
        }
        when (target) {
            is WebView -> target.scrollTo(0, 0)
            is androidx.recyclerview.widget.RecyclerView -> target.scrollToPosition(0)
            else -> Unit
        }
    }
}
