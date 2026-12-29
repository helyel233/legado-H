package io.legado.app.ui.config

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.pkg.CoverSlotApplyMode
import io.legado.app.help.config.pkg.PackageKind
import io.legado.app.help.config.pkg.UnifiedPackageRepository
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.glassPageBackgroundColor
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.LegadoSegmentedControl
import io.legado.app.ui.widget.compose.PackageActionItem
import io.legado.app.ui.widget.compose.PackageActionRow
import io.legado.app.ui.widget.compose.PackageOverflowItem
import io.legado.app.ui.widget.compose.SegmentedControlTone
import io.legado.app.ui.widget.compose.SegmentedOption
import io.legado.app.ui.widget.compose.appSettingPanelBackground
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.compose.AppStrokeTokens

@Composable
internal fun AppearanceStudioScreen(
    isNightMode: Boolean,
    isEInkMode: Boolean,
    artSlotNight: Boolean,
    paramSlotNight: Boolean,
    coverSlotNight: Boolean,
    artPackages: List<UnifiedPackageRepository.StoredEntry>,
    paramPackages: List<UnifiedPackageRepository.StoredEntry>,
    coverSlotPackages: List<UnifiedPackageRepository.StoredEntry>,
    activeDayArtId: String,
    activeNightArtId: String,
    activeDayParamId: String,
    activeNightParamId: String,
    activeDayCoverSlotId: String,
    activeNightCoverSlotId: String,
    coverSlotLocked: Boolean,
    cornerScale: Float,
    layoutAlpha: Int,
    glassMode: String,
    glassOptions: List<SegmentedOption<String>>,
    glassLevel: Int,
    stylePresetId: String?,
    presetMatched: Boolean,
    paramDirty: Boolean,
    paramSlotDirty: Boolean,
    useLegacyTokenPipeline: Boolean,
    useLegacyPackageManager: Boolean,
    topMenuActions: () -> List<AppManagementMenuAction>,
    onBack: () -> Unit,
    onSelectArtSlotNight: (Boolean) -> Unit,
    onSelectParamSlotNight: (Boolean) -> Unit,
    onSelectCoverSlotNight: (Boolean) -> Unit,
    onMountArtPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onMountParamPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onMountCoverSlotPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onToggleCoverSlotLocked: (Boolean) -> Unit,
    onCreatePackage: (PackageKind) -> Unit,
    onImportPackage: () -> Unit,
    onClonePackage: (PackageKind, UnifiedPackageRepository.StoredEntry) -> Unit,
    onEditArtPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onEditParamPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onEditCoverSlotPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onReshuffleCoverSlotPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onExportPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onUploadPackage: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onDeletePackage: (PackageKind, UnifiedPackageRepository.StoredEntry) -> Unit,
    onCornerScaleDrag: (Int) -> Unit,
    onCornerScaleCommit: () -> Unit,
    onLayoutAlphaDrag: (Int) -> Unit,
    onLayoutAlphaCommit: () -> Unit,
    onSelectGlassMode: (String) -> Unit,
    onGlassLevelDrag: (Int) -> Unit,
    onGlassLevelCommit: () -> Unit,
    onToggleLegacyTokenPipeline: (Boolean) -> Unit,
    onToggleLegacyPackageManager: (Boolean) -> Unit,
    onOpenCoverConfig: () -> Unit
) {
    val palette = rememberAppManagementPalette()
    val wallpaperVisible = rememberHasUsableBgImage() && !AppConfig.isEInkMode
    val glassSignature = rememberGlassConfigSignature()
    val effectiveGlassSig = glassSignature.takeIf { wallpaperVisible }
    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glassPageBackgroundColor(palette.settings.page, wallpaperVisible))
    ) {
        AppComposeTopBar(
            title = stringResource(R.string.appearance_studio_title),
            subtitle = stringResource(R.string.config_category_appearance),
            palette = palette,
            actions = listOf(
                AppManagementAction(
                    text = stringResource(R.string.more),
                    menuActions = topMenuActions
                )
            ),
            onBack = onBack,
            wallpaperVisible = wallpaperVisible,
            glassSignature = glassSignature
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = AppLayoutTokens.PageHorizontal,
                top = 10.dp,
                end = AppLayoutTokens.PageHorizontal,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(AppLayoutTokens.SectionGap)
        ) {
            // 1. 实时预览卡（内嵌可折叠「快速微调」抽屉）
            item("2_live_preview") {
                StudioLivePreviewCard(
                    palette = palette,
                    glassSignature = effectiveGlassSig,
                    previewCornerScale = cornerScale,
                    previewLayoutAlpha = layoutAlpha,
                    isEInkMode = isEInkMode,
                    glassMode = glassMode,
                    glassOptions = glassOptions,
                    glassLevel = glassLevel,
                    stylePresetId = stylePresetId,
                    presetMatched = presetMatched,
                    paramDirty = paramDirty,
                    onCornerScaleDrag = onCornerScaleDrag,
                    onCornerScaleCommit = onCornerScaleCommit,
                    onLayoutAlphaDrag = onLayoutAlphaDrag,
                    onLayoutAlphaCommit = onLayoutAlphaCommit,
                    onSelectGlassMode = onSelectGlassMode,
                    onGlassLevelDrag = onGlassLevelDrag,
                    onGlassLevelCommit = onGlassLevelCommit
                )
            }
            // 3. 美术资源包选择（日 / 夜双槽）
            item("3_art_packages") {
                StudioDualSlotPackageSection(
                    title = "美术资源包（日 / 夜）",
                    subtitle = "包含色板、全套壁纸、启动页图、字体与底栏图标",
                    isNightSlot = artSlotNight,
                    dayMountedId = activeDayArtId,
                    nightMountedId = activeNightArtId,
                    entries = artPackages,
                    palette = palette,
                    glassSignature = effectiveGlassSig,
                    onSelectSlotNight = onSelectArtSlotNight,
                    onSelectEntry = onMountArtPackage,
                    onCreateNew = { onCreatePackage(PackageKind.ART) },
                    onImport = onImportPackage,
                    onCloneEntry = { onClonePackage(PackageKind.ART, it) },
                    onEditEntry = onEditArtPackage,
                    onExportEntry = onExportPackage,
                    onUploadEntry = onUploadPackage,
                    onDeleteEntry = { onDeletePackage(PackageKind.ART, it) }
                )
            }
            // 4. 参数设置包选择（日 / 夜双槽）
            item("4_param_packages") {
                StudioDualSlotPackageSection(
                    title = "参数设置包（日 / 夜）",
                    subtitle = "材质档位随日/夜槽切换；圆角、阴影、空间密度与 4 区域覆写保持全局统一",
                    isNightSlot = paramSlotNight,
                    dayMountedId = activeDayParamId,
                    nightMountedId = activeNightParamId,
                    entries = paramPackages,
                    palette = palette,
                    glassSignature = effectiveGlassSig,
                    showDirtyOnSelected = paramSlotDirty,
                    onSelectSlotNight = onSelectParamSlotNight,
                    onSelectEntry = onMountParamPackage,
                    onCreateNew = { onCreatePackage(PackageKind.PARAM) },
                    onImport = onImportPackage,
                    onCloneEntry = { onClonePackage(PackageKind.PARAM, it) },
                    onEditEntry = onEditParamPackage,
                    onExportEntry = onExportPackage,
                    onUploadEntry = onUploadPackage,
                    onDeleteEntry = { onDeletePackage(PackageKind.PARAM, it) }
                )
            }
            // 5. 书架封面包选择（日 / 夜双槽）— 第三条正交轨
            item("5_cover_slot_packages") {
                StudioDualSlotPackageSection(
                    title = "书架封面包（日 / 夜）",
                    subtitle = "独立管理书架封面图集、应用模式（随机/顺序/混合/仅兜底）、日夜默认与分组封面",
                    isNightSlot = coverSlotNight,
                    dayMountedId = activeDayCoverSlotId,
                    nightMountedId = activeNightCoverSlotId,
                    entries = coverSlotPackages,
                    palette = palette,
                    glassSignature = effectiveGlassSig,
                    headerExtra = {
                        CoverSlotFollowModeBanner(
                            coverSlotLocked = coverSlotLocked,
                            palette = palette,
                            onToggleLocked = onToggleCoverSlotLocked
                        )
                        CoverConfigEntryBanner(
                            palette = palette,
                            onClick = onOpenCoverConfig
                        )
                    },
                    canDeleteEntry = { entry ->
                        entry.manifest.id != UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID
                    },
                    canReshuffleEntry = { entry ->
                        val slot = entry.manifest.coverSlot
                        val mode = CoverSlotApplyMode.normalize(slot?.applyMode)
                        entry.manifest.id != UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID &&
                            !slot?.covers.isNullOrEmpty() &&
                            (mode == CoverSlotApplyMode.RANDOM || mode == CoverSlotApplyMode.MIXED)
                    },
                    onSelectSlotNight = onSelectCoverSlotNight,
                    onSelectEntry = onMountCoverSlotPackage,
                    onCreateNew = { onCreatePackage(PackageKind.COVER_SLOT) },
                    onImport = onImportPackage,
                    onCloneEntry = { onClonePackage(PackageKind.COVER_SLOT, it) },
                    onEditEntry = onEditCoverSlotPackage,
                    onReshuffleEntry = onReshuffleCoverSlotPackage,
                    onExportEntry = onExportPackage,
                    onUploadEntry = onUploadPackage,
                    onDeleteEntry = { onDeletePackage(PackageKind.COVER_SLOT, it) }
                )
            }
            // 底部折叠的兼容回滚开关（保留 1 个大版本）
            item("6_rollback_switches") {
                StudioRollbackSwitchesSection(
                    useLegacyTokenPipeline = useLegacyTokenPipeline,
                    useLegacyPackageManager = useLegacyPackageManager,
                    palette = palette,
                    glassSignature = effectiveGlassSig,
                    onToggleLegacyTokenPipeline = onToggleLegacyTokenPipeline,
                    onToggleLegacyPackageManager = onToggleLegacyPackageManager
                )
            }
        }
    }
}

