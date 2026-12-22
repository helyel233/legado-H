package io.legado.app.ui.book.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItemStyle
import io.legado.app.ui.main.bookshelf.compose.rememberBookshelfListRenderConfig
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppBottomSheetFrame
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.ListLoadingIndicator
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.SearchBookListItem
import io.legado.app.ui.widget.compose.SearchBookPreviewOverlay
import io.legado.app.ui.widget.compose.SearchBookPreviewState
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.stableSearchBookKey

/**
 * 搜索结果列表的 Compose 实现，复用与发现页一致的 [BookListCardSurface] 卡片骨架与
 * [rememberBookshelfListRenderConfig] 主题色板，使搜索结果与发现/书架视觉统一、随主题走。
 */
@Composable
fun SearchResultScreen(
    books: List<SearchBook>,
    query: String = "",
    isLoading: Boolean,
    hasMore: Boolean,
    scrollToTopSignal: Int,
    bookshelfTick: Int,
    searchFinished: Boolean,
    isInBookshelf: (SearchBook) -> Boolean,
    lifecycle: Lifecycle,
    onBookClick: (SearchBook) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    availableSourceGroups: List<String> = emptyList(),
    sourceGroupsByUrl: Map<String, Set<String>> = emptyMap(),
    pendingSlowSources: List<PendingSlowSource> = emptyList(),
    onSkipSource: (String) -> Unit = {},
    onDisableSource: (String) -> Unit = {},
    onSkipAllSlowSources: () -> Unit = {}
) {
    LegadoComposeTheme {
        val renderConfig = rememberBookshelfListRenderConfig()
        val dialogStyle = rememberAppDialogStyle()
        val miuixPalette = dialogStyle.toMiuixPalette()
        val rounded = AppConfig.bookshelfListItemStyle == BookshelfListItemStyle.RoundedCard
        // 玻璃签名按页算一次、逐行传入：本页根布局无自绘背景，
        // 列表卡片背后就是壁纸，属标准壁纸域。
        // 书架页 / 发现页调用同一个卡片骨架但不传这个签名，因此逐值保持原实底卡面。
        val glassSignature = rememberGlassConfigSignature()
        var previewState by remember { mutableStateOf<SearchBookPreviewState?>(null) }
        var filterState by remember { mutableStateOf(SearchFilterState()) }
        var showGroupPicker by remember { mutableStateOf(false) }
        var showSlowSheet by remember { mutableStateOf(false) }

        val displayedBooks = remember(books, query, filterState, sourceGroupsByUrl) {
            SearchResultFilterEngine.apply(books, query, filterState, sourceGroupsByUrl)
        }

        val shouldLoadMore by remember(displayedBooks, hasMore, isLoading) {
            derivedStateOf {
                if (!hasMore || isLoading || displayedBooks.isEmpty()) return@derivedStateOf false
                val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                last >= displayedBooks.lastIndex - 2
            }
        }
        LaunchedEffect(shouldLoadMore) {
            if (shouldLoadMore) onLoadMore()
        }
        LaunchedEffect(scrollToTopSignal) {
            if (scrollToTopSignal > 0) listState.scrollToItem(0)
        }

        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppChoiceChip(
                    text = stringResource(R.string.search_filter_exact_title),
                    selected = filterState.exactTitleOnly,
                    palette = miuixPalette,
                    onClick = { filterState = filterState.copy(exactTitleOnly = !filterState.exactTitleOnly) }
                )
                AppChoiceChip(
                    text = stringResource(R.string.search_filter_multi_source),
                    selected = filterState.multiSourceOnly,
                    palette = miuixPalette,
                    onClick = { filterState = filterState.copy(multiSourceOnly = !filterState.multiSourceOnly) }
                )
                if (availableSourceGroups.isNotEmpty()) {
                    AppChoiceChip(
                        text = filterState.sourceGroup ?: stringResource(R.string.group),
                        selected = filterState.sourceGroup != null,
                        palette = miuixPalette,
                        onClick = { showGroupPicker = true }
                    )
                }
                if (isLoading && pendingSlowSources.isNotEmpty()) {
                    AppStatusBadge(
                        text = stringResource(R.string.search_slow_sources_badge, pendingSlowSources.size),
                        tone = AppBadgeTone.Danger,
                        palette = miuixPalette,
                        modifier = Modifier.clickable { showSlowSheet = true }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                // 三态：初次加载指示 / 搜索结束空态 / 正常列表
                val palette = renderConfig.palette
                if (displayedBooks.isEmpty() && isLoading) {
                    ListLoadingIndicator(
                        accentColor = palette.accent,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (displayedBooks.isEmpty() && (searchFinished || books.isNotEmpty()) && !isLoading) {
                    ListStatePlaceholder(
                        text = stringResource(R.string.search_result_empty),
                        hint = stringResource(R.string.search_result_empty_hint),
                        textColor = palette.secondaryText,
                        accentColor = palette.accent,
                        fontFamily = palette.bodyFontFamily,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val horizontalPadding = if (rounded) 12.dp else 8.dp
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 4.dp,
                            bottom = 86.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (rounded) 8.dp else 2.dp)
                    ) {
                        itemsIndexed(
                            items = displayedBooks,
                            key = { _, book -> book.stableSearchBookKey() }
                        ) { _, book ->
                            val inBookshelf = remember(book.bookUrl, bookshelfTick) { isInBookshelf(book) }
                            SearchBookListItem(
                                book = book,
                                inBookshelf = inBookshelf,
                                rounded = rounded,
                                renderConfig = renderConfig,
                                lifecycle = lifecycle,
                                showOriginCount = true,
                                glassSignature = glassSignature,
                                onClick = { onBookClick(book) },
                                onPreview = { bounds ->
                                    previewState = SearchBookPreviewState(book, bounds)
                                }
                            )
                        }
                    }
                }
                ComposeLazyListFastScroller(
                    state = listState,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
                SearchBookPreviewOverlay(
                    state = previewState,
                    renderConfig = renderConfig,
                    fragment = null,
                    lifecycle = lifecycle,
                    onDismissed = { previewState = null },
                    onOpen = { book ->
                        previewState = null
                        onBookClick(book)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (showGroupPicker) {
            AppDialogFrame(
                onDismissRequest = { showGroupPicker = false },
                title = stringResource(R.string.group),
                scrollContent = true,
                content = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.all),
                            color = if (filterState.sourceGroup == null) dialogStyle.accent else dialogStyle.primaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    filterState = filterState.copy(sourceGroup = null)
                                    showGroupPicker = false
                                }
                                .padding(vertical = 8.dp)
                        )
                        availableSourceGroups.forEach { group ->
                            Text(
                                text = group,
                                color = if (filterState.sourceGroup == group) dialogStyle.accent else dialogStyle.primaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        filterState = filterState.copy(sourceGroup = group)
                                        showGroupPicker = false
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                },
                actions = {
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.close),
                        palette = miuixPalette,
                        cornerRadius = dialogStyle.actionRadius,
                        onClick = { showGroupPicker = false }
                    )
                }
            )
        }

        if (showSlowSheet && pendingSlowSources.isNotEmpty()) {
            AppBottomSheetFrame(
                onDismissRequest = { showSlowSheet = false },
                title = stringResource(R.string.search_slow_sources_title)
            ) {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.search_slow_skip_all),
                    palette = miuixPalette,
                    primary = true,
                    cornerRadius = dialogStyle.actionRadius,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onSkipAllSlowSources()
                        showSlowSheet = false
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(pendingSlowSources, key = { _, it -> it.sourceUrl }) { _, slow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slow.sourceName,
                                    color = dialogStyle.primaryText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${slow.elapsedMs / 1000}s",
                                    color = dialogStyle.secondaryText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.search_slow_skip_once),
                                palette = miuixPalette,
                                primary = true,
                                minWidth = 0.dp,
                                cornerRadius = dialogStyle.actionRadius,
                                onClick = { onSkipSource(slow.sourceUrl) }
                            )
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.search_slow_disable),
                                palette = miuixPalette,
                                danger = true,
                                minWidth = 0.dp,
                                cornerRadius = dialogStyle.actionRadius,
                                onClick = { onDisableSource(slow.sourceUrl) }
                            )
                        }
                    }
                }
            }
        }
    }
}
