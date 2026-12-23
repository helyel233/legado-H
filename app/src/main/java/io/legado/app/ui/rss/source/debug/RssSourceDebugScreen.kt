package io.legado.app.ui.rss.source.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.source.RssDebugStage
import io.legado.app.help.source.RssStageDiagnostic
import io.legado.app.help.source.SourceFailureReason
import io.legado.app.help.source.StageStatus
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

/**
 * 订阅源调试页。
 *
 * 交互与原 XML 版一致：搜索框回车才提交调试（输入过程中不动）；提交或失焦时收起辅助面板；
 * 日志可长按复制；分类芯片长按切换分类并立即调试，首项为 `ERROR:` 时不允许点击。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun RssSourceDebugScreen(
    logs: List<String>,
    stages: List<RssStageDiagnostic>,
    query: String,
    helpVisible: Boolean,
    isLoading: Boolean,
    sortChipText: String,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onLongClickSortChip: () -> Unit,
    onShowListSrc: () -> Unit,
    onShowContentSrc: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = rememberAppManagementPalette()
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    // 新日志到达时贴底，等价于原 RecyclerView 的 smoothScrollToPosition(最后一条)
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
    }
    // 首次进入自动聚焦，等价于原 searchView.onActionViewExpanded()
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    // menuActions 不是 @Composable 上下文，菜单文案需提前解析
    val listSrcLabel = stringResource(R.string.list_src)
    val contentSrcLabel = stringResource(R.string.content_src)
    val myLabel = stringResource(R.string.my)
    Column(modifier = Modifier.fillMaxSize()) {
        AppComposeTopBar(
            title = stringResource(R.string.debug_source),
            onBack = onBack,
            actions = listOf(
                AppManagementAction(
                    text = stringResource(R.string.more_menu),
                    iconRes = R.drawable.ic_more_vert,
                    menuActions = {
                        listOf(
                            AppManagementMenuAction(
                                text = listSrcLabel,
                                onClick = onShowListSrc
                            ),
                            AppManagementMenuAction(
                                text = contentSrcLabel,
                                onClick = onShowContentSrc
                            )
                        )
                    }
                )
            )
        )
        AppSearchField(
            query = query,
            onQueryChange = onQueryChange,
            hint = stringResource(R.string.search),
            palette = palette,
            onSearch = { onSubmitQuery(query) },
            focusRequester = focusRequester,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        if (!helpVisible && stages.isNotEmpty()) {
            RssDebugStageBar(stages = stages, palette = palette)
        }
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                io.legado.app.ui.widget.compose.ListLoadingIndicator(
                    accentColor = palette.settings.accent,
                    size = io.legado.app.ui.widget.compose.AppLoadingSize.Small
                )
            }
        }
        if (helpVisible) {
            DebugHelpPanel(
                palette = palette,
                myLabel = myLabel,
                sortChipText = sortChipText,
                contentChipText = query,
                onSubmitQuery = onSubmitQuery,
                onLongClickSortChip = onLongClickSortChip
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            itemsIndexed(logs, key = { index, _ -> index }) { _, line ->
                SelectionContainer {
                    Text(
                        text = line,
                        color = palette.settings.primaryText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RssDebugStageBar(
    stages: List<RssStageDiagnostic>,
    palette: io.legado.app.ui.widget.compose.AppManagementPalette
) {
    LegadoMiuixCard(
        color = Color(palette.settings.row),
        contentColor = palette.settings.primaryText,
        cornerRadius = palette.miuix.panelRadius ?: 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            stages.forEach { diag ->
                val stageName = when (diag.stage) {
                    RssDebugStage.LIST_REQUEST -> stringResource(R.string.rss_debug_stage_request)
                    RssDebugStage.ARTICLE_PARSE -> stringResource(R.string.rss_debug_stage_parse)
                    RssDebugStage.CONTENT_PARSE -> stringResource(R.string.debug_stage_content)
                }
                val detail = when (diag.status) {
                    StageStatus.PENDING -> stringResource(R.string.debug_stage_pending)
                    StageStatus.RUNNING -> stringResource(R.string.debug_stage_running)
                    StageStatus.SKIPPED -> stringResource(R.string.debug_stage_skipped)
                    StageStatus.SUCCESS -> diag.elapsedMs?.let { "${it}ms" } ?: stringResource(R.string.debug_stage_ok)
                    StageStatus.FAILED -> {
                        val reasonText = when (diag.reason) {
                            SourceFailureReason.TIMEOUT -> stringResource(R.string.debug_reason_timeout)
                            SourceFailureReason.HTTP_BLOCKED -> stringResource(R.string.debug_reason_blocked)
                            SourceFailureReason.EMPTY_RESULT -> stringResource(R.string.debug_reason_empty)
                            SourceFailureReason.JS_ERROR -> stringResource(R.string.debug_reason_js)
                            SourceFailureReason.NETWORK_ERROR -> stringResource(R.string.debug_reason_network)
                            SourceFailureReason.NONE -> stringResource(R.string.debug_stage_failed)
                        }
                        val ms = diag.elapsedMs?.let { " ${it}ms" }.orEmpty()
                        "$reasonText$ms"
                    }
                }
                val tone = when (diag.status) {
                    StageStatus.SUCCESS -> AppBadgeTone.Accent
                    StageStatus.FAILED -> AppBadgeTone.Danger
                    else -> AppBadgeTone.Neutral
                }
                AppStatusBadge(
                    text = "$stageName: $detail",
                    tone = tone,
                    palette = palette.miuix
                )
            }
        }
    }
}

@Composable
private fun DebugHelpPanel(
    palette: io.legado.app.ui.widget.compose.AppManagementPalette,
    myLabel: String,
    sortChipText: String,
    contentChipText: String,
    onSubmitQuery: (String) -> Unit,
    onLongClickSortChip: () -> Unit,
) {
    val rowColor = Color(palette.settings.row)
    val textColor = palette.settings.primaryText
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowColor)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "调试搜索>>输入关键字，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            DebugChip(
                text = myLabel,
                palette = palette,
                onClick = { onSubmitQuery(myLabel) }
            )
            DebugChip(
                text = "系统",
                palette = palette,
                onClick = { onSubmitQuery("系统") }
            )
        }
        Text(
            text = "调试分类>>输入分类URL，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            DebugChip(
                text = sortChipText.ifBlank { "系统::http://xxx" },
                palette = palette,
                // 首项为 ERROR: 时不触发调试（与原 XML 版一致），未加载完成前空串也不触发，长按仍可切换分类
                onClick = {
                    if (sortChipText.isNotBlank() && !sortChipText.startsWith("ERROR:")) {
                        onSubmitQuery(sortChipText)
                    }
                },
                onLongClick = onLongClickSortChip
            )
        }
        Text(
            text = "调试内容页>>输入内容页URL，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            DebugChip(
                text = contentChipText.ifBlank { "https://m.qidian.com/book/1015609210" },
                palette = palette,
                onClick = { if (contentChipText.isNotBlank()) onSubmitQuery(contentChipText) }
            )
        }
    }
}

@Composable
private fun DebugChip(
    text: String,
    palette: io.legado.app.ui.widget.compose.AppManagementPalette,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(palette.miuix.actionRadius ?: 12.dp)
    Text(
        text = text,
        color = palette.settings.primaryText,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(3.dp)
            .clip(shape)
            .background(palette.settings.page, shape)
            .border(
                io.legado.app.ui.widget.compose.AppStrokeTokens.current(
                    io.legado.app.ui.widget.compose.AppStrokeTokens.Standard
                ),
                palette.settings.divider,
                shape
            )
            .combinedClickable(onLongClick = onLongClick) { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}
