package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookCollection
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.widget.compose.AppHapticType
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.imageBgAdaptiveScrim
import io.legado.app.ui.widget.compose.isTactileMotionDisabled
import io.legado.app.ui.widget.compose.rememberSemanticHaptic
import io.legado.app.ui.widget.compose.tactilePressScale
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.isUri
import io.legado.app.utils.toTimeAgo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import io.legado.app.R

sealed interface BookshelfItemUi {
    val key: String
    val contentType: String
}

// @Immutable：列表项为纯展示数据（字段构造后不再变化），
// 标注后 Compose 可跳过未变化 item 的重组，是书架滑动/刷新流畅度的关键
@Immutable
data class BookshelfFolderItemUi(
    val group: BookGroup
) : BookshelfItemUi {
    override val key: String = "folder:${group.groupId}"
    override val contentType: String = "folder"
}

@Immutable
data class BookshelfCollectionItemUi(
    val collection: BookCollection,
    val bookCount: Int,
    val previewBooks: List<Book>
) : BookshelfItemUi {
    override val key: String = "collection:${collection.collectionId}"
    override val contentType: String = "collection"
}

@Immutable
data class BookshelfBookItemUi(
    val display: BookShelfDisplay,
    val isUpdating: Boolean,
    val unreadCount: Int,
    val hasNewChapter: Boolean,
    val tags: List<String>,
    val lastUpdateText: String?,
    val localFileChanged: Boolean = false
) : BookshelfItemUi {
    override val key: String = "book:${display.bookUrl}"
    override val contentType: String = "book"
}

fun buildBookshelfItems(
    groups: List<BookGroup>,
    books: List<BookShelfDisplay>,
    isRootGroup: Boolean,
    groupId: Long,
    isUpdating: (String) -> Boolean,
    localChangedUrls: Set<String> = emptySet()
): List<BookshelfItemUi> {
    val configuredTags = AppConfig.bookshelfGroupTags[groupId].orEmpty()
    val hiddenTags = AppConfig.bookshelfHiddenTags[groupId].orEmpty()
    val bookItems = books.map { book ->
        BookshelfBookItemUi(
            display = book,
            isUpdating = !book.isLocal && isUpdating(book.bookUrl),
            unreadCount = book.getUnreadChapterNum(),
            hasNewChapter = book.lastCheckCount > 0,
            tags = book.displayUserTags(configuredTags, hiddenTags)
                .take(4),
            lastUpdateText = if (AppConfig.showLastUpdateTime && !book.isLocal) {
                book.latestChapterTime.toTimeAgo()
            } else {
                null
            },
            localFileChanged = book.isLocal && book.bookUrl in localChangedUrls
        )
    }
    if (!isRootGroup) {
        return bookItems
    }
    return groups.map(::BookshelfFolderItemUi) + bookItems
}

/**
 * 本地书籍文件在磁盘上被改动过（相对上次解析目录的时间）的书目集合。
 * 打开这些书时阅读器会自动重新分割目录，书架先给用户一个可见的提示。
 *
 * 只在轻量判断：content:// 走 DocumentFile 查询，文件路径直接取 mtime；
 * 取不到（如文件被移动）时返回 false，不影响书架展示。
 * 结果按（bookUrl, latestChapterTime）缓存，避免每次回前台/数据失效都重复查询 SAF。
 */
suspend fun computeLocalChangedBookUrls(books: List<BookShelfDisplay>): Set<String> {
    if (books.none { it.isLocal }) return emptySet()
    return withContext(Dispatchers.IO) {
        books.asSequence()
            .filter { it.isLocal }
            .filter { it.isLocalFileModified() }
            .mapTo(hashSetOf()) { it.bookUrl }
    }
}

/**
 * @return 文件 lastModified 是否新于上次解析目录的时间
 */
private fun BookShelfDisplay.isLocalFileModified(): Boolean {
    val cached = localModifiedCache[bookUrl]
    if (cached != null && cached.first == latestChapterTime) return cached.second
    val changed = runCatching {
        val lastModified = if (bookUrl.isUri()) {
            val uri = bookUrl.toUri()
            if (uri.isContentScheme()) {
                DocumentFile.fromSingleUri(appCtx, uri)?.lastModified() ?: return false
            } else {
                File(uri.path ?: return false).lastModified()
            }
        } else {
            File(bookUrl).lastModified()
        }
        lastModified > latestChapterTime
    }.getOrDefault(false)
    //本地书数量有限，缓存条目不会失控
    localModifiedCache[bookUrl] = latestChapterTime to changed
    return changed
}

