package io.legado.app.ui.main.rss

import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import com.bumptech.glide.request.RequestOptions
import io.legado.app.R
import io.legado.app.data.entities.RssSource
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

/**
 * 经典订阅页：订阅源宫格。
 *
 * 原来由 `item_rss.xml` + `RssAdapter` 承载（1/2/3 列三套排版），迁移后
 * `AppConfig.rssSourceLayout` 直接当列数，卡片由 [RssSourceCard] 渲染。
 * 现代模式不经过这里（顶栏是 `MainTopBarView`，正文是文章流面板）。
 */
@Composable
internal fun RssClassicScreen(
    sources: List<RssSource>,
    columns: Int,
    refreshing: Boolean,
    emptyVisible: Boolean,
    scrollToTopSignal: Int,
    fragment: Fragment,
    lifecycle: Lifecycle,
    onRefresh: () -> Unit,
    onOpenSource: (RssSource) -> Unit,
    onSourceMenu: (RssSource) -> Unit,
    unreadCounts: Map<String, Int> = emptyMap(),
) {
    val palette = rememberAppManagementPalette()
    val gridState = rememberLazyGridState()

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) gridState.scrollToItem(0)
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        if (sources.isEmpty()) {
            if (emptyVisible) {
                ListStatePlaceholder(
                    text = androidx.compose.ui.res.stringResource(R.string.rss_source_empty),
                    textColor = palette.settings.secondaryText,
                    accentColor = palette.settings.accent,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize())
            }
            return@PullToRefreshBox
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns.coerceIn(1, 3)),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(sources, key = { it.sourceUrl }) { source ->
                RssSourceCard(
                    source = source,
                    columns = columns,
                    unreadBadge = formatUnreadBadge(unreadCounts[source.sourceUrl] ?: 0),
                    fragment = fragment,
                    lifecycle = lifecycle,
                    onClick = { onOpenSource(source) },
                    onMenuClick = { onSourceMenu(source) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RssSourceCard(
    source: RssSource,
    columns: Int,
    unreadBadge: String?,
    fragment: Fragment,
    lifecycle: Lifecycle,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
) {
    val palette = rememberAppManagementPalette()
    val rowColor = Color(palette.settings.row)
    val isSingleColumn = columns <= 1
    val isHorizontal = columns <= 2
    val iconSize = when {
        isSingleColumn -> 44.dp
        columns == 2 -> 36.dp
        else -> 40.dp
    }
    val iconRadius = if (isSingleColumn) 12.dp else 10.dp
    val cardPadding = when {
        isSingleColumn -> PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        columns == 2 -> PaddingValues(horizontal = 10.dp, vertical = 10.dp)
        else -> PaddingValues(horizontal = 8.dp, vertical = 10.dp)
    }
    val cardRadius = palette.miuix.panelRadius ?: 12.dp
    val cardShape = RoundedCornerShape(cardRadius)
    // 单列/两列横排垂直居中（两列更紧凑且省略右侧箭头）；三列竖排居中
    // 整张卡片短按进列表、长按弹操作菜单，与历史 RssAdapter 交互保持一致
    LegadoMiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMenuClick
            ),
        color = rowColor,
        contentColor = palette.settings.primaryText,
        cornerRadius = cardRadius,
        insidePadding = cardPadding
    ) {
        if (isHorizontal) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isSingleColumn) 44.dp else 40.dp)
            ) {
                RssSourceIcon(source, iconSize, iconRadius, fragment, lifecycle)
                Spacer(Modifier.width(if (isSingleColumn) 12.dp else 10.dp))
                Text(
                    text = source.sourceName,
                    color = palette.settings.primaryText,
                    style = if (isSingleColumn) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!unreadBadge.isNullOrBlank()) {
                    AppStatusBadge(
                        text = unreadBadge,
                        tone = AppBadgeTone.Accent,
                        palette = palette.miuix
                    )
                }
                if (isSingleColumn) {
                    Text(
                        text = "›",
                        color = palette.settings.secondaryText,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 6.dp, end = 4.dp)
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    RssSourceIcon(source, iconSize, iconRadius, fragment, lifecycle)
                    if (!unreadBadge.isNullOrBlank()) {
                        AppStatusBadge(
                            text = unreadBadge,
                            tone = AppBadgeTone.Accent,
                            palette = palette.miuix
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = source.sourceName,
                    color = palette.settings.primaryText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    minLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** 图标沿用 [ImageLoader]（与旧 RssAdapter 同一套 Glide 管线：按 sourceOrigin 取 UA/header，失败/空图回退默认订阅图标）。 */
@Composable
private fun RssSourceIcon(
    source: RssSource,
    size: androidx.compose.ui.unit.Dp,
    cornerRadius: androidx.compose.ui.unit.Dp,
    fragment: Fragment,
    lifecycle: Lifecycle,
) {
    val loadKey = source.sourceUrl to source.sourceIcon
    AndroidView(
        // 圆角交给 Compose 裁剪：FilletImageView 的 radius 只能从 XML 属性读，程序化创建设不了
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
        },
        update = { view ->
            if (view.tag == loadKey) return@AndroidView
            view.tag = loadKey
            val options = RequestOptions()
                .set(OkHttpModelLoader.sourceOriginOption, source.sourceUrl)
            ImageLoader.load(fragment, lifecycle, source.sourceIcon)
                .apply(options)
                .centerCrop()
                .placeholder(R.drawable.image_rss)
                .error(R.drawable.image_rss)
                .into(view)
        }
    )
}
