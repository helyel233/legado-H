package io.legado.app.ui.main.homepage

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.databinding.FragmentHomepageBinding
import io.legado.app.databinding.ItemHomepageSourcePageBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.book.SearchBookOpenHelper
import io.legado.app.ui.book.explore.ExploreShowActivity
import io.legado.app.ui.glass.applyWallpaperGlassBackground
import io.legado.app.ui.rss.article.RssSortActivity
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.applyMainBottomBarPadding
import io.legado.app.utils.dpToPx
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 聚合主页 Fragment：以模块为单位聚合展示多个书源/订阅源的发现内容。
 * 数据由 [HomepageViewModel] 提供，界面遵循本项目主题语义（UiCorner/ThemeStore UI 组）。
 * 支持两种布局：混合列表（所有模块单列表）与分源Tab（按集分页，Tab 切换）。
 */
class HomepageFragment : VMBaseFragment<HomepageViewModel>(R.layout.fragment_homepage),
    HomepageAdapter.CallBack {

    public override val viewModel by viewModels<HomepageViewModel>()

    private val binding by viewBinding(FragmentHomepageBinding::bind)

    private val adapter by lazy { HomepageAdapter(requireContext(), this) }

    /** 分源Tab 模式：页与 Tab 数据 */
    private val sourcePagerAdapter = SourcePagerAdapter()
    private var tabSets = listOf<HomepageSourceManageUi>()
    private var currentTabIndex = 0
    private var tabMediator: TabLayoutMediator? = null

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        binding.run {
            setSupportToolbar(titleBar.toolbar)
            swipeRefreshLayout.setColorSchemeColors(accentColor)
            swipeRefreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
            swipeRefreshLayout.setOnChildScrollUpCallback { _, _ ->
                rvModules.canScrollVertically(-1)
            }
            swipeRefreshLayout.setOnRefreshListener {
                viewModel.onRefresh()
            }
            rvModules.layoutManager = LinearLayoutManager(requireContext())
            rvModules.setEdgeEffectColor(accentColor)
            rvModules.applyMainBottomBarPadding()
            rvModules.adapter = adapter
            rvModules.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int) {
                    viewModel.updateVisibleModuleIds(adapter.visibleModuleIds(recyclerView))
                }
            })

            tabSource.setSelectedTabIndicatorColor(accentColor)
            tabSource.setSelectedTabIndicatorHeight(2.dpToPx())
            tabSource.setTabTextColors(secondaryTextColor, accentColor)
            applySourceTabGlass()

            tvAutoSetup.setTextColor(accentColor)
            tvAutoSetup.setOnClickListener {
                if (viewModel.isAutoAssembling()) {
                    viewModel.cancelAutoAssembleStarterHomepage()
                    return@setOnClickListener
                }
                tvAutoSetup.setText(R.string.homepage_auto_setup_running)
                viewModel.autoAssembleStarterHomepage { result ->
                    if (!isAdded) return@autoAssembleStarterHomepage
                    tvAutoSetup.setText(R.string.homepage_auto_setup)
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
            tvOpenManage.setOnClickListener { showManageSheet() }

            viewPagerSource.adapter = sourcePagerAdapter
            viewPagerSource.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    currentTabIndex = position
                    notifyCurrentTab()
                }
            })

            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.uiState.collect { state ->
                    upLayoutMode(state.layoutMode == 1)
                    if (state.layoutMode == 1) {
                        upSourceTabs(state)
                    } else {
                        adapter.submitModules(state.modules)
                        rvModules.post {
                            if (isAdded && view != null) {
                                viewModel.updateVisibleModuleIds(adapter.visibleModuleIds(rvModules))
                            }
                        }
                        llEmpty.isVisible = state.modules.isEmpty() && !state.isRefreshing
                        swipeRefreshLayout.isRefreshing = state.isRefreshing
                    }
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
    }

    /** 切换布局模式：0 = 混合列表，1 = 分源Tab */
    private fun upLayoutMode(tabMode: Boolean) {
        if (binding.llSourceTabRoot.isVisible == tabMode) return
        binding.llSourceTabRoot.isVisible = tabMode
        binding.swipeRefreshLayout.isVisible = !tabMode
        supportToolbar?.menu?.findItem(R.id.menu_preload)?.let { item ->
            item.isVisible = tabMode
            item.isChecked = viewModel.uiState.value.preloadMode == 1
        }
    }

    /**
     * 刷新分源Tab 数据：页列表、Tab 行与空态。
     * 仅显示已选中且含模块的集；页按 setUrl 对齐复用，保持各页滚动位置与内嵌适配器。
     */
    private fun upSourceTabs(state: HomepageUiState) {
        val sets = state.visibleSets
        val urlsChanged = sets.map { it.sourceUrl } != tabSets.map { it.sourceUrl }
        sourcePagerAdapter.submitSets(sets)
        sourcePagerAdapter.submitModules(state.modules)
        sourcePagerAdapter.setRefreshing(state.isRefreshing)
        tabSets = sets
        if (currentTabIndex >= sets.size) currentTabIndex = 0
        binding.llEmpty.isVisible = sets.isEmpty() && !state.isRefreshing
        binding.tabSource.isVisible = sets.isNotEmpty()
        binding.viewPagerSource.isVisible = sets.isNotEmpty()
        if (urlsChanged) {
            upTabMediator()
        } else {
            sets.forEachIndexed { index, set ->
                binding.tabSource.getTabAt(index)?.text = set.sourceName
            }
        }
        notifyCurrentTab()
    }

    private fun upTabMediator() {
        binding.tabSource.removeAllTabs()
        tabMediator?.detach()
        if (tabSets.isEmpty()) return
        binding.viewPagerSource.post {
            if (isAdded && currentTabIndex < tabSets.size) {
                binding.viewPagerSource.setCurrentItem(currentTabIndex, false)
            }
        }
        tabMediator = TabLayoutMediator(
            binding.tabSource, binding.viewPagerSource
        ) { tab, position ->
            tab.text = tabSets.getOrNull(position)?.sourceName
        }.also { it.attach() }
    }

    /** 页面选中后把当前 Tab 索引与集列表回传 ViewModel，驱动按需加载 */
    private fun notifyCurrentTab() {
        if (binding.llSourceTabRoot.isVisible) {
            viewModel.updateCurrentTab(currentTabIndex, tabSets.map { it.sourceUrl })
        }
    }

    override fun onResume() {
        super.onResume()
        // 兜底重读：UP_PAGE_LAYOUT 事件为主通道，这里保证漏订阅/进程切换后切回首页仍按最新布局
        if (viewModel.uiState.value.layoutMode != AppConfig.homepageLayoutMode) {
            viewModel.setLayoutMode(AppConfig.homepageLayoutMode)
        }
        // 设置里改玻璃档 / 关背景图后返回首页：模块 holder 与分源 Tab 的页卡都常驻窗口
        // （不重建、不重绑数据、也不产生 attach 事件），必须按签名把当前已显示的卡面
        // 重铺一遍，否则 solid 档仍停在玻璃上。签名未变时零开销。
        if (isAdded && view != null) {
            adapter.refreshVisibleCardSurfaces(binding.rvModules)
            sourcePagerAdapter.refreshCardSurfaces()
            applySourceTabGlass()
        }
    }

    /**
     * 分源书源 Tab 与排行榜卡走同一条壁纸域管线：此前 TabLayout 没有任何背景，
     * 在壁纸页上表现为「书源行纯透明、下面的榜单卡却是实底/玻璃」，观感割裂。
     * 回退面沿用 12dp 主题卡 drawable，与首页其他小卡一致。
     */
    private fun applySourceTabGlass() {
        binding.tabSource.applyWallpaperGlassBackground(
            cornerRadiusPx = 12.dpToPx().toFloat()
        ) {
            ContextCompat.getDrawable(requireContext(), R.drawable.bg_homepage_card_12)
        }
    }

    override fun onCompatCreateOptionsMenu(menu: android.view.Menu) {
        super.onCompatCreateOptionsMenu(menu)
        menuInflater.inflate(R.menu.menu_homepage, menu)
    }

    override fun onCompatOptionsItemSelected(item: android.view.MenuItem) {
        super.onCompatOptionsItemSelected(item)
        when (item.itemId) {
            R.id.menu_manage -> showManageSheet()
            R.id.menu_refresh -> viewModel.onRefresh()
            R.id.menu_switch_layout -> showSwitchLayoutMenu()
            R.id.menu_preload -> {
                val newMode = if (AppConfig.homepagePreload == 1) 0 else 1
                viewModel.setPreloadMode(newMode)
                item.isChecked = newMode == 1
            }
        }
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        // 「页面布局」设置页改了首页布局后，借 ViewModel 的 configVersion 重发 uiState，
        // 让 upLayoutMode() 按新值切换混合列表 / 分源Tab
        observeEvent<String>(EventBus.UP_PAGE_LAYOUT) {
            if (!isAdded || view == null) return@observeEvent
            viewModel.setLayoutMode(AppConfig.homepageLayoutMode)
        }
    }

    private fun showSwitchLayoutMenu() {
        val current = AppConfig.homepageLayoutMode
        val options = listOf(
            getString(R.string.homepage_layout_mixed),
            getString(R.string.homepage_layout_source_tab)
        )
        showComposeChoiceListDialog(
            title = getString(R.string.homepage_switch_layout),
            labels = options,
            selectedIndex = current
        ) { index ->
            if (index != current) {
                viewModel.setLayoutMode(index)
            }
        }
    }

    fun gotoTop() {
        if (binding.llSourceTabRoot.isVisible) {
            sourcePagerAdapter.getPage(currentTabIndex)?.scrollToTop()
        } else {
            binding.rvModules.smoothScrollToPosition(0)
        }
    }

    private fun showManageSheet() {
        HomepageModuleManageSheet().show(childFragmentManager, "homepageManage")
    }

    override fun onBookClick(book: SearchBook) {
        viewModel.onBookClick(book)
        SearchBookOpenHelper.open(requireContext(), book, false)
    }

    override fun onBookLongClick(book: SearchBook) {
        showComposeChoiceListDialog(
            title = book.name,
            labels = listOf(getString(R.string.homepage_add_to_shelf), getString(R.string.homepage_view_info))
        ) { index ->
            when (index) {
                0 -> viewModel.onAddToShelf(book)
                1 -> onBookClick(book)
            }
        }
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

    /** 集内模块过滤：集 URL 与模块 customSetId 的对应——源集 URL 即 ID，自定义集需去掉 custom:// 前缀 */
    private fun modulesOfSet(
        setUrl: String,
        modules: List<HomepageModuleUi>
    ): List<HomepageModuleUi> {
        val setId = if (HomepageViewModel.isCustomSetUrl(setUrl)) {
            HomepageViewModel.customSetIdFromUrl(setUrl)
        } else {
            setUrl
        }
        return modules.filter { it.customSetId == setId }
    }

    /** 分源Tab 模式的页适配器：每页一个集的模块列表，页按集 URL 对齐复用 */
    private inner class SourcePagerAdapter :
        androidx.recyclerview.widget.RecyclerView.Adapter<SourcePageHolder>() {

        private val pages = mutableListOf<SourcePage>()
        var lastModules = listOf<HomepageModuleUi>()
            private set

        fun submitSets(newSets: List<HomepageSourceManageUi>) {
            val oldUrls = pages.map { it.setUrl }
            val newUrls = newSets.map { it.sourceUrl }
            if (oldUrls == newUrls) {
                pages.forEach { page ->
                    page.setUi = newSets.find { it.sourceUrl == page.setUrl } ?: page.setUi
                }
                return
            }
            val retained = pages.associateBy { it.setUrl }
            pages.clear()
            newSets.forEach { set ->
                pages.add(retained[set.sourceUrl] ?: SourcePage(set))
            }
            notifyDataSetChanged()
        }

        fun submitModules(modules: List<HomepageModuleUi>) {
            lastModules = modules
            pages.forEach { page ->
                page.adapter.submitModules(modulesOfSet(page.setUrl, modules))
            }
        }

        fun setRefreshing(refreshing: Boolean) {
            pages.forEach { page ->
                page.attachedBinding?.root?.isRefreshing = refreshing
            }
        }

        fun getPage(index: Int): SourcePage? = pages.getOrNull(index)

        /**
         * 改档 / 关背景图后重铺每页已显示模块的卡面。
         *
         * 分源 Tab 模式下页由 ViewPager2 常驻（`offscreenPageLimit = 1`），返回首页时
         * 不重建也不产生 attach 事件，所以由宿主在 `onResume` 主动推一次。
         * 签名未变时零开销，不重绑数据。
         */
        fun refreshCardSurfaces() {
            pages.forEach { page -> page.refreshCardSurfaces() }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SourcePageHolder {
            val pageBinding = ItemHomepageSourcePageBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return SourcePageHolder(pageBinding)
        }

        override fun onBindViewHolder(holder: SourcePageHolder, position: Int) {
            pages.getOrNull(position)?.attach(holder.binding, this@HomepageFragment)
        }

        override fun onViewRecycled(holder: SourcePageHolder) {
            pages.forEach { page ->
                if (page.attachedBinding === holder.binding) page.detach()
            }
        }

        override fun getItemCount(): Int = pages.size
    }

    /** 分源Tab 的单页：所属集、内嵌模块适配器与当前持有的视图绑定 */
    private inner class SourcePage(var setUi: HomepageSourceManageUi?) {
        val setUrl: String get() = setUi?.sourceUrl ?: ""
        val adapter by lazy { HomepageAdapter(requireContext(), this@HomepageFragment) }
        var attachedBinding: ItemHomepageSourcePageBinding? = null
            private set

        fun attach(
            binding: ItemHomepageSourcePageBinding,
            fragment: HomepageFragment
        ) {
            attachedBinding = binding
            binding.rvPage.layoutManager = LinearLayoutManager(requireContext())
            binding.rvPage.setEdgeEffectColor(accentColor)
            binding.rvPage.applyMainBottomBarPadding()
            binding.rvPage.adapter = adapter
            binding.root.setColorSchemeColors(accentColor)
            binding.root.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
            binding.root.setOnChildScrollUpCallback { _, _ ->
                binding.rvPage.canScrollVertically(-1)
            }
            binding.root.setOnRefreshListener {
                fragment.viewModel.onRefresh(setUrl.ifBlank { null })
            }
            binding.root.isRefreshing = fragment.viewModel.uiState.value.isRefreshing
        }

        fun detach() {
            attachedBinding = null
        }

        /** 重铺本页已显示模块的卡面；页未附着时为 no-op。 */
        fun refreshCardSurfaces() {
            attachedBinding?.rvPage?.let { recyclerView ->
                adapter.refreshVisibleCardSurfaces(recyclerView)
            }
        }

        fun scrollToTop() {
            attachedBinding?.rvPage?.smoothScrollToPosition(0)
        }
    }

    class SourcePageHolder(val binding: ItemHomepageSourcePageBinding) :
        androidx.recyclerview.widget.RecyclerView.ViewHolder(binding.root)

}
