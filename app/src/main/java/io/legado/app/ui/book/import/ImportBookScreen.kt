package io.legado.app.ui.book.import

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.AppStrokeTokens

data class ImportBookItemUi(
    val id: String,
    val name: String,
    val isDir: Boolean,
    val isOnBookShelf: Boolean,
    val tag: String = "",
    val sizeText: String = "",
    val dateText: String = "",
)

object ImportBookSelection {

    fun checkableIds(items: List<ImportBookItemUi>): List<String> {
        return items.filter { !it.isDir && !it.isOnBookShelf }.map { it.id }
    }

    fun toggleSelection(selectedIds: Set<String>, item: ImportBookItemUi): Set<String> {
        if (item.isDir || item.isOnBookShelf) return selectedIds
        return if (item.id in selectedIds) {
            selectedIds - item.id
        } else {
            selectedIds + item.id
        }
    }

    fun selectAll(items: List<ImportBookItemUi>, selectAll: Boolean): Set<String> {
        return if (selectAll) {
            checkableIds(items).toSet()
        } else {
            emptySet()
        }
    }

    fun revertSelection(items: List<ImportBookItemUi>, selectedIds: Set<String>): Set<String> {
        val checkable = checkableIds(items).toSet()
        return checkable - selectedIds
    }

    fun pruneSelection(items: List<ImportBookItemUi>, selectedIds: Set<String>): Set<String> {
        val checkable = checkableIds(items).toSet()
        return selectedIds.intersect(checkable)
    }
}

@Composable
fun ImportBookScreen(
    title: String,
    searchQuery: String,
    searchHint: String,
    onSearchChange: (String) -> Unit,
    topActions: List<AppManagementAction>,
    bottomActions: List<AppManagementAction>,
    pathText: String,
    canGoBack: Boolean,
    onGoBackDir: () -> Unit,
    isLoading: Boolean,
    items: List<ImportBookItemUi>,
    selectedIds: Set<String>,
    emptyText: String,
    showEmpty: Boolean,
    onBack: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onItemClick: (ImportBookItemUi) -> Unit,
    onItemLongClick: ((ImportBookItemUi) -> Unit)? = null,
) {
    val checkableCount = ImportBookSelection.checkableIds(items).size
    AppManagementScaffold(
        title = title,
        selectedCount = selectedIds.size,
        totalCount = checkableCount,
        searchQuery = searchQuery,
        searchHint = searchHint,
        onSearchChange = onSearchChange,
        topActions = topActions,
        bottomActions = bottomActions,
        onBack = onBack,
        onSelectAll = onSelectAll,
        onInvertSelection = onInvertSelection
    ) { palette ->
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(palette.settings.row))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pathText,
                    color = palette.settings.secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = palette.settings.bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val backShape = RoundedCornerShape(5.dp)
                Box(
                    modifier = Modifier
                        .clip(backShape)
                        .border(
                            width = AppStrokeTokens.Standard,
                            color = if (canGoBack) palette.settings.accent else palette.settings.divider,
                            shape = backShape
                        )
                        .clickable(enabled = canGoBack, onClick = onGoBackDir)
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.go_back),
                        color = if (canGoBack) {
                            palette.settings.primaryText
                        } else {
                            palette.settings.disabledText
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = palette.settings.bodyFontFamily
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = palette.settings.accent,
                    trackColor = Color.Transparent
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (showEmpty && items.isEmpty()) {
                    ListStatePlaceholder(
                        text = emptyText,
                        textColor = palette.settings.secondaryText,
                        accentColor = palette.settings.accent,
                        fontFamily = palette.settings.bodyFontFamily,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val navBottom = if (selectedIds.isEmpty()) {
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    } else {
                        0.dp
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp + navBottom)
                    ) {
                        items(items, key = { it.id }) { item ->
                            ImportBookRow(
                                item = item,
                                selected = !item.isDir && !item.isOnBookShelf && item.id in selectedIds,
                                palette = palette,
                                onClick = { onItemClick(item) },
                                onLongClick = onItemLongClick?.let { cb -> { cb(item) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImportBookRow(
    item: ImportBookItemUi,
    selected: Boolean,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(width = 56.dp, height = 60.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                item.isDir -> Icon(
                    painter = painterResource(id = R.drawable.ic_folder),
                    contentDescription = null,
                    tint = palette.settings.primaryText,
                    modifier = Modifier.size(24.dp)
                )
                item.isOnBookShelf -> Icon(
                    painter = painterResource(id = R.drawable.ic_book_has),
                    contentDescription = null,
                    tint = palette.settings.accent,
                    modifier = Modifier.size(24.dp)
                )
                else -> Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = palette.settings.accent,
                        uncheckedColor = palette.settings.secondaryText,
                        checkmarkColor = palette.settings.onAccent
                    )
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = item.name,
                color = palette.settings.primaryText,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = palette.settings.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.isDir) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (item.tag.isNotBlank()) {
                        Text(
                            text = item.tag,
                            color = palette.settings.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = palette.settings.bodyFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .background(
                                    palette.settings.accent.copy(alpha = 0.14f),
                                    RoundedCornerShape(3.dp)
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (item.sizeText.isNotBlank()) {
                        Text(
                            text = item.sizeText,
                            color = palette.settings.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = palette.settings.bodyFontFamily,
                            maxLines = 1
                        )
                    }
                    if (item.dateText.isNotBlank()) {
                        Text(
                            text = item.dateText,
                            color = palette.settings.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = palette.settings.bodyFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
