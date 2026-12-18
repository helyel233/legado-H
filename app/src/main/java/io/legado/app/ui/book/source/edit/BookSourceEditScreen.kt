package io.legado.app.ui.book.source.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.KeyboardAssist
import io.legado.app.ui.widget.compose.AppComposeTopBar
import io.legado.app.ui.widget.compose.AppFieldQuickJumpBar
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppRuleSwitchRow
import io.legado.app.ui.widget.compose.AppRuleTabRow
import io.legado.app.ui.widget.compose.AppRuleTextField
import io.legado.app.ui.widget.compose.ComposeKeyboardToolBar
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.QuickJumpFieldItem
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.resolveQuickJumpListIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class JumpFieldRequest(
    val nonce: Long,
    val tabIndex: Int,
    val fieldId: String,
)

/** 菜单动作 id，与原 `menu/source_edit.xml` 一一对应。 */
internal object BookSourceEditAction {
    const val SAVE = "save"
    const val FULL_EDIT = "fullscreen_edit"
    const val DEBUG = "debug_source"
    const val LOGIN = "login"
    const val SEARCH = "search"
    const val SOURCE_API = "source_api"
    const val CLEAR_COOKIE = "clear_cookie"
    const val AUTO_COMPLETE = "auto_complete"
    const val COPY = "copy_source"
    const val PASTE = "paste_source"
    const val SET_VARIABLE = "set_source_variable"
    const val QR_IMPORT = "qr_code_camera"
    const val SHARE_QR = "share_qr"
    const val SHARE_STR = "share_str"
    const val LOG = "log"
    const val HELP = "help"
}

