package io.legado.app.ui.dict.rule

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.DictRule
import io.legado.app.help.DirectLinkUpload
import io.legado.app.ui.association.ImportDictRuleDialog
import io.legado.app.ui.association.showShibbolethDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.replaceByIndex
import io.legado.app.ui.widget.compose.replaceFirst
import io.legado.app.ui.widget.compose.replaceMatching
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

class DictRuleActivity : VMBaseActivity<ViewBinding, DictRuleViewModel>() {

    override val viewModel by viewModels<DictRuleViewModel>()
    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    private val importRecordKey = "dictRuleUrls"
    private val rulesState = mutableStateListOf<DictRule>()
    private val selectedNames = mutableStateOf<Set<String>>(emptySet())
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportDictRuleDialog(it))
    }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportDictRuleDialog(uri.toString()))
        }
    }
    private val exportResult = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            val url = uri.toString()
            showComposeConfirmDialog(
                title = getString(R.string.export_success),
                message = if (url.isAbsUrl()) {
                    DirectLinkUpload.getSummary()
                } else {
                    null
                },
                positiveText = getString(R.string.ok),
                negativeText = getString(R.string.cancel),
                neutralText = getString(R.string.shibboleth)
                    .takeIf { ShibbolethCodec.canEncodeUrl(url) },
                onPositive = { sendToClip(url) },
                onNeutral = { showShibbolethDialog(url, ShibbolethCodec.DICT_RULE) }
            )
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        observeDictRuleData()
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            AppManagementScaffold(
                title = getString(R.string.dict_rule),
                selectedCount = selectedNames.value.size,
                totalCount = rulesState.size,
                topActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.create),
                        iconRes = R.drawable.ic_add,
                        onClick = { showDialogFragment<DictRuleEditDialog>() }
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
                DictRuleScreen(
                    rules = rulesState,
                    selectedNames = selectedNames.value,
                    isSelectMode = selectedNames.value.isNotEmpty(),
                    onReorder = viewModel::upSortNumber,
                    onToggleSelection = ::toggleSelection,
                    onToggleEnabled = ::toggleEnabled,
                    onEdit = ::editRule,
                    onDelete = ::deleteRule
                )
            }
        }
    }

    private fun observeDictRuleData() {
        lifecycleScope.launch {
            appDb.dictRuleDao.flowAll().catch {
                AppLog.put("字典规则获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect { rules ->
                rulesState.replaceByIndex(rules, ::sameDictRuleContent)
                // Clean up selected names for deleted rules
                val currentNames = rules.map { it.name }.toSet()
                selectedNames.value = selectedNames.value.filter { it in currentNames }.toSet()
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
            AppManagementMenuAction(getString(R.string.import_default_rule)) {
                viewModel.importDefault()
            },
            AppManagementMenuAction(getString(R.string.help)) {
                showHelp("dictRuleHelp")
            }
        )
    }

    private fun onClickSelectBarMainAction() {
        val selected = rulesState.filter { it.name in selectedNames.value }
        viewModel.delete(*selected.toTypedArray())
    }

    private fun getSelectedRules(): List<DictRule> {
        val names = selectedNames.value
        return rulesState.filter { it.name in names }
    }

    private fun enableSelected() {
        val selected = getSelectedRules()
        updateSelectedEnabled(enabled = true)
        viewModel.enableSelection(*selected.toTypedArray())
    }

    private fun disableSelected() {
        val selected = getSelectedRules()
        updateSelectedEnabled(enabled = false)
        viewModel.disableSelection(*selected.toTypedArray())
    }

    private fun exportSelected() {
        val selected = getSelectedRules()
        exportResult.launch {
            mode = HandleFileContract.EXPORT
            fileData = HandleFileContract.FileData(
                "exportDictRule.json",
                GSON.toJson(selected).toByteArray(),
                "application/json"
            )
        }
    }

    private fun selectAll(selectAll: Boolean) {
        selectedNames.value = if (selectAll) {
            rulesState.map { it.name }.toSet()
        } else {
            emptySet()
        }
    }

    private fun revertSelection() {
        val allNames = rulesState.map { it.name }.toSet()
        selectedNames.value = allNames - selectedNames.value
    }

    private fun toggleSelection(rule: DictRule) {
        selectedNames.value = selectedNames.value.toMutableSet().apply {
            if (contains(rule.name)) remove(rule.name) else add(rule.name)
        }
    }

    private fun toggleEnabled(rule: DictRule, enabled: Boolean) {
        val updated = rule.copy(enabled = enabled)
        rulesState.replaceFirst({ it.name == rule.name }) { updated }
        viewModel.update(updated)
    }

    private fun updateSelectedEnabled(enabled: Boolean) {
        val names = selectedNames.value
        if (names.isEmpty()) return
        rulesState.replaceMatching({ it.name in names }) { it.copy(enabled = enabled) }
    }

    private fun editRule(rule: DictRule) {
        showDialogFragment(DictRuleEditDialog(rule.name))
    }

    private fun deleteRule(rule: DictRule) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + rule.name,
            positiveText = getString(R.string.ok),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = { viewModel.delete(rule) }
        )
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
                    showDialogFragment(ImportDictRuleDialog(text))
                }
            }
        )
    }

    private fun sameDictRuleContent(old: DictRule, new: DictRule): Boolean {
        return old.name == new.name &&
            old.urlRule == new.urlRule &&
            old.showRule == new.showRule &&
            old.enabled == new.enabled &&
            old.sortNumber == new.sortNumber
    }
}
