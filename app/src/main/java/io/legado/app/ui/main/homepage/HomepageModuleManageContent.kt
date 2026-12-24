package io.legado.app.ui.main.homepage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.domain.model.HomepageModuleType
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.compose.AppStrokeTokens

@Composable
fun HomepageModuleManageContent(
    sheetState: HomepageManageSheetState,
    manageState: HomepageManageUiState,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSourceTab: (Int) -> Unit,
    onSetClick: (HomepageSourceManageUi) -> Unit,
    onSetToggle: (HomepageSourceManageUi, Boolean) -> Unit,
    onMoveSet: (List<HomepageSourceManageUi>, Int, Int) -> Unit,
    onRenameSet: (HomepageSourceManageUi) -> Unit,
    onDeleteSet: (HomepageSourceManageUi) -> Unit,
    onModuleToggle: (HomepageModuleManageUi, Boolean) -> Unit,
    onMoveModule: (List<HomepageModuleManageUi>, Int, Int) -> Unit,
    onEditModule: (HomepageModuleManageUi) -> Unit,
    onDeleteModule: (HomepageModuleManageUi) -> Unit,
    onCopyModule: (HomepageModuleManageUi) -> Unit,
    onSourceClick: (HomepageSourceManageUi, String) -> Unit,
    onAutoSetup: () -> Unit,
    onAddModuleFromSet: (HomepageManagePage.SetDetail) -> Unit,
    onOpenCopyFromOtherSets: (String, String) -> Unit,
    onSyncSource: (String) -> Unit,
    onToggleDiscoverKind: (String) -> Unit,
    onSelectAllDiscoverKinds: () -> Unit,
    onClearDiscoverKinds: () -> Unit,
    onSelectDiscoverModuleType: (String) -> Unit,
    onQuickAddDiscover: (HomepageManagePage.SourceDetail) -> Unit,
    onManualAddModule: (HomepageManagePage.SourceDetail) -> Unit,
    onCreateSet: () -> Unit,
    onBrowseSources: () -> Unit,
    onBrowseRssSources: () -> Unit,
    onCleanOrphanModules: () -> Unit = {},
    onExportConfig: () -> Unit = {},
    onImportConfig: () -> Unit = {},
    onSetBatchVisible: (List<String>, Boolean) -> Unit = { _, _ -> },
    onClearSetModules: (String, List<String>) -> Unit = { _, _ -> },
) {
        val surfaceState = rememberAppSurfaceState(
            domain = AppSurfaceDomain.SHEET,
            corners = SurfaceCorners.TOP,
            gravity = BackdropCropGravity.BOTTOM
        )
        val style = surfaceState.style
        val palette = rememberAppManagementPalette()
        val page = sheetState.currentPage
        val title = when (page) {
            HomepageManagePage.SetList -> stringResource(R.string.homepage_module_manage)
            is HomepageManagePage.SetDetail ->
                page.setName.ifBlank { stringResource(R.string.homepage_set_detail) }
            HomepageManagePage.BrowseSources -> stringResource(R.string.homepage_browse_book_sources)
            HomepageManagePage.BrowseRssSources -> stringResource(R.string.homepage_browse_rss_sources)
            is HomepageManagePage.SourceDetail -> page.sourceName
            is HomepageManagePage.CustomSetAdd -> page.setName
        }

        AppSurfaceShell(
            state = surfaceState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sheetState.canPop) {
                        AppManagementIconAction(
                            iconRes = R.drawable.ic_arrow_back,
                            contentDescription = stringResource(R.string.back),
                            tint = style.primaryText,
                            onClick = onBack
                        )
                    }
                    Text(
                        text = title,
                        color = style.primaryText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = style.titleFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    AppManagementIconAction(
                        iconRes = R.drawable.ic_baseline_close,
                        contentDescription = stringResource(R.string.close),
                        tint = style.primaryText,
                        onClick = onClose
                    )
                }

                if (sheetState.showSearchBar) {
                    AppSearchField(
                        query = sheetState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        hint = stringResource(R.string.homepage_search_source_hint),
                        palette = palette,
                        containerColor = style.fieldSurface,
                        outline = true
                    )
                }

                if (sheetState.showSourceTabs) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to stringResource(R.string.homepage_joined),
                            1 to stringResource(R.string.homepage_discover)
                        ).forEach { (tabIndex, label) ->
                            val selected = sheetState.sourceDetailTab == tabIndex
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(style.actionRadius))
                                    .clickable { onSelectSourceTab(tabIndex) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) style.accent else style.secondaryText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontFamily = style.bodyFontFamily
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.5f)
                                        .height(2.dp)
                                        .background(
                                            if (selected) style.accent else style.stroke.copy(alpha = 0f)
                                        )
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = style.stroke.copy(alpha = 0.4f))
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    when (page) {
                        HomepageManagePage.SetList -> {
                            val sets = manageState.sets
                            if (manageState.missingModuleCount > 0) {
                                item(key = "clean_orphan_modules") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        LegadoMiuixActionButton(
                                            text = stringResource(
                                                R.string.homepage_clean_orphan_modules,
                                                manageState.missingModuleCount,
                                            ),
                                            palette = palette.miuix,
                                            danger = true,
                                            onClick = onCleanOrphanModules,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            if (sets.isEmpty()) {
                                item(key = "empty_sets") {
                                    ManageSectionText(
                                        title = stringResource(R.string.homepage_empty_title),
                                        style = style
                                    )
                                }
                            }
                            itemsIndexed(sets, key = { _, s -> "set_${s.sourceUrl}" }) { index, set ->
                                ManageSetRow(
                                    ui = set,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < sets.lastIndex,
                                    style = style,
                                    palette = palette,
                                    onClick = { onSetClick(set) },
                                    onToggle = { onSetToggle(set, it) },
                                    onMoveUp = { onMoveSet(sets, index, -1) },
                                    onMoveDown = { onMoveSet(sets, index, 1) },
                                    onEdit = { onRenameSet(set) },
                                    onDelete = { onDeleteSet(set) }
                                )
                            }
                            item(key = "action_auto_setup") {
                                ManageActionRow(
                                    label = stringResource(R.string.homepage_auto_setup),
                                    style = style,
                                    onClick = onAutoSetup
                                )
                            }
                            item(key = "action_config_io") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.homepage_export_config),
                                        palette = palette.miuix,
                                        onClick = onExportConfig,
                                        modifier = Modifier.weight(1f),
                                    )
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.homepage_import_config),
                                        palette = palette.miuix,
                                        onClick = onImportConfig,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        is HomepageManagePage.SetDetail -> {
                            val setId = HomepageModuleManageReducer.resolveSetId(page.setUrl)
                            val modules = manageState.allJoinedModules.filter { it.customSetId == setId }
                            if (modules.isNotEmpty()) {
                                val moduleIds = modules.map { it.id }
                                item(key = "batch_set_actions") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FooterActionText(
                                            text = stringResource(R.string.homepage_show_all_in_set),
                                            style = style,
                                            onClick = { onSetBatchVisible(moduleIds, true) },
                                        )
                                        FooterActionText(
                                            text = stringResource(R.string.homepage_hide_all_in_set),
                                            style = style,
                                            onClick = { onSetBatchVisible(moduleIds, false) },
                                        )
                                        FooterActionText(
                                            text = stringResource(R.string.homepage_clear_set_modules),
                                            style = style,
                                            onClick = { onClearSetModules(page.setName, moduleIds) },
                                        )
                                    }
                                }
                            }
                            if (modules.isEmpty()) {
                                item(key = "empty_set_detail") {
                                    ManageSectionText(
                                        title = stringResource(R.string.homepage_empty_title),
                                        style = style
                                    )
                                }
                            }
                            itemsIndexed(modules, key = { _, m -> "mod_${m.id}" }) { index, mod ->
                                ManageModuleRow(
                                    ui = mod,
                                    copyMode = false,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < modules.lastIndex,
                                    style = style,
                                    palette = palette,
                                    onClick = {},
                                    onToggle = { onModuleToggle(mod, it) },
                                    onMoveUp = { onMoveModule(modules, index, -1) },
                                    onMoveDown = { onMoveModule(modules, index, 1) },
                                    onEdit = { onEditModule(mod) },
                                    onDelete = { onDeleteModule(mod) }
                                )
                            }
                            item(key = "action_set_detail") {
                                if (page.setUrl.startsWith("src_") || page.setUrl.startsWith("rss_")) {
                                    ManageActionRow(
                                        label = stringResource(R.string.homepage_add_module),
                                        style = style,
                                        onClick = { onAddModuleFromSet(page) }
                                    )
                                } else {
                                    ManageActionRow(
                                        label = stringResource(R.string.homepage_copy_from_other_sets),
                                        style = style,
                                        onClick = { onOpenCopyFromOtherSets(setId, page.setName) }
                                    )
                                }
                            }
                        }

                        HomepageManagePage.BrowseSources -> {
                            val filtered = HomepageModuleManageReducer.filterSources(
                                manageState.browseSources,
                                sheetState.searchQuery
                            )
                            if (filtered.isEmpty()) {
                                item(key = "empty_browse_sources") {
                                    ManageSectionText(
                                        title = stringResource(R.string.homepage_empty_title),
                                        style = style
                                    )
                                }
                            } else {
                                itemsIndexed(filtered, key = { _, s -> "src_${s.sourceUrl}" }) { _, src ->
                                    ManageSourceRow(
                                        ui = src,
                                        style = style,
                                        onClick = { onSourceClick(src, "book") }
                                    )
                                }
                            }
                        }

                        HomepageManagePage.BrowseRssSources -> {
                            val filtered = HomepageModuleManageReducer.filterSources(
                                manageState.rssSources,
                                sheetState.searchQuery
                            )
                            if (filtered.isEmpty()) {
                                item(key = "empty_browse_rss") {
                                    ManageSectionText(
                                        title = stringResource(R.string.homepage_empty_title),
                                        style = style
                                    )
                                }
                            } else {
                                itemsIndexed(filtered, key = { _, s -> "rss_${s.sourceUrl}" }) { _, src ->
                                    ManageSourceRow(
                                        ui = src,
                                        style = style,
                                        onClick = { onSourceClick(src, "rss") }
                                    )
                                }
                            }
                        }

                        is HomepageManagePage.SourceDetail -> {
                            if (sheetState.sourceDetailTab == 0) {
                                val effectiveSetId = HomepageModuleManageReducer.effectiveSourceSetId(page)
                                val modules = manageState.allJoinedModules.filter {
                                    it.sourceUrl == page.sourceUrl && it.customSetId == effectiveSetId
                                }
                                if (modules.isEmpty()) {
                                    item(key = "empty_joined_source") {
                                        ManageSectionText(
                                            title = stringResource(R.string.homepage_empty_title),
                                            style = style
                                        )
                                    }
                                }
                                itemsIndexed(modules, key = { _, m -> "src_mod_${m.id}" }) { index, mod ->
                                    ManageModuleRow(
                                        ui = mod,
                                        copyMode = false,
                                        canMoveUp = index > 0,
                                        canMoveDown = index < modules.lastIndex,
                                        style = style,
                                        palette = palette,
                                        onClick = {},
                                        onToggle = { onModuleToggle(mod, it) },
                                        onMoveUp = { onMoveModule(modules, index, -1) },
                                        onMoveDown = { onMoveModule(modules, index, 1) },
                                        onEdit = { onEditModule(mod) },
                                        onDelete = { onDeleteModule(mod) }
                                    )
                                }
                                if (page.sourceType == "book") {
                                    item(key = "action_sync_source") {
                                        ManageActionRow(
                                            label = stringResource(R.string.homepage_sync),
                                            style = style,
                                            onClick = { onSyncSource(page.sourceUrl) }
                                        )
                                    }
                                }
                            } else {
                                when {
                                    sheetState.discoverState.loading -> {
                                        item(key = "discover_loading") {
                                            ManageSectionText(
                                                title = stringResource(R.string.homepage_loading_categories),
                                                style = style
                                            )
                                        }
                                    }
                                    sheetState.discoverState.kinds.isEmpty() -> {
                                        item(key = "discover_empty") {
                                            ManageSectionText(
                                                title = stringResource(R.string.homepage_no_categories),
                                                style = style
                                            )
                                        }
                                    }
                                    else -> {
                                        item(key = "discover_kind_picker") {
                                            ManageKindPickerSection(
                                                discoverState = sheetState.discoverState,
                                                style = style,
                                                palette = palette,
                                                onToggleKind = onToggleDiscoverKind,
                                                onSelectAll = onSelectAllDiscoverKinds,
                                                onClearAll = onClearDiscoverKinds,
                                                onSelectType = onSelectDiscoverModuleType,
                                                onQuickAdd = { onQuickAddDiscover(page) }
                                            )
                                        }
                                    }
                                }
                                item(key = "field_manual_add") {
                                    ManageFieldRow(
                                        label = stringResource(R.string.homepage_manual_add_module),
                                        style = style,
                                        onClick = { onManualAddModule(page) }
                                    )
                                }
                            }
                        }

                        is HomepageManagePage.CustomSetAdd -> {
                            item(key = "section_copy_others") {
                                ManageSectionText(
                                    title = stringResource(R.string.homepage_copy_from_other_sets),
                                    style = style
                                )
                            }
                            val others = HomepageModuleManageReducer.filterCopyableModules(
                                modules = manageState.allJoinedModules,
                                targetSetId = page.setId,
                                query = sheetState.searchQuery
                            )
                            if (others.isEmpty()) {
                                item(key = "empty_copy_others") {
                                    ManageSectionText(
                                        title = stringResource(R.string.homepage_empty_title),
                                        style = style
                                    )
                                }
                            } else {
                                itemsIndexed(others, key = { _, m -> "copy_${m.id}" }) { _, mod ->
                                    ManageModuleRow(
                                        ui = mod,
                                        copyMode = true,
                                        canMoveUp = false,
                                        canMoveDown = false,
                                        style = style,
                                        palette = palette,
                                        onClick = { onCopyModule(mod) },
                                        onToggle = {},
                                        onMoveUp = {},
                                        onMoveDown = {},
                                        onEdit = {},
                                        onDelete = {}
                                    )
                                }
                            }
                        }
                    }
                }

                if (sheetState.showFooter) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FooterActionText(
                            text = stringResource(R.string.homepage_new_custom_set),
                            style = style,
                            onClick = onCreateSet
                        )
                        FooterActionText(
                            text = stringResource(R.string.homepage_browse_book_sources),
                            style = style,
                            onClick = onBrowseSources
                        )
                        FooterActionText(
                            text = stringResource(R.string.homepage_browse_rss_sources),
                            style = style,
                            onClick = onBrowseRssSources
                        )
                    }
                }
            }
        }
}

