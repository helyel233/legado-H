package io.legado.app.ui.rss.article

import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.SqliteInQueryPolicy
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.help.webView.WebViewPool
import io.legado.app.model.rss.Rss
import io.legado.app.ui.rss.RssTabItem
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.AppTextField
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.ui.widget.compose.ListLoadingIndicator
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.utils.stackTraceStr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
private class RssArticleFeedController(
    private val scope: CoroutineScope,
    private val source: RssSource,
    private val sortName: String,
    private val sortUrl: String,
    private val searchKey: String?
) {
    var isRefreshing by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(true)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    private var page = 1
    private var nextPageUrl: String? = null
    private var order = System.currentTimeMillis()
    private var loadJob: Coroutine<Pair<MutableList<RssArticle>, String?>>? = null

    fun refresh() {
        isRefreshing = true
        isLoadingMore = false
        loadError = null
        page = 1
        order = System.currentTimeMillis()
        loadJob?.cancel()
        loadJob = Rss.getArticles(
            scope = scope,
            sortName = sortName,
            sortUrl = sortUrl,
            rssSource = source,
            page = page,
            key = searchKey,
            webViewPoolScope = WebViewPool.Scope.RSS
        ).onSuccess(Dispatchers.IO) { result ->
            val articles = result.first
            articles.forEach { article ->
                article.order = order--
            }
            appDb.rssArticleDao.insert(*articles.toTypedArray())
            if (!source.ruleNextPage.isNullOrEmpty()) {
                appDb.rssArticleDao.clearOld(source.sourceUrl, sortName, order)
            }
            val nextUrl = result.second
            val canLoadMore = articles.isNotEmpty() &&
                !source.ruleNextPage.isNullOrEmpty() &&
                !nextUrl.isNullOrEmpty()
            withContext(Dispatchers.Main) {
                nextPageUrl = nextUrl
                hasMore = canLoadMore
                loadError = null
                isRefreshing = false
            }
        }.onError { error ->
            AppLog.put("rss获取内容失败", error)
            loadError = error.stackTraceStr
            hasMore = false
            isRefreshing = false
        }
    }

    fun loadMore() {
        if (isRefreshing || isLoadingMore || !hasMore) return
        val pageUrl = nextPageUrl
        if (pageUrl.isNullOrEmpty()) {
            hasMore = false
            return
        }
        val nextPage = page + 1
        isLoadingMore = true
        loadError = null
        loadJob?.cancel()
        loadJob = Rss.getArticles(
            scope = scope,
            sortName = sortName,
            sortUrl = pageUrl,
            rssSource = source,
            page = nextPage,
            key = searchKey,
            webViewPoolScope = WebViewPool.Scope.RSS
        ).onSuccess(Dispatchers.IO) { result ->
            val articles = result.first
            val nextUrl = result.second
            val appended = persistLoadMore(articles)
            val canLoadMore = appended && !nextUrl.isNullOrEmpty()
            withContext(Dispatchers.Main) {
                page = nextPage
                nextPageUrl = nextUrl
                hasMore = canLoadMore
                loadError = null
                isLoadingMore = false
            }
        }.onError { error ->
            AppLog.put("rss获取内容失败", error)
            loadError = error.stackTraceStr
            isLoadingMore = false
        }
    }

    private fun persistLoadMore(articles: List<RssArticle>): Boolean {
        if (articles.isEmpty()) return false
        val links = articles.map { it.link }
        val existLinks = hashSetOf<String>()
        SqliteInQueryPolicy.chunk(links).forEach { chunk ->
            existLinks += appDb.rssArticleDao.existLinks(
                articles.first().origin,
                articles.first().sort,
                chunk
            )
        }
        val existCount = articles.count { it.link in existLinks }
        if (existCount == articles.size) {
            return false
        }
        articles.forEach { article ->
            article.order = order--
        }
        appDb.rssArticleDao.append(*articles.toTypedArray())
        return true
    }

    fun cancel() {
        loadJob?.cancel()
        loadJob = null
        isRefreshing = false
        isLoadingMore = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RssArticleFeedPane(
    source: RssSource,
    sortName: String,
    sortUrl: String,
    searchKey: String?,
    articleStyle: Int,
    isActivePage: Boolean,
    refreshSignal: Int,
    palette: AppManagementPalette,
    onOpenArticle: (RssArticle) -> Unit,
    modifier: Modifier = Modifier,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    scrollToTopSignal: Int = 0,
    showFilterBar: Boolean = false,
    onToggleArticleRead: ((RssArticle) -> Unit)? = null,
    onCachedArticlesChanged: ((List<RssArticle>) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val controller = remember(source.sourceUrl, sortName, sortUrl, searchKey) {
        RssArticleFeedController(
            scope = scope,
            source = source,
            sortName = sortName,
            sortUrl = sortUrl,
            searchKey = searchKey
        )
    }

    DisposableEffect(controller) {
        onDispose { controller.cancel() }
    }

    var initialLoaded by remember(controller) { mutableStateOf(false) }
    LaunchedEffect(controller, source.preload, isActivePage) {
        if (!initialLoaded && (source.preload || isActivePage)) {
            initialLoaded = true
            controller.refresh()
        }
    }

    var handledRefreshSignal by remember(controller) { mutableIntStateOf(refreshSignal) }
    LaunchedEffect(controller, refreshSignal) {
        if (refreshSignal != handledRefreshSignal) {
            handledRefreshSignal = refreshSignal
            controller.refresh()
        }
    }

    val articles by produceState<List<RssArticle>>(initialValue = emptyList(), source.sourceUrl, sortName) {
        appDb.rssArticleDao.flowByOriginSort(source.sourceUrl, sortName)
            .catch { error ->
                AppLog.put("订阅文章界面获取数据失败\n${error.localizedMessage}", error)
            }
            .flowOn(Dispatchers.IO)
            .collect { value = it }
    }
    LaunchedEffect(articles, isActivePage) {
        if (isActivePage) onCachedArticlesChanged?.invoke(articles)
    }
    var unreadOnly by remember(source.sourceUrl, sortName) { mutableStateOf(false) }
    var localQuery by remember(source.sourceUrl, sortName) { mutableStateOf("") }
    var filterExpanded by remember(source.sourceUrl, sortName) { mutableStateOf(false) }
    val unreadCount = remember(articles) { articles.count { !it.read } }
    val displayArticles = remember(articles, unreadOnly, localQuery, showFilterBar) {
        if (showFilterBar) filterRssArticles(articles, unreadOnly, localQuery) else articles
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Column(modifier = modifier.fillMaxSize()) {
        if (showFilterBar && articles.isNotEmpty()) {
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
                AppManagementIconAction(
                    iconRes = R.drawable.ic_search,
                    contentDescription = stringResource(R.string.rss_local_filter_hint),
                    tint = if (filterExpanded || localQuery.isNotBlank()) palette.settings.accent else palette.settings.secondaryText,
                    onClick = { filterExpanded = !filterExpanded }
                )
            }
            if (filterExpanded || localQuery.isNotBlank()) {
                AppTextField(
                    value = localQuery,
                    onValueChange = { localQuery = it },
                    hint = stringResource(R.string.rss_local_filter_hint),
                    singleLine = true,
                    showClearButton = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = controller.isRefreshing,
            onRefresh = { controller.refresh() },
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            if (displayArticles.isEmpty()) {
                if (!controller.isRefreshing) {
                    ListStatePlaceholder(
                        text = if (articles.isNotEmpty()) {
                            stringResource(R.string.rss_filter_empty)
                        } else {
                            controller.loadError ?: stringResource(R.string.empty)
                        },
                        textColor = palette.settings.secondaryText,
                        accentColor = palette.settings.accent,
                        actionText = if (articles.isNotEmpty()) {
                            stringResource(R.string.clear)
                        } else {
                            stringResource(R.string.refresh)
                        },
                        onAction = {
                            if (articles.isNotEmpty()) {
                                unreadOnly = false
                                localQuery = ""
                            } else {
                                controller.refresh()
                            }
                        },
                        fontFamily = palette.settings.bodyFontFamily
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        ListLoadingIndicator(accentColor = palette.settings.accent)
                    }
                }
            } else if (articleStyle == 2 || articleStyle == 3 || articleStyle == 4) {
                val gridState = rememberLazyGridState()
                val columns = rssArticleGridColumns(articleStyle, isLandscape)
                LaunchedEffect(scrollToTopSignal) {
                    if (scrollToTopSignal > 0) gridState.scrollToItem(0)
                }
                val shouldLoadMore by remember(gridState) {
                    derivedStateOf {
                        val info = gridState.layoutInfo
                        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                        info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 5
                    }
                }
                LaunchedEffect(shouldLoadMore, displayArticles.size, controller.hasMore, controller.loadError) {
                    if (shouldLoadMore && controller.hasMore && controller.loadError == null) {
                        controller.loadMore()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 8.dp + topContentPadding,
                            bottom = 8.dp + bottomContentPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = displayArticles,
                            key = { "${it.origin}\u0000${it.link}\u0000${it.sort}" }
                        ) { article ->
                            RssArticleItemCard(
                                article = article,
                                articleStyle = articleStyle,
                                palette = palette,
                                onClick = { onOpenArticle(article) },
                                onLongClick = onToggleArticleRead?.let { cb -> { cb(article) } }
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            RssLoadMoreFooter(
                                isLoading = controller.isLoadingMore,
                                hasMore = controller.hasMore,
                                errorText = controller.loadError,
                                palette = palette,
                                onLoadMore = { controller.loadMore() }
                            )
                        }
                    }
                    ComposeLazyGridFastScroller(
                        state = gridState,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            } else {
                val listState = rememberLazyListState()
                LaunchedEffect(scrollToTopSignal) {
                    if (scrollToTopSignal > 0) listState.scrollToItem(0)
                }
                val shouldLoadMore by remember(listState) {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                        info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
                    }
                }
                LaunchedEffect(shouldLoadMore, displayArticles.size, controller.hasMore, controller.loadError) {
                    if (shouldLoadMore && controller.hasMore && controller.loadError == null) {
                        controller.loadMore()
                    }
                }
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
                            top = 8.dp + topContentPadding,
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
                                articleStyle = articleStyle,
                                palette = palette,
                                onClick = { onOpenArticle(article) },
                                onLongClick = onToggleArticleRead?.let { cb -> { cb(article) } }
                            )
                        }
                        item {
                            RssLoadMoreFooter(
                                isLoading = controller.isLoadingMore,
                                hasMore = controller.hasMore,
                                errorText = controller.loadError,
                                palette = palette,
                                onLoadMore = { controller.loadMore() }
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

@Composable
internal fun RssArticleItemCard(
    article: RssArticle,
    articleStyle: Int,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    subtitle: String? = null,
    onLongClick: (() -> Unit)? = null
) {
    val titleColor = if (article.read) {
        palette.settings.secondaryText
    } else {
        palette.settings.primaryText
    }
    AppManagementCard(
        palette = palette,
        onClick = onClick,
        onLongClick = onLongClick,
        insidePadding = when (articleStyle) {
            0 -> PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            2, 3, 4 -> PaddingValues(10.dp)
            else -> PaddingValues(12.dp)
        }
    ) {
        if (articleStyle == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.title,
                        color = titleColor,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = palette.settings.bodyFontFamily,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        subtitle?.takeIf { it.isNotBlank() },
                        article.pubDate?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = meta,
                            color = palette.settings.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            fontFamily = palette.settings.bodyFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!article.image.isNullOrBlank()) {
                    RssArticleThumbImage(
                        origin = article.origin,
                        imageUrl = article.image,
                        cacheKey = "${article.origin}\u0000${article.link}\u00000",
                        placeholderRes = null,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .width(96.dp)
                            // ui-token-ignore: 96x68 封面缩略图，比例固定，非文本控件
                            .height(68.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                }
            }
        } else {
            val isGrid = articleStyle == 2
            val imageHeight = when (articleStyle) {
                1 -> 200.dp
                2 -> 240.dp
                4 -> 160.dp
                else -> 190.dp
            }
            val placeholderRes = when (articleStyle) {
                2 -> R.drawable.transparent_placeholder
                else -> null
            }
            if (!article.image.isNullOrBlank() || isGrid) {
                RssArticleThumbImage(
                    origin = article.origin,
                    imageUrl = article.image,
                    cacheKey = "${article.origin}\u0000${article.link}\u0000$articleStyle",
                    placeholderRes = placeholderRes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(imageHeight)
                        .clip(MaterialTheme.shapes.small)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = article.title,
                color = titleColor,
                style = if (articleStyle == 1) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                fontWeight = if (articleStyle == 1 || articleStyle == 3) FontWeight.Bold else FontWeight.Medium,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = if (articleStyle == 3) 3 else 2,
                overflow = TextOverflow.Ellipsis
            )
            val pubDate = article.pubDate
            if (!pubDate.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pubDate,
                    color = palette.settings.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = palette.settings.bodyFontFamily,
                    maxLines = if (articleStyle == 3) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RssArticleThumbImage(
    origin: String,
    imageUrl: String?,
    cacheKey: String,
    placeholderRes: Int?,
    modifier: Modifier = Modifier
) {
    var loadFailed by remember(cacheKey, imageUrl) { mutableStateOf(false) }
    if (loadFailed && placeholderRes == null) return
    AndroidView(
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = ctx.getString(R.string.img_cover)
            }
        },
        update = { iv ->
            val tagKey = "$origin\u0000$imageUrl\u0000$placeholderRes"
            if (iv.tag != tagKey) {
                iv.tag = tagKey
                val options = RequestOptions().set(OkHttpModelLoader.sourceOriginOption, origin)
                val request = ImageLoader.load(iv.context, imageUrl)
                    .apply(options)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                if (placeholderRes != null) {
                    request.placeholder(placeholderRes).into(iv)
                } else {
                    request.addListener(object : RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: GlideException?,
                            model: Any?,
                            target: Target<Drawable>,
                            isFirstResource: Boolean
                        ): Boolean {
                            loadFailed = true
                            return false
                        }

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: Target<Drawable>?,
                            dataSource: DataSource,
                            isFirstResource: Boolean
                        ): Boolean = false
                    }).into(iv)
                }
            }
        },
        onRelease = { iv ->
            runCatching { Glide.with(iv).clear(iv) }
        },
        modifier = modifier
    )
}

@Composable
private fun RssLoadMoreFooter(
    isLoading: Boolean,
    hasMore: Boolean,
    errorText: String?,
    palette: AppManagementPalette,
    onLoadMore: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isLoading && (errorText != null || hasMore), onClick = onLoadMore)
            .padding(vertical = 14.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ListLoadingIndicator(
                        accentColor = palette.settings.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.loading),
                        color = palette.settings.secondaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = palette.settings.bodyFontFamily
                    )
                }
            }
            errorText != null -> {
                Text(
                    text = errorText,
                    color = palette.settings.danger,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = palette.settings.bodyFontFamily,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            hasMore -> {
                Text(
                    text = stringResource(R.string.more),
                    color = palette.settings.secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = palette.settings.bodyFontFamily
                )
            }
            else -> {
                Text(
                    text = stringResource(R.string.bottom_line),
                    color = palette.settings.secondaryText.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = palette.settings.bodyFontFamily
                )
            }
        }
    }
}

@Composable
internal fun RssSortScreen(
    source: RssSource?,
    sourceName: String,
    tabs: List<RssTabItem>,
    searchKey: String?,
    pureSearch: Boolean,
    articleStyle: Int,
    isStarred: Boolean,
    searchBarVisible: Boolean,
    searchDraft: String,
    currentTabIndex: Int,
    refreshSignal: Int,
    onBack: () -> Unit,
    onTabIndexChanged: (Int) -> Unit,
    onSearchIconClick: () -> Unit,
    onSearchDraftChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onShareSource: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLogin: () -> Unit,
    onRefreshSort: () -> Unit,
    onSetVariable: () -> Unit,
    onEditSource: () -> Unit,
    onSwitchLayout: () -> Unit,
    onReadRecord: () -> Unit,
    onMarkAllRead: () -> Unit,
    onToggleArticleRead: (RssArticle) -> Unit,
    onCachedArticlesChanged: (List<RssArticle>) -> Unit,
    onClearArticles: () -> Unit,
    onOpenArticle: (RssArticle) -> Unit
) {
    val hasSearchUrl = !source?.searchUrl.isNullOrBlank()
    val title = remember(pureSearch, searchKey, tabs, sourceName) {
        when {
            pureSearch -> searchKey
            tabs.size == 1 && tabs.first().sortName.isNotEmpty() -> searchKey ?: tabs.first().sortName
            else -> sourceName
        }
    } ?: stringResource(R.string.rss_search_hint)

    val pageCount = tabs.size
    val safeInitialPage = if (pageCount > 0) currentTabIndex.coerceIn(0, pageCount - 1) else 0
    val pagerState = rememberPagerState(initialPage = safeInitialPage, pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchBarVisible) {
        if (searchBarVisible) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(currentTabIndex, pageCount) {
        if (pageCount > 0) {
            val target = currentTabIndex.coerceIn(0, pageCount - 1)
            if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }
    }

    LaunchedEffect(pagerState.settledPage, pageCount) {
        if (pageCount > 0) {
            val settled = pagerState.settledPage.coerceIn(0, pageCount - 1)
            if (settled != currentTabIndex) {
                onTabIndexChanged(settled)
            }
        }
    }

    val topActions = buildList {
        if (hasSearchUrl) {
            add(
                AppManagementAction(
                    text = stringResource(R.string.search),
                    iconRes = R.drawable.ic_search,
                    onClick = onSearchIconClick
                )
            )
        }
        add(
            AppManagementAction(
                text = stringResource(R.string.share),
                iconRes = R.drawable.ic_share,
                onClick = onShareSource
            )
        )
        add(
            AppManagementAction(
                text = stringResource(R.string.favorite),
                iconRes = if (isStarred) R.drawable.ic_star else R.drawable.ic_star_border,
                onClick = onToggleFavorite
            )
        )
        if (!pureSearch) {
            val hasLogin = !source?.loginUrl.isNullOrBlank()
            val loginLabel = stringResource(R.string.login)
            val refreshSortLabel = stringResource(R.string.refresh_sort)
            val setVariableLabel = stringResource(R.string.set_source_variable)
            val editSourceLabel = stringResource(R.string.edit_source)
            val switchLayoutLabel = stringResource(R.string.switchLayout)
            val readRecordLabel = stringResource(R.string.read_record)
            val markAllReadLabel = stringResource(R.string.rss_mark_all_read)
            val clearLabel = stringResource(R.string.clear)
            add(
                AppManagementAction(
                    text = stringResource(R.string.more_menu),
                    iconRes = R.drawable.ic_more_vert,
                    menuActions = {
                        buildList {
                            if (hasLogin) {
                                add(
                                    AppManagementMenuAction(
                                        text = loginLabel,
                                        onClick = onLogin
                                    )
                                )
                            }
                            add(
                                AppManagementMenuAction(
                                    text = refreshSortLabel,
                                    onClick = onRefreshSort
                                )
                            )
                            add(
                                AppManagementMenuAction(
                                    text = setVariableLabel,
                                    onClick = onSetVariable
                                )
                            )
                            add(
                                AppManagementMenuAction(
                                    text = editSourceLabel,
                                    onClick = onEditSource
                                )
                            )
                            add(
                                AppManagementMenuAction(
                                    text = switchLayoutLabel,
                                    onClick = onSwitchLayout
                                )
                            )
                            add(
                                AppManagementMenuAction(
                                    text = readRecordLabel,
                                    onClick = onReadRecord
                                )
                            )
                            add(
                                AppManagementMenuAction(
                                    text = markAllReadLabel,
                                    onClick = onMarkAllRead
                                )
                            )
                            add(
                                AppManagementMenuAction(
                                    text = clearLabel,
                                    danger = true,
                                    onClick = onClearArticles
                                )
                            )
                        }
                    }
                )
            )
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    AppManagementScaffold(
        title = title,
        selectedCount = 0,
        totalCount = 0,
        topActions = topActions,
        onBack = onBack
    ) { palette ->
        Column(modifier = Modifier.fillMaxSize()) {
            if (searchBarVisible && hasSearchUrl) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppSearchField(
                        query = searchDraft,
                        onQueryChange = onSearchDraftChange,
                        modifier = Modifier.weight(1f),
                        hint = stringResource(R.string.rss_search_hint),
                        palette = palette,
                        onSearch = {
                            val trimmed = searchDraft.trim()
                            if (trimmed.isNotBlank()) {
                                focusManager.clearFocus()
                                onSubmitSearch(trimmed)
                            }
                        },
                        focusRequester = searchFocusRequester
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AppManagementIconAction(
                        iconRes = R.drawable.ic_search,
                        contentDescription = stringResource(R.string.search),
                        tint = palette.settings.accent,
                        onClick = {
                            val trimmed = searchDraft.trim()
                            if (trimmed.isNotBlank()) {
                                focusManager.clearFocus()
                                onSubmitSearch(trimmed)
                            }
                        }
                    )
                }
            }

            if (!pureSearch && tabs.size > 1) {
                var rowCount = when {
                    tabs.size <= 10 -> 1
                    tabs.size <= 20 -> 2
                    else -> 3
                }
                if (rowCount > 1 && isLandscape) rowCount--
                val maxTagsPerRow = (tabs.size + rowCount - 1) / rowCount
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.chunked(maxTagsPerRow).forEachIndexed { rowIndex, rowItems ->
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = rowItems,
                                key = { _, item -> item.itemId }
                            ) { indexInRow, tab ->
                                val globalIndex = rowIndex * maxTagsPerRow + indexInRow
                                AppPackageManageActionButton(
                                    text = tab.sortName,
                                    palette = palette.miuix,
                                    selected = globalIndex == pagerState.currentPage,
                                    onClick = {
                                        scope.launch {
                                            pagerState.animateScrollToPage(globalIndex)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (source == null || tabs.isEmpty()) {
                ListStatePlaceholder(
                    text = stringResource(R.string.empty),
                    textColor = palette.settings.secondaryText,
                    accentColor = palette.settings.accent,
                    fontFamily = palette.settings.bodyFontFamily
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    key = { page -> tabs.getOrNull(page)?.itemId ?: page },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) { page ->
                    val tab = tabs.getOrNull(page) ?: return@HorizontalPager
                    RssArticleFeedPane(
                        source = source,
                        sortName = tab.sortName,
                        sortUrl = tab.sortUrl,
                        searchKey = tab.searchKey,
                        articleStyle = articleStyle,
                        isActivePage = page == pagerState.currentPage,
                        refreshSignal = refreshSignal,
                        palette = palette,
                        onOpenArticle = onOpenArticle,
                        showFilterBar = true,
                        onToggleArticleRead = onToggleArticleRead,
                        onCachedArticlesChanged = onCachedArticlesChanged
                    )
                }
            }
        }
    }
}
