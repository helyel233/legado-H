package io.legado.app.ui.book.source.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.source.DebugStage
import io.legado.app.help.source.SourceFailureReason
import io.legado.app.help.source.StageDiagnostic
import io.legado.app.help.source.StageStatus
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

/**
 * 书源调试页（与 [io.legado.app.ui.rss.source.debug.RssSourceDebugScreen] 对齐）。
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun BookSourceDebugScreen(
    logs: List<String>,
    stageDiagnostics: List<StageDiagnostic>,
    query: String,
    helpVisible: Boolean,
    isLoading: Boolean,
    checkKeyWordChipText: String,
    exploreChipText: String,
    onQueryChange: (String) -> Unit,
    onFocusSearch: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    onStageClick: (StageDiagnostic) -> Unit,
    onLongClickExploreChip: () -> Unit,
    onPrefixAutoComplete: (String) -> Unit,
    onScanQr: () -> Unit,
    onShowSearchSrc: () -> Unit,
    onShowBookSrc: () -> Unit,
    onShowTocSrc: () -> Unit,
    onShowContentSrc: () -> Unit,
    onRefreshExplore: () -> Unit,
    onShowHelp: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = rememberAppManagementPalette()
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
    }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LaunchedEffect(helpVisible) { if (!helpVisible) focusManager.clearFocus() }

    val defaultMyLabel = stringResource(R.string.my)
    val searchSrcLabel = stringResource(R.string.search_src)
    val bookSrcLabel = stringResource(R.string.boo_src)
    val tocSrcLabel = stringResource(R.string.toc_src)
    val contentSrcLabel = stringResource(R.string.content_src)
    val refreshExploreLabel = stringResource(R.string.refresh_explore)
    val helpLabel = stringResource(R.string.help)

    val submit: (String) -> Unit = { key ->
        focusManager.clearFocus()
        onSubmitQuery(key)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AppComposeTopBar(
            title = stringResource(R.string.debug_source),
            onBack = onBack,
            actions = listOf(
                AppManagementAction(
                    text = stringResource(R.string.scan_qr_code),
                    iconRes = R.drawable.ic_scan,
                    onClick = onScanQr
                ),
                AppManagementAction(
                    text = stringResource(R.string.more_menu),
                    iconRes = R.drawable.ic_more_vert,
                    menuActions = {
                        listOf(
                            AppManagementMenuAction(searchSrcLabel, onClick = onShowSearchSrc),
                            AppManagementMenuAction(bookSrcLabel, onClick = onShowBookSrc),
                            AppManagementMenuAction(tocSrcLabel, onClick = onShowTocSrc),
                            AppManagementMenuAction(contentSrcLabel, onClick = onShowContentSrc),
                            AppManagementMenuAction(refreshExploreLabel, onClick = onRefreshExplore),
                            AppManagementMenuAction(helpLabel, onClick = onShowHelp),
                        )
                    }
                )
            )
        )
        AppSearchField(
            query = query,
            onQueryChange = onQueryChange,
            hint = stringResource(R.string.search_book_key),
            palette = palette,
            onSearch = { submit(query.ifBlank { defaultMyLabel }) },
            focusRequester = focusRequester,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .onFocusChanged { if (it.hasFocus) onFocusSearch() }
        )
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
            BookDebugHelpPanel(
                palette = palette,
                checkKeyWordChipText = checkKeyWordChipText,
                exploreChipText = exploreChipText,
                currentQuery = query,
                onSubmitQuery = submit,
                onLongClickExploreChip = onLongClickExploreChip,
                onPrefixAutoComplete = onPrefixAutoComplete
            )
        }
        if (stageDiagnostics.any { it.status != StageStatus.PENDING }) {
            BookSourceStageBar(
                stages = stageDiagnostics,
                palette = palette,
                onStageClick = onStageClick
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookSourceStageBar(
    stages: List<StageDiagnostic>,
    palette: AppManagementPalette,
    onStageClick: (StageDiagnostic) -> Unit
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
                    DebugStage.SEARCH -> stringResource(R.string.debug_stage_search)
                    DebugStage.BOOK_INFO -> stringResource(R.string.debug_stage_info)
                    DebugStage.TOC -> stringResource(R.string.debug_stage_toc)
                    DebugStage.CONTENT -> stringResource(R.string.debug_stage_content)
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
                    palette = palette.miuix,
                    modifier = if (diag.status == StageStatus.FAILED) {
                        Modifier.clickable { onStageClick(diag) }
                    } else {
                        Modifier
                    }
                )
            }
        }
    }
}

@Composable
private fun BookDebugHelpPanel(
    palette: AppManagementPalette,
    checkKeyWordChipText: String,
    exploreChipText: String,
    currentQuery: String,
    onSubmitQuery: (String) -> Unit,
    onLongClickExploreChip: () -> Unit,
    onPrefixAutoComplete: (String) -> Unit,
) {
    val rowColor = Color(palette.settings.row)
    val textColor = palette.settings.primaryText
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .background(rowColor)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "调试搜索>>输入关键字，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            BookDebugChip(
                text = checkKeyWordChipText,
                palette = palette,
                onClick = { onSubmitQuery(checkKeyWordChipText) }
            )
            BookDebugChip(
                text = "系统",
                palette = palette,
                onClick = { onSubmitQuery("系统") }
            )
        }
        Text(
            text = "调试发现>>输入发现URL，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            BookDebugChip(
                text = exploreChipText.ifBlank { "系统::http://xxx" },
                palette = palette,
                onClick = {
                    if (exploreChipText.isNotBlank() && !exploreChipText.startsWith("ERROR:")) {
                        onSubmitQuery(exploreChipText)
                    }
                },
                onLongClick = onLongClickExploreChip
            )
        }
        Text(
            text = "调试详情页>>输入详情页URL，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            BookDebugChip(
                text = currentQuery.ifBlank { "https://m.qidian.com/book/1015609210" },
                palette = palette,
                onClick = { if (currentQuery.isNotBlank()) onSubmitQuery(currentQuery) }
            )
        }
        Text(
            text = "调试目录页>>输入目录页URL，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            BookDebugChip(
                text = "++https://www.zhaishuyuan.com/read/30394",
                palette = palette,
                onClick = { onPrefixAutoComplete("++") }
            )
        }
        Text(
            text = "调试正文页>>输入正文页URL，如：",
            color = textColor,
            style = MaterialTheme.typography.labelMedium
        )
        Row {
            BookDebugChip(
                text = "--https://www.zhaishuyuan.com/chapter/30394/20940996",
                palette = palette,
                onClick = { onPrefixAutoComplete("--") }
            )
        }
    }
}

@Composable
private fun BookDebugChip(
    text: String,
    palette: AppManagementPalette,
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