@Composable
private fun CoverSlotFollowModeBanner(
    coverSlotLocked: Boolean,
    palette: AppManagementPalette,
    onToggleLocked: (Boolean) -> Unit
) {
    val bannerShape = RoundedCornerShape(palette.miuix.actionRadius ?: 8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(Color(palette.settings.slot))
            .border(AppStrokeTokens.Standard, palette.settings.divider, bannerShape)
            .clickable { onToggleLocked(!coverSlotLocked) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (coverSlotLocked) "独立固定书架封面包" else "跟随美术包推荐封面",
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (coverSlotLocked) {
                    "已锁定独立封面包：切换日/夜美术包时绝不覆盖当前书架封面设置"
                } else {
                    "跟随模式：切换含旧版封面推荐的美术包时自动应用；手动挂载自定义封面包将转为独立固定"
                },
                color = palette.settings.secondaryText,
                style = MaterialTheme.typography.labelSmall
            )
        }
        LegadoMiuixSwitch(
            checked = coverSlotLocked,
            onCheckedChange = onToggleLocked,
            palette = palette.miuix
        )
    }
}

@Composable
private fun CoverConfigEntryBanner(
    palette: AppManagementPalette,
    onClick: () -> Unit
) {
    val bannerShape = RoundedCornerShape(palette.miuix.actionRadius ?: 8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(Color(palette.settings.slot))
            .border(AppStrokeTokens.Standard, palette.settings.divider, bannerShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.cover_config),
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.cover_config_summary),
                color = palette.settings.secondaryText,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            tint = palette.settings.secondaryText,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StudioDualSlotPackageSection(
    title: String,
    subtitle: String,
    isNightSlot: Boolean,
    dayMountedId: String,
    nightMountedId: String,
    entries: List<UnifiedPackageRepository.StoredEntry>,
    palette: AppManagementPalette,
    glassSignature: String?,
    headerExtra: (@Composable () -> Unit)? = null,
    showDirtyOnSelected: Boolean = false,
    canDeleteEntry: (UnifiedPackageRepository.StoredEntry) -> Boolean = { true },
    canReshuffleEntry: (UnifiedPackageRepository.StoredEntry) -> Boolean = { false },
    onSelectSlotNight: (Boolean) -> Unit,
    onSelectEntry: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onCreateNew: () -> Unit,
    onImport: () -> Unit,
    onCloneEntry: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onEditEntry: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onReshuffleEntry: ((UnifiedPackageRepository.StoredEntry) -> Unit)? = null,
    onExportEntry: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onUploadEntry: (UnifiedPackageRepository.StoredEntry) -> Unit,
    onDeleteEntry: (UnifiedPackageRepository.StoredEntry) -> Unit
) {
    val dayName = entries.firstOrNull { it.manifest.id == dayMountedId }?.manifest?.name ?: "默认"
    val nightName = entries.firstOrNull { it.manifest.id == nightMountedId }?.manifest?.name ?: "默认"
    val slotOptions = remember {
        listOf(
            SegmentedOption(false, "☀ 日间"),
            SegmentedOption(true, "🌙 夜间")
        )
    }
    val currentMountedId = if (isNightSlot) nightMountedId else dayMountedId
    val panelShape = RoundedCornerShape(palette.miuix.panelRadius ?: 10.dp)
    val sectionTitleColor = if (AppConfig.isEInkMode) palette.settings.primaryText else palette.settings.accent

    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        color = sectionTitleColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = palette.settings.titleFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "+ 新建",
                            color = sectionTitleColor,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onCreateNew)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "导入",
                            color = sectionTitleColor,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onImport)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    color = palette.settings.secondaryText,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            headerExtra?.invoke()
            LegadoSegmentedControl(
                options = slotOptions,
                selectedValue = isNightSlot,
                palette = palette.miuix,
                onSelected = onSelectSlotNight,
                tone = SegmentedControlTone.AccentThumb,
                fontSize = MaterialTheme.typography.labelSmall.fontSize
            )
            Text(
                text = "☀ 日间：$dayName  ·  🌙 夜间：$nightName",
                color = palette.settings.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            entries.forEach { entry ->
                val isSelected = entry.manifest.id == currentMountedId
                val isAlsoOtherSlot = entry.manifest.id == (if (isNightSlot) dayMountedId else nightMountedId)
                val reshuffleAction = onReshuffleEntry
                val showReshuffle = reshuffleAction != null && canReshuffleEntry(entry)
                PackageEntryCard(
                    entry = entry,
                    isNightSlot = isNightSlot,
                    isSelected = isSelected,
                    isAlsoOtherSlot = isAlsoOtherSlot,
                    otherSlotLabel = if (isNightSlot) "日间也在用" else "夜间也在用",
                    showDirtyTag = isSelected && showDirtyOnSelected,
                    canDelete = canDeleteEntry(entry),
                    palette = palette,
                    onSelect = { onSelectEntry(entry) },
                    onEdit = { onEditEntry(entry) },
                    onReshuffle = if (showReshuffle) { { reshuffleAction(entry) } } else null,
                    onClone = { onCloneEntry(entry) },
                    onExport = { onExportEntry(entry) },
                    onUpload = { onUploadEntry(entry) },
                    onDelete = { onDeleteEntry(entry) }
                )
            }
        }
    }

    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = palette.settings.panelRadiusPx,
            configSignature = glassSignature,
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape),
            fallback = Modifier.appSettingPanelBackground(
                normalColor = palette.settings.row,
                borderColor = palette.settings.border,
                panelImage = null,
                radiusPx = palette.settings.panelRadiusPx
            ),
            requireWallpaperHost = true
        ) { body() }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .appSettingPanelBackground(
                    normalColor = palette.settings.row,
                    borderColor = palette.settings.border,
                    panelImage = null,
                    radiusPx = palette.settings.panelRadiusPx
                )
        ) { body() }
    }
}

