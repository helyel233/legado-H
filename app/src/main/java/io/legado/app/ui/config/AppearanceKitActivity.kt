package io.legado.app.ui.config

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.AppearanceKitManager
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.help.config.ThemePackageManager
import io.legado.app.help.config.pkg.ArtPackagePayload
import io.legado.app.help.config.pkg.CoverSlotApplyTarget
import io.legado.app.help.config.pkg.CoverSlotPackagePayload
import io.legado.app.help.config.pkg.LegacyPackageMigrator
import io.legado.app.help.config.pkg.PackageKind
import io.legado.app.help.config.pkg.ParamPackagePayload
import io.legado.app.help.config.pkg.ParamStylePreset
import io.legado.app.help.config.pkg.UnifiedPackageDraftStore
import io.legado.app.help.config.pkg.UnifiedPackageRepository
import io.legado.app.lib.cloud.CloudStorageFile
import io.legado.app.lib.cloud.S3ContainerScope
import io.legado.app.lib.theme.PrefBatchTransaction
import io.legado.app.lib.theme.recomputeThemeUiSignatureAfterBatch
import io.legado.app.ui.book.cache.WebDavTaskManager
import io.legado.app.ui.book.cache.WebDavTaskType
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.main.explore.EXPLORE_GLASS_MODE_SOLID
import io.legado.app.ui.main.explore.resolveExploreGlassMode
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.SegmentedOption
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getFile
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.putPrefString
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AppearanceKitActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private data class CloneDialogTarget(
        val kind: PackageKind,
        val source: UnifiedPackageRepository.StoredEntry,
        val suggestedName: String
    )

    private data class CreateDialogTarget(
        val kind: PackageKind,
        val suggestedName: String
    )

    private data class DeleteDialogTarget(
        val kind: PackageKind,
        val entry: UnifiedPackageRepository.StoredEntry,
        val mountedSlots: List<String>
    )

    private data class ImportConflictTarget(
        val file: File,
        val applySurface: Boolean,
        val applyLayout: Boolean,
        val conflictName: String,
        val existingNames: List<String>
    )

    private var isNightState by mutableStateOf(AppConfig.isNightTheme)
    private var isEInkState by mutableStateOf(AppConfig.isEInkMode)

    private var artSlotNightState by mutableStateOf(AppConfig.isNightTheme)
    private var paramSlotNightState by mutableStateOf(AppConfig.isNightTheme)
    private var coverSlotNightState by mutableStateOf(AppConfig.isNightTheme)

    private var artPackagesState by mutableStateOf<List<UnifiedPackageRepository.StoredEntry>>(emptyList())
    private var paramPackagesState by mutableStateOf<List<UnifiedPackageRepository.StoredEntry>>(emptyList())
    private var coverSlotPackagesState by mutableStateOf<List<UnifiedPackageRepository.StoredEntry>>(emptyList())

    private var activeDayArtIdState by mutableStateOf("")
    private var activeNightArtIdState by mutableStateOf("")
    private var activeDayParamIdState by mutableStateOf("")
    private var activeNightParamIdState by mutableStateOf("")
    private var activeDayCoverSlotIdState by mutableStateOf("")
    private var activeNightCoverSlotIdState by mutableStateOf("")
    private var coverSlotLockedState by mutableStateOf(false)
    private var coverSlotTargetHintDismissedState by mutableStateOf(false)

    private var cornerScaleState by mutableFloatStateOf(AppConfig.uiCornerScale)
    private var layoutAlphaState by mutableIntStateOf(AppConfig.uiLayoutAlpha)
    private var glassModeState by mutableStateOf(EXPLORE_GLASS_MODE_SOLID)
    private var glassLevelState by mutableIntStateOf(GlassMaterialPreset.DEFAULT_LIQUID_LEVEL)
    private var stylePresetIdState by mutableStateOf<String?>(null)
    private var presetMatchedState by mutableStateOf(true)
    private var paramDirtyState by mutableStateOf(false)
    private var paramDayDirtyState by mutableStateOf(false)
    private var paramNightDirtyState by mutableStateOf(false)
    private var paramDirtyDayPkgIdState by mutableStateOf("")
    private var paramDirtyNightPkgIdState by mutableStateOf("")

    private var useLegacyTokenPipelineState by mutableStateOf(false)
    private var useLegacyPackageManagerState by mutableStateOf(false)

    private var pendingParamImportFileState by mutableStateOf<File?>(null)
    private var importConflictTargetState by mutableStateOf<ImportConflictTarget?>(null)
    private var cloneTargetState by mutableStateOf<CloneDialogTarget?>(null)
    private var createTargetState by mutableStateOf<CreateDialogTarget?>(null)
    private var deleteTargetState by mutableStateOf<DeleteDialogTarget?>(null)
    private var editingArtEntryState by mutableStateOf<UnifiedPackageRepository.StoredEntry?>(null)
    private var editingParamEntryState by mutableStateOf<UnifiedPackageRepository.StoredEntry?>(null)
    private var recoveredParamDraftPairState by mutableStateOf<Pair<String, ParamPackagePayload>?>(null)
    private var pendingRecoveredParamDraftState by mutableStateOf<UnifiedPackageDraftStore.ParamDraftRecord?>(null)
    private var hasCheckedRecoveredDraft = false
    private var editingCoverSlotEntryState by mutableStateOf<UnifiedPackageRepository.StoredEntry?>(null)
    private var cloudContainerId: String? = null
    private var containerMenuLabelState by mutableStateOf<String?>(null)
    private val handledWebDavTasks = hashSetOf<String>()
    private var pendingAssetFileCallback: ((String) -> Unit)? = null
    private var pendingAssetExpectFont: Boolean = false
    private var pendingMultiImageCallback: ((List<String>) -> Unit)? = null

    private val importPackage = registerForActivityResult(HandleFileContract()) {
        it.uri?.let(::importAppearanceKit)
    }

    private val exportPackage = registerForActivityResult(HandleFileContract()) {
        if (it.uri != null) {
            toastOnUi(R.string.export_success)
        }
    }

    private val pickAssetFileLauncher = registerForActivityResult(HandleFileContract()) { result ->
        val callback = pendingAssetFileCallback
        val expectFont = pendingAssetExpectFont
        pendingAssetFileCallback = null
        pendingAssetExpectFont = false
        val uri = result.uri ?: return@registerForActivityResult
        if (callback == null) return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                val fallbackExt = if (expectFont) "font" else "dat"
                val ext = resolveAssetExtension(uri, fallback = fallbackExt)
                val staged = PackageManageUiDelegate.stageImportUriToTempFile(
                    context = this@AppearanceKitActivity,
                    uri = uri,
                    dirName = "uiPackageImport",
                    filePrefix = if (expectFont) "art_font" else "art_asset",
                    extension = ext
                )
                if (!expectFont) {
                    return@runCatching staged
                }
                val inspection = withContext(Dispatchers.IO) {
                    FontFileValidator.inspectFile(staged)
                }
                if (!inspection.isValid || !inspection.isNativeSupported) {
                    staged.delete()
                    throw IllegalArgumentException(
                        inspection.errorReason ?: "无效的字体文件（仅支持 .ttf / .otf / .ttc）"
                    )
                }
                val targetExt = inspection.suggestedExtension
                if (!targetExt.isNullOrBlank() && !staged.extension.equals(targetExt, ignoreCase = true)) {
                    val renamed = File(staged.parentFile, "${staged.nameWithoutExtension}.$targetExt")
                    if (renamed.exists()) renamed.delete()
                    if (staged.renameTo(renamed)) {
                        return@runCatching renamed
                    }
                }
                staged
            }.onSuccess { staged ->
                callback(staged.absolutePath)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private val pickMultipleImagesLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        val callback = pendingMultiImageCallback ?: return@registerForActivityResult
        pendingMultiImageCallback = null
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val batchDir = externalFiles.getFile(
                        "uiPackageImport",
                        "covers_${System.currentTimeMillis()}"
                    ).apply { mkdirs() }
                    uris.mapNotNull { uri ->
                        val fallbackExt = resolveAssetExtension(uri, fallback = "jpg")
                        val displayName = queryOpenableDisplayName(uri)
                        val (stem, ext) = if (displayName != null) {
                            sanitizePickedCoverFileName(displayName, fallbackExt)
                        } else {
                            "cover_asset_${System.currentTimeMillis()}" to fallbackExt
                        }
                        var target = File(batchDir, "$stem.$ext")
                        var suffix = 1
                        while (target.exists()) {
                            target = File(batchDir, "${stem}_$suffix.$ext")
                            suffix++
                        }
                        contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        } ?: throw IllegalArgumentException(getString(R.string.theme_zip_read_failed))
                        target.takeIf { it.isFile && it.length() > 0L }?.absolutePath
                    }
                }
            }.onSuccess { paths ->
                if (paths.isNotEmpty()) callback(paths)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun queryOpenableDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0 && cursor.moveToFirst()) {
                    cursor.getString(col)?.trim()?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun sanitizePickedCoverFileName(rawName: String, fallbackExt: String): Pair<String, String> =
        AppearanceKitPolicy.sanitizePickedCoverFileName(rawName, fallbackExt)

    private fun resolveAssetExtension(uri: Uri, fallback: String): String =
        AppearanceKitPolicy.resolveAssetExtension(uri.lastPathSegment, contentResolver.getType(uri), fallback)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        AppearanceKitManager.alignBaselineAfterMigration(this)
        installComposeContent()
        observeWebDavTasks()
        refreshStudioState()
    }

    override fun onResume() {
        super.onResume()
        refreshStudioState()
    }

    private fun updateCloudContainerState() {
        val state = PackageManageUiDelegate.resolveCloudContainerState(this, S3ContainerScope.UI_PACKAGE.key)
        cloudContainerId = state.selectedContainerId
        containerMenuLabelState = state.menuLabel
    }

    private fun observeWebDavTasks() {
        PackageManageUiDelegate.observeWebDavTasks(
            activity = this,
            taskTypes = setOf(
                WebDavTaskType.ART_PACKAGE_UPLOAD,
                WebDavTaskType.PARAM_PACKAGE_UPLOAD,
                WebDavTaskType.COVER_SLOT_PACKAGE_UPLOAD
            ),
            handledTaskTokens = handledWebDavTasks,
            onCompleted = { state ->
                toastOnUi("「${state.bookName}」${getString(R.string.package_sync_task_status_completed)}")
            },
            onFailed = { state ->
                toastOnUi("「${state.bookName}」上传失败: ${state.message}")
            }
        )
    }

    private fun topBarMenuActions(): List<AppManagementMenuAction> = buildList {
        containerMenuLabelState?.let { label ->
            add(
                AppManagementMenuAction(
                    text = "存储桶：$label",
                    onClick = ::selectCloudContainer
                )
            )
        }
        add(
            AppManagementMenuAction(
                text = "导入美术包 / 参数包 / 书架封面包",
                onClick = ::selectImportPackage
            )
        )
        add(
            AppManagementMenuAction(
                text = "从云端下载外观包",
                onClick = ::showCloudPackagesMenu
            )
        )
        add(
            AppManagementMenuAction(
                text = "新建美术资源包（从当前状态）",
                onClick = { promptCreatePackage(PackageKind.ART) }
            )
        )
        add(
            AppManagementMenuAction(
                text = "新建参数设置包（从当前状态）",
                onClick = { promptCreatePackage(PackageKind.PARAM) }
            )
        )
        add(
            AppManagementMenuAction(
                text = "新建书架封面包",
                onClick = { promptCreatePackage(PackageKind.COVER_SLOT) }
            )
        )
        add(
            AppManagementMenuAction(
                text = getString(R.string.package_sync_task_menu),
                onClick = ::showSyncTasks
            )
        )
    }

    private fun installComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
                val glassOptions = remember {
                    ParamStylePreset.all.map { SegmentedOption(it.id, it.label) }
                }
                val activeModeDirtyState = isParamSlotDirty(isNightState)
                val paramSlotDirtyState = isParamSlotDirty(paramSlotNightState)
                LegadoComposeTheme {
                    AppearanceStudioScreen(
                        isNightMode = isNightState,
                        isEInkMode = isEInkState,
                        artSlotNight = artSlotNightState,
                        paramSlotNight = paramSlotNightState,
                        coverSlotNight = coverSlotNightState,
                        artPackages = artPackagesState,
                        paramPackages = paramPackagesState,
                        coverSlotPackages = coverSlotPackagesState,
                        activeDayArtId = activeDayArtIdState,
                        activeNightArtId = activeNightArtIdState,
                        activeDayParamId = activeDayParamIdState,
                        activeNightParamId = activeNightParamIdState,
                        activeDayCoverSlotId = activeDayCoverSlotIdState,
                        activeNightCoverSlotId = activeNightCoverSlotIdState,
                        coverSlotLocked = coverSlotLockedState,
                        cornerScale = cornerScaleState,
                        layoutAlpha = layoutAlphaState,
                        glassMode = glassModeState,
                        glassOptions = glassOptions,
                        glassLevel = glassLevelState,
                        stylePresetId = stylePresetIdState,
                        presetMatched = presetMatchedState,
                        paramDirty = activeModeDirtyState,
                        paramSlotDirty = paramSlotDirtyState,
                        useLegacyTokenPipeline = useLegacyTokenPipelineState,
                        useLegacyPackageManager = useLegacyPackageManagerState,
                        topMenuActions = ::topBarMenuActions,
                        onBack = ::supportFinishAfterTransition,
                        onSelectArtSlotNight = { artSlotNightState = it },
                        onSelectParamSlotNight = { paramSlotNightState = it },
                        onSelectCoverSlotNight = { coverSlotNightState = it },
                        onMountArtPackage = { entry -> mountArtPackage(entry, artSlotNightState) },
                        onMountParamPackage = { entry -> mountParamPackage(entry, paramSlotNightState) },
                        onMountCoverSlotPackage = { entry -> mountCoverSlotPackage(entry, coverSlotNightState) },
                        onToggleCoverSlotLocked = ::toggleCoverSlotLocked,
                        onCreatePackage = ::promptCreatePackage,
                        onImportPackage = ::selectImportPackage,
                        onClonePackage = ::promptClonePackage,
                        onEditArtPackage = { editingArtEntryState = it },
                        onEditParamPackage = { editingParamEntryState = it },
                        onEditCoverSlotPackage = ::openEditCoverSlot,
                        onReshuffleCoverSlotPackage = ::executeReshuffleCoverSlot,
                        onExportPackage = ::exportPackageEntry,
                        onUploadPackage = ::uploadPackageEntry,
                        onDeletePackage = ::promptDeletePackage,
                        onCornerScaleDrag = { step ->
                            cornerScaleState = sliderStepToCornerScale(step)
                        },
                        onCornerScaleCommit = {
                            commitCornerScale(cornerScaleState)
                        },
                        onLayoutAlphaDrag = { alpha ->
                            layoutAlphaState = alpha.coerceIn(0, 100)
                        },
                        onLayoutAlphaCommit = {
                            commitLayoutAlpha(layoutAlphaState)
                        },
                        onSelectGlassMode = ::applyStylePreset,
                        onGlassLevelDrag = { level ->
                            glassLevelState = level.coerceIn(0, 100)
                        },
                        onGlassLevelCommit = {
                            commitGlassLevel(glassLevelState)
                        },
                        onToggleLegacyTokenPipeline = ::toggleLegacyTokenPipeline,
                        onToggleLegacyPackageManager = ::toggleLegacyPackageManager
                    )

                    pendingParamImportFileState?.let { pendingFile ->
                        ParamImportLayerDialog(
                            onDismiss = {
                                pendingFile.delete()
                                pendingParamImportFileState = null
                            },
                            onConfirm = { applySurface, applyLayout ->
                                pendingParamImportFileState = null
                                executeUnifiedImport(pendingFile, applySurface, applyLayout, customName = null)
                            }
                        )
                    }

                    importConflictTargetState?.let { target ->
                        PackageNamePromptDialog(
                            title = "导入包重名冲突",
                            subtitle = "本地已存在名为「${target.conflictName}」且内容不同的包，请修改名称后导入：",
                            initialName = UnifiedPackageRepository.suggestUniquePackageName(
                                target.existingNames,
                                target.conflictName
                            ),
                            existingNames = target.existingNames,
                            confirmText = "改名导入",
                            onDismiss = {
                                target.file.delete()
                                importConflictTargetState = null
                            },
                            onConfirm = { newName ->
                                importConflictTargetState = null
                                executeUnifiedImport(
                                    target.file,
                                    target.applySurface,
                                    target.applyLayout,
                                    customName = newName
                                )
                            }
                        )
                    }

                    createTargetState?.let { target ->
                        val existingNames = existingNamesForKind(target.kind)
                        val title = when (target.kind) {
                            PackageKind.ART -> "新建美术资源包"
                            PackageKind.PARAM -> "新建参数设置包"
                            PackageKind.COVER_SLOT -> "新建书架封面包"
                            else -> "新建外观包"
                        }
                        val subtitle = if (target.kind == PackageKind.COVER_SLOT) {
                            "将创建空书架封面包并打开编辑器配置图集与兜底封面（同类型内包名唯一）："
                        } else {
                            "将从当前界面状态捕获并生成新包（同类型内包名唯一）："
                        }
                        PackageNamePromptDialog(
                            title = title,
                            subtitle = subtitle,
                            initialName = target.suggestedName,
                            existingNames = existingNames,
                            confirmText = "创建",
                            onDismiss = { createTargetState = null },
                            onConfirm = { newName ->
                                createTargetState = null
                                executeCreatePackage(target.kind, newName)
                            }
                        )
                    }

                    cloneTargetState?.let { target ->
                        val existingNames = existingNamesForKind(target.kind)
                        PackageNamePromptDialog(
                            title = "复制包（写时复制克隆）",
                            subtitle = "基于「${target.source.manifest.name}」创建派生包（仅存储增量修改文件，导出时自动物化）：",
                            initialName = target.suggestedName,
                            existingNames = existingNames,
                            confirmText = "复制并编辑",
                            onDismiss = { cloneTargetState = null },
                            onConfirm = { newName ->
                                cloneTargetState = null
                                executeClonePackage(target.kind, target.source.manifest.id, newName)
                            }
                        )
                    }

                    deleteTargetState?.let { target ->
                        DeletePackageConfirmDialog(
                            packageName = target.entry.manifest.name,
                            mountedSlots = target.mountedSlots,
                            onDismiss = { deleteTargetState = null },
                            onConfirm = {
                                deleteTargetState = null
                                executeDeletePackage(target.kind, target.entry.manifest.id)
                            }
                        )
                    }

                    editingArtEntryState?.let { entry ->
                        val artBaseDir = entry.manifest.basePackageId?.let { baseId ->
                            artPackagesState.firstOrNull { it.manifest.id == baseId }?.dir
                        }
                        ArtPackageEditorDialog(
                            entry = entry,
                            existingNames = artPackagesState.map { it.manifest.name },
                            preferNightSlot = artSlotNightState,
                            baseDir = artBaseDir,
                            onPickAssetFile = { _, onPicked ->
                                pendingAssetExpectFont = false
                                pendingAssetFileCallback = onPicked
                                pickAssetFileLauncher.launch {
                                    mode = HandleFileContract.FILE
                                    title = "选择美术资源文件"
                                }
                            },
                            onPickFontFile = { onPicked ->
                                pendingAssetExpectFont = true
                                pendingAssetFileCallback = onPicked
                                pickAssetFileLauncher.launch {
                                    mode = HandleFileContract.FILE
                                    title = "选择字体文件 (.ttf / .otf / .ttc)"
                                    allowExtensions = arrayOf("ttf", "otf", "ttc")
                                }
                            },
                            onDismiss = { editingArtEntryState = null },
                            onSave = { newName, updatedArt ->
                                editingArtEntryState = null
                                executeSaveEditedArt(entry.manifest.id, newName, updatedArt)
                            }
                        )
                    }

                    pendingRecoveredParamDraftState?.let { draft ->
                        val style = rememberAppDialogStyle()
                        val dialogPalette = style.toMiuixPalette()
                        Dialog(onDismissRequest = { pendingRecoveredParamDraftState = null }) {
                            AppDialogFrame(
                                title = "恢复未保存的参数包草稿？",
                                content = {
                                    Text(
                                        text = "检测到上次编辑「${draft.packageName.ifBlank { draft.packageId }}」时未保存退出，是否恢复草稿继续编辑？",
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                actions = {
                                    LegadoMiuixActionButton(
                                        text = "丢弃草稿",
                                        palette = dialogPalette,
                                        onClick = {
                                            pendingRecoveredParamDraftState = null
                                            UnifiedPackageDraftStore.clearParamDraft(this@AppearanceKitActivity)
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    LegadoMiuixActionButton(
                                        text = "恢复编辑",
                                        palette = dialogPalette,
                                        primary = true,
                                        onClick = {
                                            pendingRecoveredParamDraftState = null
                                            val matched = paramPackagesState.firstOrNull {
                                                it.manifest.id == draft.packageId
                                            }
                                            if (matched != null) {
                                                recoveredParamDraftPairState = draft.packageName to draft.payload
                                                editingParamEntryState = matched
                                            } else {
                                                UnifiedPackageDraftStore.clearParamDraft(this@AppearanceKitActivity)
                                            }
                                        }
                                    )
                                }
                            )
                        }
                    }

                    editingParamEntryState?.let { entry ->
                        val isMountedActive = entry.manifest.id ==
                            (if (isNightState) activeNightParamIdState else activeDayParamIdState)
                        val isParamDirtyForEntry = UnifiedPackageRepository.isParamDirty(
                            this@AppearanceKitActivity,
                            isNight = isNightState,
                            packageId = entry.manifest.id
                        )
                        ParamPackageEditorDialog(
                            entry = entry,
                            existingNames = paramPackagesState.map { it.manifest.name },
                            isMountedActive = isMountedActive,
                            isParamDirty = isParamDirtyForEntry,
                            recoveredDraft = recoveredParamDraftPairState,
                            onLiveRuntimeChanged = ::syncStudioRuntimeStates,
                            onDismiss = {
                                recoveredParamDraftPairState = null
                                editingParamEntryState = null
                            },
                            onSave = { newName, updatedParam ->
                                recoveredParamDraftPairState = null
                                editingParamEntryState = null
                                executeSaveEditedParam(entry.manifest.id, newName, updatedParam)
                            }
                        )
                    }

                    editingCoverSlotEntryState?.let { entry ->
                        CoverSlotPackageEditorDialog(
                            entry = entry,
                            existingNames = coverSlotPackagesState.map { it.manifest.name },
                            showTargetHintBanner = !coverSlotTargetHintDismissedState,
                            onDismissTargetHint = {
                                coverSlotTargetHintDismissedState = true
                                putPrefBoolean(PreferKey.coverSlotTargetHintDismissed, true)
                            },
                            onReshuffle = { executeReshuffleCoverSlot(entry) },
                            onPickSingleImage = { _, onPicked ->
                                pendingAssetFileCallback = onPicked
                                pickAssetFileLauncher.launch {
                                    mode = HandleFileContract.FILE
                                    title = "选择封面图片"
                                    allowExtensions = arrayOf("jpg", "jpeg", "png", "webp", "bmp", "gif")
                                }
                            },
                            onPickMultipleImages = { onPicked ->
                                pendingMultiImageCallback = onPicked
                                pickMultipleImagesLauncher.launch("image/*")
                            },
                            onDismiss = { editingCoverSlotEntryState = null },
                            onSave = { newName, updatedSlot ->
                                editingCoverSlotEntryState = null
                                executeSaveEditedCoverSlot(entry.manifest.id, newName, updatedSlot)
                            }
                        )
                    }
                }
            }
        }

    private fun syncStudioRuntimeStates() {
        val night = AppConfig.isNightTheme
        val eInk = AppConfig.isEInkMode
        isNightState = night
        isEInkState = eInk
        cornerScaleState = AppConfig.uiCornerScale
        layoutAlphaState = AppConfig.uiLayoutAlpha
        val storedGlassMode = getPrefString(PreferKey.exploreGlassEffectMode, "") ?: ""
        val legacyGlassEnabled = getPrefBoolean(PreferKey.exploreGlassEnabled, true)
        val resolvedGlassMode = resolveExploreGlassMode(storedGlassMode, legacyGlassEnabled)
        glassModeState = resolvedGlassMode
        val frosted = getPrefInt(PreferKey.frostedGlassLevel, AppConfig.frostedGlassLevel)
        val liquid = getPrefInt(PreferKey.liquidGlassLevel, AppConfig.liquidGlassLevel)
        glassLevelState = GlassMaterialPreset.levelFor(resolvedGlassMode, frosted, liquid).coerceIn(0, 100)
        presetMatchedState = ParamStylePreset.readRuntimePresetMatched(this, night)
        stylePresetIdState = ParamStylePreset.resolveEffectivePresetId(
            presetMatched = presetMatchedState,
            stylePresetId = ParamStylePreset.readRuntimePresetId(this, night),
            materialMode = resolvedGlassMode
        ).orEmpty()
        paramDayDirtyState = UnifiedPackageRepository.isParamDirty(this, isNight = false)
        paramNightDirtyState = UnifiedPackageRepository.isParamDirty(this, isNight = true)
        paramDirtyDayPkgIdState = UnifiedPackageRepository.paramDirtyPackageId(this, isNight = false)
        paramDirtyNightPkgIdState = UnifiedPackageRepository.paramDirtyPackageId(this, isNight = true)
        paramDirtyState = isParamSlotDirty(night)
    }

    private fun isParamSlotDirty(night: Boolean): Boolean {
        val dirty = if (night) paramNightDirtyState else paramDayDirtyState
        if (!dirty) return false
        val dirtyPkgId = if (night) paramDirtyNightPkgIdState else paramDirtyDayPkgIdState
        val activePkgId = if (night) activeNightParamIdState else activeDayParamIdState
        return dirtyPkgId.isNotEmpty() && dirtyPkgId == activePkgId
    }

    private fun refreshStudioState() {
        updateCloudContainerState()
        syncStudioRuntimeStates()
        useLegacyTokenPipelineState = getPrefBoolean(PreferKey.useLegacyTokenPipeline, false)
        useLegacyPackageManagerState = getPrefBoolean(PreferKey.useLegacyPackageManager, false)
        coverSlotTargetHintDismissedState = getPrefBoolean(PreferKey.coverSlotTargetHintDismissed, false)

        lifecycleScope.launch {
            LegacyPackageMigrator.migrateLocalPackagesIfNeeded(this@AppearanceKitActivity)
            UnifiedPackageRepository.ensureDefaultPackagesExist(this@AppearanceKitActivity)
            val arts = UnifiedPackageRepository.listArtPackages()
            val params = UnifiedPackageRepository.listParamPackages()
            val coverSlots = UnifiedPackageRepository.listCoverSlotPackages()
            artPackagesState = arts
            paramPackagesState = params
            coverSlotPackagesState = coverSlots
            activeDayArtIdState = UnifiedPackageRepository.activeArtPackageId(this@AppearanceKitActivity, false)
            activeNightArtIdState = UnifiedPackageRepository.activeArtPackageId(this@AppearanceKitActivity, true)
            activeDayParamIdState = UnifiedPackageRepository.activeParamPackageId(this@AppearanceKitActivity, false)
            activeNightParamIdState = UnifiedPackageRepository.activeParamPackageId(this@AppearanceKitActivity, true)
            activeDayCoverSlotIdState = UnifiedPackageRepository.activeCoverSlotPackageId(this@AppearanceKitActivity, false)
            activeNightCoverSlotIdState = UnifiedPackageRepository.activeCoverSlotPackageId(this@AppearanceKitActivity, true)
            coverSlotLockedState = UnifiedPackageRepository.isCoverSlotLocked(this@AppearanceKitActivity)
            if (!hasCheckedRecoveredDraft) {
                hasCheckedRecoveredDraft = true
                val draft = UnifiedPackageDraftStore.loadParamDraft(this@AppearanceKitActivity)
                if (draft != null) {
                    if (params.any { it.manifest.id == draft.packageId }) {
                        pendingRecoveredParamDraftState = draft
                    } else {
                        UnifiedPackageDraftStore.clearParamDraft(this@AppearanceKitActivity)
                    }
                }
            }
        }
    }

    private fun existingNamesForKind(kind: PackageKind): List<String> {
        return when (kind) {
            PackageKind.ART -> artPackagesState.map { it.manifest.name }
            PackageKind.PARAM -> paramPackagesState.map { it.manifest.name }
            PackageKind.COVER_SLOT -> coverSlotPackagesState.map { it.manifest.name }
            else -> emptyList()
        }
    }

    private fun mountArtPackage(entry: UnifiedPackageRepository.StoredEntry, forNight: Boolean) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.mountArtPackage(
                    context = this@AppearanceKitActivity,
                    entry = entry,
                    forNight = forNight
                )
            }.onSuccess {
                refreshStudioState()
                toastOnUi(R.string.success)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun mountParamPackage(entry: UnifiedPackageRepository.StoredEntry, forNight: Boolean) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.mountParamPackage(
                    context = this@AppearanceKitActivity,
                    entry = entry,
                    forNight = forNight,
                    applyGeometryGlobal = true
                )
            }.onSuccess {
                refreshStudioState()
                toastOnUi(R.string.success)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun mountCoverSlotPackage(entry: UnifiedPackageRepository.StoredEntry, forNight: Boolean) {
        lifecycleScope.launch {
            runCatching {
                val lock = if (entry.manifest.id != UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID) {
                    true
                } else {
                    null
                }
                UnifiedPackageRepository.mountCoverSlotPackage(
                    context = this@AppearanceKitActivity,
                    entry = entry,
                    forNight = forNight,
                    lockCoverSlot = lock
                )
            }.onSuccess {
                refreshStudioState()
                toastOnUi(R.string.success)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun toggleCoverSlotLocked(locked: Boolean) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.setCoverSlotFollowArt(
                    context = this@AppearanceKitActivity,
                    followArt = !locked
                )
            }.onSuccess {
                refreshStudioState()
                toastOnUi(if (locked) "已切换为独立固定书架封面包" else "已切换为跟随美术包推荐封面")
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun openEditCoverSlot(entry: UnifiedPackageRepository.StoredEntry) {
        if (entry.manifest.id == UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID) {
            toastOnUi("内置默认「原生书架封面」不可直接修改，请复制后自定义")
            promptClonePackage(PackageKind.COVER_SLOT, entry)
            return
        }
        editingCoverSlotEntryState = entry
    }

    private fun promptCreatePackage(kind: PackageKind) {
        val existing = existingNamesForKind(kind)
        val base = when (kind) {
            PackageKind.ART -> "自定义美术包"
            PackageKind.PARAM -> "自定义参数包"
            PackageKind.COVER_SLOT -> "自定义书架封面包"
            else -> "自定义包"
        }
        createTargetState = CreateDialogTarget(
            kind = kind,
            suggestedName = UnifiedPackageRepository.suggestUniquePackageName(existing, base)
        )
    }

    private fun executeCreatePackage(kind: PackageKind, newName: String) {
        lifecycleScope.launch {
            runCatching {
                when (kind) {
                    PackageKind.ART -> {
                        val created = UnifiedPackageRepository.captureArtFromCurrent(
                            context = this@AppearanceKitActivity,
                            name = newName,
                            enforceUniqueName = true
                        )
                        UnifiedPackageRepository.mountArtPackage(
                            context = this@AppearanceKitActivity,
                            entry = created,
                            forNight = artSlotNightState
                        )
                        created
                    }
                    PackageKind.PARAM -> {
                        val created = UnifiedPackageRepository.captureParamFromCurrent(
                            context = this@AppearanceKitActivity,
                            name = newName,
                            enforceUniqueName = true,
                            isNight = paramSlotNightState
                        )
                        UnifiedPackageRepository.mountParamPackage(
                            context = this@AppearanceKitActivity,
                            entry = created,
                            forNight = paramSlotNightState,
                            applyGeometryGlobal = true
                        )
                        created
                    }
                    PackageKind.COVER_SLOT -> {
                        val rememberedTarget = getPrefString(PreferKey.lastCoverSlotApplyTarget)
                            ?.takeIf { it.isNotBlank() }
                        val created = UnifiedPackageRepository.createEmptyPackage(
                            kind = PackageKind.COVER_SLOT,
                            name = newName,
                            enforceUniqueName = true,
                            initialCoverSlotApplyTarget = rememberedTarget
                        )
                        UnifiedPackageRepository.mountCoverSlotPackage(
                            context = this@AppearanceKitActivity,
                            entry = created,
                            forNight = coverSlotNightState,
                            lockCoverSlot = true
                        )
                        created
                    }
                    else -> throw IllegalArgumentException("Unsupported package kind: ${kind.id}")
                }
            }.onSuccess { created ->
                refreshStudioState()
                if (kind == PackageKind.COVER_SLOT) {
                    editingCoverSlotEntryState = created
                } else {
                    toastOnUi(R.string.success)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun promptClonePackage(kind: PackageKind, source: UnifiedPackageRepository.StoredEntry) {
        val existing = existingNamesForKind(kind)
        cloneTargetState = CloneDialogTarget(
            kind = kind,
            source = source,
            suggestedName = UnifiedPackageRepository.suggestUniquePackageName(existing, source.manifest.name)
        )
    }

    private fun executeClonePackage(kind: PackageKind, sourceId: String, newName: String) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.clonePackageCoW(kind, sourceId, newName)
            }.onSuccess { cloned ->
                refreshStudioState()
                when (kind) {
                    PackageKind.ART -> editingArtEntryState = cloned
                    PackageKind.PARAM -> editingParamEntryState = cloned
                    PackageKind.COVER_SLOT -> editingCoverSlotEntryState = cloned
                    else -> Unit
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun executeSaveEditedArt(entryId: String, newName: String, updatedArt: ArtPackagePayload) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.saveEditedArtPackage(
                    context = this@AppearanceKitActivity,
                    entryId = entryId,
                    newName = newName,
                    updatedArt = updatedArt
                )
            }.onSuccess {
                refreshStudioState()
                toastOnUi(R.string.success)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun executeSaveEditedParam(entryId: String, newName: String, updatedParam: ParamPackagePayload) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.saveEditedParamPackage(
                    context = this@AppearanceKitActivity,
                    entryId = entryId,
                    newName = newName,
                    updatedParam = updatedParam
                )
            }.onSuccess {
                refreshStudioState()
                toastOnUi(R.string.success)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun executeSaveEditedCoverSlot(
        entryId: String,
        newName: String,
        updatedCoverSlot: CoverSlotPackagePayload
    ) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.saveEditedCoverSlotPackage(
                    context = this@AppearanceKitActivity,
                    entryId = entryId,
                    newName = newName,
                    updatedCoverSlot = updatedCoverSlot
                )
            }.onSuccess {
                val normalizedTarget = CoverSlotApplyTarget.normalize(
                    updatedCoverSlot.applyTarget,
                    defaultValue = CoverSlotApplyTarget.DEFAULT_NEW_PACKAGE
                )
                putPrefString(PreferKey.lastCoverSlotApplyTarget, normalizedTarget)
                if (normalizedTarget != CoverSlotApplyTarget.DEFAULT_NEW_PACKAGE && !coverSlotTargetHintDismissedState) {
                    coverSlotTargetHintDismissedState = true
                    putPrefBoolean(PreferKey.coverSlotTargetHintDismissed, true)
                }
                refreshStudioState()
                toastOnUi(R.string.success)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun executeReshuffleCoverSlot(entry: UnifiedPackageRepository.StoredEntry) {
        CoverCollectionManager.reshuffle(entry.manifest.id)
        postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, isNightState)
        postEvent(EventBus.MAIN_THEME_BACKGROUND_CHANGED, isNightState)
        toastOnUi("已重新洗牌封面分配")
    }

    private fun promptDeletePackage(kind: PackageKind, entry: UnifiedPackageRepository.StoredEntry) {
        if (kind == PackageKind.COVER_SLOT && entry.manifest.id == UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID) {
            toastOnUi("内置默认「原生书架封面」不可删除")
            return
        }
        val list = when (kind) {
            PackageKind.ART -> artPackagesState
            PackageKind.PARAM -> paramPackagesState
            PackageKind.COVER_SLOT -> coverSlotPackagesState
            else -> emptyList()
        }
        if (list.size <= 1) {
            toastOnUi("至少需保留 1 个预设包，无法删除最后一个包")
            return
        }
        deleteTargetState = DeleteDialogTarget(
            kind = kind,
            entry = entry,
            mountedSlots = UnifiedPackageRepository.getMountedSlotLabels(this, entry.manifest.id)
        )
    }

    private fun executeDeletePackage(kind: PackageKind, entryId: String) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.deletePackage(this@AppearanceKitActivity, kind, entryId)
            }.onSuccess { result ->
                refreshStudioState()
                if (result.affectedSlots.isNotEmpty() && result.fallbackEntry != null) {
                    toastOnUi("已删除，[${result.affectedSlots.joinToString("、")}] 已回退至「${result.fallbackEntry.manifest.name}」")
                } else {
                    toastOnUi(R.string.delete_success)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun exportPackageEntry(entry: UnifiedPackageRepository.StoredEntry) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.exportEntryZip(entry)
            }.onSuccess { zipFile ->
                val suffix = when (entry.manifest.kind) {
                    PackageKind.ART -> "lart.zip"
                    PackageKind.PARAM -> "lparam.zip"
                    PackageKind.COVER_SLOT -> "lcover.zip"
                    else -> "zip"
                }
                PackageManageUiDelegate.launchExportZip(
                    exportPackage,
                    zipFile,
                    "${entry.manifest.name}.$suffix"
                )
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun markActiveParamDirtyState(night: Boolean) {
        val activeId = if (night) activeNightParamIdState else activeDayParamIdState
        UnifiedPackageRepository.markParamDirty(this, true, isNight = night, packageId = activeId)
        if (night) {
            paramNightDirtyState = true
            paramDirtyNightPkgIdState = activeId
        } else {
            paramDayDirtyState = true
            paramDirtyDayPkgIdState = activeId
        }
        if (night == isNightState) {
            paramDirtyState = true
        }
    }

    private fun commitCornerScale(scale: Float) {
        val clamped = scale.coerceIn(0f, 3f)
        val night = isNightState
        markActiveParamDirtyState(night)
        lifecycleScope.launch {
            runCatching {
                ThemePackageManager.updateActiveRuntimeOverride(
                    context = this@AppearanceKitActivity,
                    isNightTheme = night
                ) { config ->
                    config.copy(uiCornerScale = clamped)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun commitLayoutAlpha(alpha: Int) {
        val clamped = alpha.coerceIn(0, 100)
        val night = isNightState
        ParamStylePreset.clearRuntimePresetMatch(this, night)
        markActiveParamDirtyState(night)
        presetMatchedState = false
        stylePresetIdState = ""
        lifecycleScope.launch {
            runCatching {
                ThemePackageManager.updateActiveRuntimeOverride(
                    context = this@AppearanceKitActivity,
                    isNightTheme = night
                ) { config ->
                    config.copy(uiLayoutAlpha = clamped)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun applyStylePreset(presetId: String) {
        val night = isNightState
        val applied = PrefBatchTransaction.run(this) {
            ParamStylePreset.applyToRuntimePrefs(this, presetId, night)?.also {
                markActiveParamDirtyState(night)
            }
        } ?: return
        layoutAlphaState = applied.surfaceAlpha
        glassModeState = applied.materialMode
        glassLevelState = GlassMaterialPreset.levelFor(
            applied.materialMode,
            applied.frostedLevel,
            applied.liquidLevel
        ).coerceIn(0, 100)
        stylePresetIdState = applied.id
        presetMatchedState = true
        postEvent(EventBus.MAIN_THEME_BACKGROUND_CHANGED, night)
        postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, night)
    }

    private fun commitGlassLevel(level: Int) {
        val clamped = level.coerceIn(0, 100)
        val night = isNightState
        PrefBatchTransaction.run(this) {
            putPrefInt(PreferKey.frostedGlassLevel, clamped)
            putPrefInt(PreferKey.liquidGlassLevel, clamped)
            ParamStylePreset.clearRuntimePresetMatch(this, night)
            markActiveParamDirtyState(night)
        }
        presetMatchedState = false
        stylePresetIdState = ""
        postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, night)
    }

    private fun toggleLegacyTokenPipeline(enabled: Boolean) {
        useLegacyTokenPipelineState = enabled
        putPrefBoolean(PreferKey.useLegacyTokenPipeline, enabled)
        recomputeThemeUiSignatureAfterBatch()
        postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, isNightState)
    }

    private fun toggleLegacyPackageManager(enabled: Boolean) {
        useLegacyPackageManagerState = enabled
        putPrefBoolean(PreferKey.useLegacyPackageManager, enabled)
        recomputeThemeUiSignatureAfterBatch()
        postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, isNightState)
    }

    private fun selectImportPackage() {
        importPackage.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.appearance_kit_import)
            allowExtensions = arrayOf("red", "zip", "json")
        }
    }

    private fun importAppearanceKit(uri: Uri) {
        lifecycleScope.launch {
            runCatching {
                val file = PackageManageUiDelegate.stageImportUriToTempFile(
                    context = this@AppearanceKitActivity,
                    uri = uri,
                    dirName = "uiPackageImport",
                    filePrefix = "import_appearance_pkg",
                    extension = "zip"
                )
                val kind = UnifiedPackageRepository.peekKind(file)
                if (kind == PackageKind.PARAM || kind == PackageKind.KIT) {
                    pendingParamImportFileState = file
                } else {
                    executeUnifiedImport(file, applySurface = true, applyLayout = false, customName = null)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun executeUnifiedImport(
        file: File,
        applySurface: Boolean,
        applyLayout: Boolean,
        customName: String?
    ) {
        lifecycleScope.launch {
            runCatching {
                val result = UnifiedPackageRepository.importFile(
                    context = this@AppearanceKitActivity,
                    file = file,
                    importSurface = applySurface,
                    importLayout = applyLayout,
                    customNameOverride = customName
                )
                if (result.nameConflictName != null) {
                    val kind = UnifiedPackageRepository.peekKind(file)
                    val existingNames = existingNamesForKind(kind ?: PackageKind.ART)
                    importConflictTargetState = ImportConflictTarget(
                        file = file,
                        applySurface = applySurface,
                        applyLayout = applyLayout,
                        conflictName = result.nameConflictName,
                        existingNames = existingNames
                    )
                    return@runCatching null
                }
                file.delete()
                result.duplicateArt?.let { dup ->
                    UnifiedPackageRepository.mountArtPackage(
                        context = this@AppearanceKitActivity,
                        entry = dup,
                        forNight = artSlotNightState
                    )
                }
                result.duplicateParam?.let { dup ->
                    UnifiedPackageRepository.mountParamPackage(
                        context = this@AppearanceKitActivity,
                        entry = dup,
                        forNight = paramSlotNightState,
                        applyGeometryGlobal = applySurface
                    )
                }
                result.duplicateCoverSlot?.let { dup ->
                    UnifiedPackageRepository.mountCoverSlotPackage(
                        context = this@AppearanceKitActivity,
                        entry = dup,
                        forNight = coverSlotNightState,
                        lockCoverSlot = true
                    )
                }
                result.importedArt?.let {
                    UnifiedPackageRepository.mountArtPackage(
                        context = this@AppearanceKitActivity,
                        entry = it,
                        forNight = artSlotNightState
                    )
                }
                result.importedParam?.let {
                    UnifiedPackageRepository.mountParamPackage(
                        context = this@AppearanceKitActivity,
                        entry = it,
                        forNight = paramSlotNightState,
                        applyGeometryGlobal = applySurface
                    )
                }
                result.importedCoverSlot?.let {
                    UnifiedPackageRepository.mountCoverSlotPackage(
                        context = this@AppearanceKitActivity,
                        entry = it,
                        forNight = coverSlotNightState,
                        lockCoverSlot = true
                    )
                }
                result
            }.onSuccess { result ->
                if (result == null) return@onSuccess
                refreshStudioState()
                val newItems = listOfNotNull(
                    result.importedArt?.manifest?.name,
                    result.importedParam?.manifest?.name,
                    result.importedCoverSlot?.manifest?.name
                )
                val reusedItems = listOfNotNull(
                    result.duplicateArt?.manifest?.name,
                    result.duplicateParam?.manifest?.name,
                    result.duplicateCoverSlot?.manifest?.name
                )
                val message = when {
                    newItems.isNotEmpty() && reusedItems.isNotEmpty() ->
                        "已导入「${newItems.joinToString("、")}」，并复用相同内容的「${reusedItems.joinToString("、")}」"
                    newItems.isNotEmpty() ->
                        "成功导入并挂载「${newItems.joinToString("、")}」"
                    reusedItems.isNotEmpty() ->
                        "已存在相同内容的包「${reusedItems.joinToString("、")}」，已直接挂载"
                    result.legacyTotal > 0 ->
                        "已从旧版套件转换导入 ${result.legacyTotal} 项配置"
                    else ->
                        "未识别到可导入的美术包、参数包或书架封面包"
                }
                toastOnUi(message)
            }.onFailure {
                file.delete()
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun uploadPackageEntry(entry: UnifiedPackageRepository.StoredEntry) {
        val type = when (entry.manifest.kind) {
            PackageKind.ART -> WebDavTaskType.ART_PACKAGE_UPLOAD
            PackageKind.PARAM -> WebDavTaskType.PARAM_PACKAGE_UPLOAD
            PackageKind.COVER_SLOT -> WebDavTaskType.COVER_SLOT_PACKAGE_UPLOAD
            else -> WebDavTaskType.ART_PACKAGE_UPLOAD
        }
        val queued = WebDavTaskManager.enqueueUpload(
            key = "unified_upload:${entry.manifest.kind.id}:${entry.manifest.id}",
            name = entry.manifest.name,
            type = type,
            runningMessage = "正在上传至云端...",
            successMessage = "已上传至云端"
        ) {
            UnifiedPackageRepository.uploadEntry(
                entry = entry,
                containerId = cloudContainerId,
                scope = S3ContainerScope.UI_PACKAGE.key
            )
        }
        if (queued) {
            toastOnUi("已加入云端上传队列")
            showSyncTasks()
        } else {
            toastOnUi("该外观包正在上传中")
        }
    }

    private fun selectCloudContainer() {
        val actions = PackageManageUiDelegate.buildContainerSelectorActions(
            context = this,
            scope = S3ContainerScope.UI_PACKAGE.key,
            currentSelectedId = cloudContainerId
        ) {
            updateCloudContainerState()
        }
        if (actions.isEmpty()) return
        showComposeChoiceListDialog(
            title = getString(R.string.s3_bucket),
            labels = actions.map { it.text },
            selectedIndex = actions.indexOfFirst { it.checked }.coerceAtLeast(0)
        ) { idx ->
            actions.getOrNull(idx)?.onClick?.invoke()
        }
    }

    private fun showCloudPackagesMenu() {
        lifecycleScope.launch {
            runCatching {
                val arts = UnifiedPackageRepository.listCloudPackages(
                    kind = PackageKind.ART,
                    containerId = cloudContainerId,
                    scope = S3ContainerScope.UI_PACKAGE.key
                ).map { PackageKind.ART to it }
                val params = UnifiedPackageRepository.listCloudPackages(
                    kind = PackageKind.PARAM,
                    containerId = cloudContainerId,
                    scope = S3ContainerScope.UI_PACKAGE.key
                ).map { PackageKind.PARAM to it }
                val coverSlots = UnifiedPackageRepository.listCloudPackages(
                    kind = PackageKind.COVER_SLOT,
                    containerId = cloudContainerId,
                    scope = S3ContainerScope.UI_PACKAGE.key
                ).map { PackageKind.COVER_SLOT to it }
                arts + params + coverSlots
            }.onSuccess { remoteItems ->
                if (remoteItems.isEmpty()) {
                    toastOnUi("云端 uiPackages/{art,param,cover_slot}/ 目录暂无可用外观包")
                    return@onSuccess
                }
                showComposeChoiceListDialog(
                    title = "云端外观包（点击下载并导入）",
                    labels = remoteItems.map { (kind, file) ->
                        val prefix = when (kind) {
                            PackageKind.ART -> "[美术]"
                            PackageKind.PARAM -> "[参数]"
                            PackageKind.COVER_SLOT -> "[封面]"
                            else -> "[外观]"
                        }
                        "$prefix ${file.displayName.removeSuffix(".zip")}"
                    },
                    selectedIndex = -1
                ) { idx ->
                    val chosen = remoteItems.getOrNull(idx) ?: return@showComposeChoiceListDialog
                    downloadCloudPackage(chosen.first, chosen.second)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun downloadCloudPackage(kind: PackageKind, remoteFile: CloudStorageFile) {
        lifecycleScope.launch {
            runCatching {
                UnifiedPackageRepository.downloadAndImportCloudPackage(
                    context = this@AppearanceKitActivity,
                    kind = kind,
                    remoteName = remoteFile.displayName,
                    importSurface = true,
                    importLayout = false,
                    containerId = cloudContainerId,
                    scope = S3ContainerScope.UI_PACKAGE.key
                )
            }.onSuccess { result ->
                if (result.nameConflictName != null) {
                    toastOnUi("本地已有同名不同内容包「${result.nameConflictName}」，已取消覆盖")
                    return@onSuccess
                }
                result.duplicateArt?.let {
                    UnifiedPackageRepository.mountArtPackage(this@AppearanceKitActivity, it, artSlotNightState)
                }
                result.importedArt?.let {
                    UnifiedPackageRepository.mountArtPackage(this@AppearanceKitActivity, it, artSlotNightState)
                }
                result.duplicateParam?.let {
                    UnifiedPackageRepository.mountParamPackage(this@AppearanceKitActivity, it, paramSlotNightState, applyGeometryGlobal = true)
                }
                result.importedParam?.let {
                    UnifiedPackageRepository.mountParamPackage(this@AppearanceKitActivity, it, paramSlotNightState, applyGeometryGlobal = true)
                }
                result.duplicateCoverSlot?.let {
                    UnifiedPackageRepository.mountCoverSlotPackage(this@AppearanceKitActivity, it, coverSlotNightState, lockCoverSlot = true)
                }
                result.importedCoverSlot?.let {
                    UnifiedPackageRepository.mountCoverSlotPackage(this@AppearanceKitActivity, it, coverSlotNightState, lockCoverSlot = true)
                }
                refreshStudioState()
                toastOnUi("已从云端下载并挂载「${remoteFile.displayName.removeSuffix(".zip")}」")
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun showSyncTasks() {
        showPackageSyncTaskDialog(
            setOf(
                WebDavTaskType.ART_PACKAGE_UPLOAD,
                WebDavTaskType.PARAM_PACKAGE_UPLOAD,
                WebDavTaskType.COVER_SLOT_PACKAGE_UPLOAD,
                WebDavTaskType.THEME_PACKAGE_UPLOAD,
                WebDavTaskType.TOP_BAR_PACKAGE_UPLOAD,
                WebDavTaskType.NAVIGATION_BAR_PACKAGE_UPLOAD
            )
        )
    }

    companion object : ActivitySearchSource {
        override fun searchEntries(context: android.content.Context): List<SettingsSearchIndex.Entry> = listOf(
            SettingsSearchIndex.Entry(
                ownerKey = "appearanceKit",
                ownerConfigTag = "",
                key = "activity_appearance_kit_art",
                title = "美术资源包（日/夜）",
                summary = "在外观中心自由搭配与编辑主题色板、全套壁纸、启动页图、字体与底栏图标",
                aliases = listOf(
                    "美术包", "美术资源包", "主题包", "主题管理", "配色", "字体", "壁纸",
                    "背景图", "启动页", "图标", "appearance", "theme", "welcome"
                ),
                destination = SearchDestination.Activity(AppearanceKitActivity::class.java.name)
            ),
            SettingsSearchIndex.Entry(
                ownerKey = "appearanceKit",
                ownerConfigTag = "",
                key = "activity_appearance_kit_param",
                title = "参数设置包与外观微调",
                summary = "调整全局及顶栏/底栏/卡片/弹窗四区域材质（实底/透明/磨砂/液态玻璃）、圆角、阴影与密度",
                aliases = listOf(
                    "参数包", "参数设置包", "外观中心", "顶栏包", "底栏包", "发现玻璃", "液态玻璃",
                    "毛玻璃", "实底", "透明", "圆角", "阴影", "密度", "glass", "topbar", "navbar"
                ),
                destination = SearchDestination.Activity(AppearanceKitActivity::class.java.name)
            ),
            SettingsSearchIndex.Entry(
                ownerKey = "appearanceKit",
                ownerConfigTag = "",
                key = "activity_appearance_kit_cover_slot",
                title = "书架封面包（日/夜）",
                summary = "独立配置书架封面图集、应用模式（随机/顺序/混合/仅兜底）、日夜兜底单图与分组默认封面",
                aliases = listOf(
                    "书架封面包", "封面包", "封面集", "默认封面", "分组封面", "cover", "cover_slot"
                ),
                destination = SearchDestination.Activity(AppearanceKitActivity::class.java.name)
            )
        )
    }
}
