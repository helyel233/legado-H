package io.legado.app.ui.association

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.BookSource
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixCheckbox
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

@Composable
internal fun BookSourceDiffDialog(
    local: BookSource,
    incoming: BookSource,
    diffs: List<SourceSectionDiff>,
    onDismiss: () -> Unit,
    onApplyMerge: (BookSource) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    val checkedMap = remember(diffs) {
        mutableStateMapOf<SourceDiffSection, Boolean>().apply {
            diffs.forEach { put(it.section, true) }
        }
    }
    val expandedMap = remember(diffs) { mutableStateMapOf<SourceDiffSection, Boolean>() }

    AppDialogFrame(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.source_diff_title),
        message = local.bookSourceName,
        size = AppDialogSize.Management,
        scrollContent = false,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.source_diff_keep_rules),
                    palette = palette,
                    cornerRadius = style.actionRadius,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onApplyMerge(
                            BookSourceDiffEngine.merge(
                                local = local,
                                incoming = incoming,
                                policy = SourceMergePolicy.KEEP_LOCAL_RULES_UPDATE_META
                            )
                        )
                    }
                )
                if (diffs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.source_diff_none),
                        color = style.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(diffs, key = { it.section.name }) { sectionDiff ->
                            val isChecked = checkedMap[sectionDiff.section] ?: true
                            val isExpanded = expandedMap[sectionDiff.section] ?: false
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedMap[sectionDiff.section] = !isExpanded
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LegadoMiuixCheckbox(
                                        checked = isChecked,
                                        onCheckedChange = { checkedMap[sectionDiff.section] = it },
                                        palette = palette
                                    )
                                    Text(
                                        text = sectionDiff.section.displayName,
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 6.dp)
                                    )
                                    AppStatusBadge(
                                        text = "${sectionDiff.fieldChanges.size}",
                                        tone = AppBadgeTone.Accent,
                                        palette = palette
                                    )
                                }
                                if (isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 36.dp, bottom = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        sectionDiff.fieldChanges.forEach { change ->
                                            val oldStr = change.oldValue?.take(80) ?: "<empty>"
                                            val newStr = change.newValue?.take(80) ?: "<empty>"
                                            Text(
                                                text = "${change.fieldName}: $oldStr → $newStr",
                                                color = style.secondaryText,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        actions = {
            LegadoMiuixActionButton(
                text = stringResource(R.string.cancel),
                palette = palette,
                cornerRadius = style.actionRadius,
                onClick = onDismiss
            )
            if (diffs.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = stringResource(R.string.source_diff_apply_merge),
                    palette = palette,
                    primary = true,
                    cornerRadius = style.actionRadius,
                    onClick = {
                        val selected = checkedMap.filterValues { it }.keys
                        onApplyMerge(
                            BookSourceDiffEngine.merge(
                                local = local,
                                incoming = incoming,
                                policy = SourceMergePolicy.SELECTIVE_SECTIONS,
                                selectedSections = selected
                            )
                        )
                    }
                )
            }
        }
    )
}
