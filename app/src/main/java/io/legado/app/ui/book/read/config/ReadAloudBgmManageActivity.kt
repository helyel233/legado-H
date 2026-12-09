package io.legado.app.ui.book.read.config

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReadAloudBgmGroup
import io.legado.app.data.entities.ReadAloudBgmTrack
import io.legado.app.help.readaloud.ReadAloudConfigChangeNotifier
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ReadAloudBgmManageActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var groups by mutableStateOf<List<ReadAloudBgmGroup>>(emptyList())
    private var tracks by mutableStateOf<List<ReadAloudBgmTrack>>(emptyList())
    private var selectedIds by mutableStateOf<Set<Long>>(emptySet())
    private var expandedGroupIds by mutableStateOf<Set<Long>>(emptySet())
    private var expandedGroupsInitialized = false
    private var currentAssetType by mutableStateOf(ReadAloudBgmTrack.TYPE_BGM)
    private var pendingPackageAssetType: String = ReadAloudBgmTrack.TYPE_SFX
    private var pendingExportPackageFile: File? = null
    private var loadJob: Job? = null
    private var importing by mutableStateOf(false)
    private var importingText by mutableStateOf("")

    private val currentAssetLabel: String
        get() = assetLabel(currentAssetType)

    private val importAudio = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            if (importing) return@registerForActivityResult
            val targetType = currentAssetType
            val targetLabel = assetLabel(targetType)
            lifecycleScope.launch {
                setImporting(true, appCtx.getString(R.string.ra_cfg_importing, targetLabel))
                kotlin.runCatching {
                    withContext(Dispatchers.IO) { importTrack(uri, targetType) }
                }.onSuccess {
                    selectedIds = emptySet()
                    notifyAudioChanged()
                    finishImportingAndLoad()
                    toastOnUi(appCtx.getString(R.string.ra_cfg_import_complete))
                }.onFailure {
                    finishImportingAndLoad()
                    toastOnUi(it.localizedMessage ?: appCtx.getString(R.string.ra_cfg_import_failed))
                }
            }
        }
    }

    private val importAudios = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@registerForActivityResult
        if (importing) return@registerForActivityResult
        val targetType = currentAssetType
        val targetLabel = assetLabel(targetType)
        lifecycleScope.launch {
            setImporting(true, appCtx.getString(R.string.ra_cfg_batch_importing, targetLabel))
            var success = 0
            kotlin.runCatching {
                withContext(Dispatchers.IO) {
                    uris.forEach { uri ->
                        runCatching {
                            importTrack(uri, targetType)
                            success += 1
                        }
                    }
                }
            }.onSuccess {
                selectedIds = emptySet()
                if (success > 0) notifyAudioChanged()
                finishImportingAndLoad()
                toastOnUi(appCtx.getString(R.string.ra_cfg_imported, success, targetLabel))
            }.onFailure {
                finishImportingAndLoad()
                toastOnUi(it.localizedMessage ?: appCtx.getString(R.string.ra_cfg_batch_import_failed))
            }
        }
    }

    private val importAudioPackage = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            val assetType = pendingPackageAssetType
            confirmImportAudioPackage(uri, assetType)
        }
    }

    private val exportAudioPackage = registerForActivityResult(HandleFileContract()) { result ->
        pendingExportPackageFile?.delete()
        pendingExportPackageFile = null
        result.uri?.let {
            toastOnUi(appCtx.getString(R.string.ra_cfg_exported_zip, currentAssetLabel))
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                ReadAloudBgmManageScreen(
                currentAssetType = currentAssetType,
                currentAssetLabel = currentAssetLabel,
                rows = buildRows(),
                totalTracks = tracks.size,
                selectedIds = selectedIds,
                importing = importing,
                summaryText = buildSummaryText(),
                trackSubtitle = ::buildTrackSubtitle,
                onSwitchAssetType = ::switchAssetType,
                onShowImportActions = ::showImportActions,
                onExportPackage = ::exportCurrentAudioPackage,
                onAddGroup = { showGroupEditor() },
                onManageGroups = ::showGroupManage,
                onToggleGroup = ::toggleGroup,
                onToggleGroupSelection = ::toggleGroupSelection,
                onToggleTrackSelection = ::toggleTrackSelection,
                onTrackClick = ::showTrackActions,
                onToggleSelectAll = ::toggleSelectAll,
                onInvertSelection = ::invertSelection,
                onMoveSelected = ::moveSelected,
                onDeleteSelected = ::deleteSelected,
                onClearSelection = { selectedIds = emptySet() },
                onBack = ::finish
            )
            }
        }
        load()
    }

    override fun onDestroy() {
        pendingExportPackageFile?.delete()
        pendingExportPackageFile = null
        super.onDestroy()
    }

    private fun buildSummaryText(): String {
        return if (importing) {
            importingText.ifBlank { appCtx.getString(R.string.ra_cfg_importing_2) }
        } else if (tracks.isEmpty()) {
            if (currentAssetType == ReadAloudBgmTrack.TYPE_SFX) {
                appCtx.getString(R.string.ra_cfg_no_sound_effects_yet_import)
            } else {
                appCtx.getString(R.string.ra_cfg_no_background_score_yet_import)
            }
        } else {
            "${tracks.size} 个${currentAssetLabel} · ${groups.size.coerceAtLeast(1)} 个分组 · 已选 ${selectedIds.size}"
        }
    }

    private fun buildTrackSubtitle(track: ReadAloudBgmTrack): String = buildList {
        add(groupName(track.groupId))
        add(track.assetTypeLabel())
        if (track.tags.isNotBlank()) add(track.tags)
        add(appCtx.getString(R.string.ra_cfg_volume, (track.defaultVolume * 100).toInt().coerceIn(0, 100)))
        if (track.durationMs > 0) add("${track.durationMs / 1000}s")
    }.joinToString(" · ")

    private fun showImportActions() {
        if (importing) {
            toastOnUi(importingText.ifBlank { appCtx.getString(R.string.ra_cfg_importing_please_wait) })
            return
        }
        showComposeChoiceListDialog(
            title = appCtx.getString(R.string.ra_cfg_import_smart_audio),
            labels = listOf(
                appCtx.getString(R.string.ra_cfg_batch_import, currentAssetLabel),
                appCtx.getString(R.string.ra_cfg_import_one, currentAssetLabel),
                appCtx.getString(R.string.ra_cfg_import_score_zip),
                appCtx.getString(R.string.ra_cfg_import_sound_effect_zip),
                appCtx.getString(R.string.ra_cfg_new_group),
                appCtx.getString(R.string.ra_cfg_manage_groups)
            )
        ) { index ->
            when (index) {
                0 -> importAudios.launch("audio/*")
                1 -> importAudio.launch {
                    mode = HandleFileContract.FILE
                    title = appCtx.getString(R.string.ra_cfg_import, currentAssetLabel)
                    allowExtensions = arrayOf("mp3", "wav", "m4a", "aac", "ogg", "flac")
                }
                2 -> openAudioPackageImport(ReadAloudBgmTrack.TYPE_BGM)
                3 -> openAudioPackageImport(ReadAloudBgmTrack.TYPE_SFX)
                4 -> showGroupEditor()
                5 -> showGroupManage()
            }
        }
    }

    private fun openAudioPackageImport(assetType: String) {
        if (importing) return
        pendingPackageAssetType = ReadAloudBgmTrack.normalizeAssetType(assetType)
        importAudioPackage.launch {
            mode = HandleFileContract.FILE
            title = appCtx.getString(R.string.ra_cfg_import_zip, assetLabel(pendingPackageAssetType))
            allowExtensions = arrayOf("zip")
        }
    }

    private fun confirmImportAudioPackage(uri: Uri, assetType: String) {
        val normalized = ReadAloudBgmTrack.normalizeAssetType(assetType)
        val label = assetLabel(normalized)
        showComposeChoiceListDialog(
            title = appCtx.getString(R.string.ra_cfg_import_zip_2, label),
            labels = listOf(
                appCtx.getString(R.string.ra_cfg_clear_existing_import, label),
                appCtx.getString(R.string.ra_cfg_append_import)
            )
        ) { index ->
            val replaceOld = index == 0
            lifecycleScope.launch {
                setImporting(true, appCtx.getString(R.string.ra_cfg_importing_zip, label))
                kotlin.runCatching {
                    withContext(Dispatchers.IO) {
                        importAudioPackage(uri, normalized, replaceOld = replaceOld)
                    }
                }.onSuccess { count ->
                    currentAssetType = normalized
                    selectedIds = emptySet()
                    expandedGroupIds = emptySet()
                    expandedGroupsInitialized = false
                    notifyAudioChanged()
                    finishImportingAndLoad()
                    toastOnUi(appCtx.getString(R.string.ra_cfg_imported_2, count, label))
                }.onFailure {
                    finishImportingAndLoad()
                    toastOnUi(it.localizedMessage ?: appCtx.getString(R.string.ra_cfg_audio_package_import_failed))
                }
            }
        }
    }

    private fun exportCurrentAudioPackage() {
        if (importing) {
            toastOnUi(importingText.ifBlank { appCtx.getString(R.string.ra_cfg_processing_please_wait) })
            return
        }
        val assetType = currentAssetType
        val label = assetLabel(assetType)
        lifecycleScope.launch {
            setImporting(true, appCtx.getString(R.string.ra_cfg_preparing_zip, label))
            val result = kotlin.runCatching {
                withContext(Dispatchers.IO) { buildAudioPackageZip(assetType) }
            }
            finishImportingAndLoad()
            result.onSuccess { data ->
                pendingExportPackageFile?.delete()
                pendingExportPackageFile = data
                exportAudioPackage.launch {
                    mode = HandleFileContract.EXPORT
                    title = appCtx.getString(R.string.ra_cfg_export_zip, label)
                    fileData = HandleFileContract.FileData(
                        "${label}包_${System.currentTimeMillis()}.zip",
                        data,
                        "application/zip"
                    )
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: appCtx.getString(R.string.ra_cfg_zip_export_failed, label))
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        val targetType = currentAssetType
        loadJob = lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                appDb.readAloudBgmDao.groupsByType(targetType) to appDb.readAloudBgmDao.enabledTracksByType(targetType)
            }
            if (targetType != currentAssetType) return@launch
            groups = data.first
            tracks = data.second
            val validIds = data.second.mapTo(hashSetOf()) { it.id }
            selectedIds = selectedIds.filterTo(linkedSetOf()) { it in validIds }
            syncExpandedGroups()
        }
    }

    private fun switchAssetType(assetType: String) {
        if (importing) {
            toastOnUi(importingText.ifBlank { appCtx.getString(R.string.ra_cfg_importing_please_wait) })
            return
        }
        val normalized = ReadAloudBgmTrack.normalizeAssetType(assetType)
        if (currentAssetType == normalized) return
        currentAssetType = normalized
        selectedIds = emptySet()
        expandedGroupIds = emptySet()
        expandedGroupsInitialized = false
        load()
    }

    private fun setImporting(value: Boolean, text: String = "") {
        importing = value
        importingText = if (value) text else ""
    }

    private fun finishImportingAndLoad() {
        setImporting(false)
        load()
    }

    private fun assetLabel(assetType: String): String {
        return if (ReadAloudBgmTrack.normalizeAssetType(assetType) == ReadAloudBgmTrack.TYPE_SFX) {
            appCtx.getString(R.string.ra_cfg_sound_effect)
        } else {
            appCtx.getString(R.string.ra_cfg_background_score)
        }
    }

    private fun notifyAudioChanged() {
        ReadAloudConfigChangeNotifier.notifyAudio()
    }

    private fun showGroupEditor(group: ReadAloudBgmGroup? = null) {
        showComposeTextInputDialog(
            title = if (group == null) {
                appCtx.getString(R.string.ra_cfg_new_group)
            } else {
                appCtx.getString(R.string.group_edit)
            },
            hint = appCtx.getString(R.string.group_name),
            initialValue = group?.name.orEmpty(),
            validateInput = { raw ->
                if (raw.trim().isBlank()) {
                    toastOnUi(appCtx.getString(R.string.ra_cfg_group_name_cannot_be_empty))
                    false
                } else {
                    true
                }
            },
            onPositive = { raw ->
                val name = raw.trim()
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val now = System.currentTimeMillis()
                        if (group == null) {
                            appDb.readAloudBgmDao.insertGroup(
                                ReadAloudBgmGroup(
                                    name = name,
                                    assetType = currentAssetType,
                                    sortOrder = (appDb.readAloudBgmDao.maxGroupOrderByType(currentAssetType) ?: 0) + 1,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                        } else {
                            appDb.readAloudBgmDao.updateGroup(group.copy(name = name, updatedAt = now))
                        }
                    }
                    notifyAudioChanged()
                    load()
                }
            }
        )
    }

    private fun showGroupManage() {
        val managedGroups = groups.filterNot { it.isDefaultGroup() }
        if (managedGroups.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.ra_cfg_no_groups))
            return
        }
        showComposeChoiceListDialog(
            title = appCtx.getString(R.string.ra_cfg_manage_groups),
            labels = managedGroups.map { it.displayName() }
        ) { index ->
            val group = managedGroups[index]
            showComposeChoiceListDialog(
                title = group.displayName(),
                labels = listOf(appCtx.getString(R.string.group_edit), appCtx.getString(R.string.ra_cfg_delete_group))
            ) { action ->
                when (action) {
                    0 -> showGroupEditor(group)
                    1 -> confirmDeleteGroup(group)
                }
            }
        }
    }

    private fun confirmDeleteGroup(group: ReadAloudBgmGroup) {
        if (group.isDefaultGroup()) {
            toastOnUi(appCtx.getString(R.string.ra_cfg_default_group_cannot_be_deleted))
            return
        }
        showComposeConfirmDialog(
            title = appCtx.getString(R.string.ra_cfg_delete_group),
            message = appCtx.getString(R.string.ra_cfg_delete_this_group_will_move, group.displayName(), currentAssetLabel),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        appDb.readAloudBgmDao.resetTrackGroup(group.id, currentAssetType)
                        appDb.readAloudBgmDao.deleteGroup(group.id, currentAssetType)
                    }
                    selectedIds = emptySet()
                    notifyAudioChanged()
                    load()
                }
            }
        )
    }

    private suspend fun importTrack(uri: Uri, assetType: String) {
        val normalizedType = ReadAloudBgmTrack.normalizeAssetType(assetType)
        val groupId = ensureDefaultGroup(normalizedType)
        val displayName = displayName(uri).ifBlank { "${normalizedType}-${System.currentTimeMillis()}" }
        val extension = displayName.substringAfterLast('.', "mp3").lowercase()
        val folder = File(filesDir, "readAloudAudio/$normalizedType").apply { mkdirs() }
        val target = File(folder, "${System.currentTimeMillis()}_${displayName.toSafeFileName(extension, normalizedType)}")
        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: error(appCtx.getString(R.string.ra_cfg_cannot_read_audio_file))
        val checksum = target.inputStream().use { MD5Utils.md5Encode(it) }
        val duration = readDuration(target)
        val now = System.currentTimeMillis()
        appDb.readAloudBgmDao.insertTrack(
            ReadAloudBgmTrack(
                groupId = groupId,
                assetType = normalizedType,
                name = displayName.substringBeforeLast('.'),
                fileName = displayName,
                filePath = target.absolutePath,
                checksum = checksum,
                durationMs = duration,
                sortOrder = (appDb.readAloudBgmDao.maxTrackOrder(groupId, normalizedType) ?: 0) + 1,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun importAudioPackage(
        uri: Uri,
        assetType: String,
        replaceOld: Boolean
    ): Int {
        val normalizedType = ReadAloudBgmTrack.normalizeAssetType(assetType)
        val metadata = readAudioPackageMetadata(uri)
        val folder = File(filesDir, "readAloudAudio/$normalizedType").apply { mkdirs() }
        // 上次导入被中断会留下 .staging_*：只有本次调用的 finally 会清自己的，这里顺手扫掉旧残骸
        folder.listFiles { file -> file.isDirectory && file.name.startsWith(".staging_") }
            ?.forEach { it.deleteRecursively() }
        val stagingDir = File(folder, ".staging_${System.currentTimeMillis()}").apply { mkdirs() }
        val stagedEntries = mutableListOf<StagedAudioEntry>()
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val entryName = entry.name
                        if (!entry.isDirectory && entryName.isSupportedAudioEntry()) {
                            val fileName = entryName.substringAfterLast('/').ifBlank {
                                "audio-${System.currentTimeMillis()}.mp3"
                            }
                            val info = metadata[fileName.lowercase(Locale.ROOT)]
                                ?: metadata[entryName.substringAfterLast('/').lowercase(Locale.ROOT)]
                            val extension = fileName.substringAfterLast('.', "mp3").lowercase(Locale.ROOT)
                            val finalName = "${System.currentTimeMillis()}_${stagedEntries.size}_${fileName.toSafeFileName(extension)}"
                            val stagedFile = File(stagingDir, finalName)
                            stagedFile.outputStream().use { output -> zip.copyTo(output) }
                            val checksum = stagedFile.inputStream().use { MD5Utils.md5Encode(it) }
                            val fallbackGroup = fallbackGroupName(entryName)
                            val groupName = info?.groupName?.ifBlank { fallbackGroup } ?: fallbackGroup
                            stagedEntries += StagedAudioEntry(
                                stagedFile = stagedFile,
                                finalFile = File(folder, finalName),
                                fileName = fileName,
                                groupName = groupName,
                                name = info?.name?.ifBlank { fallbackTrackName(fileName) }
                                    ?: fallbackTrackName(fileName),
                                tags = info?.tags?.ifBlank { fallbackTags(groupName, fileName) }
                                    ?: fallbackTags(groupName, fileName),
                                checksum = checksum,
                                durationMs = readDuration(stagedFile),
                                defaultVolume = (info?.volume ?: 1f).coerceIn(0f, 1f)
                            )
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: error(appCtx.getString(R.string.ra_cfg_cannot_read_audio_package))
            if (stagedEntries.isEmpty()) error(appCtx.getString(R.string.ra_cfg_no_importable_audio_package))

            // 全部解压校验通过后再移入正式目录并在事务内替换，最后删旧文件，防止失败丢库
            stagedEntries.forEach { item ->
                if (!item.stagedFile.renameTo(item.finalFile)) {
                    item.stagedFile.copyTo(item.finalFile, overwrite = true)
                    item.stagedFile.delete()
                }
            }
            val oldFilePaths = if (replaceOld) {
                appDb.readAloudBgmDao.tracksByType(normalizedType).map { it.filePath }
            } else {
                emptyList()
            }
            appDb.runInTransaction {
                if (replaceOld) {
                    appDb.readAloudBgmDao.deleteTracksByType(normalizedType)
                    appDb.readAloudBgmDao.deleteGroupsByType(normalizedType)
                }
                val groupIds = mutableMapOf<String, Long>()
                val nextSortByGroup = mutableMapOf<Long, Int>()
                val now = System.currentTimeMillis()
                stagedEntries.forEach { item ->
                    val groupId = groupIds.getOrPut(item.groupName) { ensureGroup(item.groupName, normalizedType) }
                    val sortOrder = nextSortByGroup.getOrPut(groupId) {
                        (appDb.readAloudBgmDao.maxTrackOrder(groupId, normalizedType) ?: 0) + 1
                    }
                    nextSortByGroup[groupId] = sortOrder + 1
                    appDb.readAloudBgmDao.insertTrack(
                        ReadAloudBgmTrack(
                            groupId = groupId,
                            assetType = normalizedType,
                            name = item.name,
                            fileName = item.fileName,
                            filePath = item.finalFile.absolutePath,
                            tags = item.tags,
                            checksum = item.checksum,
                            durationMs = item.durationMs,
                            defaultVolume = item.defaultVolume,
                            sortOrder = sortOrder,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
            }
            oldFilePaths.forEach { path -> runCatching { File(path).delete() } }
            return stagedEntries.size
        } catch (t: Throwable) {
            stagedEntries.forEach { runCatching { it.finalFile.delete() } }
            throw t
        } finally {
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    private data class StagedAudioEntry(
        val stagedFile: File,
        val finalFile: File,
        val fileName: String,
        val groupName: String,
        val name: String,
        val tags: String,
        val checksum: String,
        val durationMs: Long,
        val defaultVolume: Float
    )

    private fun buildAudioPackageZip(assetType: String): File {
        val normalizedType = ReadAloudBgmTrack.normalizeAssetType(assetType)
        val exportTracks = appDb.readAloudBgmDao.enabledTracksByType(normalizedType)
        if (exportTracks.isEmpty()) error("暂无可导出的${assetLabel(normalizedType)}")
        val exportGroups = appDb.readAloudBgmDao.groupsByType(normalizedType).associateBy { it.id }
        val entries = buildPackageExportEntries(exportTracks, exportGroups)
        if (entries.isEmpty()) error(appCtx.getString(R.string.ra_cfg_no_local_audio_files_export))
        val output = File.createTempFile("read_aloud_${normalizedType}_", ".zip", cacheDir)
        runCatching {
            ZipOutputStream(output.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("config.yaml"))
                zip.write(buildPackageConfigYaml(entries).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                entries.forEach { entry ->
                    zip.putNextEntry(ZipEntry(entry.entryName))
                    entry.file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }.onFailure {
            output.delete()
            throw it
        }
        return output
    }

    private fun buildPackageExportEntries(
        exportTracks: List<ReadAloudBgmTrack>,
        exportGroups: Map<Long, ReadAloudBgmGroup>
    ): List<PackageExportEntry> {
        val usedNames = linkedSetOf<String>()
        return exportTracks.mapNotNull { track ->
            val file = File(track.filePath)
            if (!file.exists() || file.length() <= 0L) return@mapNotNull null
            val groupName = exportGroups[track.groupId]?.name
                ?.takeUnless { it == "默认分组" }
                ?: appCtx.getString(R.string.ra_cfg_default_group)
            val extension = track.fileName.substringAfterLast('.', "mp3").lowercase(Locale.ROOT)
            val safeFileName = track.fileName
                .ifBlank { "${track.displayName()}.$extension" }
                .toSafeFileName(extension)
            val folder = groupName.toZipPathSegment()
            var entryName = "$folder/$safeFileName"
            var index = 1
            while (!usedNames.add(entryName.lowercase(Locale.ROOT))) {
                val base = safeFileName.substringBeforeLast('.', safeFileName)
                val ext = safeFileName.substringAfterLast('.', "")
                entryName = if (ext.isBlank()) {
                    "$folder/${base}_$index"
                } else {
                    "$folder/${base}_$index.$ext"
                }
                index += 1
            }
            PackageExportEntry(
                track = track,
                groupName = groupName,
                entryName = entryName,
                file = file
            )
        }
    }

    private fun buildPackageConfigYaml(entries: List<PackageExportEntry>): String {
        return buildString {
            entries.forEach { entry ->
                val track = entry.track
                val tags = track.tags.split(',', '，')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                val desc = (listOf(entry.groupName) + tags)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("｜")
                appendLine("- name: ${track.displayName().toYamlScalar()}")
                appendLine("  desc: ${desc.toYamlScalar()}")
                appendLine("  param: ${entry.entryName.toYamlScalar()}")
                appendLine("  volume: ${track.defaultVolume.coerceIn(0f, 1f)}")
            }
        }
    }

    private fun readAudioPackageMetadata(uri: Uri): Map<String, PackageAudioInfo> {
        val configText = contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.substringAfterLast('/') == "config.yaml") {
                        return@use zip.readTextLimited(MAX_AUDIO_PACKAGE_CONFIG_BYTES)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
                ""
            }
        }.orEmpty()
        return parsePackageAudioConfig(configText)
    }

    private fun ZipInputStream.readTextLimited(maxBytes: Int): String {
        val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            require(total <= maxBytes) { appCtx.getString(R.string.ra_cfg_audio_package_config_file_too) }
            output.write(buffer, 0, read)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun parsePackageAudioConfig(text: String): Map<String, PackageAudioInfo> {
        if (text.isBlank()) return emptyMap()
        val result = linkedMapOf<String, PackageAudioInfo>()
        var name = ""
        var desc = ""
        var param = ""
        var volume = 1f

        fun commit() {
            val fileName = param.substringAfterLast('/').trim()
            if (!fileName.isSupportedAudioFileName()) return
            val groupName = desc.substringBefore('｜')
                .substringBefore('|')
                .trim()
                .ifBlank { appCtx.getString(R.string.ra_cfg_default_group) }
            val tags = desc.replace('｜', ',')
                .replace('|', ',')
                .split(',', '，')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(",")
            result[fileName.lowercase(Locale.ROOT)] = PackageAudioInfo(
                name = name.ifBlank { fileName.substringBeforeLast('.') },
                groupName = groupName,
                tags = tags,
                volume = volume
            )
        }

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trimStart()
            if (line.startsWith("- ")) {
                commit()
                name = ""
                desc = ""
                param = ""
                volume = 1f
            }
            when {
                line.startsWith("name:") -> name = line.substringAfter(':').cleanYamlScalar()
                line.startsWith("desc:") -> desc = line.substringAfter(':').cleanYamlScalar()
                line.startsWith("param:") -> param = line.substringAfter(':').cleanYamlScalar()
                line.startsWith("volume:") -> volume = line.substringAfter(':').cleanYamlScalar()
                    .toFloatOrNull()
                    ?: 1f
            }
        }
        commit()
        return result
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index).orEmpty()
            }
        }
        return uri.lastPathSegment.orEmpty().substringAfterLast('/')
    }

    private fun readDuration(file: File): Long {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                retriever.release()
            }
        }.getOrDefault(0L)
    }

    private fun ensureDefaultGroup(assetType: String = currentAssetType): Long {
        val normalized = ReadAloudBgmTrack.normalizeAssetType(assetType)
        groups.firstOrNull { (it.id == 0L || it.name == "默认分组") && it.assetType == normalized }?.let { return it.id }
        appDb.readAloudBgmDao.groupsByType(normalized).firstOrNull { it.name == "默认分组" }?.let { return it.id }
        val now = System.currentTimeMillis()
        return appDb.readAloudBgmDao.insertGroup(
            ReadAloudBgmGroup(name = appCtx.getString(R.string.ra_cfg_default_group), assetType = normalized, sortOrder = 0, createdAt = now, updatedAt = now)
        )
    }

    private fun ensureGroup(name: String, assetType: String = currentAssetType): Long {
        val normalizedType = ReadAloudBgmTrack.normalizeAssetType(assetType)
        val normalized = name.trim().ifBlank { appCtx.getString(R.string.ra_cfg_default_group) }
        if (normalized == "默认分组") return ensureDefaultGroup(normalizedType)
        appDb.readAloudBgmDao.groupsByType(normalizedType).firstOrNull { it.name == normalized }?.let { return it.id }
        val now = System.currentTimeMillis()
        return appDb.readAloudBgmDao.insertGroup(
            ReadAloudBgmGroup(
                name = normalized,
                assetType = normalizedType,
                sortOrder = (appDb.readAloudBgmDao.maxGroupOrderByType(normalizedType) ?: 0) + 1,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun showTrackActions(track: ReadAloudBgmTrack) {
        showComposeChoiceListDialog(
            title = track.displayName(),
            labels = listOf(
                appCtx.getString(R.string.bookshelf_tag_edit),
                appCtx.getString(R.string.ra_cfg_default_volume),
                appCtx.getString(R.string.ra_cfg_move_group),
                appCtx.getString(R.string.delete)
            )
        ) { index ->
            when (index) {
                0 -> showTagsEditor(track)
                1 -> showVolumeEditor(track)
                2 -> moveTracks(listOf(track.id))
                3 -> confirmDelete(listOf(track.id))
            }
        }
    }

    private fun showTagsEditor(track: ReadAloudBgmTrack) {
        showComposeTextInputDialog(
            title = appCtx.getString(R.string.bookshelf_tag_edit),
            hint = appCtx.getString(R.string.ra_cfg_separate_tags_commas_e_g),
            initialValue = track.tags,
            onPositive = { raw ->
                val tags = raw
                    .split(',', '，')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(",")
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        appDb.readAloudBgmDao.updateTrack(track.copy(tags = tags, updatedAt = System.currentTimeMillis()))
                    }
                    notifyAudioChanged()
                    load()
                }
            }
        )
    }

    private fun showVolumeEditor(track: ReadAloudBgmTrack) {
        val current = (track.defaultVolume * 100).toInt().coerceIn(0, 100)
        io.legado.app.ui.widget.number.NumberPickerDialog(this)
            .setTitle(appCtx.getString(R.string.ra_cfg_default_volume_2, track.assetTypeLabel()))
            .setMinValue(0)
            .setMaxValue(100)
            .setValue(current)
            .show { value ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        appDb.readAloudBgmDao.updateTrack(
                            track.copy(
                                defaultVolume = (value / 100f).coerceIn(0f, 1f),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    notifyAudioChanged()
                    load()
                }
            }
    }

    private fun moveSelected() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.ra_cfg_long_press_select_first, currentAssetLabel))
            return
        }
        moveTracks(ids)
    }

    private fun moveTracks(ids: List<Long>) {
        val options = listOf(ReadAloudBgmGroup(id = 0L, name = appCtx.getString(R.string.ra_cfg_default_group), assetType = currentAssetType)) +
            groups.filterNot { it.isDefaultGroup() }
        showComposeChoiceListDialog(
            title = appCtx.getString(R.string.smart_group_select_group),
            labels = options.map { it.displayName() }
        ) { index ->
            val groupId = options[index].id
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    appDb.readAloudBgmDao.moveTracks(ids, groupId)
                }
                selectedIds = emptySet()
                notifyAudioChanged()
                load()
            }
        }
    }

    private fun deleteSelected() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.ra_cfg_long_press_select_first, currentAssetLabel))
            return
        }
        confirmDelete(ids)
    }

    private fun confirmDelete(ids: List<Long>) {
        showComposeConfirmDialog(
            title = appCtx.getString(R.string.ra_cfg_delete, currentAssetLabel),
            message = appCtx.getString(R.string.ra_cfg_delete_selected_local_files_will, ids.size, currentAssetLabel),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        ids.mapNotNull { appDb.readAloudBgmDao.track(it) }.forEach { track ->
                            runCatching { File(track.filePath).delete() }
                        }
                        appDb.readAloudBgmDao.deleteTracks(ids)
                    }
                    selectedIds = emptySet()
                    notifyAudioChanged()
                    load()
                }
            }
        )
    }

    private fun String.toSafeFileName(extension: String, fallbackPrefix: String = currentAssetType): String {
        val safe = replace(Regex("""[\\/:*?"<>|]"""), "_").ifBlank { "$fallbackPrefix.$extension" }
        return if (safe.contains('.')) safe else "$safe.$extension"
    }

    private fun String.toZipPathSegment(): String {
        return replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .ifBlank { appCtx.getString(R.string.ra_cfg_default_group) }
    }

    private fun String.toYamlScalar(): String {
        return "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }

    private fun String.cleanYamlScalar(): String {
        val value = trim()
        if (value.isBlank() || value == "null" || value.startsWith("|")) return ""
        return value.trim('"', '\'')
    }

    private fun fallbackGroupName(entryName: String): String {
        val firstSegment = entryName.split('/').firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != entryName.substringAfterLast('/') }
        return firstSegment ?: appCtx.getString(R.string.ra_cfg_default_group)
    }

    private fun fallbackTrackName(fileName: String): String {
        return fileName.substringBeforeLast('.')
            .replace(Regex("""^\d+[-_ ]*"""), "")
            .trim()
            .ifBlank { fileName.substringBeforeLast('.') }
    }

    private fun fallbackTags(groupName: String, fileName: String): String {
        val bracketTags = Regex("""[（(【\[]([^）)】\]]+)[）)】\]]""")
            .findAll(fileName)
            .map { it.groupValues.getOrNull(1).orEmpty().trim() }
            .filter { it.isNotBlank() }
        return (sequenceOf(groupName.takeIf { it != "默认分组" }.orEmpty()) + bracketTags)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",")
    }

    private fun String.isSupportedAudioEntry(): Boolean {
        return substringAfterLast('/').isSupportedAudioFileName()
    }

    private fun String.isSupportedAudioFileName(): Boolean {
        val ext = substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in supportedAudioExtensions
    }

    private fun groupName(groupId: Long): String {
        if (groupId == 0L) return appCtx.getString(R.string.ra_cfg_default_group)
        return groups.firstOrNull { it.id == groupId }?.displayName() ?: appCtx.getString(R.string.ra_cfg_default_group)
    }

    private fun ReadAloudBgmGroup.isDefaultGroup(): Boolean {
        return id == 0L || name == "默认分组"
    }

    private fun sortedRowGroups(): List<ReadAloudBgmGroup> {
        val tracksByGroup = tracks.groupBy { it.groupId }
        return (
            listOf(
                ReadAloudBgmGroup(
                    id = 0L,
                    name = appCtx.getString(R.string.ra_cfg_default_group),
                    assetType = currentAssetType,
                    sortOrder = Int.MIN_VALUE
                )
            ) + groups
            )
            .distinctBy { it.id }
            .filter { group -> group.id != 0L || tracksByGroup.containsKey(0L) }
            .sortedWith(compareBy<ReadAloudBgmGroup> { it.sortOrder }.thenBy { it.id })
    }

    private fun syncExpandedGroups() {
        val rowGroups = sortedRowGroups()
        if (!expandedGroupsInitialized) {
            expandedGroupIds = rowGroups.filterNot { it.isDefaultGroup() }.mapTo(linkedSetOf()) { it.id }
            expandedGroupsInitialized = true
        } else {
            val validGroupIds = rowGroups.mapTo(hashSetOf()) { it.id }
            expandedGroupIds = expandedGroupIds.filterTo(linkedSetOf()) { it in validGroupIds }
        }
    }

    private fun buildRows(): List<ReadAloudAudioRow> {
        val tracksByGroup = tracks.groupBy { it.groupId }
        val rowGroups = sortedRowGroups()
        return buildList {
            rowGroups.forEach { group ->
                val groupTracks = tracksByGroup[group.id].orEmpty()
                val expanded = group.id in expandedGroupIds
                add(
                    ReadAloudAudioRow.GroupHeader(
                        group = group,
                        count = groupTracks.size,
                        selectedCount = groupTracks.count { it.id in selectedIds },
                        expanded = expanded
                    )
                )
                if (expanded) {
                    groupTracks.forEach { track ->
                        add(ReadAloudAudioRow.TrackItem(track))
                    }
                }
            }
        }
    }

    private fun toggleGroup(groupId: Long) {
        expandedGroupIds = if (groupId in expandedGroupIds) {
            expandedGroupIds - groupId
        } else {
            expandedGroupIds + groupId
        }
    }

    private fun toggleTrackSelection(id: Long) {
        selectedIds = if (id in selectedIds) {
            selectedIds - id
        } else {
            selectedIds + id
        }
    }

    private fun toggleSelectAll() {
        if (tracks.isEmpty()) return
        selectedIds = if (selectedIds.size == tracks.size) {
            emptySet()
        } else {
            tracks.mapTo(linkedSetOf()) { it.id }
        }
    }

    private fun invertSelection() {
        if (tracks.isEmpty()) return
        selectedIds = tracks.mapNotNullTo(linkedSetOf()) { track ->
            track.id.takeIf { it !in selectedIds }
        }
    }

    private fun toggleGroupSelection(groupId: Long) {
        val ids = tracks.filter { it.groupId == groupId }.map { it.id }
        if (ids.isEmpty()) return
        selectedIds = if (ids.all { it in selectedIds }) {
            selectedIds - ids.toSet()
        } else {
            selectedIds + ids
        }
    }

    companion object {
        private const val MAX_AUDIO_PACKAGE_CONFIG_BYTES = 1024 * 1024
        private val supportedAudioExtensions = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac")
    }

    private data class PackageAudioInfo(
        val name: String,
        val groupName: String,
        val tags: String,
        val volume: Float
    )

    private data class PackageExportEntry(
        val track: ReadAloudBgmTrack,
        val groupName: String,
        val entryName: String,
        val file: File
    )
}
