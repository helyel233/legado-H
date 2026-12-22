package io.legado.app.ui.book.changesource

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.toMiuixPalette
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.SearchBook
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppSearchField

@Composable
internal fun ChangeSourceHeader(
    title: String,
    subtitle: String?,
    showBack: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    isSearching: Boolean,
    style: AppDialogStyle,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onStartStopSearch: () -> Unit,
    onOpenMoreMenu: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                io.legado.app.ui.widget.compose.AppManagementIconAction(
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = stringResource(R.string.close),
                    tint = style.primaryText,
                    onClick = onBack
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = if (showBack) 2.dp else 4.dp)
            ) {
                Text(
                    text = title,
                    color = style.primaryText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = style.titleFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = style.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            io.legado.app.ui.widget.compose.AppManagementIconAction(
                iconRes = R.drawable.ic_screen,
                contentDescription = stringResource(R.string.screen),
                tint = if (showSearch) style.accent else style.primaryText,
                onClick = onToggleSearch
            )
            io.legado.app.ui.widget.compose.AppManagementIconAction(
                iconRes = if (isSearching) R.drawable.ic_stop_black_24dp else R.drawable.ic_refresh_black_24dp,
                contentDescription = stringResource(if (isSearching) R.string.stop else R.string.refresh),
                tint = style.primaryText,
                onClick = onStartStopSearch
            )
            LegadoMiuixActionButton(
                text = stringResource(R.string.more),
                palette = style.toMiuixPalette(),
                minWidth = 0.dp,
                cornerRadius = style.actionRadius,
                onClick = onOpenMoreMenu
            )
        }
        if (showSearch) {
            AppSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                hint = stringResource(R.string.screen),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            )
        }
        if (isSearching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = style.accent,
                trackColor = style.stroke.copy(alpha = 0.25f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChangeSourceItemRow(
    item: SearchBook,
    isCurrent: Boolean,
    score: Int,
    showWordCount: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSetScore: (Int) -> Unit,
    onPreview: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (score >= 0) {
                    Icon(
                        painter = painterResource(R.drawable.ic_praise),
                        contentDescription = stringResource(R.string.like_source),
                        tint = colorResource(
                            if (score > 0) R.color.md_red_A200 else R.color.md_red_100
                        ),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onSetScore(if (score > 0) 0 else 1) }
                            .padding(3.dp)
                    )
                }
                if (score <= 0) {
                    Icon(
                        painter = painterResource(R.drawable.ic_praise),
                        contentDescription = stringResource(R.string.not_like_source),
                        tint = colorResource(
                            if (score < 0) R.color.md_blue_A200 else R.color.md_blue_100
                        ),
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { rotationX = 180f }
                            .clickable { onSetScore(if (score < 0) 0 else -1) }
                            .padding(3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.originName,
                        color = style.primaryText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.respondTime in 1 until 180_000) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val tone = when {
                            item.respondTime <= 1500 -> AppBadgeTone.Accent
                            item.respondTime <= 4000 -> AppBadgeTone.Neutral
                            else -> AppBadgeTone.Danger
                        }
                        AppStatusBadge(
                            text = "${item.respondTime}ms",
                            tone = tone,
                            palette = style.toMiuixPalette()
                        )
                    }
                    if (item.author.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.author,
                            color = style.secondaryText,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp)
                        )
                    }
                }
                val lastChapter = item.getDisplayLastChapterTitle()
                if (lastChapter.isNotBlank()) {
                    Text(
                        text = lastChapter,
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showWordCount && !item.chapterWordCountText.isNullOrBlank()) {
                    Text(
                        text = item.chapterWordCountText.orEmpty(),
                        color = style.secondaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (showWordCount && item.respondTime >= 0) {
                    Text(
                        text = stringResource(R.string.respondTime, item.respondTime),
                        color = style.secondaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (onPreview != null) {
                Spacer(modifier = Modifier.width(6.dp))
                LegadoMiuixActionButton(
                    text = stringResource(R.string.change_source_preview),
                    palette = style.toMiuixPalette(),
                    minWidth = 0.dp,
                    cornerRadius = style.actionRadius,
                    onClick = onPreview
                )
            }
            if (isCurrent) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = style.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(color = style.stroke.copy(alpha = 0.45f))
    }
}

@Composable
internal fun ChangeSourceBottomBar(
    durText: String,
    style: AppDialogStyle,
    onScrollToDur: () -> Unit,
    onScrollToTop: () -> Unit,
    onScrollToBottom: () -> Unit
) {
    io.legado.app.ui.widget.compose.AppBottomActionBar(
        glassSignature = null,
        includeNavigationBarsPadding = false,
        showTopDivider = false,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        horizontalPadding = 0.dp,
        verticalPadding = 4.dp,
        modifier = Modifier.heightIn(min = 40.dp)
    ) {
        Text(
            text = durText,
            color = style.primaryText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onScrollToDur)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        io.legado.app.ui.widget.compose.AppManagementIconAction(
            iconRes = R.drawable.ic_arrow_drop_up,
            contentDescription = stringResource(R.string.go_to_top),
            tint = style.primaryText,
            onClick = onScrollToTop
        )
        io.legado.app.ui.widget.compose.AppManagementIconAction(
            iconRes = R.drawable.ic_arrow_drop_down,
            contentDescription = stringResource(R.string.go_to_bottom),
            tint = style.primaryText,
            onClick = onScrollToBottom
        )
    }
}
