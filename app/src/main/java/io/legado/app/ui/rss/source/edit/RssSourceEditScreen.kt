package io.legado.app.ui.rss.source.edit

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

/** 表单字段定义：Tab 归属 + 标签 + 是否为开关行，顺序与原 XML 版一致。 */
private data class RssFieldSpec(
    val key: String,
    val labelRes: Int,
    val tab: Int,
    val checkBox: Boolean = false,
    val literalLabel: String? = null,
)

private const val TAB_BASE = 0
private const val TAB_START = 1
private const val TAB_LIST = 2
private const val TAB_WEB = 3

private val rssFieldSpecs = listOf(
    RssFieldSpec("sourceName", R.string.source_name, TAB_BASE),
    RssFieldSpec("sourceUrl", R.string.source_url, TAB_BASE),
    RssFieldSpec("sourceIcon", R.string.source_icon, TAB_BASE),
    RssFieldSpec("sourceGroup", R.string.source_group, TAB_BASE),
    RssFieldSpec("sourceComment", R.string.comment, TAB_BASE),
    RssFieldSpec("searchUrl", R.string.r_search_url, TAB_BASE),
    RssFieldSpec("sortUrl", R.string.sort_url, TAB_BASE),
    RssFieldSpec("loginUrl", R.string.login_url, TAB_BASE),
    RssFieldSpec("loginUi", R.string.login_ui, TAB_BASE),
    RssFieldSpec("loginCheckJs", R.string.login_check_js, TAB_BASE),
    RssFieldSpec("coverDecodeJs", R.string.cover_decode_js, TAB_BASE),
    RssFieldSpec("header", R.string.source_http_header, TAB_BASE),
    RssFieldSpec("variableComment", R.string.variable_comment, TAB_BASE),
    RssFieldSpec("concurrentRate", R.string.concurrent_rate, TAB_BASE),
    RssFieldSpec("jsLib", 0, TAB_BASE, literalLabel = "jsLib"),

    RssFieldSpec("startHtml", R.string.r_startHtml, TAB_START),
    RssFieldSpec("startStyle", R.string.r_startStyle, TAB_START),
    RssFieldSpec("startJs", R.string.r_startJs, TAB_START),
    RssFieldSpec("preloadJs", R.string.r_preloadJs, TAB_START),

    RssFieldSpec("ruleArticles", R.string.r_articles, TAB_LIST),
    RssFieldSpec("ruleNextPage", R.string.r_next, TAB_LIST),
    RssFieldSpec("ruleTitle", R.string.r_title, TAB_LIST),
    RssFieldSpec("rulePubDate", R.string.r_date, TAB_LIST),
    RssFieldSpec("ruleDescription", R.string.r_description, TAB_LIST),
    RssFieldSpec("ruleImage", R.string.r_image, TAB_LIST),
    RssFieldSpec("ruleLink", R.string.r_link, TAB_LIST),

    RssFieldSpec("enableJs", R.string.enable_js, TAB_WEB, checkBox = true),
    RssFieldSpec("loadWithBaseUrl", R.string.load_with_base_url, TAB_WEB, checkBox = true),
    RssFieldSpec("showWebLog", R.string.load_with_web_log, TAB_WEB, checkBox = true),
    RssFieldSpec("cacheFirst", R.string.cache_first, TAB_WEB, checkBox = true),
    RssFieldSpec("ruleContent", R.string.r_content, TAB_WEB),
    RssFieldSpec("style", R.string.r_style, TAB_WEB),
    RssFieldSpec("injectJs", R.string.r_inject_js, TAB_WEB),
    RssFieldSpec("contentWhitelist", R.string.c_whitelist, TAB_WEB),
    RssFieldSpec("contentBlacklist", R.string.c_blacklist, TAB_WEB),
    RssFieldSpec(
        "shouldOverrideUrlLoading",
        R.string.ui_main_url_redirect_interception_js_return,
        TAB_WEB
    ),
)

/** 菜单动作 id，与 `menu/source_edit.xml` 的 item 一一对应。 */
internal object RssEditAction {
    const val SAVE = "save"
    const val FULL_EDIT = "fullscreen_edit"
    const val DEBUG = "debug_source"
    const val LOGIN = "login"
    const val SET_VARIABLE = "set_source_variable"
    const val CLEAR_COOKIE = "clear_cookie"
    const val AUTO_COMPLETE = "auto_complete"
    const val COPY = "copy_source"
    const val QR_IMPORT = "qr_code_camera"
    const val PASTE = "paste_source"
    const val SHARE_STR = "share_str"
    const val SHARE_QR = "share_qr"
    const val LOG = "log"
    const val HELP = "help"
}

