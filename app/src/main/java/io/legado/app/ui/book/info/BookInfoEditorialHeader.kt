package io.legado.app.ui.book.info

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookInfoComponentType
import io.legado.app.ui.book.info.compose.BookInfoComposeStyle
import io.legado.app.ui.book.info.compose.bookInfoComposeCardAlpha
import io.legado.app.ui.glass.progressiveEdgeFade
import io.legado.app.ui.main.bookshelf.compose.BookCoverCraftPolicy
import io.legado.app.ui.main.bookshelf.compose.bookSpineRealismOverlay
import io.legado.app.ui.widget.compose.AppHapticType
import io.legado.app.ui.widget.compose.BookCoverImage
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.rememberSemanticHaptic
import io.legado.app.ui.widget.image.CoverImageView

/**
 * 书籍详情页无边界杂志 Hero 与顶栏折叠策略（纯 JVM，无 Android 框架依赖）。
 */
object BookInfoEditorialPolicy {

    /**
     * 仅在竖屏且 HEADER 为第一个可见组件时启用无边界环境渐变 Hero 与滚动折叠顶栏。
     */
    fun shouldUseBorderlessCollapsingHero(
        isLandscape: Boolean,
        visibleOrderedTypes: List<BookInfoComponentType>,
    ): Boolean {
        if (isLandscape) return false
        return visibleOrderedTypes.firstOrNull() == BookInfoComponentType.HEADER
    }

    /**
     * 根据纵向滚动距离计算顶栏折叠进度 [0f, 1f]。
     * 未启用折叠时恒返回 1f（常驻不透明顶栏）。
     */
    fun computeTopBarCollapseFraction(
        scrollValuePx: Int,
        collapseDistancePx: Float,
        enabled: Boolean,
    ): Float {
        if (!enabled) return 1f
        if (collapseDistancePx <= 0f) return if (scrollValuePx > 0) 1f else 0f
        return (scrollValuePx.toFloat() / collapseDistancePx).coerceIn(0f, 1f)
    }

