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
import io.legado.app.data.entities.SearchBook
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.domain.model.HomepageModuleType
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.imageBgTextShadow
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.StringUtils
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

internal data class HomepagePalette(
    val cardSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val outline: Color,
)

@Composable
private fun rememberHomepagePalette(): HomepagePalette {
    val context = LocalContext.current
    val themePalette = rememberThemeUiPalette()
    return remember(context, themePalette.signature) {
        HomepagePalette(
            cardSurface = Color(themePalette.cardColor),
            primaryText = Color(context.primaryTextColor),
            secondaryText = Color(context.secondaryTextColor),
            accent = Color(context.accentColor),
            outline = Color(UiCorner.borderLineColor(context)),
        )
    }
}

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
}

@Composable
internal fun HomepageScreen(
    uiState: HomepageUiState,
    autoSetupRunning: Boolean,
    gotoTopSignal: Int,
    surfaceRefreshEpoch: Int,
    callbacks: HomepageScreenCallbacks,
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

    if (uiState.layoutMode == 1) {
        HomepageSourceTabContent(
            uiState = uiState,
            autoSetupRunning = autoSetupRunning,
            gotoTopSignal = gotoTopSignal,
            bottomPadding = bottomPadding,
            palette = palette,
            glassSignature = glassSignature,
            callbacks = callbacks,
        )
    } else {
        HomepageMixedContent(
            uiState = uiState,
            autoSetupRunning = autoSetupRunning,
            gotoTopSignal = gotoTopSignal,
            bottomPadding = bottomPadding,
            palette = palette,
            glassSignature = glassSignature,
            callbacks = callbacks,
        )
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

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { callbacks.onRefresh(null) },
            modifier = Modifier.fillMaxSize(),
        ) {
            HomepageModuleList(
                modules = uiState.modules,
                listState = listState,
                bottomPadding = bottomPadding,
                palette = palette,
                glassSignature = glassSignature,
                callbacks = callbacks,
            )
        }
        if (uiState.modules.isEmpty() && !uiState.isRefreshing) {
            HomepageEmptyState(
                autoSetupRunning = autoSetupRunning,
                palette = palette,
                onAutoSetupClick = callbacks::onAutoSetupClick,
                onOpenManageClick = callbacks::onOpenManageClick,
                modifier = Modifier.align(Alignment.Center),
            )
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
            val pageModules = remember(set.sourceUrl, uiState.modules) {
                val setId = if (HomepageViewModel.isCustomSetUrl(set.sourceUrl)) {
                    HomepageViewModel.customSetIdFromUrl(set.sourceUrl)
                } else {
                    set.sourceUrl
                }
                uiState.modules.filter { it.customSetId == setId }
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
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { callbacks.onRefresh(set.sourceUrl.ifBlank { null }) },
                modifier = Modifier.fillMaxSize(),
            ) {
                HomepageModuleList(
                    modules = pageModules,
                    listState = pageListState,
                    bottomPadding = bottomPadding,
                    palette = palette,
                    glassSignature = glassSignature,
                    callbacks = callbacks,
                )
            }
        }
    }
}