@Composable
internal fun RssSourceEditScreen(
    state: RssSourceEditState,
    assists: List<KeyboardAssist>,
    autoComplete: Boolean,
    loginVisible: Boolean,
    typeLabel: String,
    articleStyleLabel: String,
    showKeyboardToolBar: Boolean,
    onStateChange: (RssSourceEditState) -> Unit,
    onFullEdit: (String) -> Unit,
    onPickType: () -> Unit,
    onPickArticleStyle: () -> Unit,
    onMenuAction: (String) -> Unit,
    onShowHelpMenu: () -> Unit,
    onBack: () -> Unit,
) {
    val tabs = listOf(
        stringResource(R.string.source_tab_base),
        stringResource(R.string.source_tab_start),
        stringResource(R.string.source_tab_list),
        "WEB_VIEW"
    )
    val saveLabel = stringResource(R.string.action_save)
    val moreLabels = rememberActionLabels(loginVisible, autoComplete)
    val visibleSpecs = rssFieldSpecs.filter { it.tab == state.selectedTab }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        AppComposeTopBar(
            title = stringResource(R.string.rss_source_edit),
            onBack = onBack,
            actions = listOf(
                AppManagementAction(
                    text = saveLabel,
                    showText = true,
                    onClick = { onMenuAction(RssEditAction.SAVE) }
                ),
                AppManagementAction(
                    text = stringResource(R.string.more_menu),
                    iconRes = R.drawable.ic_more_vert,
                    menuActions = { moreLabels.map { it.toAction(onMenuAction) } }
                )
            )
        )
        val listState = rememberLazyListState()
        val coroutineScope = rememberCoroutineScope()
        var jumpJob by remember { mutableStateOf<Job?>(null) }
        val focusRequesters = remember {
            rssFieldSpecs.filterNot { it.checkBox }.associate { it.key to FocusRequester() }
        }
        var selectedJumpId by remember(state.selectedTab) { mutableStateOf<String?>(null) }
        val quickJumpItems = visibleSpecs.map { spec ->
            QuickJumpFieldItem(
                id = spec.key,
                label = spec.literalLabel ?: stringResource(spec.labelRes),
                hasValue = if (spec.checkBox) {
                    state.checkBoxValue(spec.key)
                } else {
                    state.fields[spec.key]?.text?.isNotBlank() == true
                }
            )
        }
        val activeJumpId = state.focusedFieldKey
            ?.takeIf { key -> quickJumpItems.any { it.id == key } }
            ?: selectedJumpId
        LaunchedEffect(state.selectedTab) {
            listState.scrollToItem(0)
        }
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
                if (focusRequesters[fieldId] == null && state.focusedFieldKey != null) {
                    onStateChange(state.focus(null))
                }
                val targetIndex = resolveQuickJumpListIndex(
                    items = quickJumpItems,
                    targetId = fieldId,
                    headerItemCount = if (state.selectedTab == TAB_BASE) 1 else 0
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
            if (state.selectedTab == TAB_BASE) {
                item(key = "__base_switches") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppRuleSwitchRow(
                            text = stringResource(R.string.is_enable),
                            checked = state.enabled,
                            onCheckedChange = { onStateChange(state.copy(enabled = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.single_url),
                            checked = state.singleUrl,
                            onCheckedChange = { onStateChange(state.copy(singleUrl = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.auto_save_cookie),
                            checked = state.enabledCookieJar,
                            onCheckedChange = { onStateChange(state.copy(enabledCookieJar = it)) }
                        )
                        AppRuleSwitchRow(
                            text = stringResource(R.string.enable_preload),
                            checked = state.preload,
                            onCheckedChange = { onStateChange(state.copy(preload = it)) }
                        )
                        DropRow(
                            label = stringResource(R.string.book_type),
                            value = typeLabel,
                            onClick = onPickType
                        )
                        DropRow(
                            label = stringResource(R.string.layout_type),
                            value = articleStyleLabel,
                            onClick = onPickArticleStyle
                        )
                    }
                }
            }
            items(visibleSpecs, key = { it.key }) { spec ->
                val label = spec.literalLabel ?: stringResource(spec.labelRes)
                if (spec.checkBox) {
                    AppRuleSwitchRow(
                        text = label,
                        checked = state.checkBoxValue(spec.key),
                        onCheckedChange = { onStateChange(state.withCheckBox(spec.key, it)) }
                    )
                } else {
                    AppRuleTextField(
                        value = state.fields[spec.key] ?: androidx.compose.ui.text.input.TextFieldValue(""),
                        onValueChange = { onStateChange(state.updateField(spec.key, it)) },
                        label = label,
                        focusRequester = focusRequesters[spec.key],
                        onFocused = { onStateChange(state.focus(spec.key)) },
                        onOpenEditor = { onFullEdit(spec.key) }
                    )
                }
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
private fun rememberActionLabels(loginVisible: Boolean, autoComplete: Boolean): List<ActionLabel> {
    val actions = mutableListOf(
        ActionLabel(RssEditAction.FULL_EDIT, stringResource(R.string.edit_content)),
        ActionLabel(RssEditAction.DEBUG, stringResource(R.string.debug_source)),
    )
    // 与原 onMenuOpened 一致：没有 loginUrl 时不显示登录项
    if (loginVisible) {
        actions += ActionLabel(RssEditAction.LOGIN, stringResource(R.string.login))
    }
    actions += listOf(
        ActionLabel(RssEditAction.SET_VARIABLE, stringResource(R.string.set_source_variable)),
        ActionLabel(RssEditAction.CLEAR_COOKIE, stringResource(R.string.cookie)),
        ActionLabel(
            RssEditAction.AUTO_COMPLETE,
            stringResource(R.string.auto_complete),
            checked = autoComplete
        ),
        ActionLabel(RssEditAction.COPY, stringResource(R.string.copy_source)),
        ActionLabel(RssEditAction.QR_IMPORT, stringResource(R.string.import_by_qr_code)),
        ActionLabel(RssEditAction.PASTE, stringResource(R.string.paste_source)),
        ActionLabel(RssEditAction.SHARE_STR, stringResource(R.string.str_share)),
        ActionLabel(RssEditAction.SHARE_QR, stringResource(R.string.qr_share)),
        ActionLabel(RssEditAction.LOG, stringResource(R.string.log)),
        ActionLabel(RssEditAction.HELP, stringResource(R.string.help)),
    )
    return actions
}

private data class ActionLabel(val id: String, val text: String, val checked: Boolean = false) {
    fun toAction(onMenuAction: (String) -> Unit) =
        AppManagementMenuAction(text = text, checked = checked) { onMenuAction(id) }
}

@Composable
private fun DropRow(label: String, value: String, onClick: () -> Unit) {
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
