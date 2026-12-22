package io.legado.app.ui.replace

import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.help.DirectLinkUpload
import io.legado.app.help.replace.ReplaceRuleHealthItem
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppLoadingSize
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.ListLoadingIndicator
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.ui.association.ImportReplaceRuleDialog
import io.legado.app.ui.association.showShibbolethDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.replace.edit.ReplaceEditActivity
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.replaceByIndex
import io.legado.app.ui.widget.compose.replaceFirst
import io.legado.app.ui.widget.compose.replaceMatching
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.ACache
import io.legado.app.utils.GSON
import io.legado.app.utils.ShibbolethCodec
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.launch
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.splitNotBlank
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 替换规则管理
 */
class ReplaceRuleActivity : VMBaseActivity<ViewBinding, ReplaceRuleViewModel>() {
    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<ReplaceRuleViewModel>()
    private val importRecordKey = "replaceRuleRecordKey"
    private val rulesState = mutableStateListOf<ReplaceRule>()
    private val selectedIds = mutableStateOf<Set<Long>>(emptySet())
    private val searchQueryState = mutableStateOf("")
    private val auditDialogVisible = mutableStateOf(false)
    private val auditLoading = mutableStateOf(false)
    private val auditItems = mutableStateOf<List<ReplaceRuleHealthItem>>(emptyList())
    private var groups = arrayListOf<String>()
    private var replaceRuleFlowJob: Job? = null
    private var dataInit = false
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportReplaceRuleDialog(it))
    }
    private val editActivity =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) {
                setResult(RESULT_OK)
            }
        }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportReplaceRuleDialog(uri.toString()))
        }
    }
    private val exportResult = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            val url = uri.toString()
            showComposeConfirmDialog(
                title = getString(R.string.export_success),
                message = buildString {
                    if (url.isAbsUrl()) {
                        append(DirectLinkUpload.getSummary())
                        append("\n")
                    }
                    append(url)
                },
                positiveText = getString(R.string.copy_text),
                negativeText = getString(R.string.cancel),
                neutralText = getString(R.string.shibboleth)
                    .takeIf { ShibbolethCodec.canEncodeUrl(url) },
                onPositive = { sendToClip(url) },
                onNeutral = { showShibbolethDialog(url, ShibbolethCodec.REPLACE_RULE) }
            )
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        observeReplaceRuleData()
        observeGroupData()
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            AppManagementScaffold(
                title = getString(R.string.replace_purify),
                selectedCount = selectedIds.value.size,
                totalCount = rulesState.size,
                searchQuery = searchQueryState.value,
                searchHint = getString(R.string.replace_purify_search),
                onSearchChange = ::updateSearchQuery,
                topActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.menu_action_group),
                        iconRes = R.drawable.ic_groups,
                        onClick = ::showFilterMenu
                    ),
                    AppManagementAction(
                        text = getString(R.string.add_replace_rule),
                        iconRes = R.drawable.ic_add,
                        onClick = {
                            editActivity.launch(
                                ReplaceEditActivity.startIntent(this@ReplaceRuleActivity)
                            )
                        }
                    ),
                    AppManagementAction(
                        text = getString(R.string.more_menu),
                        iconRes = R.drawable.ic_more_vert,
                        menuActions = ::pageMenuActions
                    )
                ),
                bottomActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.enable_selection),
                        onClick = ::enableSelected
                    ),
                    AppManagementAction(
                        text = getString(R.string.disable_selection),
                        onClick = ::disableSelected
                    ),
                    AppManagementAction(
                        text = getString(R.string.selection_to_top),
                        onClick = { viewModel.topSelect(getSelectedRules()) }
                    ),
                    AppManagementAction(
                        text = getString(R.string.selection_to_bottom),
                        onClick = { viewModel.bottomSelect(getSelectedRules()) }
                    ),
                    AppManagementAction(
                        text = getString(R.string.export_selection),
                        onClick = ::exportSelected
                    ),
                    AppManagementAction(
                        text = getString(R.string.delete),
                        danger = true,
                        onClick = ::onClickSelectBarMainAction
                    )
                ),
                onBack = { finish() },
                onSelectAll = { selectAll(true) },
                onInvertSelection = { revertSelection() }
            ) {
                ReplaceRuleScreen(
                    rules = rulesState,
                    selected = selectedIds.value,
                    isSelectMode = selectedIds.value.isNotEmpty(),
                    reorderEnabled = searchQueryState.value.isBlank(),
                    onReorder = { reordered ->
                        setResult(RESULT_OK)
                        viewModel.upOrder(reordered)
                    },
                    onSelectToggle = ::onSelectToggle,
                    onToggleEnabled = ::onToggleEnabled,
                    onEdit = ::edit,
                    ruleMenuActions = ::ruleMenuActions
                )
            }
            if (auditDialogVisible.value) {
                val style = rememberAppDialogStyle()
                val miuixPalette = style.toMiuixPalette()
                val items = auditItems.value
                val abnormalIds = items.filter { it.isSlow || it.timedOut || it.error != null }
                    .map { it.ruleId }.toSet()
                AppDialogFrame(
                    onDismissRequest = { auditDialogVisible.value = false },
                    title = getString(R.string.replace_audit_title),
                    message = if (auditLoading.value) null else getString(
                        R.string.replace_audit_summary,
                        items.size,
                        abnormalIds.size
                    ),
                    scrollContent = false,
                    content = {
                        if (auditLoading.value) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ListLoadingIndicator(
                                    accentColor = style.accent,
                                    size = AppLoadingSize.Medium
                                )
                            }
                        } else if (items.isEmpty()) {
                            Text(
                                text = getString(R.string.empty),
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(items, key = { it.ruleId }) { item ->
                                    val isAbnormal = item.isSlow || item.timedOut || item.error != null
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.ruleName,
                                                color = style.primaryText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1
                                            )
                                            val detail = when {
                                                item.timedOut -> getString(R.string.replace_sandbox_timeout)
                                                item.error != null -> item.error
                                                else -> "${item.elapsedMs}ms · ${getString(R.string.replace_sandbox_hits, item.hitCount)}"
                                            }
                                            AppStatusBadge(
                                                text = detail,
                                                tone = if (isAbnormal) AppBadgeTone.Danger else AppBadgeTone.Neutral,
                                                palette = miuixPalette
                                            )
                                        }
                                        if (isAbnormal) {
                                            LegadoMiuixActionButton(
                                                text = getString(R.string.disable_selection),
                                                palette = miuixPalette,
                                                minWidth = 0.dp,
                                                onClick = {
                                                    viewModel.disableRulesByIds(setOf(item.ruleId)) {
                                                        auditItems.value = auditItems.value.filterNot { it.ruleId == item.ruleId }
                                                        setResult(RESULT_OK)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        LegadoMiuixActionButton(
                            text = getString(R.string.close),
                            palette = miuixPalette,
                            cornerRadius = style.actionRadius,
                            onClick = { auditDialogVisible.value = false }
                        )
                        if (!auditLoading.value && abnormalIds.isNotEmpty()) {
                            LegadoMiuixActionButton(
                                text = getString(R.string.replace_audit_disable_all),
                                palette = miuixPalette,
                                primary = true,
                                danger = true,
                                cornerRadius = style.actionRadius,
                                onClick = {
                                    viewModel.disableRulesByIds(abnormalIds) {
                                        auditItems.value = auditItems.value.filterNot { it.ruleId in abnormalIds }
                                        setResult(RESULT_OK)
                                    }
                                }
                            )
                        }
                    }
                )
            }
        }
    }

    private fun selectAll(selectAll: Boolean) {
        if (selectAll) {
            selectedIds.value = rulesState.map { it.id }.toSet()
        } else {
            revertSelection()
        }
    }

    private fun revertSelection() {
        val currentRules = rulesState
        val currentSelected = selectedIds.value
        selectedIds.value = currentRules
            .filter { it.id !in currentSelected }
            .map { it.id }
            .toSet()
    }

    private fun onClickSelectBarMainAction() {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del),
            positiveText = getString(R.string.ok),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = { viewModel.delSelection(getSelectedRules()) }
        )
    }

    private fun observeReplaceRuleData(searchKey: String? = null) {
        dataInit = false
        replaceRuleFlowJob?.cancel()
        replaceRuleFlowJob = lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> {
                    appDb.replaceRuleDao.flowAll()
                }

                searchKey == getString(R.string.enabled) -> {
                    appDb.replaceRuleDao.flowEnabled()
                }

                searchKey == getString(R.string.disabled) -> {
                    appDb.replaceRuleDao.flowDisabled()
                }

                searchKey == getString(R.string.no_group) -> {
                    appDb.replaceRuleDao.flowNoGroup()
                }

                searchKey.startsWith("group:") -> {
                    val key = searchKey.substringAfter("group:")
                    appDb.replaceRuleDao.flowGroupSearch("%$key%")
                }

                else -> {
                    appDb.replaceRuleDao.flowSearch("%$searchKey%")
                }
            }.catch {
                AppLog.put("替换规则管理界面更新数据出错", it)
            }.flowOn(IO).conflate().collect {
                if (dataInit) {
                    setResult(RESULT_OK)
                }
                rulesState.replaceByIndex(it, ::sameReplaceRuleContent)
                // Remove stale selected IDs
                val currentIds = it.map { rule -> rule.id }.toSet()
                selectedIds.value = selectedIds.value.filter { id -> id in currentIds }.toSet()
                dataInit = true
                delay(100)
            }
        }
    }

    private fun observeGroupData() {
        lifecycleScope.launch {
            appDb.replaceRuleDao.flowGroups().collect {
                groups.clear()
                groups.addAll(it)
            }
        }
    }

    private fun showFilterMenu() {
        val fixedLabels = listOf(
            getString(R.string.group_manage),
            getString(R.string.enabled),
            getString(R.string.disabled),
            getString(R.string.no_group)
        )
        val labels = fixedLabels + groups
        showComposeActionListDialog(
            title = getString(R.string.menu_action_group),
            labels = labels
        ) { index ->
            when (index) {
                0 -> showDialogFragment<GroupManageDialog>()
                1 -> updateSearchQuery(getString(R.string.enabled))
                2 -> updateSearchQuery(getString(R.string.disabled))
                3 -> updateSearchQuery(getString(R.string.no_group))
                else -> updateSearchQuery("group:${labels[index]}")
            }
        }
    }

    private fun pageMenuActions(): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(getString(R.string.import_local)) {
                importDoc.launch {
                    mode = HandleFileContract.FILE
                    allowExtensions = arrayOf("txt", "json")
                }
            },
            AppManagementMenuAction(getString(R.string.import_on_line)) {
                showImportDialog()
            },
            AppManagementMenuAction(getString(R.string.import_by_qr_code)) {
                qrCodeResult.launch()
            },
            AppManagementMenuAction(getString(R.string.replace_audit_title)) {
                auditDialogVisible.value = true
                auditLoading.value = true
                viewModel.auditEnabledRules { result ->
                    auditItems.value = result
                    auditLoading.value = false
                }
            },
            AppManagementMenuAction(getString(R.string.help)) {
                showHelp("replaceRuleHelp")
            }
        )
    }

    private fun enableSelected() {
        val selected = getSelectedRules()
        updateSelectedEnabled(enabled = true)
        viewModel.enableSelection(selected)
    }

    private fun disableSelected() {
        val selected = getSelectedRules()
        updateSelectedEnabled(enabled = false)
        viewModel.disableSelection(selected)
    }

    private fun exportSelected() {
        exportResult.launch {
            mode = HandleFileContract.EXPORT
            fileData = HandleFileContract.FileData(
                "exportReplaceRule.json",
                GSON.toJson(getSelectedRules()).toByteArray(),
                "application/json"
            )
        }
    }

    private fun showImportDialog() {
        val aCache = ACache.get(cacheDir = false)
        val cacheUrls: MutableList<String> = aCache
            .getAsString(importRecordKey)
            ?.splitNotBlank(",")
            ?.toMutableList() ?: mutableListOf()
        showComposeTextInputDialog(
            title = getString(R.string.import_on_line),
            hint = "url",
            initialValue = "",
            positiveText = getString(R.string.ok),
            negativeText = getString(R.string.cancel),
            onPositive = { text ->
                if (text.isNotBlank()) {
                    if (text.isAbsUrl() && !cacheUrls.contains(text)) {
                        cacheUrls.add(0, text)
                        aCache.put(importRecordKey, cacheUrls.joinToString(","))
                    }
                    showDialogFragment(ImportReplaceRuleDialog(text))
                }
            }
        )
    }

    private fun onSelectToggle(rule: ReplaceRule) {
        val current = selectedIds.value.toMutableSet()
        if (rule.id in current) {
            current.remove(rule.id)
        } else {
            current.add(rule.id)
        }
        selectedIds.value = current
    }

    private fun onToggleEnabled(rule: ReplaceRule, isEnabled: Boolean) {
        setResult(RESULT_OK)
        val updated = rule.copy(isEnabled = isEnabled)
        rulesState.replaceFirst({ it.id == rule.id }) { updated }
        viewModel.update(updated)
    }

    private fun edit(rule: ReplaceRule) {
        setResult(RESULT_OK)
        editActivity.launch(ReplaceEditActivity.startIntent(this, rule.id))
    }

    private fun ruleMenuActions(rule: ReplaceRule): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(getString(R.string.to_top)) {
                setResult(RESULT_OK)
                viewModel.toTop(rule)
            },
            AppManagementMenuAction(getString(R.string.to_bottom)) {
                setResult(RESULT_OK)
                viewModel.toBottom(rule)
            },
            AppManagementMenuAction(
                text = getString(R.string.delete),
                danger = true
            ) {
                showComposeConfirmDialog(
                    title = getString(R.string.draw),
                    message = getString(R.string.sure_del) + "\n" + rule.name,
                    positiveText = getString(R.string.ok),
                    negativeText = getString(R.string.cancel),
                    dangerPositive = true,
                    onPositive = {
                        setResult(RESULT_OK)
                        viewModel.delete(rule)
                    }
                )
            }
        )
    }

    private fun getSelectedRules(): List<ReplaceRule> {
        val ids = selectedIds.value
        return rulesState.filter { it.id in ids }
    }

    private fun updateSelectedEnabled(enabled: Boolean) {
        val ids = selectedIds.value
        if (ids.isEmpty()) return
        rulesState.replaceMatching({ it.id in ids }) { it.copy(isEnabled = enabled) }
    }

    private fun updateSearchQuery(query: String) {
        if (searchQueryState.value == query) {
            return
        }
        searchQueryState.value = query
        observeReplaceRuleData(query)
    }

    override fun onDestroy() {
        super.onDestroy()
        Coroutine.async(Coroutine.defaultScope) { ContentProcessor.upReplaceRules() }
    }

    private fun sameReplaceRuleContent(old: ReplaceRule, new: ReplaceRule): Boolean {
        return old.id == new.id &&
            old.name == new.name &&
            old.group == new.group &&
            old.pattern == new.pattern &&
            old.replacement == new.replacement &&
            old.scope == new.scope &&
            old.scopeTitle == new.scopeTitle &&
            old.scopeContent == new.scopeContent &&
            old.excludeScope == new.excludeScope &&
            old.isEnabled == new.isEnabled &&
            old.isRegex == new.isRegex &&
            old.timeoutMillisecond == new.timeoutMillisecond &&
            old.order == new.order
    }
}