@Composable
private fun PackageEntryCard(
    entry: UnifiedPackageRepository.StoredEntry,
    isNightSlot: Boolean,
    isSelected: Boolean,
    isAlsoOtherSlot: Boolean,
    otherSlotLabel: String,
    showDirtyTag: Boolean = false,
    canDelete: Boolean = true,
    palette: AppManagementPalette,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onReshuffle: (() -> Unit)? = null,
    onClone: () -> Unit,
    onExport: () -> Unit,
    onUpload: () -> Unit,
    onDelete: () -> Unit
) {
    val cardShape = RoundedCornerShape(palette.miuix.actionRadius ?: 8.dp)
    val borderColor = if (isSelected) {
        palette.settings.accent
    } else {
        palette.settings.border?.let(::Color) ?: palette.settings.divider
    }
    val containerColor = if (isSelected) {
        palette.settings.accent.copy(alpha = 0.12f)
    } else {
        Color(palette.settings.slot)
    }

    Surface(
        shape = cardShape,
        color = containerColor,
        border = BorderStroke(if (isSelected) AppStrokeTokens.Emphasis else AppStrokeTokens.Standard, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onSelect)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PackageSwatchDot(entry = entry, isNightSlot = isNightSlot, palette = palette)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.manifest.name,
                            color = if (isSelected) palette.settings.accent else palette.settings.primaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.manifest.basePackageId != null) {
                            Text(
                                text = "CoW克隆",
                                color = palette.settings.secondaryText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (isAlsoOtherSlot) {
                            Text(
                                text = otherSlotLabel,
                                color = palette.settings.secondaryText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Text(
                        text = AppearanceKitPolicy.buildPackageMetaSummary(entry.manifest),
                        color = palette.settings.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSelected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showDirtyTag) {
                            Text(
                                text = "已微调",
                                color = palette.settings.secondaryText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.settings.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = "当前使用",
                            color = palette.settings.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            PackageActionRow(
                primary = remember(isSelected, onSelect, onEdit) {
                    listOf(
                        PackageActionItem(
                            label = if (isSelected) "使用中" else "选用",
                            selected = isSelected,
                            onClick = onSelect
                        ),
                        PackageActionItem(
                            label = "编辑",
                            accent = true,
                            onClick = onEdit
                        )
                    )
                },
                overflow = remember(onReshuffle, canDelete, onClone, onUpload, onExport, onDelete) {
                    buildList {
                        if (onReshuffle != null) {
                            add(PackageOverflowItem(label = "重新洗牌", onClick = onReshuffle))
                        }
                        add(PackageOverflowItem(label = "复制", onClick = onClone))
                        add(PackageOverflowItem(label = "上传", onClick = onUpload))
                        add(PackageOverflowItem(label = "导出", onClick = onExport))
                        if (canDelete) {
                            add(PackageOverflowItem(label = "删除", danger = true, onClick = onDelete))
                        }
                    }
                },
                palette = palette
            )
        }
    }
}

@Composable
private fun PackageSwatchDot(
    entry: UnifiedPackageRepository.StoredEntry,
    isNightSlot: Boolean,
    palette: AppManagementPalette
) {
    if (entry.manifest.kind == PackageKind.COVER_SLOT) {
        val count = entry.manifest.coverSlot?.covers?.size ?: 0
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.settings.accent.copy(alpha = 0.16f))
                .border(AppStrokeTokens.Standard, palette.settings.accent.copy(alpha = 0.45f), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (count > 0) count.coerceAtMost(99).toString() else "书",
                color = palette.settings.accent,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        return
    }
    val art = entry.manifest.art
    val artPalette = if (isNightSlot) {
        art?.nightPalette ?: art?.dayPalette
    } else {
        art?.dayPalette ?: art?.nightPalette
    }
    val primary = parseSwatchColor(artPalette?.primaryColor, palette.settings.primaryText)
    val accent = parseSwatchColor(artPalette?.accentColor, palette.settings.accent)
    val bg = parseSwatchColor(artPalette?.backgroundColor, palette.settings.page)
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(bg)
            .border(AppStrokeTokens.Standard, palette.settings.divider, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Row {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(primary)
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

private fun parseSwatchColor(raw: String?, fallback: Color): Color {
    if (raw.isNullOrBlank()) return fallback
    return runCatching { Color(raw.trim().toColorInt()) }.getOrElse { fallback }
}

@Composable
private fun StudioRollbackSwitchesSection(
    useLegacyTokenPipeline: Boolean,
    useLegacyPackageManager: Boolean,
    palette: AppManagementPalette,
    glassSignature: String?,
    onToggleLegacyTokenPipeline: (Boolean) -> Unit,
    onToggleLegacyPackageManager: (Boolean) -> Unit
) {
    var expanded by remember { mutableStateOf(useLegacyTokenPipeline || useLegacyPackageManager) }
    val panelShape = RoundedCornerShape(palette.miuix.panelRadius ?: 10.dp)
    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (expanded) "收起兼容回滚开关 ▴" else "高级兼容回滚开关（保留 1 个版本）▾",
                    color = palette.settings.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = palette.settings.divider, thickness = 0.5.dp)
                    StudioSwitchRow(
                        title = "回退旧版 Token 管线（停用级联覆写）",
                        subtitle = "开启后忽略 4 区域级联覆写并沿用全局默认值",
                        checked = useLegacyTokenPipeline,
                        onCheckedChange = onToggleLegacyTokenPipeline,
                        palette = palette
                    )
                    HorizontalDivider(color = palette.settings.divider, thickness = 0.5.dp)
                    StudioSwitchRow(
                        title = "回退旧版分体包读写（Kill Switch）",
                        subtitle = "开启后暂停日夜双包重投影，保留旧版兼容行为",
                        checked = useLegacyPackageManager,
                        onCheckedChange = onToggleLegacyPackageManager,
                        palette = palette
                    )
                }
            }
        }
    }

    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = palette.settings.panelRadiusPx,
            configSignature = glassSignature,
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape),
            fallback = Modifier.appSettingPanelBackground(
                normalColor = palette.settings.row,
                borderColor = palette.settings.border,
                panelImage = null,
                radiusPx = palette.settings.panelRadiusPx
            ),
            requireWallpaperHost = true
        ) { body() }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .appSettingPanelBackground(
                    normalColor = palette.settings.row,
                    borderColor = palette.settings.border,
                    panelImage = null,
                    radiusPx = palette.settings.panelRadiusPx
                )
        ) { body() }
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: AppManagementPalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.settings.secondaryText,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        LegadoMiuixSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            palette = palette.miuix
        )
    }
}

