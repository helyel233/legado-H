package io.legado.app.ui.main.bookshelf.compose

import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.lib.theme.composePanelRadius
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.ColorUtils as LegadoColorUtils
import io.legado.app.utils.BookIntroUtils
import splitties.init.appCtx

object BookshelfListItemStyle {
    const val Classic = 0
    const val RoundedCard = 1
}

@Immutable
data class BookshelfListPalette(
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val rowColor: Int,
    val rowPressedColor: Int,
    val borderColor: Int?,
    val panelRadiusPx: Float,
    val panelRadius: Dp,
    val actionRadius: Dp,
    val titleFontFamily: FontFamily,
    val bodyFontFamily: FontFamily,
    val themeSignature: String,
    val cardMaterialMode: String = GlassMaterialPreset.SOLID,
    val cardUsesGlassSampling: Boolean = false,
    val cardShadowDp: Dp = 0.dp,
    val hasUsableWallpaper: Boolean = false,
    val isEInk: Boolean = false
)

@Immutable
data class BookshelfListRenderConfig(
    val palette: BookshelfListPalette,
    val panelImage: Drawable?,
    val classicMinHeight: Dp = 112.dp,
    val classicCompactMinHeight: Dp = 82.dp,
    val roundedMinHeight: Dp = 154.dp,
    val roundedCompactMinHeight: Dp = 112.dp,
    val classicCoverWidth: Dp = 78.dp,
    val classicCompactCoverWidth: Dp = 58.dp,
    val cardCoverWidth: Dp = 94.dp,
    val cardCompactCoverWidth: Dp = 68.dp
)

@Composable
fun rememberBookshelfListPalette(): BookshelfListPalette {
    val context = LocalContext.current
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val cardScope = tokens.bookshelfCard
    val themeUiPalette = rememberThemeUiPalette()
    val rowBaseColor = themeUiPalette.cardColor
    val rowColor = cardScope.resolveSurfaceColorIfActive(rowBaseColor, tokens.env.isEInk)
    val rowPressedColor = if (tokens.env.isEInk) {
        rowBaseColor
    } else {
        val baseAlpha = android.graphics.Color.alpha(rowColor) / 255f
        LegadoColorUtils.withAlpha(rowBaseColor, (baseAlpha + 0.08f).coerceIn(0f, 1f))
    }
    val primaryText = Color(tokens.colors.titleTextArgb)
    val secondaryText = Color(tokens.colors.secondaryTextArgb)
    val accent = Color(tokens.colors.accentArgb)
    val border = UiCorner.panelBorderColor(context, cardScope.borderAlphaPercent)
    val panelRadiusPx = cardScope.panelRadiusPx
    val panelRadius = cardScope.panelRadiusDp.dp
    val actionRadius = cardScope.actionRadiusDp.dp
    val cardShadowDp = if (!tokens.env.isEInk && cardScope.shadowElevationDp > 0) {
        cardScope.shadowElevationDp.dp
    } else {
        0.dp
    }
    val cardUsesGlassSampling = !tokens.env.isEInk && cardScope.usesGlassSampling
    val titleFontFamily = FontFamily(context.titleTypeface())
    val bodyFontFamily = FontFamily(context.uiTypeface())
    return remember(
        rowColor,
        rowPressedColor,
        primaryText,
        secondaryText,
        accent,
        border,
        panelRadiusPx,
        panelRadius,
        actionRadius,
        cardScope.materialMode,
        cardUsesGlassSampling,
        cardShadowDp,
        tokens.wallpaperVisible,
        tokens.env.isEInk,
        titleFontFamily,
        bodyFontFamily,
        tokens.signature,
        themeUiPalette.signature
    ) {
        BookshelfListPalette(
            primaryText = primaryText,
            secondaryText = secondaryText,
            accent = accent,
            rowColor = rowColor,
            rowPressedColor = rowPressedColor,
            borderColor = border,
            panelRadiusPx = panelRadiusPx,
            panelRadius = panelRadius,
            actionRadius = actionRadius,
            titleFontFamily = titleFontFamily,
            bodyFontFamily = bodyFontFamily,
            themeSignature = themeUiPalette.signature,
            cardMaterialMode = cardScope.materialMode,
            cardUsesGlassSampling = cardUsesGlassSampling,
            cardShadowDp = cardShadowDp,
            hasUsableWallpaper = tokens.wallpaperVisible,
            isEInk = tokens.env.isEInk
        )
    }
}

@Composable
fun rememberBookshelfListRenderConfig(): BookshelfListRenderConfig {
    val context = LocalContext.current
    val palette = rememberBookshelfListPalette()
    val panelImage = remember(context, palette.panelRadiusPx, palette.themeSignature) {
        UiCorner.panelImageDrawable(context, palette.panelRadiusPx)
    }
    return remember(palette, panelImage) {
        BookshelfListRenderConfig(
            palette = palette,
            panelImage = panelImage
        )
    }
}

