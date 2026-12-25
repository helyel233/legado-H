package io.legado.app.ui.main.homepage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.domain.model.HomepageModuleType
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.imageBgTextShadow
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.StringUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppStrokeTokens

private const val GRID_SPAN = 3
private const val GRID_INITIAL_MAX_ITEMS = 6
private const val RANK_INITIAL_COUNT = 5
private const val RANK_MAX_COUNT = 20
private const val GRID_RANK_ROWS_PER_PAGE = 5
private const val BUTTON_MAX_COLUMNS = 5

internal interface HomepageScreenCallbacks {
    fun onRefresh(targetSetUrl: String? = null)
    fun onVisibleModuleIdsChange(ids: Set<String>)
    fun onSelectSourceTab(tabIndex: Int, setUrls: List<String>)
    fun onAutoSetupClick()
    fun onOpenManageClick()
    fun onBookClick(book: SearchBook)
    fun onBookLongClick(book: SearchBook)
    fun onModuleHeaderClick(module: HomepageModuleUi, exploreUrl: String?)
    fun onKindClick(module: HomepageModuleUi, kind: ExploreKind)
    fun onRetry(module: HomepageModuleUi)
    fun onRetryRankingTab(module: HomepageModuleUi, tabIndex: Int)
    fun onLoadMore(module: HomepageModuleUi)
    fun onLoadMoreRankingTab(module: HomepageModuleUi, tabIndex: Int)
    fun onSelectRankingTab(module: HomepageModuleUi, index: Int)
    fun onModuleMoreClick(module: HomepageModuleUi)
    fun onRetryAllFailed(targetSetId: String?)
    fun onContinueReadingClick(book: Book)
    fun onSearchQueryChange(query: String)
    fun onGlobalSearchClick(query: String)
    fun onUndoHideModule(moduleId: String)
    fun onDismissUndoHideModule()
}