@Composable
internal fun ParamImportLayerDialog(
    onDismiss: () -> Unit,
    onConfirm: (applySurface: Boolean, applyLayout: Boolean) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    var applySurface by remember { mutableStateOf(true) }
    var applyLayout by remember { mutableStateOf(false) }
    AppDialogFrame(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.appearance_kit_import),
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { applySurface = !applySurface }
                            .padding(vertical = 4.dp)
                    ) {
                        io.legado.app.ui.widget.compose.LegadoMiuixCheckbox(
                            checked = applySurface,
                            onCheckedChange = { applySurface = it },
                            palette = style.toMiuixPalette()
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "应用材质与几何参数 (@atmosphere + @geometry)",
                            color = style.primaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { applyLayout = !applyLayout }
                            .padding(vertical = 4.dp)
                    ) {
                        io.legado.app.ui.widget.compose.LegadoMiuixCheckbox(
                            checked = applyLayout,
                            onCheckedChange = { applyLayout = it },
                            palette = style.toMiuixPalette()
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "应用界面布局骨架 (@layout · 谨慎覆盖)",
                            color = style.primaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.cancel),
                    palette = palette,
                    onClick = onDismiss
                )
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = stringResource(R.string.ok),
                    palette = palette,
                    primary = true,
                    enabled = applySurface || applyLayout,
                    onClick = { onConfirm(applySurface, applyLayout) }
                )
            }
        )
}