@Composable
private fun ObserveVisibleModules(
    listState: LazyListState,
    modules: List<HomepageModuleUi>,
    onVisibleModuleIdsChange: (Set<String>) -> Unit,
    onInfiniteGridReachEnd: (HomepageModuleUi) -> Unit,
) {
    val moduleById = remember(modules) { modules.associateBy { it.globalId } }
    val lastTriggeredBookCounts = remember { mutableStateMapOf<String, Int>() }
    LaunchedEffect(listState, moduleById) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }
            .distinctUntilChanged()
            .collect { keys ->
                val visibleIds = HomepageModulePriority.extractVisibleModuleIds(
                    visibleKeys = keys,
                    knownModuleIds = moduleById.keys,
                )
                onVisibleModuleIdsChange(visibleIds)

                val lastRow = keys.lastOrNull()?.let { HomepageModulePriority.parseInfiniteGridRowKey(it) }
                    ?: return@collect
                val (moduleId, lastVisibleRowIndex) = lastRow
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
                val totalRows = (books.size + GRID_SPAN - 1) / GRID_SPAN
                if (HomepageModulePriority.shouldTriggerInfiniteGridLoadMore(
                        lastVisibleRowIndex = lastVisibleRowIndex,
                        totalRows = totalRows,
                        totalBooks = books.size,
                        hasMore = hasMore,
                        isLoadingMore = isLoadingMore,
                        lastTriggeredBookCount = lastTriggeredBookCounts[moreKey],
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
) {
    val expandedRankingIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedGridKeys = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomPadding + 12.dp),
        verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.currentSectionGap()),
        modifier = Modifier.fillMaxSize(),
    ) {
        modules.forEach { module ->
            val infiniteBooks = module.infiniteGridLoadedBooks()
            if (infiniteBooks != null) {
                item(key = module.globalId) {
                    HomepageModuleItem(
                        module = module,
                        rankingExpanded = false,
                        onToggleRankingExpand = {},
                        isGridMoreShown = { false },
                        onMarkGridMoreShown = {},
                        palette = palette,
                        glassSignature = glassSignature,
                        callbacks = callbacks,
                        renderBody = false,
                    )
                }
                val rows = infiniteBooks.chunked(GRID_SPAN)
                itemsIndexed(
                    items = rows,
                    key = { rowIndex, _ -> HomepageModulePriority.infiniteGridRowKey(module.globalId, rowIndex) },
                ) { _, rowBooks ->
                    HomepageGridRow(
                        rowBooks = rowBooks,
                        palette = palette,
                        onBookClick = callbacks::onBookClick,
                        onBookLongClick = callbacks::onBookLongClick,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
            } else {
                item(key = module.globalId) {
                    HomepageModuleItem(
                        module = module,
                        rankingExpanded = expandedRankingIds[module.globalId] == true,
                        onToggleRankingExpand = {
                            val next = !(expandedRankingIds[module.globalId] == true)
                            expandedRankingIds[module.globalId] = next
                        },
                        isGridMoreShown = { moreKey -> expandedGridKeys[moreKey] == true },
                        onMarkGridMoreShown = { moreKey -> expandedGridKeys[moreKey] = true },
                        palette = palette,
                        glassSignature = glassSignature,
                        callbacks = callbacks,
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
    renderBody: Boolean = true,
) {
    val state = module.state
    val isRevalidating = when (state) {
        is ModuleLoadState.Loaded -> state.isRevalidating
        is ModuleLoadState.RankingTabs -> state.tabs.getOrNull(state.selectedIndex)?.isRevalidating == true
        else -> false
    }
    val showTabsBar = state is ModuleLoadState.RankingTabs && state.tabs.size >= 2
    val hideTitleForButtons = state is ModuleLoadState.Buttons && state.kinds.size >= 2
    val showStaticTitle = !showTabsBar && !hideTitleForButtons

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 2.dp),
    ) {
        if (showStaticTitle) {
            val titleShadow = imageBgTextShadow(palette.primaryText)
            val clickableTitle = module.type != HomepageModuleType.ButtonGroup
            val headerExploreUrl = (state as? ModuleLoadState.RankingTabs)
                ?.tabs?.getOrNull(state.selectedIndex)?.exploreUrl
                ?: module.exploreUrl
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (clickableTitle) {
                            Modifier.clickable {
                                callbacks.onModuleHeaderClick(module, headerExploreUrl)
                            }
                        } else {
                            Modifier
                        }
                    ),
            ) {
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold,
                        shadow = titleShadow,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isRevalidating) {
                    Spacer(modifier = Modifier.width(6.dp))
                    io.legado.app.ui.widget.compose.ListLoadingIndicator(
                        accentColor = palette.accent,
                        size = io.legado.app.ui.widget.compose.AppLoadingSize.Small
                    )
                }
            }
        }

        if (showTabsBar && state is ModuleLoadState.RankingTabs) {
            val activeTab = state.tabs.getOrNull(state.selectedIndex)
            HomepageRankingTabBar(
                tabs = state.tabs,
                selectedIndex = state.selectedIndex,
                isRevalidating = isRevalidating,
                showJumpArrow = activeTab?.exploreUrl != null,
                palette = palette,
                onSelect = { index -> callbacks.onSelectRankingTab(module, index) },
                onArrowClick = {
                    activeTab?.let { tab ->
                        callbacks.onModuleHeaderClick(module, tab.exploreUrl)
                    }
                },
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (!renderBody) return

        when (state) {
            is ModuleLoadState.Loading -> {
                HomepageModuleSkeleton(type = module.type, palette = palette)
            }

            is ModuleLoadState.Error -> {
                HomepageErrorCard(
                    palette = palette,
                    glassSignature = glassSignature,
                    onRetry = { callbacks.onRetry(module) },
                )
            }

            is ModuleLoadState.Buttons -> {
                HomepageButtonGroup(
                    kinds = state.kinds,
                    palette = palette,
                    glassSignature = glassSignature,
                    onKindClick = { kind -> callbacks.onKindClick(module, kind) },
                )
            }

            is ModuleLoadState.Loaded -> {
                HomepageBooksContent(
                    module = module,
                    books = state.books,
                    hasMore = state.hasMore,
                    isLoadingMore = state.isLoadingMore,
                    showRankLoadMore = true,
                    moreKey = module.globalId,
                    rankingExpanded = rankingExpanded,
                    onToggleRankingExpand = onToggleRankingExpand,
                    isGridMoreShown = isGridMoreShown,
                    onMarkGridMoreShown = onMarkGridMoreShown,
                    palette = palette,
                    glassSignature = glassSignature,
                    onBookClick = callbacks::onBookClick,
                    onBookLongClick = callbacks::onBookLongClick,
                    onLoadMore = { callbacks.onLoadMore(module) },
                )
            }

            is ModuleLoadState.RankingTabs -> {
                val activeTab = state.tabs.getOrNull(state.selectedIndex)
                when {
                    activeTab?.books == null && activeTab?.errorMessage != null -> {
                        HomepageErrorCard(
                            palette = palette,
                            glassSignature = glassSignature,
                            onRetry = { callbacks.onRetryRankingTab(module, state.selectedIndex) },
                        )
                    }

                    activeTab?.books == null -> {
                        HomepageModuleSkeleton(type = module.type, palette = palette)
                    }

                    else -> {
                        HomepageBooksContent(
                            module = module,
                            books = activeTab.books,
                            hasMore = activeTab.hasMore,
                            isLoadingMore = activeTab.isLoadingMore,
                            showRankLoadMore = false,
                            moreKey = "${module.globalId}#${state.selectedIndex}",
                            rankingExpanded = rankingExpanded,
                            onToggleRankingExpand = onToggleRankingExpand,
                            isGridMoreShown = isGridMoreShown,
                            onMarkGridMoreShown = onMarkGridMoreShown,
                            palette = palette,
                            glassSignature = glassSignature,
                            onBookClick = callbacks::onBookClick,
                            onBookLongClick = callbacks::onBookLongClick,
                            onLoadMore = { callbacks.onLoadMoreRankingTab(module, state.selectedIndex) },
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
) {
    val tabState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in tabs.indices) {
            tabState.animateScrollToItem(selectedIndex)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        LazyRow(
            state = tabState,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            itemsIndexed(tabs, key = { index, tab -> "${tab.title}#$index" }) { index, tab ->
                val selected = index == selectedIndex
                val shape = MaterialTheme.shapes.small
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(shape)
                        .then(
                            if (selected) {
                                Modifier.background(palette.accent.copy(alpha = 0.12f), shape)
                            } else {
                                Modifier.border(AppStrokeTokens.Standard, palette.outline, shape)
                            }
                        )
                        .clickable {
                            if (index != selectedIndex) onSelect(index)
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = tab.title,
                        color = if (selected) palette.accent else palette.secondaryText,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        }
        if (isRevalidating) {
            Spacer(modifier = Modifier.width(4.dp))
            io.legado.app.ui.widget.compose.ListLoadingIndicator(
                accentColor = palette.accent,
                size = io.legado.app.ui.widget.compose.AppLoadingSize.Small
            )
        }
        if (showJumpArrow) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_right),
                contentDescription = stringResource(R.string.homepage_more),
                tint = palette.secondaryText,
                modifier = Modifier
                    .padding(start = 4.dp, end = 4.dp)
                    .size(20.dp)
                    .clickable(onClick = onArrowClick),
            )
        }
    }
}

@Composable
private fun HomepageBooksContent(
    module: HomepageModuleUi,
    books: List<HomepageBookItemUi>,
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


