package io.legado.app.ui.config

import android.os.Bundle
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.config.AdvancedTipPackageManager
import io.legado.app.help.config.AdvancedTipSlot
import io.legado.app.help.config.AdvancedTitlePackageManager
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BubblePackageManager
import io.legado.app.help.config.EpubLoadingTemplateStore
import io.legado.app.help.config.ShareNoteTemplateManager
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.glassPageBackgroundColor
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppSettingSectionTitle
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.appSettingPanelBackground
import io.legado.app.ui.widget.compose.appSettingRowDecoration
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import io.legado.app.utils.startActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.ui.widget.compose.AppStrokeTokens

/**
 * 阅读装饰中心：统一集中管理阅读器内的 5 类视觉素材包与模板
 * （正文气泡包、高级标题包、页眉/页脚模板包、EPUB 加载模板、分享笔记模板）。
 */
class ReadingDecorCenterActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var summaryState by mutableStateOf(ReadingDecorSummaries())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val palette = rememberAppManagementPalette()
                ReadingDecorCenterScreen(
                    summaries = summaryState,
                    palette = palette,
                    onBack = ::supportFinishAfterTransition,
                    onOpenBubble = { startActivity<BubbleManageActivity>() },
                    onOpenAdvancedTitle = { startActivity<AdvancedTitleManageActivity>() },
                    onOpenHeaderTip = {
                        AdvancedTipManageActivity.start(
                            this@ReadingDecorCenterActivity,
                            AdvancedTipSlot.HEADER
                        )
                    },
                    onOpenFooterTip = {
                        AdvancedTipManageActivity.start(
                            this@ReadingDecorCenterActivity,
                            AdvancedTipSlot.FOOTER
                        )
                    },
                    onOpenEpubLoading = { startActivity<EpubLoadingTemplateManageActivity>() },
                    onOpenShareNote = { startActivity<ShareNoteTemplateManageActivity>() }
                )
            }
        }
        refreshSummaries()
    }

    override fun onResume() {
        super.onResume()
        refreshSummaries()
    }

    private fun refreshSummaries() {
        lifecycleScope.launch {
            summaryState = withContext(Dispatchers.IO) {
                val bubbleName = BubblePackageManager.currentEntry().config.name
                val advTitleName = AdvancedTitlePackageManager.loadEntries()
                    .firstOrNull { it.config.id == AdvancedTitlePackageManager.activeId() }
                    ?.config?.name
                    .orEmpty()
                val headerManager = AdvancedTipPackageManager.of(AdvancedTipSlot.HEADER)
                val headerName = headerManager.loadEntries()
                    .firstOrNull { it.id == headerManager.activeId() }
                    ?.name
                    .orEmpty()
                val footerManager = AdvancedTipPackageManager.of(AdvancedTipSlot.FOOTER)
                val footerName = footerManager.loadEntries()
                    .firstOrNull { it.id == footerManager.activeId() }
                    ?.name
                    .orEmpty()
                val epubName = EpubLoadingTemplateStore.selected(this@ReadingDecorCenterActivity).name
                val shareName = ShareNoteTemplateManager.loadEntries()
                    .firstOrNull { it.dirName == ShareNoteTemplateManager.activeDirName() }
                    ?.meta?.name
                    .orEmpty()
                ReadingDecorSummaries(
                    bubble = bubbleName,
                    advancedTitle = advTitleName,
                    headerTip = headerName,
                    footerTip = footerName,
                    epubLoading = epubName,
                    shareNote = shareName
                )
            }
        }
    }
}

private data class ReadingDecorSummaries(
    val bubble: String = "",
    val advancedTitle: String = "",
    val headerTip: String = "",
    val footerTip: String = "",
    val epubLoading: String = "",
    val shareNote: String = ""
)

private data class DecorEntrySpec(
    @DrawableRes val iconRes: Int,
    val title: String,
    val subtitle: String,
    val activeName: String,
    val onClick: () -> Unit
)