/** 文件改动判断结果缓存：bookUrl -> (判断时的 latestChapterTime, 是否已改动) */
private val localModifiedCache = ConcurrentHashMap<String, Pair<Long, Boolean>>()

private fun BookShelfDisplay.displayUserTags(
    configuredTags: List<String>,
    hiddenTags: Set<String>
): List<String> {
    val userTags = BookTagHelper.parse(customTag)
    val visibleConfiguredTags = configuredTags
        .filterNot { configured -> hiddenTags.any { it.equals(configured, ignoreCase = true) } }
    val candidateTags = visibleConfiguredTags.ifEmpty { userTags }
    return candidateTags.filter { candidate ->
        userTags.any { it.equals(candidate, ignoreCase = true) }
    }.distinctBy { it.lowercase() }
}

fun updateBookshelfItemUpdating(
    items: List<BookshelfItemUi>,
    bookUrl: String,
    isUpdating: (String) -> Boolean
): List<BookshelfItemUi> {
    var changed = false
    val updatedItems = items.map { item ->
        if (item is BookshelfBookItemUi && item.display.bookUrl == bookUrl) {
            val nextUpdating = !item.display.isLocal && isUpdating(bookUrl)
            if (nextUpdating != item.isUpdating) {
                changed = true
                item.copy(isUpdating = nextUpdating)
            } else {
                item
            }
        } else {
            item
        }
    }
    return if (changed) updatedItems else items
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookshelfGridItem(
    item: BookshelfItemUi,
    /**
     * 玻璃观感签名，由页面（`BookshelfGridContent`）用 `rememberGlassConfigSignature()`
     * 算一次后下传。
     *
     * 不能在本函数里自己算：它会给每个可见项各注册一个偏好监听（网格通常 3 列 × 7 行
     * ≈ 20 个可见项），滚动时反复建销；而签名是整页同一份，页面算一次即可。
     */
    glassSignature: String,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit
) {
    val context = LocalContext.current
    @Suppress("UNUSED_VARIABLE")
    val appearanceVersion = LocalBookshelfAppearanceVersion.current
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val cardScope = tokens.bookshelfCard
    val themeSignature = tokens.paletteSignature
    val showBookName = AppConfig.showBookname
    val titleFontFamily = remember(context, themeSignature) {
        FontFamily(context.titleTypeface())
    }
    val titleColorArgb = tokens.colors.titleTextArgb
    val titleColor = remember(titleColorArgb) {
        Color(titleColorArgb)
    }
    val coverCorner = if (cardScope.isCustomOverride) {
        cardScope.actionRadiusDp.coerceAtLeast(2f).dp
    } else {
        4.dp
    }
    val coverShadow = if (!tokens.env.isEInk && cardScope.shadowElevationDp > 0) {
        cardScope.shadowElevationDp.dp
    } else {
        0.dp
    }
    val coverShape = RoundedCornerShape(coverCorner)
    val spineCorner = maxOf(coverCorner, CoverImageView.CoverStyle.GRID.radiusDp.dp)
    val tactileDisabled = tokens.env.isEInk || isTactileMotionDisabled()
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberSemanticHaptic()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .tactilePressScale(
                interactionSource = interactionSource,
                pressedScale = 0.965f,
                enabled = !tokens.env.isEInk
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = if (tactileDisabled) LocalIndication.current else null,
                hapticFeedbackEnabled = false,
                onClick = { onClick(item) },
                onLongClick = {
                    haptic(AppHapticType.Threshold)
                    onLongClick(item)
                }
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (coverShadow > 0.dp) Modifier.shadow(coverShadow, coverShape, clip = false) else Modifier)
                .clip(coverShape),
            contentAlignment = Alignment.TopEnd
        ) {
            BookshelfCover(
                item = item,
                modifier = Modifier
                    .fillMaxWidth()
                    .bookSpineRealismOverlay(
                        enabled = !tokens.env.isEInk,
                        cornerRadius = spineCorner
                    ),
                fragment = fragment,
                lifecycle = lifecycle
            )
            val readProgress = if (item is BookshelfBookItemUi && showBookName != 2) {
                BookCoverCraftPolicy.computeReadProgressFraction(
                    durChapterIndex = item.display.durChapterIndex,
                    totalChapterNum = item.display.totalChapterNum
                )
            } else {
                null
            }
            if (item is BookshelfBookItemUi) {
                BookshelfStatusBadge(item)
            }
            if (item is BookshelfBookItemUi && item.localFileChanged && !item.isUpdating) {
                BookshelfLocalFileChangedBadge(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .then(if (readProgress != null) Modifier.padding(bottom = 6.dp) else Modifier)
                )
            }
            if (readProgress != null) {
                BookCoverProgressMicroBar(
                    progress = readProgress,
                    accentColor = Color(tokens.colors.accentArgb),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                )
            }
            if (showBookName == 2) {
                Text(
                    text = item.displayName,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    color = Color.White,
                    fontFamily = titleFontFamily,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    // 封面自身排版复杂时白字易糊，加轻投影兜底
                    style = MaterialTheme.typography.bodySmall.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.7f),
                            offset = Offset(1f, 1f),
                            blurRadius = 4f
                        )
                    )
                )
            }
        }
        if (showBookName == 0) {
            // 自定义背景图下主题文字色直接压图难分辨：背景图模式时给标签加自适应衬底条
            // （浅色文字配深衬底、深色文字配浅衬底）；无背景图时不加，普通主题观感不变
            val baseScrim = imageBgAdaptiveScrim(titleColor)
            val scrimColor = when {
                tokens.env.isEInk -> baseScrim
                cardScope.isClearMode -> baseScrim.copy(alpha = baseScrim.alpha * GlassMaterialPreset.CLEAR_SURFACE_ALPHA)
                cardScope.isCustomOverride -> baseScrim.copy(alpha = baseScrim.alpha * cardScope.alphaFraction)
                else -> baseScrim
            }
            val labelCorner = if (cardScope.isCustomOverride) {
                cardScope.actionRadiusDp.coerceAtLeast(2f).dp
            } else {
                6.dp
            }
            val useGlassLabel = !tokens.env.isEInk && cardScope.usesGlassSampling
            if (useGlassLabel) {
                GlassPanel(
                    domain = GlassSamplingDomain.WALLPAPER,
                    cornerRadiusPx = with(LocalDensity.current) { labelCorner.toPx() },
                    configSignature = "$glassSignature|card=${cardScope.materialMode}:${cardScope.alphaPercent}:${cardScope.actionRadiusDp}",
                    requireWallpaperHost = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    fallback = Modifier
                        .clip(RoundedCornerShape(labelCorner))
                        .background(scrimColor)
                ) {
                    Text(
                        text = item.displayName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        color = titleColor,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = titleFontFamily,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(labelCorner))
                        .background(scrimColor)
                ) {
                    Text(
                        text = item.displayName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        color = titleColor,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = titleFontFamily,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BookshelfCover(
    item: BookshelfItemUi,
    modifier: Modifier,
    fragment: Fragment?,
    lifecycle: Lifecycle?
) {
    BookshelfComposeCover(
        item = item,
        modifier = modifier,
        fragment = fragment,
        lifecycle = lifecycle
    )
}

/** 本地 txt 文件在磁盘上被改动过的角标（打开时会自动重新分割目录） */
@Composable
private fun BookshelfLocalFileChangedBadge(modifier: Modifier = Modifier) {
    io.legado.app.ui.widget.compose.AppStatusBadge(
        text = appCtx.getString(R.string.ui_main_updated),
        modifier = modifier.padding(5.dp),
        tone = io.legado.app.ui.widget.compose.AppBadgeTone.Accent,
        backgroundColor = Color(LocalContext.current.accentColor),
        contentColor = Color.White
    )
}

@Composable
private fun BookshelfStatusBadge(item: BookshelfBookItemUi) {
    if (item.isUpdating) {
        io.legado.app.ui.widget.compose.ListLoadingIndicator(
            accentColor = Color(LocalContext.current.accentColor),
            size = io.legado.app.ui.widget.compose.AppLoadingSize.Small,
            modifier = Modifier.padding(5.dp)
        )
        return
    }
    if (!AppConfig.showUnread || item.unreadCount <= 0) return
    io.legado.app.ui.widget.compose.AppStatusBadge(
        text = item.unreadCount.coerceAtMost(99999).toString(),
        modifier = Modifier
            .padding(5.dp)
            .widthIn(min = 20.dp),
        tone = if (item.hasNewChapter) {
            io.legado.app.ui.widget.compose.AppBadgeTone.Accent
        } else {
            io.legado.app.ui.widget.compose.AppBadgeTone.Neutral
        },
        backgroundColor = if (item.hasNewChapter) {
            Color(LocalContext.current.accentColor)
        } else {
            Color.Black.copy(alpha = 0.55f)
        },
        contentColor = Color.White
    )
}

private val BookshelfItemUi.displayName: String
    get() = when (this) {
        is BookshelfBookItemUi -> display.name
        is BookshelfFolderItemUi -> group.groupName
        is BookshelfCollectionItemUi -> collection.name
    }