    /**
     * 组装紧凑的杂志元数据段，过滤空值与空白，最多保留 4 项。
     */
    fun buildEditorialMetaSegments(
        wordCount: String?,
        status: String?,
        readTime: String?,
        originName: String?,
    ): List<String> {
        return listOfNotNull(wordCount, status, readTime, originName)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(4)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookInfoEditorialHeader(
    state: BookInfoUiState,
    style: BookInfoComposeStyle,
    coverColor: Int?,
    borderlessHero: Boolean,
    actions: BookInfoScreenActions,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalLegadoTokens.current
    val isEInk = tokens?.env?.isEInk ?: AppConfig.isEInkMode
    val isDark = tokens?.env?.isNight ?: AppConfig.isNightTheme
    val haptic = rememberSemanticHaptic()
    val accentArgb = style.colors.accent.toArgb()
    val glowColor = remember(coverColor, accentArgb, isDark) {
        Color(
            BookCoverCraftPolicy.sanitizeAmbientGlowArgb(
                extractedArgb = coverColor,
                fallbackAccentArgb = accentArgb,
                isDark = isDark
            )
        )
    }
    val downloadingLabel = stringResource(R.string.downloading)
    val latestDisplay = BookInfoLayoutPolicy.formatLatestDisplay(
        latestChapterTitle = state.latestChapterTitle,
        isWebFile = state.isWebFile,
        downloadingLabel = downloadingLabel
    )
    val localLabel = stringResource(R.string.local_book)
    val originDisplay = BookInfoLayoutPolicy.formatOriginDisplay(
        originName = state.originName,
        isLocal = state.isLocal,
        localLabel = localLabel
    )
    val metaSegments = remember(latestDisplay, state.readTimeText, originDisplay) {
        BookInfoEditorialPolicy.buildEditorialMetaSegments(
            wordCount = null,
            status = latestDisplay.ifBlank { null },
            readTime = state.readTimeText.ifBlank { null },
            originName = originDisplay.ifBlank { null }
        )
    }

    val headerBody: @Composable (Modifier) -> Unit = { bodyModifier ->
        val coverInteraction = remember { MutableInteractionSource() }
        val detailCorner = CoverImageView.CoverStyle.DETAIL.radiusDp.dp
        Row(
            modifier = bodyModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            BookCoverImage(
                path = state.coverPath,
                name = state.name,
                author = state.author,
                sourceOrigin = state.sourceUrl,
                style = CoverImageView.CoverStyle.DETAIL,
                fillBounds = true,
                modifier = Modifier
                    .width(if (borderlessHero) 110.dp else 104.dp)
                    .height(if (borderlessHero) 148.dp else 140.dp)
                    .bookSpineRealismOverlay(
                        enabled = !isEInk,
                        cornerRadius = detailCorner
                    )
                    .combinedClickable(
                        interactionSource = coverInteraction,
                        indication = LocalIndication.current,
                        hapticFeedbackEnabled = false,
                        onClick = {
                            haptic(AppHapticType.Tap)
                            actions.onChangeCover()
                        },
                        onLongClick = {
                            haptic(AppHapticType.Threshold)
                            actions.onPreviewCover()
                        }
                    )
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = state.name.ifBlank { stringResource(R.string.book_name) },
                    color = style.colors.primaryText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.combinedClickable(
                        hapticFeedbackEnabled = false,
                        onClick = actions.onNameClick,
                        onLongClick = {
                            haptic(AppHapticType.Threshold)
                            actions.onNameLongClick()
                        }
                    )
                )
                Text(
                    text = stringResource(
                        R.string.author_show,
                        state.author.ifBlank { stringResource(R.string.author) }
                    ),
                    color = style.colors.secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.combinedClickable(
                        hapticFeedbackEnabled = false,
                        onClick = actions.onAuthorClick,
                        onLongClick = {
                            haptic(AppHapticType.Threshold)
                            actions.onAuthorLongClick()
                        }
                    )
                )
                if (latestDisplay.isNotBlank()) {
                    EditorialMetaLine(
                        iconRes = R.drawable.ic_book_last,
                        text = stringResource(R.string.lasted_show, latestDisplay),
                        color = style.colors.secondaryText
                    )
                }
                if (state.readTimeText.isNotBlank()) {
                    EditorialMetaLine(
                        iconRes = R.drawable.ic_timer_black_24dp,
                        text = state.readTimeText,
                        color = style.colors.secondaryText
                    )
                } else if (metaSegments.isNotEmpty() && latestDisplay.isBlank()) {
                    Text(
                        text = metaSegments.joinToString(" · "),
                        color = style.colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.kinds.isNotEmpty()) {
                    val kindsScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .progressiveEdgeFade(
                                orientation = Orientation.Horizontal,
                                startFadeDp = if (kindsScroll.canScrollBackward) 8.dp else 0.dp,
                                endFadeDp = if (kindsScroll.canScrollForward) 16.dp else 0.dp,
                                enabled = !isEInk
                            )
                            .horizontalScroll(kindsScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.kinds.forEach { kind ->
                            Text(
                                text = kind,
                                color = style.colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(style.colors.accent.copy(alpha = 0.14f))
                                    .combinedClickable(
                                        hapticFeedbackEnabled = false,
                                        onClick = { actions.onKindClick(kind) },
                                        onLongClick = {
                                            haptic(AppHapticType.Threshold)
                                            actions.onKindLongClick(kind)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (borderlessHero) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val washAlphaTop = if (isDark) 0.24f else 0.18f
        val washAlphaMid = if (isDark) 0.10f else 0.06f
        val ambientModifier = if (isEInk) {
            Modifier
        } else {
            Modifier.drawWithCache {
                val radial = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to glowColor.copy(alpha = washAlphaTop),
                        0.55f to glowColor.copy(alpha = washAlphaMid),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(size.width * 0.26f, size.height * 0.36f),
                    radius = (size.width * 0.95f).coerceAtLeast(1f)
                )
                onDrawBehind {
                    drawRect(brush = radial)
                }
            }
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .then(ambientModifier)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = statusTop + 58.dp,
                    bottom = 14.dp
                )
        ) {
            headerBody(Modifier)
        }
    } else {
        val hasOutline = style.colors.glassStroke != Color.Transparent
        val cardAlpha = bookInfoComposeCardAlpha(
            glassEnabled = style.colors.glassEnabled,
            clearEnabled = style.colors.clearEnabled,
            opaqueAlpha = 0.92f
        )
        val ambientCardModifier = if (isEInk) {
            Modifier
        } else {
            Modifier.drawWithCache {
                val wash = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to glowColor.copy(alpha = if (isDark) 0.16f else 0.11f),
                        0.65f to Color.Transparent
                    )
                )
                onDrawBehind {
                    drawRect(brush = wash)
                }
            }
        }
        LegadoMiuixCard(
            modifier = modifier.fillMaxWidth(),
            color = style.colors.surface.copy(alpha = cardAlpha),
            contentColor = style.colors.primaryText,
            cornerRadius = style.metrics.panelRadius,
            insidePadding = PaddingValues(0.dp),
            outline = hasOutline
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(ambientCardModifier)
                    .padding(14.dp)
            ) {
                headerBody(Modifier)
            }
        }
    }
}

@Composable
private fun EditorialMetaLine(iconRes: Int, text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
