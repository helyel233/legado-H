package io.legado.app.ui.association

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.R
import splitties.init.appCtx

/**
 * Load state for import dialogs.
 */
enum class ImportLoadState {
    LOADING,
    SUCCESS,
    ERROR
}

/**
 * Common source item row used by all import dialogs.
 */
@Composable
fun ImportSourceItemRow(
    name: String,
    isChecked: Boolean,
    stateText: String,
    style: AppDialogStyle,
    comment: String? = null,
    groupText: String? = null,
    onCompareDiff: (() -> Unit)? = null,
    onCodeView: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = style.toMiuixPalette()
    var commentExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!isChecked) }
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        io.legado.app.ui.widget.compose.LegadoMiuixCheckbox(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            palette = palette
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
        ) {
            Text(
                text = name,
                color = style.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!groupText.isNullOrBlank()) {
                Text(
                    text = groupText.trim(),
                    color = style.secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (comment != null) {
                Text(
                    text = comment,
                    color = style.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (commentExpanded) 39 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clickable { commentExpanded = !commentExpanded }
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stateText,
            color = style.secondaryText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
        if (onCompareDiff != null) {
            Spacer(modifier = Modifier.width(6.dp))
            LegadoMiuixActionButton(
                text = appCtx.getString(R.string.source_diff_btn),
                palette = palette,
                onClick = onCompareDiff,
                cornerRadius = style.actionRadius,
                minWidth = 48.dp,
                minHeight = 32.dp
            )
        }
        if (onCodeView != null) {
            Spacer(modifier = Modifier.width(8.dp))
            LegadoMiuixActionButton(
                text = appCtx.getString(R.string.see),
                palette = palette,
                onClick = onCodeView,
                cornerRadius = style.actionRadius,
                minWidth = 48.dp,
                minHeight = 32.dp
            )
        }
    }
}

/**
 * 保留选项切换芯片：高亮（accent 填充）表示已开启，与普通动作按钮区分
 */
@Composable
internal fun KeepOptionChip(
    text: String,
    checked: Boolean,
    palette: LegadoMiuixPalette,
    cornerRadius: Dp,
    onToggle: (Boolean) -> Unit
) {
    AppChoiceChip(
        text = text,
        selected = checked,
        onClick = { onToggle(!checked) },
        palette = palette.copy(actionRadius = cornerRadius)
    )
}