@Composable
internal fun HomepageScreen(
    uiState: HomepageUiState,
    autoSetupRunning: Boolean,
    gotoTopSignal: Int,
    surfaceRefreshEpoch: Int,
    callbacks: HomepageScreenCallbacks,
    searchBarVisible: Boolean = false,
    undoHiddenModule: Pair<String, String>? = null,
) {
    val context = LocalContext.current
    val palette = rememberHomepagePalette()
    val baseGlassSignature = rememberGlassConfigSignature()
    val glassSignature = remember(baseGlassSignature, surfaceRefreshEpoch) {
        "$baseGlassSignature#$surfaceRefreshEpoch"
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val extraBottom = remember(context) {
        (context.resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding) /
            context.resources.displayMetrics.density).dp
    }
    val bottomPadding = navBottom + extraBottom

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (searchBarVisible) {
                HomepageSearchFilterBar(
                    query = uiState.searchQuery,
                    onQueryChange = callbacks::onSearchQueryChange,
                    onGlobalSearch = { callbacks.onGlobalSearchClick(uiState.searchQuery) },
                    palette = palette,
                )
            }
            if (uiState.showContinueReading && uiState.recentBooks.isNotEmpty()) {
                HomepageContinueReadingStrip(
                    books = uiState.recentBooks,
                    palette = palette,
                    glassSignature = glassSignature,
                    onBookClick = callbacks::onContinueReadingClick,
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (uiState.layoutMode == 1) {
                    HomepageSourceTabContent(uiState, autoSetupRunning, gotoTopSignal, bottomPadding, palette, glassSignature, callbacks)
                } else {
                    HomepageMixedContent(uiState, autoSetupRunning, gotoTopSignal, bottomPadding, palette, glassSignature, callbacks)
                }
            }
        }
        if (undoHiddenModule != null) {
            LaunchedEffect(undoHiddenModule) { delay(4000); callbacks.onDismissUndoHideModule() }
            HomepageUndoBanner(
                message = stringResource(R.string.homepage_module_hidden, undoHiddenModule.second),
                palette = palette,
                onUndo = { callbacks.onUndoHideModule(undoHiddenModule.first) },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding + 12.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomepageMixedContent(
    uiState: HomepageUiState,
    autoSetupRunning: Boolean,
    gotoTopSignal: Int,
    bottomPadding: Dp,
    palette: HomepagePalette,
    glassSignature: String,
    callbacks: HomepageScreenCallbacks,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(gotoTopSignal) {
        if (gotoTopSignal > 0 && listState.layoutInfo.totalItemsCount > 0) {
            listState.animateScrollToItem(0)
        }
    }
    ObserveVisibleModules(
        listState = listState,
        modules = uiState.modules,
        hideInShelf = uiState.hideInShelf,
        searchQuery = uiState.searchQuery,
        onVisibleModuleIdsChange = callbacks::onVisibleModuleIdsChange,
        onInfiniteGridReachEnd = { module ->
            val state = module.state
            if (state is ModuleLoadState.RankingTabs) {
                callbacks.onLoadMoreRankingTab(module, state.selectedIndex)
            } else {
                callbacks.onLoadMore(module)
            }
        },
    )

    val failedCount = remember(uiState.modules) {
        HomepageModulePriority.findFailedModules(uiState.modules).size
    }
    Column(modifier = Modifier.fillMaxSize()) {
        if (failedCount >= 2) {
            HomepageFailedModulesBanner(failedCount, palette, glassSignature) { callbacks.onRetryAllFailed(null) }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { callbacks.onRefresh(null) },
                modifier = Modifier.fillMaxSize(),
            ) {
                HomepageModuleList(
                    modules = uiState.modules, listState = listState, bottomPadding = bottomPadding,
                    palette = palette, glassSignature = glassSignature, callbacks = callbacks,
                    hideInShelf = uiState.hideInShelf, searchQuery = uiState.searchQuery, layoutMode = uiState.layoutMode,
                )
            }
            if (uiState.modules.isEmpty() && !uiState.isRefreshing) {
                HomepageEmptyState(
                    autoSetupRunning = autoSetupRunning, palette = palette,
                    onAutoSetupClick = callbacks::onAutoSetupClick,
                    onOpenManageClick = callbacks::onOpenManageClick,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomepageSourceTabContent(
    uiState: HomepageUiState,
    autoSetupRunning: Boolean,
    gotoTopSignal: Int,
    bottomPadding: Dp,
    palette: HomepagePalette,
    glassSignature: String,
    callbacks: HomepageScreenCallbacks,
) {
    val sets = uiState.visibleSets
    if (sets.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!uiState.isRefreshing) {
                HomepageEmptyState(
                    autoSetupRunning = autoSetupRunning,
                    palette = palette,
                    onAutoSetupClick = callbacks::onAutoSetupClick,
                    onOpenManageClick = callbacks::onOpenManageClick,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { sets.size })
    val scope = rememberCoroutineScope()
    val setUrls = remember(sets) { sets.map { it.sourceUrl } }
    val tabRowState = rememberLazyListState()

    LaunchedEffect(pagerState.currentPage, setUrls) {
        val safePage = pagerState.currentPage.coerceIn(0, (sets.size - 1).coerceAtLeast(0))
        callbacks.onSelectSourceTab(safePage, setUrls)
        tabRowState.animateScrollToItem(safePage)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassSurfaceCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            cornerRadius = 12.dp,
            fillColor = palette.cardSurface,
            contentColor = palette.primaryText,
            configSignature = glassSignature,
        ) {
            LazyRow(
                state = tabRowState,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(sets, key = { _, item -> item.sourceUrl }) { index, set ->
                    val selected = index == pagerState.currentPage
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = set.sourceName,
                            color = if (selected) palette.accent else palette.secondaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(2.dp)
                                .background(
                                    color = if (selected) palette.accent else Color.Transparent,
                                    shape = RoundedCornerShape(1.dp),
                                ),
                        )
                    }
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { index -> sets.getOrNull(index)?.sourceUrl ?: index },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { pageIndex ->
            val set = sets.getOrNull(pageIndex) ?: return@HorizontalPager
            val setId = remember(set.sourceUrl) { HomepageTabSelectionPolicy.toSetId(set.sourceUrl) }
            val pageModules = remember(setId, uiState.modules) {
                uiState.modules.filter { it.customSetId == setId }
            }
            val pageFailedCount = remember(pageModules) {
                HomepageModulePriority.findFailedModules(pageModules).size
            }
            val pageListState = rememberLazyListState()
            LaunchedEffect(gotoTopSignal) {
                if (gotoTopSignal > 0 && pagerState.currentPage == pageIndex && pageListState.layoutInfo.totalItemsCount > 0) {
                    pageListState.animateScrollToItem(0)
                }
            }
            if (pagerState.currentPage == pageIndex) {
                ObserveVisibleModules(
                    listState = pageListState,
                    modules = pageModules,
                    hideInShelf = uiState.hideInShelf,
                    searchQuery = uiState.searchQuery,
                    onVisibleModuleIdsChange = callbacks::onVisibleModuleIdsChange,
                    onInfiniteGridReachEnd = { module ->
                        val state = module.state
                        if (state is ModuleLoadState.RankingTabs) {
                            callbacks.onLoadMoreRankingTab(module, state.selectedIndex)
                        } else {
                            callbacks.onLoadMore(module)
                        }
                    },
                )
            }
            Column(modifier = Modifier.fillMaxSize()) {
                if (pageFailedCount >= 2) {
                    HomepageFailedModulesBanner(pageFailedCount, palette, glassSignature) { callbacks.onRetryAllFailed(setId) }
                }
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = { callbacks.onRefresh(set.sourceUrl.ifBlank { null }) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    HomepageModuleList(
                        modules = pageModules, listState = pageListState, bottomPadding = bottomPadding,
                        palette = palette, glassSignature = glassSignature, callbacks = callbacks,
                        hideInShelf = uiState.hideInShelf, searchQuery = uiState.searchQuery, layoutMode = uiState.layoutMode,
                    )
                }
            }
        }
    }
}

@Composable
private fun ObserveVisibleModules(
    listState: LazyListState,
    modules: List<HomepageModuleUi>,
    hideInShelf: Boolean,
    searchQuery: String,
    onVisibleModuleIdsChange: (Set<String>) -> Unit,
    onInfiniteGridReachEnd: (HomepageModuleUi) -> Unit,
) {
    val moduleById = remember(modules) { modules.associateBy { it.globalId } }
    val lastTriggeredBookCounts = remember { mutableStateMapOf<String, Int>() }
    LaunchedEffect(listState, moduleById, hideInShelf, searchQuery) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }
            .distinctUntilChanged()
            .collect { keys ->
                onVisibleModuleIdsChange(
                    HomepageModulePriority.extractVisibleModuleIds(keys, moduleById.keys)
                )
                if (searchQuery.isNotBlank()) return@collect
                val (moduleId, lastVisibleRowIndex) = keys.lastOrNull()
                    ?.let { HomepageModulePriority.parseInfiniteGridRowKey(it) } ?: return@collect
                val lastModule = moduleById[moduleId] ?: return@collect
                if (lastModule.type != HomepageModuleType.InfiniteGrid) return@collect
                val (books, hasMore, isLoadingMore, moreKey) = when (val st = lastModule.state) {
                    is ModuleLoadState.Loaded -> Quad(st.books, st.hasMore, st.isLoadingMore, moduleId)
                    is ModuleLoadState.RankingTabs -> {
                        val tab = st.tabs.getOrNull(st.selectedIndex) ?: return@collect
                        Quad(tab.books.orEmpty(), tab.hasMore, tab.isLoadingMore, "$moduleId#${st.selectedIndex}")
                    }
                    else -> return@collect
                }
                val filteredCount = HomepageModulePriority.filterBooks(books, hideInShelf, searchQuery).size
                val totalRows = (filteredCount + GRID_SPAN - 1) / GRID_SPAN
                if (HomepageModulePriority.shouldTriggerInfiniteGridLoadMore(
                        lastVisibleRowIndex, totalRows, books.size, hasMore, isLoadingMore, lastTriggeredBookCounts[moreKey]
                    )
                ) {
                    lastTriggeredBookCounts[moreKey] = books.size
                    onInfiniteGridReachEnd(lastModule)
                }
            }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun HomepageModuleUi.infiniteGridLoadedBooks(): List<HomepageBookItemUi>? {
    if (type != HomepageModuleType.InfiniteGrid) return null
    return when (val st = state) {
        is ModuleLoadState.Loaded -> st.books
        is ModuleLoadState.RankingTabs -> st.tabs.getOrNull(st.selectedIndex)?.books
        else -> null
    }
}

@Composable
private fun HomepageModuleList(
    modules: List<HomepageModuleUi>,
    listState: LazyListState,
    bottomPadding: Dp,
    palette: HomepagePalette,
    glassSignature: String,
    callbacks: HomepageScreenCallbacks,
    hideInShelf: Boolean,
    searchQuery: String,
    layoutMode: Int,
) {
    val expandedRankingIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedGridKeys = remember { mutableStateMapOf<String, Boolean>() }
    val anyLoading = modules.any { m ->
        m.state is ModuleLoadState.Loading ||
            (m.state is ModuleLoadState.RankingTabs && m.state.tabs.getOrNull(m.state.selectedIndex)?.books == null && m.state.tabs.getOrNull(m.state.selectedIndex)?.errorMessage == null)
    }
    val sharedSkeletonPulse = if (anyLoading) io.legado.app.ui.widget.compose.rememberSkeletonPulseAlpha() else 0.5f
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.currentSectionGap()),
        modifier = Modifier.fillMaxSize(),
    ) {
        modules.forEach { module ->
            val rawInfinite = module.infiniteGridLoadedBooks()
            val filteredInfinite = rawInfinite?.let { HomepageModulePriority.filterBooks(it, hideInShelf, searchQuery) }
            if (rawInfinite != null && filteredInfinite!!.isNotEmpty()) {
                item(key = module.globalId) {
                    HomepageModuleItem(
                        module, false, {}, { false }, {}, palette, glassSignature, callbacks,
                        hideInShelf, searchQuery, layoutMode, renderBody = false,
                    )
                }
                val rows = filteredInfinite.chunked(GRID_SPAN)
                itemsIndexed(rows, key = { rowIndex, _ -> HomepageModulePriority.infiniteGridRowKey(module.globalId, rowIndex) }) { _, rowBooks ->
                    HomepageGridRow(
                        rowBooks = rowBooks, palette = palette,
                        onBookClick = callbacks::onBookClick, onBookLongClick = callbacks::onBookLongClick,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
            } else {
                item(key = module.globalId) {
                    HomepageModuleItem(
                        module, expandedRankingIds[module.globalId] == true,
                        { expandedRankingIds[module.globalId] = expandedRankingIds[module.globalId] != true },
                        { expandedGridKeys[it] == true }, { expandedGridKeys[it] = true },
                        palette, glassSignature, callbacks, hideInShelf, searchQuery, layoutMode,
                        skeletonPulseAlpha = sharedSkeletonPulse,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomepageModuleItem(
    module: HomepageModuleUi,
    rankingExpanded: Boolean,
    onToggleRankingExpand: () -> Unit,
    isGridMoreShown: (String) -> Boolean,
    onMarkGridMoreShown: (String) -> Unit,
    palette: HomepagePalette,
    glassSignature: String,
    callbacks: HomepageScreenCallbacks,
    hideInShelf: Boolean,
    searchQuery: String,
    layoutMode: Int,
    renderBody: Boolean = true,
    skeletonPulseAlpha: Float = 0.5f,
) {
    val state = module.state
    val isRevalidating = when (state) {
        is ModuleLoadState.Loaded -> state.isRevalidating
        is ModuleLoadState.RankingTabs -> state.tabs.getOrNull(state.selectedIndex)?.isRevalidating == true
        else -> false
    }
    val updatedAt = when (state) {
        is ModuleLoadState.Loaded -> state.updatedAt
        is ModuleLoadState.RankingTabs -> state.tabs.getOrNull(state.selectedIndex)?.updatedAt ?: 0L
        else -> 0L
    }
    val sourceLabel = if (layoutMode == 0 && module.setName.isNotBlank() && module.setName != module.title) module.setName else null
    val freshnessText = if (isRevalidating) stringResource(R.string.homepage_updating)
        else HomepageModulePriority.formatCacheAge(updatedAt, System.currentTimeMillis())
    val hideTitleForButtons = state is ModuleLoadState.Buttons && state.kinds.size >= 2

    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 2.dp)) {
        when {
            state is ModuleLoadState.RankingTabs && state.tabs.size >= 2 -> {
                val activeTab = state.tabs.getOrNull(state.selectedIndex)
                HomepageRankingTabBar(
                    tabs = state.tabs, selectedIndex = state.selectedIndex, isRevalidating = isRevalidating,
                    showJumpArrow = activeTab?.exploreUrl != null, palette = palette,
                    onSelect = { callbacks.onSelectRankingTab(module, it) },
                    onArrowClick = { activeTab?.let { callbacks.onModuleHeaderClick(module, it.exploreUrl) } },
                    onMoreClick = { callbacks.onModuleMoreClick(module) },
                )
                HomepageModuleSubtitleRow(sourceLabel, freshnessText, palette)
            }
            !hideTitleForButtons -> {
                val clickableTitle = module.type != HomepageModuleType.ButtonGroup
                val headerExploreUrl = (state as? ModuleLoadState.RankingTabs)?.tabs?.getOrNull(state.selectedIndex)?.exploreUrl ?: module.exploreUrl
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).then(if (clickableTitle) Modifier.clickable { callbacks.onModuleHeaderClick(module, headerExploreUrl) } else Modifier),
                    ) {
                        Text(
                            text = module.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(color = palette.primaryText, fontWeight = FontWeight.Bold, shadow = imageBgTextShadow(palette.primaryText)),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isRevalidating) {
                            Spacer(modifier = Modifier.width(6.dp))
                            io.legado.app.ui.widget.compose.ListLoadingIndicator(accentColor = palette.accent, size = io.legado.app.ui.widget.compose.AppLoadingSize.Small)
                        }
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.homepage_more),
                        tint = palette.secondaryText, modifier = Modifier.size(24.dp).clickable { callbacks.onModuleMoreClick(module) }.padding(2.dp),
                    )
                }
                HomepageModuleSubtitleRow(sourceLabel, freshnessText, palette)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        if (!renderBody) return

        when (state) {
            is ModuleLoadState.Loading -> HomepageModuleSkeleton(type = module.type, palette = palette, pulseAlpha = skeletonPulseAlpha)
            is ModuleLoadState.Error -> HomepageErrorCard(palette, glassSignature) { callbacks.onRetry(module) }
            is ModuleLoadState.Buttons -> if (hideTitleForButtons) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f)) { HomepageButtonGroup(state.kinds, palette, glassSignature) { callbacks.onKindClick(module, it) } }
                    Icon(
                        painter = painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.homepage_more),
                        tint = palette.secondaryText, modifier = Modifier.size(24.dp).clickable { callbacks.onModuleMoreClick(module) }.padding(2.dp),
                    )
                }
            } else HomepageButtonGroup(state.kinds, palette, glassSignature) { callbacks.onKindClick(module, it) }
            is ModuleLoadState.Loaded -> {
                val filtered = remember(state.books, hideInShelf, searchQuery) {
                    HomepageModulePriority.filterBooks(state.books, hideInShelf, searchQuery)
                }
                HomepageBooksContent(
                    module, filtered, state.books.size, hideInShelf, searchQuery, state.hasMore, state.isLoadingMore,
                    true, module.globalId, rankingExpanded, onToggleRankingExpand, isGridMoreShown, onMarkGridMoreShown,
                    palette, glassSignature, callbacks::onBookClick, callbacks::onBookLongClick, { callbacks.onLoadMore(module) },
                )
            }
            is ModuleLoadState.RankingTabs -> {
                val activeTab = state.tabs.getOrNull(state.selectedIndex)
                when {
                    activeTab?.books == null && activeTab?.errorMessage != null ->
                        HomepageErrorCard(palette, glassSignature) { callbacks.onRetryRankingTab(module, state.selectedIndex) }
                    activeTab?.books == null -> HomepageModuleSkeleton(type = module.type, palette = palette, pulseAlpha = skeletonPulseAlpha)
                    else -> {
                        val filtered = remember(activeTab.books, hideInShelf, searchQuery) {
                            HomepageModulePriority.filterBooks(activeTab.books, hideInShelf, searchQuery)
                        }
                        HomepageBooksContent(
                            module, filtered, activeTab.books.size, hideInShelf, searchQuery, activeTab.hasMore, activeTab.isLoadingMore,
                            false, "${module.globalId}#${state.selectedIndex}", rankingExpanded, onToggleRankingExpand, isGridMoreShown, onMarkGridMoreShown,
                            palette, glassSignature, callbacks::onBookClick, callbacks::onBookLongClick, { callbacks.onLoadMoreRankingTab(module, state.selectedIndex) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomepageRankingTabBar(
    tabs: List<RankingTabData>,
    selectedIndex: Int,
    isRevalidating: Boolean,
    showJumpArrow: Boolean,
    palette: HomepagePalette,
    onSelect: (Int) -> Unit,
    onArrowClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val tabState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in tabs.indices) tabState.animateScrollToItem(selectedIndex)
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        LazyRow(state = tabState, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            itemsIndexed(tabs, key = { index, tab -> "${tab.title}#$index" }) { index, tab ->
                val selected = index == selectedIndex
                val shape = MaterialTheme.shapes.small
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.clip(shape)
                        .then(if (selected) Modifier.background(palette.accent.copy(alpha = 0.12f), shape) else Modifier.border(AppStrokeTokens.Standard, palette.outline, shape))
                        .clickable { if (index != selectedIndex) onSelect(index) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(text = tab.title, color = if (selected) palette.accent else palette.secondaryText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
        if (isRevalidating) {
            Spacer(modifier = Modifier.width(4.dp))
            io.legado.app.ui.widget.compose.ListLoadingIndicator(accentColor = palette.accent, size = io.legado.app.ui.widget.compose.AppLoadingSize.Small)
        }
        if (showJumpArrow) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_right), contentDescription = stringResource(R.string.homepage_more),
                tint = palette.secondaryText, modifier = Modifier.padding(start = 4.dp).size(20.dp).clickable(onClick = onArrowClick),
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.homepage_more),
            tint = palette.secondaryText, modifier = Modifier.padding(start = 2.dp).size(22.dp).clickable(onClick = onMoreClick).padding(2.dp),
        )
    }
}

@Composable
private fun HomepageBooksContent(
    module: HomepageModuleUi,
    books: List<HomepageBookItemUi>,
    rawBookCount: Int,
    hideInShelf: Boolean,
    searchQuery: String,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    showRankLoadMore: Boolean,
    moreKey: String,
    rankingExpanded: Boolean,
    onToggleRankingExpand: () -> Unit,
    isGridMoreShown: (String) -> Boolean,
    onMarkGridMoreShown: (String) -> Unit,
    palette: HomepagePalette,
    glassSignature: String,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
    onLoadMore: () -> Unit,
) {
    if (rawBookCount > 0 && books.isEmpty()) {
        HomepageFilteredEmptyHint(
            isSearchActive = searchQuery.isNotBlank(),
            canLoadNextPage = hideInShelf && searchQuery.isBlank() && hasMore,
            isLoadingMore = isLoadingMore,
            palette = palette,
            onLoadMore = onLoadMore,
        )
        return
    }
    when (module.type) {
        HomepageModuleType.Banner -> {
            HomepageBannerRow(
                books = books,
                hasMore = hasMore,
                isLoadingMore = isLoadingMore,
                palette = palette,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                onLoadMore = onLoadMore,
            )
        }

        HomepageModuleType.Card -> {
            HomepageCardRow(
                books = books,
                hasMore = hasMore,
                isLoadingMore = isLoadingMore,
                palette = palette,
                glassSignature = glassSignature,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                onLoadMore = onLoadMore,
            )
        }

        HomepageModuleType.Grid -> {
            val plan = HomepageModulePriority.resolveGridDisplay(
                totalBooks = books.size,
                isMoreShown = isGridMoreShown(moreKey),
                hasMore = hasMore,
                isLoadingMore = isLoadingMore,
                initialMaxItems = GRID_INITIAL_MAX_ITEMS,
            )
            HomepageGridSection(
                books = books.take(plan.visibleCount),
                palette = palette,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
            )
            if (plan.showLoadMoreBar) {
                HomepageLoadMoreBar(
                    hasMore = plan.hasHiddenLocal || hasMore,
                    isLoadingMore = isLoadingMore,
                    palette = palette,
                    onClick = {
                        onMarkGridMoreShown(moreKey)
                        if (plan.shouldRequestRemote) onLoadMore()
                    },
                )
            }
        }

        HomepageModuleType.InfiniteGrid -> {
            HomepageGridSection(
                books = books,
                palette = palette,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
            )
        }

        HomepageModuleType.Ranking -> {
            HomepageRankingCard(
                books = books,
                expanded = rankingExpanded,
                onToggleExpand = onToggleRankingExpand,
                palette = palette,
                glassSignature = glassSignature,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
            )
            if (showRankLoadMore && (hasMore || isLoadingMore)) {
                HomepageLoadMoreBar(
                    hasMore = hasMore,
                    isLoadingMore = isLoadingMore,
                    palette = palette,
                    onClick = onLoadMore,
                )
            }
        }

        HomepageModuleType.GridRanking -> {
            HomepageGridRankingPager(
                books = books,
                hasMore = hasMore,
                isLoadingMore = isLoadingMore,
                palette = palette,
                glassSignature = glassSignature,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                onLoadMore = onLoadMore,
            )
        }

        HomepageModuleType.Waterfall -> {
            HomepageWaterfallSection(
                books = books,
                palette = palette,
                glassSignature = glassSignature,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
            )
            if (hasMore || isLoadingMore) {
                HomepageLoadMoreBar(
                    hasMore = hasMore,
                    isLoadingMore = isLoadingMore,
                    palette = palette,
                    onClick = onLoadMore,
                )
            }
        }

        HomepageModuleType.ButtonGroup, HomepageModuleType.Unknown -> Unit
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageBannerRow(
    books: List<HomepageBookItemUi>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    palette: HomepagePalette,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
    onLoadMore: () -> Unit,
) {
    val rowState = rememberLazyListState()
    ObserveHorizontalLoadMore(rowState, books.size, hasMore, isLoadingMore, onLoadMore)
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(books, key = { index, item -> "${item.book.bookUrl}#$index" }) { _, item ->
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .clip(MaterialTheme.shapes.small)
                    .combinedClickable(
                        onClick = { onBookClick(item.book) },
                        onLongClick = { onBookLongClick(item.book) },
                    ),
            ) {
                BookCoverImage(
                    book = item.book,
                    style = CoverImageView.CoverStyle.GRID,
                    loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f),
                )
                HomepageShelfBadge(
                    shelfState = item.shelfState,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageCardRow(
    books: List<HomepageBookItemUi>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    palette: HomepagePalette,
    glassSignature: String,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
    onLoadMore: () -> Unit,
) {
    val rowState = rememberLazyListState()
    ObserveHorizontalLoadMore(rowState, books.size, hasMore, isLoadingMore, onLoadMore)
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(books, key = { index, item -> "${item.book.bookUrl}#$index" }) { _, item ->
            GlassSurfaceCard(
                modifier = Modifier
                    .width(120.dp)
                    .combinedClickable(
                        onClick = { onBookClick(item.book) },
                        onLongClick = { onBookLongClick(item.book) },
                    ),
                cornerRadius = 4.dp,
                fillColor = palette.cardSurface,
                contentColor = palette.primaryText,
                configSignature = glassSignature,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    BookCoverImage(
                        book = item.book,
                        style = CoverImageView.CoverStyle.GRID,
                        loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.75f),
                    )
                    HomepageShelfBadge(
                        shelfState = item.shelfState,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    )
                }
                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    Text(
                        text = item.book.name,
                        color = palette.primaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val intro = remember(item.book.intro) {
                        item.book.intro?.takeIf { it.isNotBlank() }?.replace("\\s+".toRegex(), " ")
                    }
                    if (!intro.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = intro,
                            color = palette.secondaryText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomepageGridSection(
    books: List<HomepageBookItemUi>,
    palette: HomepagePalette,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
) {
    val rows = remember(books) { books.chunked(GRID_SPAN) }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        rows.forEach { rowBooks ->
            HomepageGridRow(
                rowBooks = rowBooks,
                palette = palette,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageGridRow(
    rowBooks: List<HomepageBookItemUi>,
    palette: HomepagePalette,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nameShadow = imageBgTextShadow(palette.primaryText)
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        rowBooks.forEach { item ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .combinedClickable(
                        onClick = { onBookClick(item.book) },
                        onLongClick = { onBookLongClick(item.book) },
                    ),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    BookCoverImage(
                        book = item.book,
                        style = CoverImageView.CoverStyle.GRID,
                        loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.75f),
                    )
                    HomepageShelfBadge(
                        shelfState = item.shelfState,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.book.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = palette.primaryText,
                        shadow = nameShadow,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        repeat(GRID_SPAN - rowBooks.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageRankingCard(
    books: List<HomepageBookItemUi>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    palette: HomepagePalette,
    glassSignature: String,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
) {
    val visibleBooks = remember(books, expanded) {
        books.take(if (expanded) RANK_MAX_COUNT else RANK_INITIAL_COUNT)
    }
    GlassSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        fillColor = palette.cardSurface,
        contentColor = palette.primaryText,
        insidePadding = PaddingValues(top = 12.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
        configSignature = glassSignature,
    ) {
        visibleBooks.forEachIndexed { index, item ->
            val rank = index + 1
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onBookClick(item.book) },
                        onLongClick = { onBookLongClick(item.book) },
                    )
                    .padding(horizontal = 4.dp, vertical = 5.dp),
            ) {
                Text(
                    text = rank.toString(),
                    color = if (rank <= 3) palette.accent else palette.secondaryText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    fontStyle = if (rank <= 3) FontStyle.Italic else FontStyle.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(38.dp),
                )
                Box(modifier = Modifier.width(52.dp)) {
                    BookCoverImage(
                        book = item.book,
                        style = CoverImageView.CoverStyle.COMPACT,
                        loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.75f),
                    )
                    HomepageShelfBadge(
                        shelfState = item.shelfState,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.book.name,
                        color = palette.primaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val stat = remember(item.book.wordCount, item.book.author) {
                        buildString {
                            val wc = StringUtils.wordCountFormat(item.book.wordCount)
                            if (wc.isNotEmpty()) append(wc)
                            if (item.book.author.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(item.book.author)
                            }
                        }
                    }
                    val kind = remember(item.book.kind) {
                        item.book.kind?.split(",")?.firstOrNull()?.takeIf { it.isNotBlank() }
                    }
                    if (stat.isNotBlank() || !kind.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (stat.isNotBlank()) {
                                Text(
                                    text = stat,
                                    color = palette.secondaryText,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                            if (!kind.isNullOrBlank()) {
                                Text(
                                    text = kind,
                                    color = palette.secondaryText,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .border(AppStrokeTokens.current(AppStrokeTokens.Hairline), palette.outline, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    val intro = remember(item.book.intro) {
                        item.book.intro?.takeIf { it.isNotBlank() }?.replace("\\s+".toRegex(), " ")
                    }
                    if (!intro.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = intro,
                            color = palette.secondaryText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (books.size > RANK_INITIAL_COUNT) {
            val actionColor = if (expanded) palette.secondaryText else palette.accent
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down),
                    contentDescription = stringResource(R.string.homepage_expand_all),
                    tint = actionColor,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(if (expanded) 180f else 0f),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (expanded) R.string.homepage_collapse else R.string.homepage_expand_all
                    ),
                    color = actionColor,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageGridRankingPager(
    books: List<HomepageBookItemUi>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    palette: HomepagePalette,
    glassSignature: String,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
    onLoadMore: () -> Unit,
) {
    val pages = remember(books) { books.chunked(GRID_RANK_ROWS_PER_PAGE) }
    if (pages.isEmpty()) return
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })

    LaunchedEffect(pagerState.currentPage, pages.size, hasMore, isLoadingMore) {
        if (hasMore && !isLoadingMore && pagerState.currentPage >= pages.lastIndex) {
            onLoadMore()
        }
    }

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(end = 96.dp),
        pageSpacing = 12.dp,
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxWidth(),
    ) { pageIndex ->
        val pageBooks = pages.getOrNull(pageIndex).orEmpty()
        GlassSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            fillColor = palette.cardSurface,
            contentColor = palette.primaryText,
            insidePadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
            configSignature = glassSignature,
        ) {
            pageBooks.forEachIndexed { rowIndex, item ->
                val rank = pageIndex * GRID_RANK_ROWS_PER_PAGE + rowIndex + 1
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 68.dp)
                        .combinedClickable(
                            onClick = { onBookClick(item.book) },
                            onLongClick = { onBookLongClick(item.book) },
                        )
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                ) {
                    Box(modifier = Modifier.width(48.dp)) {
                        BookCoverImage(
                            book = item.book,
                            style = CoverImageView.CoverStyle.COMPACT,
                            loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.75f),
                        )
                        HomepageShelfBadge(
                            shelfState = item.shelfState,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = rank.toString(),
                        color = if (rank <= 3) palette.accent else palette.secondaryText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontStyle = if (rank <= 3) FontStyle.Italic else FontStyle.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(24.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.book.name,
                            color = palette.primaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = remember(item.book.kind, item.book.author) {
                            buildString {
                                append(item.book.kind?.split(",")?.firstOrNull().orEmpty())
                                if (item.book.author.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(item.book.author)
                                }
                            }
                        }
                        if (sub.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sub,
                                color = palette.secondaryText.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            repeat((GRID_RANK_ROWS_PER_PAGE - pageBooks.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.defaultMinSize(minHeight = 68.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageWaterfallSection(
    books: List<HomepageBookItemUi>,
    palette: HomepagePalette,
    glassSignature: String,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
) {
    val leftColumn = remember(books) { books.filterIndexed { index, _ -> index % 2 == 0 } }
    val rightColumn = remember(books) { books.filterIndexed { index, _ -> index % 2 == 1 } }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            leftColumn.forEach { item ->
                HomepageWaterfallCard(item, palette, glassSignature, onBookClick, onBookLongClick)
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            rightColumn.forEach { item ->
                HomepageWaterfallCard(item, palette, glassSignature, onBookClick, onBookLongClick)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomepageWaterfallCard(
    item: HomepageBookItemUi,
    palette: HomepagePalette,
    glassSignature: String,
    onBookClick: (SearchBook) -> Unit,
    onBookLongClick: (SearchBook) -> Unit,
) {
    GlassSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onBookClick(item.book) },
                onLongClick = { onBookLongClick(item.book) },
            ),
        cornerRadius = 8.dp,
        fillColor = palette.cardSurface,
        contentColor = palette.primaryText,
        configSignature = glassSignature,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            BookCoverImage(
                book = item.book,
                style = CoverImageView.CoverStyle.GRID,
                loadOnlyWifi = AppConfig.loadCoverOnlyWifi,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f),
            )
            HomepageShelfBadge(
                shelfState = item.shelfState,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
            )
        }
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = item.book.name,
                color = palette.primaryText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.book.author.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.book.author,
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val intro = remember(item.book.intro) {
                item.book.intro?.takeIf { it.isNotBlank() }?.replace("\\s+".toRegex(), " ")
            }
            if (!intro.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = intro,
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomepageButtonGroup(
    kinds: List<ExploreKind>,
    palette: HomepagePalette,
    glassSignature: String,
    onKindClick: (ExploreKind) -> Unit,
) {
    if (kinds.isEmpty()) return
    val numRows = (kinds.size + BUTTON_MAX_COLUMNS - 1) / BUTTON_MAX_COLUMNS
    val actualColumns = (kinds.size + numRows - 1) / numRows
    val rows = remember(kinds, actualColumns) { kinds.chunked(actualColumns) }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        rows.forEach { rowKinds ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rowKinds.forEach { kind ->
                    GlassSurfaceCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onKindClick(kind) },
                        cornerRadius = 8.dp,
                        fillColor = palette.cardSurface,
                        contentColor = palette.primaryText,
                        insidePadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                        configSignature = glassSignature,
                    ) {
                        Text(
                            text = kind.title,
                            color = palette.primaryText,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}


