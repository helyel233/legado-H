package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class QuickJumpFieldItem(
    val id: String,
    val label: String,
    val hasValue: Boolean = false
)

internal fun shouldShowFieldQuickJumpBar(items: List<QuickJumpFieldItem>): Boolean =
    items.isNotEmpty()

internal fun resolveQuickJumpListIndex(
    items: List<QuickJumpFieldItem>,
    targetId: String,
    headerItemCount: Int = 0
): Int {
    val fieldIndex = items.indexOfFirst { it.id == targetId }
    if (fieldIndex < 0) return -1
    return headerItemCount.coerceAtLeast(0) + fieldIndex
}

@Composable
internal fun AppFieldQuickJumpBar(
    items: List<QuickJumpFieldItem>,
    activeId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: AppDialogStyle = rememberAppDialogStyle()
) {
    if (!shouldShowFieldQuickJumpBar(items)) return
    val listState = rememberLazyListState()
    val itemIds = items.map { it.id }
    LaunchedEffect(activeId, itemIds) {
        val targetIndex = activeId?.let { id -> itemIds.indexOf(id) } ?: -1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AppLayoutTokens.PageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(AppLayoutTokens.CardGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(items, key = { it.id }) { item ->
            val selected = item.id == activeId
            LegadoMiuixCard(
                modifier = Modifier
                    .heightIn(min = AppLayoutTokens.ControlHeightCompact)
                    .clickable { onSelect(item.id) },
                color = if (selected) style.accent.copy(alpha = 0.16f) else style.fieldSurface,
                contentColor = if (selected) style.accent else style.primaryText,
                cornerRadius = style.actionRadius,
                insidePadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (item.hasValue) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) style.accent else style.accent.copy(alpha = 0.72f)
                                )
                        )
                    }
                    Text(
                        text = item.label,
                        color = if (selected) style.accent else style.primaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
