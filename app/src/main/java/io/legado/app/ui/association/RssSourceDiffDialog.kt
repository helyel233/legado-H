package io.legado.app.ui.association

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.RssSource
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

internal fun diffRssSource(local: RssSource, incoming: RssSource): List<SourceFieldChange> {
    val changes = mutableListOf<SourceFieldChange>()
    fun compareText(field: String, oldVal: String?, newVal: String?) {
        val a = oldVal?.takeIf { it.isNotBlank() }
        val b = newVal?.takeIf { it.isNotBlank() }
        if (a != b) changes.add(SourceFieldChange(field, a, b))
    }
    fun compareVal(field: String, oldVal: Any?, newVal: Any?) {
        if (oldVal != newVal) changes.add(SourceFieldChange(field, oldVal?.toString(), newVal?.toString()))
    }
    compareText("sourceName", local.sourceName, incoming.sourceName)
    compareText("sourceGroup", local.sourceGroup, incoming.sourceGroup)
    compareVal("enabled", local.enabled, incoming.enabled)
    compareText("sourceIcon", local.sourceIcon, incoming.sourceIcon)
    compareText("sourceComment", local.sourceComment, incoming.sourceComment)
    compareText("header", local.header, incoming.header)
    compareText("concurrentRate", local.concurrentRate, incoming.concurrentRate)
    compareVal("enabledCookieJar", local.enabledCookieJar, incoming.enabledCookieJar)
    compareText("loginUrl", local.loginUrl, incoming.loginUrl)
    compareText("loginUi", local.loginUi, incoming.loginUi)
    compareText("loginCheckJs", local.loginCheckJs, incoming.loginCheckJs)
    compareText("coverDecodeJs", local.coverDecodeJs, incoming.coverDecodeJs)
    compareText("sortUrl", local.sortUrl, incoming.sortUrl)
    compareVal("singleUrl", local.singleUrl, incoming.singleUrl)
    compareVal("articleStyle", local.articleStyle, incoming.articleStyle)
    compareText("searchUrl", local.searchUrl, incoming.searchUrl)
    compareText("ruleArticles", local.ruleArticles, incoming.ruleArticles)
    compareText("ruleNextPage", local.ruleNextPage, incoming.ruleNextPage)
    compareText("ruleTitle", local.ruleTitle, incoming.ruleTitle)
    compareText("rulePubDate", local.rulePubDate, incoming.rulePubDate)
    compareText("ruleDescription", local.ruleDescription, incoming.ruleDescription)
    compareText("ruleImage", local.ruleImage, incoming.ruleImage)
    compareText("ruleLink", local.ruleLink, incoming.ruleLink)
    compareText("ruleContent", local.ruleContent, incoming.ruleContent)
    compareText("contentWhitelist", local.contentWhitelist, incoming.contentWhitelist)
    compareText("contentBlacklist", local.contentBlacklist, incoming.contentBlacklist)
    compareText("shouldOverrideUrlLoading", local.shouldOverrideUrlLoading, incoming.shouldOverrideUrlLoading)
    compareText("style", local.style, incoming.style)
    compareVal("enableJs", local.enableJs, incoming.enableJs)
    compareVal("loadWithBaseUrl", local.loadWithBaseUrl, incoming.loadWithBaseUrl)
    compareText("injectJs", local.injectJs, incoming.injectJs)
    compareText("preloadJs", local.preloadJs, incoming.preloadJs)
    compareText("startHtml", local.startHtml, incoming.startHtml)
    compareText("startStyle", local.startStyle, incoming.startStyle)
    compareText("startJs", local.startJs, incoming.startJs)
    compareVal("type", local.type, incoming.type)
    compareVal("preload", local.preload, incoming.preload)
    compareVal("cacheFirst", local.cacheFirst, incoming.cacheFirst)
    return changes
}

internal fun mergeRssSourceKeepingLocalMeta(local: RssSource, incoming: RssSource): RssSource {
    return incoming.copy(
        sourceUrl = local.sourceUrl,
        sourceName = local.sourceName,
        sourceGroup = local.sourceGroup,
        enabled = local.enabled,
        customOrder = local.customOrder
    )
}

@Composable
internal fun RssSourceDiffDialog(
    local: RssSource,
    incoming: RssSource,
    diffs: List<SourceFieldChange>,
    onDismiss: () -> Unit,
    onApplyMerge: (RssSource) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    AppDialogFrame(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.source_diff_title),
        message = local.sourceName,
        size = AppDialogSize.Management,
        scrollContent = false,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.rss_source_diff_update_rules),
                    palette = palette,
                    cornerRadius = style.actionRadius,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onApplyMerge(mergeRssSourceKeepingLocalMeta(local, incoming)) }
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
                        itemsIndexed(diffs, key = { index, item -> "${item.fieldName}#$index" }) { _, change ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SourceFieldChangeRow(change = change, style = style)
                                HorizontalDivider(color = style.stroke.copy(alpha = 0.4f))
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
            Spacer(modifier = Modifier.width(8.dp))
            LegadoMiuixActionButton(
                text = stringResource(R.string.rss_source_diff_overwrite_all),
                palette = palette,
                primary = true,
                cornerRadius = style.actionRadius,
                onClick = {
                    onApplyMerge(incoming.copy(sourceUrl = local.sourceUrl, customOrder = local.customOrder))
                }
            )
        }
    )
}