@Composable
private fun ReadingDecorCenterScreen(
    summaries: ReadingDecorSummaries,
    palette: AppManagementPalette,
    onBack: () -> Unit,
    onOpenBubble: () -> Unit,
    onOpenAdvancedTitle: () -> Unit,
    onOpenHeaderTip: () -> Unit,
    onOpenFooterTip: () -> Unit,
    onOpenEpubLoading: () -> Unit,
    onOpenShareNote: () -> Unit
) {
    val isEInk = AppConfig.isEInkMode
    val wallpaperVisible = rememberHasUsableBgImage() && !isEInk
    val glassSignature = rememberGlassConfigSignature()
    val effectiveGlassSignature = glassSignature.takeIf { wallpaperVisible }
    val density = LocalDensity.current
    val panelRadiusDp = palette.settings.panelRadiusPx.takeIf { it > 0f }?.let {
        with(density) { it.toDp() }
    } ?: (LocalLegadoTokens.current?.corners?.panelRadiusDp ?: 14f).dp
    val panelShape = RoundedCornerShape(panelRadiusDp)

    val layoutEntries = listOf(
        DecorEntrySpec(
            iconRes = R.drawable.ic_bubble_chart,
            title = stringResource(R.string.bubble_manage),
            subtitle = stringResource(R.string.reading_decor_bubble_desc),
            activeName = summaries.bubble,
            onClick = onOpenBubble
        ),
        DecorEntrySpec(
            iconRes = R.drawable.ic_chapter_list,
            title = stringResource(R.string.reading_decor_advanced_title),
            subtitle = stringResource(R.string.reading_decor_advanced_title_desc),
            activeName = summaries.advancedTitle,
            onClick = onOpenAdvancedTitle
        ),
        DecorEntrySpec(
            iconRes = R.drawable.ic_view_quilt,
            title = stringResource(R.string.reading_decor_header_tip),
            subtitle = stringResource(R.string.reading_decor_header_tip_desc),
            activeName = summaries.headerTip,
            onClick = onOpenHeaderTip
        ),
        DecorEntrySpec(
            iconRes = R.drawable.ic_view_column,
            title = stringResource(R.string.reading_decor_footer_tip),
            subtitle = stringResource(R.string.reading_decor_footer_tip_desc),
            activeName = summaries.footerTip,
            onClick = onOpenFooterTip
        )
    )
    val templateEntries = listOf(
        DecorEntrySpec(
            iconRes = R.drawable.ic_book_has,
            title = stringResource(R.string.epub_loading_templates),
            subtitle = stringResource(R.string.reading_decor_epub_loading_desc),
            activeName = summaries.epubLoading,
            onClick = onOpenEpubLoading
        ),
        DecorEntrySpec(
            iconRes = R.drawable.ic_share,
            title = stringResource(R.string.share_note_template_manage),
            subtitle = stringResource(R.string.reading_decor_share_note_desc),
            activeName = summaries.shareNote,
            onClick = onOpenShareNote
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glassPageBackgroundColor(palette.settings.page, wallpaperVisible))
    ) {
        AppComposeTopBar(
            title = stringResource(R.string.reading_decor_center_title),
            subtitle = stringResource(R.string.config_category_reading_experience),
            palette = palette,
            onBack = onBack,
            wallpaperVisible = wallpaperVisible,
            glassSignature = glassSignature
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = AppLayoutTokens.PageHorizontal,
                top = 12.dp,
                end = AppLayoutTokens.PageHorizontal,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.SectionGap)
        ) {
            item("hero_overview") {
                DecorPanelCard(
                    palette = palette,
                    panelShape = panelShape,
                    effectiveGlassSignature = effectiveGlassSignature
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = AppLayoutTokens.RowPaddingHorizontal,
                                vertical = 14.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DecorIconBadge(
                            iconRes = R.drawable.ic_cfg_theme,
                            palette = palette,
                            isEInk = isEInk,
                            badgeSize = 40.dp,
                            iconSize = 22.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.reading_decor_overview_title),
                                color = palette.settings.primaryText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = palette.settings.titleFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.reading_decor_center_summary),
                                color = palette.settings.secondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 17.sp,
                                fontFamily = palette.settings.bodyFontFamily,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            item("section_layout") {
                DecorSectionGroup(
                    sectionTitle = stringResource(R.string.reading_decor_section_layout),
                    entries = layoutEntries,
                    palette = palette,
                    isEInk = isEInk,
                    panelShape = panelShape,
                    effectiveGlassSignature = effectiveGlassSignature
                )
            }
            item("section_templates") {
                DecorSectionGroup(
                    sectionTitle = stringResource(R.string.reading_decor_section_templates),
                    entries = templateEntries,
                    palette = palette,
                    isEInk = isEInk,
                    panelShape = panelShape,
                    effectiveGlassSignature = effectiveGlassSignature
                )
            }
        }
    }
}

