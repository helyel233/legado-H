package io.legado.app.ui.main.rss

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import io.legado.app.ui.rss.article.RssArticleItemCard
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn

internal fun formatUnreadBadge(count: Int): String? = when {
    count <= 0 -> null
    count >= 100 -> "99+"
    else -> count.toString()
}

internal fun filterRefreshableSources(sources: List<RssSource>): List<RssSource> {
    return sources.filter { it.enabled && !it.singleUrl }
}

internal fun filterAggregateFeed(
    articles: List<RssArticle>,
    unreadOnly: Boolean,
    sourceOrigin: String?
): List<RssArticle> {
    return articles.filter { article ->
        (!unreadOnly || !article.read) &&
            (sourceOrigin.isNullOrBlank() || article.origin == sourceOrigin)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RssAggregateFeedPane(
    sourceNameMap: Map<String, String>,
    batchRefreshState: RssBatchRefreshState,
    palette: AppManagementPalette,
    onRefreshAll: () -> Unit,
    onCancelRefresh: () -> Unit,
    onOpenArticle: (RssArticle) -> Unit,
    onToggleArticleRead: ((RssArticle) -> Unit)? = null,
    modifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    scrollToTopSignal: Int = 0
) {
    val articles by produceState<List<RssArticle>>(initialValue = emptyList()) {
        appDb.rssArticleDao.flowRecentArticles(200)
            .catch { error ->
                AppLog.put("订阅聚合流获取失败\n${error.localizedMessage}", error)
            }
            .flowOn(Dispatchers.IO)
            .collect { value = it }
    }
    var unreadOnly by remember { mutableStateOf(false) }
    val unreadCount = remember(articles) { articles.count { !it.read } }
    val displayArticles = remember(articles, unreadOnly) {
        filterAggregateFeed(articles, unreadOnly = unreadOnly, sourceOrigin = null)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topContentPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppChoiceChip(
                text = stringResource(R.string.all),
                selected = !unreadOnly,
                onClick = { unreadOnly = false },
                palette = palette.miuix
            )
            AppChoiceChip(
                text = stringResource(R.string.rss_filter_unread_count, unreadCount),
                selected = unreadOnly,
                onClick = { unreadOnly = !unreadOnly },
                palette = palette.miuix
            )
            Spacer(modifier = Modifier.weight(1f))
            if (batchRefreshState.running) {
                AppChoiceChip(
                    text = "${batchRefreshState.done}/${batchRefreshState.total}",
                    selected = true,
                    onClick = onCancelRefresh,
                    palette = palette.miuix
                )
            } else if (batchRefreshState.failed > 0) {
                AppStatusBadge(
                    text = stringResource(R.string.rss_refresh_failed_count, batchRefreshState.failed),
                    tone = AppBadgeTone.Danger,
                    palette = palette.miuix
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = batchRefreshState.running,
            onRefresh = onRefreshAll,
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            if (displayArticles.isEmpty()) {
                ListStatePlaceholder(
                    text = if (articles.isNotEmpty()) {
                        stringResource(R.string.rss_filter_empty)
                    } else {
                        stringResource(R.string.empty)
                    },
                    textColor = palette.settings.secondaryText,
                    accentColor = palette.settings.accent,
                    actionText = if (articles.isNotEmpty()) {
                        stringResource(R.string.clear)
                    } else {
                        stringResource(R.string.refresh)
                    },
                    onAction = {
                        if (articles.isNotEmpty()) unreadOnly = false else onRefreshAll()
                    },
                    fontFamily = palette.settings.bodyFontFamily
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 4.dp,
                            bottom = 8.dp + bottomContentPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = displayArticles,
                            key = { "${it.origin}\u0000${it.link}\u0000${it.sort}" }
                        ) { article ->
                            RssArticleItemCard(
                                article = article,
                                articleStyle = 0,
                                palette = palette,
                                subtitle = sourceNameMap[article.origin],
                                onClick = { onOpenArticle(article) },
                                onLongClick = onToggleArticleRead?.let { cb -> { cb(article) } }
                            )
                        }
                    }
                    ComposeLazyListFastScroller(
                        state = listState,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
}
