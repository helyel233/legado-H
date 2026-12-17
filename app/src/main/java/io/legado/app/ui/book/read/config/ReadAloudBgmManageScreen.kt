package io.legado.app.ui.book.read.config

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.ReadAloudBgmGroup
import io.legado.app.data.entities.ReadAloudBgmTrack
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.LegadoSegmentedControl
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.LocalAppManagementGlassSignature
import io.legado.app.ui.widget.compose.SegmentedControlTone
import io.legado.app.ui.widget.compose.SegmentedOption
import io.legado.app.ui.widget.compose.imageBgTextShadow
import splitties.init.appCtx

internal sealed class ReadAloudAudioRow {
    abstract val key: String

    data class GroupHeader(
        val group: ReadAloudBgmGroup,
        val count: Int,
        val selectedCount: Int,
        val expanded: Boolean
    ) : ReadAloudAudioRow() {
        override val key: String = "group:${group.id}"
    }

    data class TrackItem(val track: ReadAloudBgmTrack) : ReadAloudAudioRow() {
        override val key: String = "track:${track.id}"
    }
}

@Composable
internal fun ReadAloudBgmManageScreen(
    currentAssetType: String,
    currentAssetLabel: String,
    rows: List<ReadAloudAudioRow>,
    totalTracks: Int,
    selectedIds: Set<Long>,
    importing: Boolean,
    summaryText: String,
    trackSubtitle: (ReadAloudBgmTrack) -> String,
    onSwitchAssetType: (String) -> Unit,
    onShowImportActions: () -> Unit,
    onExportPackage: () -> Unit,
    onAddGroup: () -> Unit,
    onManageGroups: () -> Unit,
    onToggleGroup: (Long) -> Unit,
    onToggleGroupSelection: (Long) -> Unit,
    onToggleTrackSelection: (Long) -> Unit,
    onTrackClick: (ReadAloudBgmTrack) -> Unit,
    onToggleSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClearSelection: () -> Unit,
    onBack: () -> Unit
) {
        AppManagementScaffold(
            title = appCtx.getString(R.string.ra_panel_smart_audio),
            selectedCount = if (importing) 0 else selectedIds.size,
            totalCount = totalTracks,
            topActions = listOf(
                AppManagementAction(
                    text = stringResource(R.string.more_menu),
                    iconRes = R.drawable.ic_more_vert,
                    menuActions = {
                        listOf(
                            AppManagementMenuAction(
                                text = appCtx.getString(R.string.import_str),
                                onClick = onShowImportActions
                            ),
                            AppManagementMenuAction(
                                text = appCtx.getString(R.string.theme_export_zip),
                                onClick = onExportPackage
                            ),
                            AppManagementMenuAction(
                                text = appCtx.getString(R.string.ra_cfg_new_group),
                                onClick = onAddGroup
                            ),
                            AppManagementMenuAction(
                                text = appCtx.getString(R.string.ra_cfg_manage_groups),
                                onClick = onManageGroups
                            )
                        )
                    }
                )
            ),
            bottomActions = listOf(
                AppManagementAction(
                    text = appCtx.getString(R.string.ra_cfg_batch_grouping),
                    onClick = onMoveSelected
                ),
                AppManagementAction(
                    text = appCtx.getString(R.string.ra_cfg_clear_selection),
                    onClick = onClearSelection
                ),
                AppManagementAction(
                    text = appCtx.getString(R.string.delete),
                    danger = true,
                    onClick = onDeleteSelected
                )
            ),
            onBack = onBack,
            onSelectAll = onToggleSelectAll,
            onInvertSelection = onInvertSelection
        ) { palette ->
            Column(modifier = Modifier.fillMaxSize()) {
                LegadoSegmentedControl(
                    options = listOf(
                        SegmentedOption(
                            value = ReadAloudBgmTrack.TYPE_BGM,
                            label = appCtx.getString(R.string.ra_cfg_background_score)
                        ),
                        SegmentedOption(
                            value = ReadAloudBgmTrack.TYPE_SFX,
                            label = appCtx.getString(R.string.ra_cfg_sound_effect)
                        )
                    ),
                    selectedValue = currentAssetType,
                    palette = palette.miuix,
                    onSelected = onSwitchAssetType,
                    tone = SegmentedControlTone.SurfaceThumb,
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                    glassSignature = LocalAppManagementGlassSignature.current,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
                if (rows.isEmpty()) {
                    ListStatePlaceholder(
                        text = summaryText,
                        textColor = palette.settings.secondaryText,
                        accentColor = palette.settings.accent,
                        fontFamily = palette.settings.bodyFontFamily,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = summaryText,
                        color = palette.settings.secondaryText,
                        fontFamily = palette.settings.bodyFontFamily,
                        style = MaterialTheme.typography.labelMedium.copy(shadow = imageBgTextShadow(palette.settings.secondaryText)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    AppManagementLazyColumn(
                        palette = palette,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (importing) 0.45f else 1f),
                        contentPadding = AppLayoutTokens.pageContentPadding(top = 4.dp, bottom = 12.dp)
                    ) {
                        items(
                            items = rows,
                            key = { it.key },
                            contentType = { row ->
                                when (row) {
                                    is ReadAloudAudioRow.GroupHeader -> "group"
                                    is ReadAloudAudioRow.TrackItem -> "track"
                                }
                            }
                        ) { row ->
                            when (row) {
                                is ReadAloudAudioRow.GroupHeader -> {
                                    val arrow = if (row.expanded) "▼" else "▶"
                                    val sub = buildList {
                                        add(appCtx.getString(R.string.ra_cfg_text, row.count, currentAssetLabel))
                                        if (row.selectedCount > 0) {
                                            add(appCtx.getString(R.string.ra_cfg_selected, row.selectedCount))
                                        }
                                    }.joinToString(" · ")
                                    AppManagementCard(
                                        palette = palette,
                                        insidePadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        onClick = { onToggleGroup(row.group.id) },
                                        onLongClick = { onToggleGroupSelection(row.group.id) }
                                    ) {
                                        Text(
                                            text = "$arrow ${row.group.displayName()}",
                                            color = palette.settings.primaryText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = palette.settings.bodyFontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sub,
                                            color = palette.settings.secondaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = palette.settings.bodyFontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 3.dp)
                                        )
                                    }
                                }
                                is ReadAloudAudioRow.TrackItem -> {
                                    val track = row.track
                                    val selected = track.id in selectedIds
                                    AppManagementListRow(
                                        title = track.displayName(),
                                        subtitle = trackSubtitle(track),
                                        palette = palette,
                                        selected = selected,
                                        selectionVisible = selectedIds.isNotEmpty(),
                                        subtitleMaxLines = 3,
                                        outerPadding = PaddingValues(start = 16.dp),
                                        onToggleSelection = { onToggleTrackSelection(track.id) },
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                onToggleTrackSelection(track.id)
                                            } else {
                                                onTrackClick(track)
                                            }
                                        },
                                        onLongClick = { onToggleTrackSelection(track.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
}