@Composable
fun BookshelfListItem(
    item: BookshelfItemUi,
    listLayout: Int,
    cardStyle: Int,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    showReadProgress: Boolean = false,
    glassSignature: String? = null,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    @Suppress("UNUSED_VARIABLE")
    val appearanceVersion = io.legado.app.ui.main.bookshelf.compose.LocalBookshelfAppearanceVersion.current
    val compact = listLayout == 1
    val normalizedIntroMaxLines = introMaxLines.coerceIn(0, 3)
    when (cardStyle) {
        BookshelfListItemStyle.RoundedCard -> BookshelfRoundedCardListItem(
            item = item,
            compact = compact,
            introMaxLines = normalizedIntroMaxLines,
            renderConfig = renderConfig,
            showReadProgress = showReadProgress,
            glassSignature = glassSignature,
            modifier = modifier,
            fragment = fragment,
            lifecycle = lifecycle,
            onClick = onClick,
            onLongClick = onLongClick
        )

        else -> BookshelfClassicListItem(
            item = item,
            compact = compact,
            introMaxLines = normalizedIntroMaxLines,
            renderConfig = renderConfig,
            showReadProgress = showReadProgress,
            glassSignature = glassSignature,
            modifier = modifier,
            fragment = fragment,
            lifecycle = lifecycle,
            onClick = onClick,
            onLongClick = onLongClick
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfClassicListItem(
    item: BookshelfItemUi,
    compact: Boolean,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    showReadProgress: Boolean,
    glassSignature: String?,
    modifier: Modifier,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    val palette = renderConfig.palette
    BookListCardSurface(
        rounded = false,
        compact = compact,
        renderConfig = renderConfig,
        modifier = modifier
            .fillMaxWidth(),
        glassSignature = glassSignature,
        onClick = { onClick(item) },
        onLongClick = { onLongClick(item) }
    ) { metrics ->
        BookshelfCoverBlock(
            item = item,
            width = metrics.coverWidth,
            style = CoverImageView.CoverStyle.COMPACT,
            fragment = fragment,
            lifecycle = lifecycle
        )
        Spacer(modifier = Modifier.width(12.dp))
        BookshelfListTextContent(
            item = item,
            compact = compact,
            palette = palette,
            modifier = Modifier.weight(1f),
            showIntro = true,
            showTags = false,
            introMaxLines = introMaxLines
        )
        BookshelfListStatus(
            item = item,
            palette = palette,
            showReadProgress = showReadProgress
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfRoundedCardListItem(
    item: BookshelfItemUi,
    compact: Boolean,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    showReadProgress: Boolean,
    glassSignature: String?,
    modifier: Modifier,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    val palette = renderConfig.palette
    BookListCardSurface(
        rounded = true,
        compact = compact,
        renderConfig = renderConfig,
        modifier = modifier
            .fillMaxWidth(),
        glassSignature = glassSignature,
        onClick = { onClick(item) },
        onLongClick = { onLongClick(item) }
    ) { metrics ->
        BookshelfCoverBlock(
            item = item,
            width = metrics.coverWidth,
            style = CoverImageView.CoverStyle.LIST,
            fragment = fragment,
            lifecycle = lifecycle
        )
        Spacer(modifier = Modifier.width(12.dp))
        BookshelfListTextContent(
            item = item,
            compact = compact,
            palette = palette,
            modifier = Modifier.weight(1f),
            showIntro = true,
            showTags = true,
            introMaxLines = introMaxLines
        )
        BookshelfListStatus(
            item = item,
            palette = palette,
            showReadProgress = showReadProgress
        )
    }
}

@Composable
private fun BookshelfCoverBlock(
    item: BookshelfItemUi,
    width: Dp,
    style: CoverImageView.CoverStyle,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.width(width)) {
        BookshelfListCover(
            item = item,
            width = width,
            style = style,
            fragment = fragment,
            lifecycle = lifecycle
        )
    }
}

@Composable
private fun BookshelfUnreadBadge(
    item: BookshelfItemUi,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier
) {
    if (item !is BookshelfBookItemUi) return
    if (!AppConfig.showUnread || item.unreadCount <= 0) return
    AppStatusBadge(
        text = item.unreadCount.coerceAtMost(99999).toString(),
        modifier = modifier.widthIn(min = 22.dp),
        tone = if (item.hasNewChapter) AppBadgeTone.Accent else AppBadgeTone.Neutral,
        backgroundColor = if (item.hasNewChapter) palette.accent else Color.Black.copy(alpha = 0.58f),
        contentColor = Color.White
    )
}

@Composable
private fun BookshelfListCover(
    item: BookshelfItemUi,
    width: Dp,
    style: CoverImageView.CoverStyle,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false
) {
    val tokens = LocalLegadoTokens.current
    val isEInk = tokens?.env?.isEInk ?: AppConfig.isEInkMode
    BookshelfComposeCover(
        item = item,
        modifier = modifier
            .then(if (fillWidth) Modifier else Modifier.width(width).aspectRatio(0.75f))
            .bookSpineRealismOverlay(
                enabled = !isEInk,
                cornerRadius = style.radiusDp.dp
            ),
        fragment = fragment,
        lifecycle = lifecycle,
        fillBounds = true,
        style = style
    )
}

@Composable
private fun BookshelfListTextContent(
    item: BookshelfItemUi,
    compact: Boolean,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier,
    showIntro: Boolean,
    showTags: Boolean,
    introMaxLines: Int
) {
    Column(modifier = modifier) {
        Text(
            text = item.displayName,
            color = palette.primaryText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            fontFamily = palette.titleFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))
        when (item) {
            is BookshelfBookItemUi -> BookshelfBookMeta(
                item = item,
                compact = compact,
                palette = palette,
                showIntro = showIntro,
                showTags = showTags,
                introMaxLines = introMaxLines
            )

            is BookshelfFolderItemUi -> Text(
                text = stringResource(R.string.bookshelf),
                color = palette.secondaryText,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            is BookshelfCollectionItemUi -> Text(
                text = stringResource(R.string.book_collection),
                color = palette.secondaryText,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BookshelfBookMeta(
    item: BookshelfBookItemUi,
    compact: Boolean,
    palette: BookshelfListPalette,
    showIntro: Boolean,
    showTags: Boolean,
    introMaxLines: Int
) {
    val book = item.display
    if (compact) {
        Text(
            text = listOf(book.author, book.durChapterTitle)
                .filter { !it.isNullOrBlank() }
                .joinToString(" • "),
            color = palette.secondaryText,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = palette.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    } else {
        BookshelfMetaLine(
            iconRes = R.drawable.ic_author,
            text = book.author,
            palette = palette
        )
        BookshelfMetaLine(
            iconRes = R.drawable.ic_history,
            text = book.durChapterTitle,
            palette = palette
        )
    }
    BookshelfMetaLine(
        iconRes = R.drawable.ic_book_last,
        text = book.latestChapterTitle,
        palette = palette
    )
    if (item.localFileChanged) {
        //本地 txt 文件在磁盘上被改动过，打开时会自动重新分割目录
        Text(
            text = appCtx.getString(R.string.ui_main_local_file_updated),
            color = palette.accent,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = palette.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
    if (showIntro && introMaxLines > 0) {
        // 简介清洗有正则开销，缓存到书籍维度，重组不重复计算
        val intro = remember(book) { BookIntroUtils.listIntro(book.getDisplayIntro()) }
        intro?.let { intro ->
            Text(
                text = intro,
                color = palette.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 17.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = introMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = if (compact) 3.dp else 4.dp)
            )
        }
    }
    if (showTags && item.tags.isNotEmpty()) {
        BookshelfTagChips(
            tags = item.tags,
            palette = palette,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun BookshelfMetaLine(
    iconRes: Int,
    text: String?,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier
) {
    if (text.isNullOrBlank()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = palette.secondaryText,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = palette.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BookshelfTagChips(
    tags: List<String>,
    palette: BookshelfListPalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.take(3).forEach { tag ->
            Text(
                text = tag,
                color = palette.accent,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(palette.actionRadius))
                    .background(palette.accent.copy(alpha = 0.12f))
                    .widthIn(max = 84.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun BookshelfListStatus(
    item: BookshelfItemUi,
    palette: BookshelfListPalette,
    showReadProgress: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (item !is BookshelfBookItemUi) return
    Column(
        modifier = modifier
            .padding(start = 8.dp)
            .widthIn(min = 42.dp, max = 76.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center
    ) {
        if (item.isUpdating) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                io.legado.app.ui.widget.compose.ListLoadingIndicator(
                    accentColor = Color.White,
                    size = io.legado.app.ui.widget.compose.AppLoadingSize.Small
                )
            }
        } else {
            BookshelfUnreadBadge(item = item, palette = palette)
        }
        item.lastUpdateText?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = palette.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (showReadProgress && item is BookshelfBookItemUi) {
            item.display.readProgressText?.let {
                Text(
                    text = it,
                    color = palette.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = palette.bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

private val BookshelfItemUi.displayName: String
    get() = when (this) {
        is BookshelfBookItemUi -> display.name
        is BookshelfFolderItemUi -> group.groupName
        is BookshelfCollectionItemUi -> collection.name
    }