@Composable
private fun DecorSectionGroup(
    sectionTitle: String,
    entries: List<DecorEntrySpec>,
    palette: AppManagementPalette,
    isEInk: Boolean,
    panelShape: RoundedCornerShape,
    effectiveGlassSignature: String?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AppSettingSectionTitle(
            title = sectionTitle,
            palette = palette.settings,
            inCard = false
        )
        DecorPanelCard(
            palette = palette,
            panelShape = panelShape,
            effectiveGlassSignature = effectiveGlassSignature
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                entries.forEachIndexed { index, entry ->
                    DecorItemRow(
                        entry = entry,
                        palette = palette,
                        isEInk = isEInk,
                        isFirst = index == 0,
                        isLast = index == entries.lastIndex,
                        showDivider = index < entries.lastIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun DecorPanelCard(
    palette: AppManagementPalette,
    panelShape: RoundedCornerShape,
    effectiveGlassSignature: String?,
    content: @Composable () -> Unit
) {
    val solidModifier = Modifier
        .fillMaxWidth()
        // 与玻璃分支保持一致地裁剪：appSettingPanelBackground 只画圆角路径、
        // 不限制子项绘制，行按压底色是直角矩形，不裁剪会把首/末行的圆角盖成方角。
        .clip(panelShape)
        .appSettingPanelBackground(
            normalColor = palette.settings.row,
            borderColor = palette.settings.border,
            panelImage = null,
            radiusPx = palette.settings.panelRadiusPx
        )
    if (effectiveGlassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = palette.settings.panelRadiusPx,
            configSignature = effectiveGlassSignature,
            requireWallpaperHost = true,
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape),
            fallback = solidModifier
        ) {
            content()
        }
    } else {
        Column(modifier = solidModifier) {
            content()
        }
    }
}

@Composable
private fun DecorIconBadge(
    @DrawableRes iconRes: Int,
    palette: AppManagementPalette,
    isEInk: Boolean,
    badgeSize: Dp = 36.dp,
    iconSize: Dp = 19.dp
) {
    val badgeShape = MaterialTheme.shapes.small
    val bgColor = if (isEInk) {
        Color(palette.settings.slot)
    } else {
        palette.settings.accent.copy(alpha = 0.13f)
    }
    val iconTint = if (isEInk) palette.settings.primaryText else palette.settings.accent
    Box(
        modifier = Modifier
            .size(badgeSize)
            .clip(badgeShape)
            .background(bgColor)
            .then(
                if (isEInk) {
                    Modifier.border(AppStrokeTokens.Standard, palette.settings.divider, badgeShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun DecorItemRow(
    entry: DecorEntrySpec,
    palette: AppManagementPalette,
    isEInk: Boolean,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    showDivider: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hasActiveName = entry.activeName.isNotBlank()
    val pillShape = MaterialTheme.shapes.small
    val pillBg = when {
        isEInk -> Color(palette.settings.slot)
        hasActiveName -> palette.settings.accent.copy(alpha = 0.12f)
        else -> Color(palette.settings.slot)
    }
    val pillTextColor = when {
        isEInk -> palette.settings.primaryText
        hasActiveName -> palette.settings.accent
        else -> palette.settings.secondaryText
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppLayoutTokens.RowMinHeight)
            .appSettingRowDecoration(
                pressed = pressed,
                pressedColor = palette.settings.rowPressed,
                dividerColor = palette.settings.divider,
                showDivider = showDivider,
                radiusPx = palette.settings.panelRadiusPx,
                isFirst = isFirst,
                isLast = isLast
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = entry.onClick
            )
            .padding(
                horizontal = AppLayoutTokens.RowPaddingHorizontal,
                vertical = AppLayoutTokens.RowPaddingVertical
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DecorIconBadge(
            iconRes = entry.iconRes,
            palette = palette,
            isEInk = isEInk
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(AppLayoutTokens.TextMetaSpacing))
            Text(
                text = entry.subtitle,
                color = palette.settings.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = entry.activeName.ifBlank { stringResource(R.string.text_default) },
            color = pillTextColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (hasActiveName) FontWeight.Medium else FontWeight.Normal,
            fontFamily = palette.settings.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 104.dp)
                .clip(pillShape)
                .background(pillBg)
                .then(
                    if (isEInk) {
                        Modifier.border(AppStrokeTokens.Standard, palette.settings.divider, pillShape)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            tint = palette.settings.secondaryText.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
    }
}
