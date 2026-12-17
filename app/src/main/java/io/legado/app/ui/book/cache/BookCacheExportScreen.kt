package io.legado.app.ui.book.cache

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

/**
 * 书籍缓存导出界面：勾选有缓存的书籍，全选/全不选，导出为 ZIP 或从 ZIP 恢复。
 */
@Composable
fun BookCacheExportScreen(
    items: List<BookCacheExportItem>,
    state: BookCacheExportState,
    onToggle: (BookCacheExportItem) -> Unit,
    onToggleAll: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    val exporting = state is BookCacheExportState.Exporting

    Column(modifier = Modifier.fillMaxSize()) {
        if (items.isEmpty() && !exporting) {
            Text(
                text = stringResource(R.string.book_cache_export_empty),
                color = style.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.book_cache_export_summary, items.size),
                    color = style.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(
                        if (allSelected(items)) R.string.un_select_all else R.string.select_all
                    ),
                    color = style.accent,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { onToggleAll() }
                )
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.book.bookUrl }) { item ->
                    BookCacheExportItemCard(
                        item = item,
                        style = style,
                        onClick = { onToggle(item) }
                    )
                }
            }
        }
        if (exporting) {
            Text(
                text = state.message,
                color = style.accent,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LegadoMiuixActionButton(
                text = stringResource(R.string.book_cache_import),
                palette = palette,
                cornerRadius = style.actionRadius,
                onClick = onImport
            )
            LegadoMiuixActionButton(
                text = stringResource(R.string.book_cache_export),
                palette = palette,
                primary = true,
                cornerRadius = style.actionRadius,
                modifier = Modifier.weight(1f),
                onClick = onExport
            )
            LegadoMiuixActionButton(
                text = stringResource(R.string.close),
                palette = palette,
                cornerRadius = style.actionRadius,
                onClick = onDismiss
            )
        }
    }
}

private fun allSelected(items: List<BookCacheExportItem>): Boolean {
    return items.isNotEmpty() && items.all { it.isSelected }
}

/** 单本书缓存条目卡片：勾选框 + 书名 + 作者 + 缓存大小 */
@Composable
private fun BookCacheExportItemCard(
    item: BookCacheExportItem,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    // 卡面走页面卡片玻璃壳：壁纸可见时让位给壁纸域玻璃，否则原样铺主题实底。
    // 实底下勾选态保留 accent 低透明度叠色；玻璃档卡面固定透明，叠色不参与绘制，
    // 选中态靠 ☑/☐ 字形与 accent 文字色辨认。
    // 页面根（Activity 根视图 → ComposeView → 本 Column）本来就是透明的，
    // 壁纸可见性由 BaseActivity 的根背景策略决定，这里不额外铺底色。
    GlassSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        cornerRadius = style.actionRadius,
        fillColor = if (item.isSelected) style.accent.copy(alpha = 0.10f) else style.fieldSurface,
        contentColor = style.primaryText,
        insidePadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (item.isSelected) "☑" else "☐",
                color = if (item.isSelected) style.accent else style.secondaryText,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.book.name,
                    color = style.primaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                item.book.author?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        color = style.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.formattedSize,
                color = style.secondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
