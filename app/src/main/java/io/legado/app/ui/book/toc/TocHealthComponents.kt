package io.legado.app.ui.book.toc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton

@Composable
internal fun TocHealthFilterStrip(
    issueCount: Int,
    issuesOnly: Boolean,
    palette: AppManagementPalette,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppChoiceChip(
            text = stringResource(R.string.toc_health_filter, issueCount),
            selected = issuesOnly,
            palette = palette.miuix,
            onClick = onToggle
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TocChapterIssueBadges(
    issues: List<TocIssue>,
    showChangeSource: Boolean,
    palette: AppManagementPalette,
    onChangeSource: () -> Unit
) {
    FlowRow(
        modifier = Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        issues.forEach { issue ->
            val (label, tone) = when (issue.type) {
                TocIssueType.MISSING_GAP -> stringResource(R.string.toc_issue_gap, issue.detail) to AppBadgeTone.Danger
                TocIssueType.DUPLICATE_TITLE -> stringResource(R.string.toc_issue_duplicate) to AppBadgeTone.Accent
                TocIssueType.SHORT_CACHED -> stringResource(R.string.toc_issue_short, issue.detail) to AppBadgeTone.Danger
            }
            AppStatusBadge(
                text = label,
                tone = tone,
                palette = palette.miuix
            )
        }
        if (showChangeSource) {
            LegadoMiuixActionButton(
                text = stringResource(R.string.change_origin),
                palette = palette.miuix,
                minWidth = 0.dp,
                onClick = onChangeSource
            )
        }
    }
}