@Composable
private fun ManageSectionText(title: String, style: AppDialogStyle) {
    Text(
        text = title,
        color = style.secondaryText,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = style.bodyFontFamily,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun ManageSetRow(
    ui: HomepageSourceManageUi,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    style: AppDialogStyle,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReorderIconColumn(
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            style = style,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ui.sourceName,
                color = style.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                fontFamily = style.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.homepage_module_count, ui.moduleCount),
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = style.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LegadoMiuixSwitch(
            checked = ui.isSelected,
            onCheckedChange = onToggle,
            palette = palette.miuix
        )
        AppManagementIconAction(
            iconRes = R.drawable.ic_edit,
            contentDescription = stringResource(R.string.edit),
            tint = style.secondaryText,
            onClick = onEdit
        )
        AppManagementIconAction(
            iconRes = R.drawable.ic_outline_delete,
            contentDescription = stringResource(R.string.delete),
            tint = style.secondaryText,
            onClick = onDelete
        )
    }
}

@Composable
private fun ManageModuleRow(
    ui: HomepageModuleManageUi,
    copyMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    style: AppDialogStyle,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val editable = !copyMode
    val typeLabel = stringResource(HomepageModuleType.fromKey(ui.type).titleRes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(enabled = copyMode, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editable) {
            ReorderIconColumn(
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                style = style,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ui.title,
                color = style.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                fontFamily = style.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = typeLabel,
                    color = style.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = style.bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (ui.sourceHealth == HomepageSourceHealth.MISSING) {
                    AppStatusBadge(
                        text = stringResource(R.string.homepage_source_deleted),
                        tone = AppBadgeTone.Danger,
                        palette = palette.miuix,
                    )
                } else if (ui.sourceHealth == HomepageSourceHealth.DISABLED) {
                    AppStatusBadge(
                        text = stringResource(R.string.homepage_source_disabled),
                        tone = AppBadgeTone.Neutral,
                        palette = palette.miuix,
                    )
                }
            }
        }
        if (editable) {
            LegadoMiuixSwitch(
                checked = ui.isVisible,
                onCheckedChange = onToggle,
                palette = palette.miuix
            )
            AppManagementIconAction(
                iconRes = R.drawable.ic_edit,
                contentDescription = stringResource(R.string.edit),
                tint = style.secondaryText,
                onClick = onEdit
            )
            AppManagementIconAction(
                iconRes = R.drawable.ic_outline_delete,
                contentDescription = stringResource(R.string.delete),
                tint = style.secondaryText,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun ReorderIconColumn(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    style: AppDialogStyle,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .clickable(enabled = canMoveUp, onClick = onMoveUp)
                .alpha(if (canMoveUp) 1f else 0.28f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_expand_less),
                contentDescription = null,
                tint = style.secondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(4.dp))
                .clickable(enabled = canMoveDown, onClick = onMoveDown)
                .alpha(if (canMoveDown) 1f else 0.28f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_expand_more),
                contentDescription = null,
                tint = style.secondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ManageSourceRow(
    ui: HomepageSourceManageUi,
    style: AppDialogStyle,
    onClick: () -> Unit,
) {
    val moduleCountLabel = if (ui.moduleCount > 0) {
        stringResource(R.string.homepage_module_count, ui.moduleCount)
    } else {
        ""
    }
    val desc = buildString {
        ui.sourceGroup?.takeIf { it.isNotBlank() }?.let {
            append(it)
            if (moduleCountLabel.isNotEmpty()) append(" · ")
        }
        append(moduleCountLabel)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = ui.sourceName,
            color = style.primaryText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            fontFamily = style.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (desc.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = style.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ManageFieldRow(
    label: String,
    style: AppDialogStyle,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = style.primaryText,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = style.bodyFontFamily,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ManageActionRow(
    label: String,
    style: AppDialogStyle,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = style.accent,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        fontFamily = style.bodyFontFamily,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageKindPickerSection(
    discoverState: HomepageDiscoverState,
    style: AppDialogStyle,
    palette: AppManagementPalette,
    onToggleKind: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onSelectType: (String) -> Unit,
    onQuickAdd: () -> Unit,
) {
    val selectedCount = discoverState.selectedKindKeys.size
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.homepage_select_kinds),
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = style.bodyFontFamily,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.homepage_select_all_kinds),
                color = style.accent,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = style.bodyFontFamily,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onSelectAll)
                    .padding(6.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.homepage_clear_kinds),
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = style.bodyFontFamily,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onClearAll)
                    .padding(6.dp)
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            discoverState.kinds.forEach { kind ->
                val key = HomepageModuleManageReducer.kindKey(kind)
                ManagePickerChip(
                    text = kind.title,
                    selected = key in discoverState.selectedKindKeys,
                    style = style,
                    onClick = { onToggleKind(key) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.homepage_choose_style),
            color = style.secondaryText,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = style.bodyFontFamily
        )
        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomepageModuleBuilder.quickModuleTypes.forEach { type ->
                ManagePickerChip(
                    text = stringResource(type.titleRes),
                    selected = discoverState.selectedTypeKey == type.key,
                    style = style,
                    onClick = { onSelectType(type.key) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        LegadoMiuixActionButton(
            text = stringResource(R.string.homepage_quick_add_selected, selectedCount),
            palette = palette.miuix,
            onClick = onQuickAdd,
            enabled = selectedCount > 0,
            primary = true,
            cornerRadius = style.actionRadius,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ManagePickerChip(
    text: String,
    selected: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit,
) {
    AppChoiceChip(
        text = text,
        selected = selected,
        onClick = onClick,
        palette = style.toMiuixPalette(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun FooterActionText(
    text: String,
    style: AppDialogStyle,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        color = style.accent,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        fontFamily = style.bodyFontFamily,
        modifier = Modifier
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    )
}
