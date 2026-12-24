package io.legado.app.ui.main.homepage

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.ui.widget.compose.AppChoiceChip
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.getClipText
import io.legado.app.utils.sendToClip
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * 主页模块管理底部弹窗：集列表 → 集详情 → 浏览书源/订阅源 → 源模块详情（已加入/发现 两 Tab），
 * 以及自定义集复制模块，所有层级共用一个 Compose 列表，按页面栈切换。
 */
class HomepageModuleManageSheet : ComposeDialogFragment() {

    override val dialogTheme: Int = R.style.Theme_Legado_ComposeDialog_Bottom
    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom

    internal val viewModel: HomepageViewModel
        get() = (parentFragment as HomepageFragment).viewModel

    private var sheetState by mutableStateOf(HomepageManageSheetState())
    private var discoverLoadJob: Job? = null
    private var pendingExportJson: String? = null
    private var showImportDialog by mutableStateOf(false)
    private var importJsonText by mutableStateOf("")
    private var importReplaceExisting by mutableStateOf(false)

    private val createExportFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val cached = pendingExportJson
        pendingExportJson = null
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val json = cached ?: HomepageConfigCodec.exportFromDb()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("OutputStream null")
                }
            }
            if (!isAdded) return@launch
            result.onSuccess {
                requireContext().toastOnUi(getString(R.string.homepage_export_saved))
            }.onFailure { e ->
                requireContext().toastOnUi(getString(R.string.homepage_export_failed, e.localizedMessage ?: ""))
            }
        }
    }

    private val openImportFile = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val maxBytes = 2 * 1024 * 1024
                    requireContext().contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) error("FILE_TOO_LARGE")
                            out.write(buffer, 0, read)
                        }
                        out.toString(Charsets.UTF_8.name())
                    }
                }
            }
            if (!isAdded) return@launch
            result.onSuccess { text ->
                if (!text.isNullOrBlank()) importJsonText = text
            }.onFailure {
                requireContext().toastOnUi(getString(R.string.homepage_import_failed))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, 0.72f)
    }

    override fun handleDialogBack(): Boolean {
        if (sheetState.canPop) {
            popPage()
            return true
        }
        return super.handleDialogBack()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                val manageState by viewModel.manageStateFlow.collectAsStateWithLifecycle()
                HomepageModuleManageContent(
                    sheetState = sheetState,
                    manageState = manageState,
                    onBack = ::popPage,
                    onClose = ::dismissAllowingStateLoss,
                    onSearchQueryChange = { q ->
                        sheetState = HomepageModuleManageReducer.updateSearchQuery(sheetState, q)
                    },
                    onSelectSourceTab = { tab ->
                        sheetState = HomepageModuleManageReducer.selectSourceDetailTab(sheetState, tab)
                    },
                    onSetClick = ::onSetRowClick,
                    onSetToggle = ::onSetToggle,
                    onMoveSet = ::moveSet,
                    onRenameSet = ::showRenameSetDialog,
                    onDeleteSet = ::showDeleteSetDialog,
                    onModuleToggle = ::onModuleToggle,
                    onMoveModule = ::moveModule,
                    onEditModule = { ui -> showEditDialog(ui, isCreate = false) },
                    onDeleteModule = ::showDeleteModuleDialog,
                    onCopyModule = ::onCopyModule,
                    onSourceClick = ::onSourceRowClick,
                    onAutoSetup = ::runAutoSetup,
                    onAddModuleFromSet = { page ->
                        val sourceType = if (page.setUrl.startsWith("rss_")) "rss" else "book"
                        val sourceUrl = if (sourceType == "rss") {
                            page.setUrl.removePrefix("rss_")
                        } else {
                            page.setUrl.removePrefix("src_")
                        }
                        pushPage(
                            HomepageManagePage.SourceDetail(
                                sourceUrl = sourceUrl,
                                sourceName = page.setName,
                                setId = page.setUrl,
                                sourceType = sourceType,
                            )
                        )
                    },
                    onOpenCopyFromOtherSets = { setId, setName ->
                        pushPage(HomepageManagePage.CustomSetAdd(setId, setName))
                    },
                    onSyncSource = ::syncSourceModules,
                    onToggleDiscoverKind = { key ->
                        sheetState = sheetState.copy(
                            discoverState = HomepageModuleManageReducer.toggleDiscoverKind(
                                sheetState.discoverState,
                                key
                            )
                        )
                    },
                    onSelectAllDiscoverKinds = {
                        sheetState = sheetState.copy(
                            discoverState = HomepageModuleManageReducer.selectAllDiscoverKinds(
                                sheetState.discoverState
                            )
                        )
                    },
                    onClearDiscoverKinds = {
                        sheetState = sheetState.copy(
                            discoverState = HomepageModuleManageReducer.clearDiscoverKinds(
                                sheetState.discoverState
                            )
                        )
                    },
                    onSelectDiscoverModuleType = { typeKey ->
                        sheetState = sheetState.copy(
                            discoverState = HomepageModuleManageReducer.selectDiscoverModuleType(
                                sheetState.discoverState,
                                typeKey
                            )
                        )
                    },
                    onQuickAddDiscover = ::quickAddDiscover,
                    onManualAddModule = ::openManualAddDialog,
                    onCreateSet = ::showCreateSetDialog,
                    onBrowseSources = { pushPage(HomepageManagePage.BrowseSources) },
                    onBrowseRssSources = { pushPage(HomepageManagePage.BrowseRssSources) },
                    onCleanOrphanModules = { showCleanOrphanDialog(manageState.missingModuleCount) },
                    onExportConfig = ::startExportConfig,
                    onImportConfig = {
                        importJsonText = ""
                        importReplaceExisting = false
                        showImportDialog = true
                    },
                    onSetBatchVisible = viewModel::setSetModulesEnabled,
                    onClearSetModules = ::showClearSetDialog,
                )
                if (showImportDialog) {
                    val style = rememberAppDialogStyle()
                    val miuixPalette = style.toMiuixPalette()
                    AppDialogFrame(
                        onDismissRequest = { showImportDialog = false },
                        size = AppDialogSize.Form,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.homepage_import_config),
                                color = style.primaryText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.homepage_paste_clipboard),
                                    palette = miuixPalette,
                                    onClick = {
                                        requireContext().getClipText()?.let { importJsonText = it }
                                    },
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.homepage_choose_json_file),
                                    palette = miuixPalette,
                                    onClick = {
                                        openImportFile.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                )
                            }
                            AppTextField(
                                value = importJsonText,
                                onValueChange = { importJsonText = it },
                                hint = stringResource(R.string.homepage_import_hint),
                                minLines = 4,
                                maxLines = 8,
                                style = style,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppChoiceChip(
                                    text = stringResource(R.string.homepage_import_mode_merge),
                                    selected = !importReplaceExisting,
                                    palette = miuixPalette,
                                    onClick = { importReplaceExisting = false },
                                )
                                AppChoiceChip(
                                    text = stringResource(R.string.homepage_import_mode_replace),
                                    selected = importReplaceExisting,
                                    palette = miuixPalette,
                                    onClick = { importReplaceExisting = true },
                                )
                            }
                            if (importReplaceExisting) {
                                Text(
                                    text = stringResource(R.string.homepage_import_replace_warning),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            ) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.cancel),
                                    palette = miuixPalette,
                                    onClick = { showImportDialog = false },
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.ok),
                                    palette = miuixPalette,
                                    primary = true,
                                    onClick = ::confirmImportConfig,
                                )
                            }
                        }
                    }
                }
            }
                }
        }
    }

    private fun pushPage(page: HomepageManagePage) {
        sheetState = HomepageModuleManageReducer.pushPage(
            state = sheetState,
            page = page,
            manageState = viewModel.manageStateFlow.value
        )
        if (page is HomepageManagePage.SourceDetail) {
            loadDiscoverKinds(page)
        }
    }

    private fun popPage() {
        discoverLoadJob?.cancel()
        discoverLoadJob = null
        val next = HomepageModuleManageReducer.popPage(sheetState)
        if (next != null) {
            sheetState = next
        } else {
            dismissAllowingStateLoss()
        }
    }

    private fun loadDiscoverKinds(page: HomepageManagePage.SourceDetail) {
        discoverLoadJob?.cancel()
        discoverLoadJob = viewLifecycleOwner.lifecycleScope.launch {
            sheetState = sheetState.copy(
                discoverState = sheetState.discoverState.copy(
                    loading = true,
                    kinds = emptyList(),
                    selectedKindKeys = emptySet(),
                )
            )
            try {
                val kinds = if (page.sourceType == "rss") {
                    viewModel.getRssKinds(page.sourceUrl).map { (title, url) ->
                        ExploreKind(title = title, url = url)
                    }
                } else {
                    viewModel.getExploreKinds(page.sourceUrl)
                }.filter { !it.title.startsWith("ERROR:") && !it.url.isNullOrBlank() }
                sheetState = sheetState.copy(
                    discoverState = sheetState.discoverState.copy(
                        loading = false,
                        kinds = kinds,
                        selectedKindKeys = emptySet(),
                    )
                )
            } finally {
                if (sheetState.discoverState.loading) {
                    sheetState = sheetState.copy(
                        discoverState = sheetState.discoverState.copy(loading = false)
                    )
                }
            }
        }
    }

    private fun runAutoSetup() {
        if (viewModel.isAutoAssembling()) {
            viewModel.cancelAutoAssembleStarterHomepage()
            return
        }
        requireContext().toastOnUi(getString(R.string.homepage_auto_setup_running))
        viewModel.autoAssembleStarterHomepage { result ->
            if (!isAdded) return@autoAssembleStarterHomepage
            val msg = when (result.status) {
                AutoSetupStatus.ADDED ->
                    getString(R.string.homepage_auto_setup_done, result.addedCount)
                AutoSetupStatus.NO_SOURCES ->
                    getString(R.string.homepage_auto_setup_empty)
                AutoSetupStatus.NO_CATEGORIES ->
                    getString(R.string.homepage_auto_setup_no_categories)
                AutoSetupStatus.CANCELLED ->
                    getString(R.string.homepage_auto_setup_cancelled)
            }
            requireContext().toastOnUi(msg)
        }
    }

    private fun syncSourceModules(sourceUrl: String) {
        viewModel.syncSourceModules(sourceUrl) { result ->
            if (!isAdded) return@syncSourceModules
            val msg = if (!result.hasConfig) {
                getString(R.string.homepage_sync_empty)
            } else {
                getString(R.string.homepage_sync_count, result.moduleCount)
            }
            requireContext().toastOnUi(msg)
        }
    }

    private fun quickAddDiscover(page: HomepageManagePage.SourceDetail) {
        val selectedKinds = HomepageModuleManageReducer.selectedDiscoverKinds(sheetState.discoverState)
        if (selectedKinds.isEmpty()) return
        viewModel.quickAddExploreModule(
            sourceUrl = page.sourceUrl,
            sourceName = page.sourceName,
            sourceType = page.sourceType,
            setId = page.setId,
            typeKey = sheetState.discoverState.selectedTypeKey,
            kinds = selectedKinds,
        )
        sheetState = sheetState.copy(
            sourceDetailTab = 0,
            discoverState = HomepageModuleManageReducer.clearDiscoverKinds(sheetState.discoverState)
        )
        requireContext().toastOnUi(getString(R.string.homepage_module_added))
    }

    private fun openManualAddDialog(page: HomepageManagePage.SourceDetail) {
        showEditDialog(
            HomepageModuleManageUi(
                id = "",
                sourceUrl = page.sourceUrl,
                sourceName = page.sourceName,
                moduleKey = "",
                title = "",
                type = "",
                originalTitle = "",
                sourceType = page.sourceType,
            ),
            isCreate = true,
            setId = page.setId,
        )
    }

    private fun showCreateSetDialog() {
        showComposeTextInputDialog(
            title = getString(R.string.homepage_new_custom_set),
            hint = getString(R.string.homepage_set_name),
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isNotEmpty()) {
                    viewModel.createCustomSet(name)
                    if (isAdded) {
                        requireContext().toastOnUi(getString(R.string.homepage_set_created))
                    }
                }
            }
        )
    }

    private fun onSetRowClick(ui: HomepageSourceManageUi) {
        pushPage(HomepageManagePage.SetDetail(ui.sourceUrl, ui.sourceName))
    }

    private fun onSetToggle(ui: HomepageSourceManageUi, visible: Boolean) {
        viewModel.toggleSet(ui.sourceUrl, visible)
    }

    private fun moveSet(sets: List<HomepageSourceManageUi>, index: Int, delta: Int) {
        val nextUrls = HomepageModuleManageReducer.moveSet(sets, index, delta)
        if (nextUrls != sets.map { it.sourceUrl }) {
            viewModel.reorderCustomSets(nextUrls)
        }
    }

    private fun showRenameSetDialog(ui: HomepageSourceManageUi) {
        val setId = HomepageModuleManageReducer.resolveSetId(ui.sourceUrl)
        showComposeTextInputDialog(
            title = getString(R.string.homepage_rename_set),
            initialValue = ui.sourceName,
            onPositive = { raw ->
                val name = raw.trim()
                if (name.isNotEmpty() && name != ui.sourceName) {
                    viewModel.renameCustomSet(setId, name)
                }
            }
        )
    }

    private fun showDeleteSetDialog(ui: HomepageSourceManageUi) {
        showComposeConfirmDialog(
            title = getString(R.string.homepage_delete_set),
            message = getString(R.string.homepage_delete_set_confirm, ui.sourceName),
            dangerPositive = true,
            onPositive = {
                viewModel.deleteCustomSet(HomepageModuleManageReducer.resolveSetId(ui.sourceUrl))
                val page = sheetState.currentPage
                if (page is HomepageManagePage.SetDetail && page.setUrl == ui.sourceUrl) {
                    popPage()
                }
            }
        )
    }

    private fun onModuleToggle(ui: HomepageModuleManageUi, visible: Boolean) {
        viewModel.toggleModule(ui.id, visible)
    }

    private fun moveModule(modules: List<HomepageModuleManageUi>, index: Int, delta: Int) {
        val nextIds = HomepageModuleManageReducer.moveModule(modules, index, delta)
        if (nextIds != modules.map { it.id }) {
            viewModel.reorderModules(nextIds)
        }
    }

    private fun showDeleteModuleDialog(ui: HomepageModuleManageUi) {
        showComposeConfirmDialog(
            title = getString(R.string.homepage_delete_module),
            message = getString(R.string.homepage_delete_module_confirm, ui.title),
            dangerPositive = true,
            onPositive = {
                viewModel.deleteModule(ui.id)
            }
        )
    }

    private fun onSourceRowClick(ui: HomepageSourceManageUi, sourceType: String) {
        val page = sheetState.currentPage
        val setId = if (page is HomepageManagePage.SetDetail) {
            page.setUrl.takeIf { it.startsWith("src_") || it.startsWith("rss_") }
        } else {
            null
        }
        pushPage(
            HomepageManagePage.SourceDetail(
                sourceUrl = ui.sourceUrl,
                sourceName = ui.sourceName,
                setId = setId,
                sourceType = sourceType,
            )
        )
    }

    private fun onCopyModule(ui: HomepageModuleManageUi) {
        val page = sheetState.currentPage
        if (page !is HomepageManagePage.CustomSetAdd) return
        viewModel.assignModuleToCustomSet(
            ui.id,
            HomepageModuleManageReducer.resolveSetId(page.setId)
        )
        requireContext().toastOnUi(getString(R.string.homepage_copied))
    }

    private fun showCleanOrphanDialog(count: Int) {
        if (count <= 0) return
        showComposeConfirmDialog(
            title = getString(R.string.homepage_clean_orphan_modules, count),
            message = getString(R.string.homepage_clean_orphan_confirm, count),
            dangerPositive = true,
            onPositive = {
                viewModel.cleanOrphanModules(includeDisabled = false) { cleaned ->
                    if (isAdded) {
                        requireContext().toastOnUi(getString(R.string.homepage_clean_orphan_done, cleaned))
                    }
                }
            }
        )
    }

    private fun startExportConfig() {
        viewModel.exportHomepageConfig { json ->
            if (!isAdded) return@exportHomepageConfig
            showComposeChoiceListDialog(
                title = getString(R.string.homepage_export_config),
                labels = listOf(
                    getString(R.string.homepage_copy_json),
                    getString(R.string.homepage_save_json_file),
                ),
            ) { index ->
                when (index) {
                    0 -> {
                        requireContext().sendToClip(json)
                        requireContext().toastOnUi(getString(R.string.homepage_export_copied))
                    }
                    1 -> {
                        pendingExportJson = json
                        createExportFile.launch("legado-homepage-config.json")
                    }
                }
            }
        }
    }

    private fun confirmImportConfig() {
        val raw = importJsonText
        val replace = importReplaceExisting
        viewModel.importHomepageConfig(raw, replace) { result ->
            if (!isAdded) return@importHomepageConfig
            result.onSuccess { stats ->
                showImportDialog = false
                requireContext().toastOnUi(
                    getString(
                        R.string.homepage_import_done,
                        stats.importedModules,
                        stats.importedSets,
                        stats.skippedMissingSource,
                    )
                )
            }.onFailure { e ->
                val msg = if (e.message == "NO_VALID_ITEMS") {
                    getString(R.string.homepage_import_empty_valid)
                } else {
                    getString(R.string.homepage_import_failed)
                }
                requireContext().toastOnUi(msg)
            }
        }
    }

    private fun showClearSetDialog(setName: String, moduleIds: List<String>) {
        if (moduleIds.isEmpty()) return
        showComposeConfirmDialog(
            title = getString(R.string.homepage_clear_set_modules),
            message = getString(R.string.homepage_clear_set_confirm, moduleIds.size, setName),
            dangerPositive = true,
            onPositive = { viewModel.clearSetModules(moduleIds) },
        )
    }

    private fun showEditDialog(
        ui: HomepageModuleManageUi,
        isCreate: Boolean,
        setId: String? = null,
    ) {
        val dialog = HomepageModuleEditDialog()
        dialog.arguments = Bundle().apply {
            putString("id", ui.id)
            putString("sourceUrl", ui.sourceUrl)
            putString("sourceName", ui.sourceName)
            putString("moduleKey", ui.moduleKey)
            putString("title", ui.title)
            putString("type", ui.type)
            putString("url", ui.url)
            putString("args", ui.args)
            putString("layoutConfig", ui.layoutConfig)
            putString("setId", setId)
            putString("sourceType", ui.sourceType)
            putBoolean("isCreate", isCreate)
        }
        dialog.show(childFragmentManager, "homepageModuleEdit")
    }
}
