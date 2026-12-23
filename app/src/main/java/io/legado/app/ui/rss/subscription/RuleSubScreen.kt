package io.legado.app.ui.rss.subscription

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.RuleSub
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppLoadingSize
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.ListLoadingIndicator
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

@Composable
internal fun RuleSubScreen(
    subscriptions: List<RuleSub>,
    typeLabels: List<String>,
    emptyMessage: String,
    dragEnabled: Boolean,
    isSyncing: Boolean = false,
    syncSummary: RuleSubBatchSyncSummary? = null,
    onOpen: (RuleSub) -> Unit,
    onEdit: (RuleSub) -> Unit,
    ruleSubMenuActions: (RuleSub) -> List<AppManagementMenuAction>,
    onMoveBy: (RuleSub, Int) -> Unit,
    onMoveFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppManagementPalette()

    Column(modifier = modifier.fillMaxSize()) {
        if (isSyncing || syncSummary != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSyncing) {
                    ListLoadingIndicator(
                        accentColor = palette.settings.accent,
                        size = AppLoadingSize.Small
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rss_rule_sub_syncing),
                        color = palette.settings.secondaryText,
                        style = MaterialTheme.typography.labelMedium
                    )
                } else if (syncSummary != null) {
                    AppStatusBadge(
                        text = stringResource(
                            R.string.rss_rule_sub_sync_summary,
                            syncSummary.updated,
                            syncSummary.unchanged,
                            syncSummary.failed
                        ),
                        tone = if (syncSummary.failed > 0) AppBadgeTone.Danger else AppBadgeTone.Accent,
                        palette = palette.miuix
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            AppManagementLazyColumn(
                palette = palette,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = subscriptions,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "ruleSub" }
                ) { _, item ->
                    RuleSubItemRow(
                        ruleSub = item,
                        typeLabel = typeLabels.getOrNull(item.type).orEmpty(),
                        palette = palette,
                        dragEnabled = dragEnabled,
                        onOpen = { onOpen(item) },
                        onEdit = { onEdit(item) },
                        moreActions = ruleSubMenuActions(item),
                        onMoveBy = { delta -> onMoveBy(item, delta) },
                        onMoveFinished = onMoveFinished
                    )
                }
            }
            if (subscriptions.isEmpty()) {
                Text(
                    text = emptyMessage,
                    color = palette.settings.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp,
                    fontFamily = palette.settings.bodyFontFamily,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                )
            }
        }
    }
}

@Composable
private fun RuleSubItemRow(
    ruleSub: RuleSub,
    typeLabel: String,
    palette: AppManagementPalette,
    dragEnabled: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    moreActions: List<AppManagementMenuAction>,
    onMoveBy: (Int) -> Unit,
    onMoveFinished: () -> Unit
) {
    AppManagementListRow(
        title = ruleSub.name.ifBlank { ruleSub.url },
        subtitle = ruleSub.url,
        palette = palette,
        titleMaxLines = 1,
        subtitleMaxLines = 1,
        minHeight = 58.dp,
        drawPanelImage = false,
        onClick = onOpen,
        onEdit = onEdit,
        moreActions = moreActions,
        trailingBeforeSwitch = {
            if (typeLabel.isNotBlank()) {
                RuleSubTypeChip(label = typeLabel, palette = palette)
                Spacer(modifier = Modifier.width(8.dp))
            }
            if (dragEnabled) {
                RuleSubDragHandle(
                    palette = palette,
                    onMoveBy = onMoveBy,
                    onMoveFinished = onMoveFinished
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
        }
    )
}

@Composable
private fun RuleSubTypeChip(
    label: String,
    palette: AppManagementPalette
) {
    AppStatusBadge(
        text = label,
        tone = AppBadgeTone.Accent,
        palette = palette.miuix
    )
}

@Composable
private fun RuleSubDragHandle(
    palette: AppManagementPalette,
    onMoveBy: (Int) -> Unit,
    onMoveFinished: () -> Unit
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 58.dp.toPx() }
    var accumulatedY by remember { mutableFloatStateOf(0f) }
    Icon(
        painter = painterResource(R.drawable.ic_menu),
        contentDescription = null,
        tint = palette.settings.secondaryText,
        modifier = Modifier
            .size(36.dp)
            .padding(8.dp)
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragEnd = {
                        accumulatedY = 0f
                        onMoveFinished()
                    },
                    onDragCancel = {
                        accumulatedY = 0f
                        onMoveFinished()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedY += dragAmount.y
                        while (accumulatedY >= thresholdPx) {
                            onMoveBy(1)
                            accumulatedY -= thresholdPx
                        }
                        while (accumulatedY <= -thresholdPx) {
                            onMoveBy(-1)
                            accumulatedY += thresholdPx
                        }
                    }
                )
            }
    )
}