@Composable
internal fun BookSourceEditScreen(
    state: BookSourceEditState,
    assists: List<KeyboardAssist>,
    autoComplete: Boolean,
    loginVisible: Boolean,
    bookTypeLabel: String,
    fieldMaxLines: Int,
    showKeyboardToolBar: Boolean,
    jumpRequest: JumpFieldRequest?,
    onJumpHandled: () -> Unit,
    onStateChange: (BookSourceEditState) -> Unit,
    onFullEdit: (String) -> Unit,
    onPickBookType: () -> Unit,
    onMenuAction: (String) -> Unit,
    onShowHelpMenu: () -> Unit,
    onBack: () -> Unit,
) {
    val tabs = listOf(
        stringResource(R.string.source_tab_base),
        stringResource(R.string.source_tab_search),
        stringResource(R.string.source_tab_find),
        stringResource(R.string.source_tab_info),
        stringResource(R.string.source_tab_toc),
        stringResource(R.string.source_tab_content),
    )
    val saveLabel = stringResource(R.string.action_save)
    val moreLabels = rememberBookSourceActionLabels(loginVisible, autoComplete)
    val visibleSpecs = remember(state.selectedTab) {
        bookSourceFieldSpecs.filter { it.tab == state.selectedTab }
    }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var jumpJob by remember { mutableStateOf<Job?>(null) }
    val focusRequesters = remember {
        bookSourceFieldSpecs.associate { it.id to FocusRequester() }
    }
    var selectedJumpId by remember(state.selectedTab) { mutableStateOf<String?>(null) }
    val quickJumpItems = visibleSpecs.map { spec ->
        QuickJumpFieldItem(
            id = spec.id,
            label = spec.literalLabel ?: stringResource(spec.labelRes),
            hasValue = state.fields[spec.id]?.text?.isNotBlank() == true
        )
    }
    val activeJumpId = state.focusedFieldKey
        ?.takeIf { key -> quickJumpItems.any { it.id == key } }
        ?: selectedJumpId

    LaunchedEffect(state.selectedTab) {
        if (jumpRequest == null) {
            listState.scrollToItem(0)
        }
    }
    LaunchedEffect(jumpRequest) {
        val request = jumpRequest ?: return@LaunchedEffect
        val tabSpecs = bookSourceFieldSpecs.filter { it.tab == request.tabIndex }
        val specIndex = tabSpecs.indexOfFirst { it.id == request.fieldId }
        if (specIndex >= 0) {
            selectedJumpId = request.fieldId
            val listIndex = specIndex + if (request.tabIndex == BookSourceEditState.TAB_BASE) 1 else 0
            listState.scrollToItem(listIndex)
            withFrameNanos {}
            runCatching { focusRequesters[request.fieldId]?.requestFocus() }
        }
        onJumpHandled()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        AppComposeTopBar(
            title = stringResource(R.string.edit_book_source),
            onBack = onBack,
            actions = listOf(
                AppManagementAction(
                    text = stringResource(R.string.debug_source),
                    iconRes = R.drawable.ic_bug_report,
                    onClick = { onMenuAction(BookSourceEditAction.DEBUG) }
                ),
                AppManagementAction(
                    text = saveLabel,
                    showText = true,
                    onClick = { onMenuAction(BookSourceEditAction.SAVE) }
                ),
                AppManagementAction(
                    text = stringResource(R.string.more_menu),
                    iconRes = R.drawable.ic_more_vert,
                    menuActions = { moreLabels.map { it.toAction(onMenuAction) } }
                )
            )
        )
        AppRuleTabRow(
            tabs = tabs,
            selectedIndex = state.selectedTab,
            onSelected = { onStateChange(state.selectTab(it)) },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        AppFieldQuickJumpBar(
            items = quickJumpItems,
            activeId = activeJumpId,
            onSelect = { fieldId ->
                selectedJumpId = fieldId
                val targetIndex = resolveQuickJumpListIndex(
                    items = quickJumpItems,
                    targetId = fieldId,
                    headerItemCount = if (state.selectedTab == BookSourceEditState.TAB_BASE) 1 else 0
                )
                if (targetIndex >= 0) {
                    jumpJob?.cancel()
                    jumpJob = coroutineScope.launch {
                        listState.animateScrollToItem(targetIndex)
                        withFrameNanos {}
                        runCatching { focusRequesters[fieldId]?.requestFocus() }
                    }
                }
            },
            modifier = Modifier.padding(bottom = 4.dp)
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (showKeyboardToolBar) Modifier else Modifier.navigationBarsPadding()),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.selectedTab == BookSourceEditState.TAB_BASE) {
                item(key = "__base_switches") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BookSourceTypeRow(
                            label = stringResource(R.string.book_type),
                            value = bookTypeLabel,
                            onClick = onPickBookType
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.is_enable),
                            checked = state.enabled,
                            onCheckedChange = { onStateChange(state.copy(enabled = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.discovery),
                            checked = state.enabledExplore,
                            onCheckedChange = { onStateChange(state.copy(enabledExplore = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.auto_save_cookie),
                            checked = state.enabledCookieJar,
                            onCheckedChange = { onStateChange(state.copy(enabledCookieJar = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.is_event_listener),
                            checked = state.eventListener,
                            onCheckedChange = { onStateChange(state.copy(eventListener = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.custom_button),
                            checked = state.customButton,
                            onCheckedChange = { onStateChange(state.copy(customButton = it)) }
                        )
                    }
                }
            }
            items(visibleSpecs, key = { it.id }) { spec ->
                val label = spec.literalLabel ?: stringResource(spec.labelRes)
                AppRuleTextField(
                    value = state.fields[spec.id] ?: TextFieldValue(""),
                    onValueChange = { onStateChange(state.updateField(spec.id, it)) },
                    label = label,
                    maxLines = fieldMaxLines.coerceAtLeast(1),
                    focusRequester = focusRequesters[spec.id],
                    onFocused = { onStateChange(state.focus(spec.id)) },
                    onOpenEditor = { onFullEdit(spec.id) }
                )
            }
        }
        if (showKeyboardToolBar) {
            ComposeKeyboardToolBar(
                assists = assists,
                canUndo = state.canUndoFocused(),
                canRedo = state.canRedoFocused(),
                onUndo = { onStateChange(state.undoFocused()) },
                onRedo = { onStateChange(state.redoFocused()) },
                onInsertText = { text ->
                    val key = state.focusedFieldKey
                    if (key != null) onStateChange(state.insertTextAtFocus(key, text))
                },
                onShowHelpActions = onShowHelpMenu
            )
        }
    }
}

@Composable
private fun rememberBookSourceActionLabels(
    loginVisible: Boolean,
    autoComplete: Boolean,
): List<BookSourceActionLabel> {
    val actions = mutableListOf(
        BookSourceActionLabel(
            BookSourceEditAction.FULL_EDIT,
            stringResource(R.string.edit_content)
        ),
    )
    if (loginVisible) {
        actions += BookSourceActionLabel(
            BookSourceEditAction.LOGIN,
            stringResource(R.string.login)
        )
    }
    actions += listOf(
        BookSourceActionLabel(BookSourceEditAction.SEARCH, stringResource(R.string.search)),
        BookSourceActionLabel(
            BookSourceEditAction.SOURCE_API,
            stringResource(R.string.source_api_usage)
        ),
        BookSourceActionLabel(BookSourceEditAction.CLEAR_COOKIE, stringResource(R.string.cookie)),
        BookSourceActionLabel(
            BookSourceEditAction.AUTO_COMPLETE,
            stringResource(R.string.auto_complete),
            checked = autoComplete
        ),
        BookSourceActionLabel(BookSourceEditAction.COPY, stringResource(R.string.copy_source)),
        BookSourceActionLabel(BookSourceEditAction.PASTE, stringResource(R.string.paste_source)),
        BookSourceActionLabel(
            BookSourceEditAction.SET_VARIABLE,
            stringResource(R.string.set_source_variable)
        ),
        BookSourceActionLabel(
            BookSourceEditAction.QR_IMPORT,
            stringResource(R.string.import_by_qr_code)
        ),
        BookSourceActionLabel(BookSourceEditAction.SHARE_QR, stringResource(R.string.qr_share)),
        BookSourceActionLabel(BookSourceEditAction.SHARE_STR, stringResource(R.string.str_share)),
        BookSourceActionLabel(BookSourceEditAction.LOG, stringResource(R.string.log)),
        BookSourceActionLabel(BookSourceEditAction.HELP, stringResource(R.string.help)),
    )
    return actions
}

private data class BookSourceActionLabel(
    val id: String,
    val text: String,
    val checked: Boolean = false,
) {
    fun toAction(onMenuAction: (String) -> Unit) =
        AppManagementMenuAction(text = text, checked = checked) { onMenuAction(id) }
}

@Composable
private fun BookSourceTypeRow(label: String, value: String, onClick: () -> Unit) {
    val style = rememberAppDialogStyle()
    LegadoMiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        cornerRadius = style.actionRadius,
        insidePadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = label,
                color = style.primaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$value ›",
                color = style.secondaryText,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
