package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.KeyboardAssist

/**
 * 按字段维护的轻量撤销/重做栈。
 *
 * 不可变：每次 `push` / `undo` / `redo` 返回新实例，便于挂进 Compose 状态。
 * `past` 存「编辑前的值」，`undo` 把它弹回 `future`，所以撤销后再写入会清空 redo。
 */
internal data class ComposeTextUndoStack(
    private val past: Map<String, List<TextFieldValue>> = emptyMap(),
    private val future: Map<String, List<TextFieldValue>> = emptyMap(),
) {

    companion object {
        const val DEFAULT_MAX_DEPTH = 30
    }

    fun canUndo(key: String): Boolean = past[key]?.isNotEmpty() == true

    fun canRedo(key: String): Boolean = future[key]?.isNotEmpty() == true

    fun push(
        key: String,
        previous: TextFieldValue,
        maxDepth: Int = DEFAULT_MAX_DEPTH,
    ): ComposeTextUndoStack {
        val stack = (past[key].orEmpty() + previous).takeLast(maxDepth)
        return copy(past = past + (key to stack), future = future - key)
    }

    fun undo(key: String, current: TextFieldValue): Pair<ComposeTextUndoStack, TextFieldValue?> {
        val restore = past[key].orEmpty().lastOrNull() ?: return this to null
        return copy(
            past = past + (key to past[key].orEmpty().dropLast(1)),
            future = future + (key to future[key].orEmpty() + current)
        ) to restore
    }

    fun redo(key: String, current: TextFieldValue): Pair<ComposeTextUndoStack, TextFieldValue?> {
        val restore = future[key].orEmpty().lastOrNull() ?: return this to null
        return copy(
            past = past + (key to past[key].orEmpty() + current),
            future = future + (key to future[key].orEmpty().dropLast(1))
        ) to restore
    }
}

/**
 * 规则编辑页的快捷符号条：左侧撤销/重做/帮助，右侧是用户在
 * 「键盘辅助」里配置的快捷符号（`keyboardAssists.type == 0`）。
 *
 * 可见性交给调用方判断（输入法弹出或文本字段获得焦点），避免在这里依赖
 * 窗口是否 resize —— 不同页面 `windowSoftInputMode` 不一致，靠 IME inset 判断会失灵。
 */
@Composable
fun ComposeKeyboardToolBar(
    assists: List<KeyboardAssist>,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onInsertText: (String) -> Unit,
    onShowHelpActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberAppManagementPalette()
    val textColor = palette.settings.primaryText
    val rowColor = androidx.compose.ui.graphics.Color(palette.settings.row)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowColor)
            .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToolBarAction(text = stringResource(R.string.undo), enabled = canUndo, onClick = onUndo)
        ToolBarAction(text = stringResource(R.string.redo), enabled = canRedo, onClick = onRedo)
        ToolBarAction(text = stringResource(R.string.help), enabled = true, onClick = onShowHelpActions)
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(assists, key = { index, assist -> "${assist.type}:${assist.key}:$index" }) { _, assist ->
                Text(
                    text = assist.key.ifBlank { assist.value },
                    color = textColor,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(palette.settings.page)
                        .combinedClickable { onInsertText(assist.value) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolBarAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = rememberAppManagementPalette()
    Text(
        text = text,
        // 禁用态用 38% 透明度，和 Material 的 disabled 惯例一致
        color = palette.settings.primaryText.copy(alpha = if (enabled) 1f else 0.38f),
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(palette.settings.page)
            .combinedClickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}
