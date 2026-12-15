package io.legado.app.help

import android.net.Uri
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookProgress
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.book.CacheCloudIndex
import io.legado.app.help.book.CacheCloudIndexStore
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.pkg.PackageKind
import io.legado.app.help.storage.AssetLayer
import io.legado.app.help.storage.AssetsBackupManager
import io.legado.app.help.storage.Backup
import io.legado.app.help.storage.Restore
import io.legado.app.lib.cloud.CloudStorageBackend
import io.legado.app.lib.cloud.CloudStorageFile
import io.legado.app.lib.cloud.CloudStorageType
import io.legado.app.lib.cloud.S3BackupIndexItem
import io.legado.app.lib.cloud.S3CloudStorageBackend
import io.legado.app.lib.cloud.S3Container
import io.legado.app.lib.cloud.S3ContainerManager
import io.legado.app.lib.cloud.S3ContainerScope
import io.legado.app.lib.cloud.WebDavCloudStorageBackend
import io.legado.app.lib.webdav.ObjectNotFoundException
import io.legado.app.model.remote.RemoteBookWebDav
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.AlphanumComparator
import io.legado.app.utils.GSON
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.UrlUtil
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.isContentScheme
import io.legado.app.help.storage.BackupArchiveExtractor
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getFile
import io.legado.app.utils.getPrefString
import io.legado.app.utils.isJson
import io.legado.app.utils.normalizeFileName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.UUID
import io.legado.app.R

object AppCloudStorage {

    private const val BOOK_PROGRESS_DIR = "bookProgress/"
    private const val EXPORTS_DIR = "books/"
    private const val BG_DIR = "background/"
    private const val THEMES_DIR = "themes/"
    private const val NAVIGATION_BARS_DIR = "navigationBars/"
    private const val TOP_BARS_DIR = "topBars/"
    private const val COVER_COLLECTIONS_DIR = "coverCollections/"
    private const val BUBBLES_DIR = "bubbles/"
    private const val COVERS_DIR = "covers/"
    private const val UI_PACKAGES_DIR = "uiPackages/"
    private const val ASSETS_BACKUP_PREFIX = "backup_assets"

    private val webDavBackend = WebDavCloudStorageBackend()
    private val s3Backend = S3CloudStorageBackend()
    private var backend: CloudStorageBackend = webDavBackend
    val type: CloudStorageType
        get() = CloudStorageType.from(appCtx.getPrefString(PreferKey.cloudStorageType))

    val isOk: Boolean
        get() = selectBackend().isOk

    val isJianGuoYun: Boolean
        get() = selectBackend().isJianGuoYun

    val defaultBookWebDav: RemoteBookWebDav?
        get() = webDavBackend.defaultBookWebDav

    private fun selectBackend(): CloudStorageBackend {
        backend = when (type) {
            CloudStorageType.WEBDAV -> webDavBackend
            CloudStorageType.S3 -> s3Backend
        }
        return backend
    }

    suspend fun upConfig() {
        if (type == CloudStorageType.S3) S3ContainerManager.containers()
        selectBackend().upConfig()
    }

    suspend fun getBackupNames(): ArrayList<String> {
        ensureNetwork()
        val files = backupFiles()
            // 资源包不作为独立恢复项出现，云端恢复时单独询问
            .filter { !it.displayName.startsWith(ASSETS_BACKUP_PREFIX, ignoreCase = true) }
            .sortedWith { o1, o2 -> AlphanumComparator.compare(o1.displayName, o2.displayName) }
            .reversed()
        return ArrayList(files.map { it.displayName })
    }

    suspend fun restore(
        name: String,
        assetsFileNames: List<String> = emptyList(),
        overlay: Boolean = true
    ) {
        // 主包与资源包的下载解压在 Backup.mutex 锁内执行（prepare），
        // 避免自动备份的删建把已解压内容清掉；主包下载/解压失败即中断恢复。
        Restore.restoreLocked(
            path = Backup.backupPath,
            assetsOnly = false,
            sourceFileName = name,
            overlay = overlay
        ) { warnings ->
            val location = findBackupLocation(name)
            if (location != null && type == CloudStorageType.S3) {
                s3Backend.downloadTo(location.containerId, name, File(Backup.zipFilePath), true)
            } else {
                storage(S3ContainerScope.MAIN_BACKUP).downloadTo(name, File(Backup.zipFilePath), true)
            }
            BackupArchiveExtractor.extract(File(Backup.zipFilePath), File(Backup.backupPath))
            // 资源包（字体/背景图/头像/分组封面）与主包解压到同一目录，恢复逻辑按条目前缀统一处理；
            // 单个资源包失败不阻断主包恢复。
            assetsFileNames.forEach { assetsName ->
                val assetsZip = File(appCtx.cacheDir, "restore_assets_${UUID.randomUUID()}.zip")
                try {
                    val assetLocation = if (type == CloudStorageType.S3) findAssetLocation(assetsName) else null
                    if (assetLocation != null && type == CloudStorageType.S3) {
                        s3Backend.downloadTo(assetLocation.containerId, assetsName, assetsZip, true)
                    } else {
                        storage(S3ContainerScope.MAIN_BACKUP).downloadTo(assetsName, assetsZip, true)
                    }
                    // 追加解压：不清空目标目录，否则会把主包已恢复的书架/书源等全部删掉
                    BackupArchiveExtractor.extract(assetsZip, File(Backup.backupPath), resetDestination = false)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    io.legado.app.constant.AppLog.put("恢复资源包出错 $assetsName\n${e.localizedMessage}", e)
                    warnings.add("资源包 $assetsName")
                } finally {
                    assetsZip.delete()
                }
            }
        }
    }

    suspend fun restoreAssetsOnly(assetsFileNames: List<String>, overlay: Boolean = true) {
        if (assetsFileNames.isEmpty()) return
        ensureNetwork()
        Restore.restoreLocked(
            path = Backup.backupPath,
            assetsOnly = true,
            sourceFileName = assetsFileNames.first(),
            overlay = overlay
        ) { warnings ->
            var extractedAny = false
            assetsFileNames.forEachIndexed { index, assetsFileName ->
                val assetsZip = File(appCtx.cacheDir, "restore_assets_${UUID.randomUUID()}.zip")
                try {
                    val assetLocation = if (type == CloudStorageType.S3) findAssetLocation(assetsFileName) else null
                    if (assetLocation != null && type == CloudStorageType.S3) {
                        s3Backend.downloadTo(assetLocation.containerId, assetsFileName, assetsZip, true)
                    } else {
                        storage(S3ContainerScope.MAIN_BACKUP).downloadTo(assetsFileName, assetsZip, true)
                    }
                    BackupArchiveExtractor.extract(
                        assetsZip,
                        File(Backup.backupPath),
                        resetDestination = index == 0 || !extractedAny
                    )
                    extractedAny = true
                } catch (e: Exception) {
                    if (e is CancellationException || assetsFileNames.size == 1) {
                        throw e
                    }
                    io.legado.app.constant.AppLog.put("恢复资源包出错 $assetsFileName\n${e.localizedMessage}", e)
                    warnings.add("资源包 $assetsFileName")
                } finally {
                    assetsZip.delete()
                }
            }
            if (!extractedAny) {
                throw NoStackTraceException("所有资源包下载或解压均失败")
            }
        }
    }

    suspend fun restoreAssetsOnly(assetsFileName: String, overlay: Boolean = true) {
        restoreAssetsOnly(listOf(assetsFileName), overlay)
    }

    /**
     * 云端资源包文件列表（backup_assets 前缀，含大小/时间），供云端恢复展示分层标签。
     * S3 模式下跨启用容器扫描去重；列取失败返回空列表，不应因此中断恢复流程。
     */
    suspend fun listAssetsBackupFiles(): List<CloudStorageFile> {
        return runCatching {
            if (type == CloudStorageType.S3) {
                scanAssetsBackupIndexItems()
                    .sortedByDescending { it.time }
                    .distinctBy { it.fileName }
                    .map { CloudStorageFile(it.fileName, it.fileName, it.size, it.time, false) }
            } else {
                storage(S3ContainerScope.MAIN_BACKUP).listFiles("")
                    .filter { !it.isDir && AssetsBackupManager.isAssetsZipName(it.displayName) }
                    .distinctBy { it.displayName }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * 云端资源包文件名列表（backup_assets 前缀），供云端恢复时询问用户是否一并恢复。
     */
    suspend fun listAssetsBackupNames(): List<String> =
        listAssetsBackupFiles().map { it.displayName }

    /**
     * 按主备份名筛选最匹配的资源包：
     * - 同一设备后缀下存在分层资源包（`backup_assets_<layer>[-<device>].zip`）时，仅返回全部命中的分层包
     *   （按 [AssetLayer] 顺序与文件名排序），严格忽略同设备的旧版单包；
     * - 无分层包时回退兼容旧版单包 `backup_assets[-<device>].zip`；
     * - 主包带设备后缀时优先匹配该设备后缀，无则回退无后缀；无设备后缀时依次尝试本机后缀与无后缀。
     */
    fun filterMatchingAssets(
        assetsNames: List<String>,
        mainBackupName: String,
        localAssetsFileName: String = AssetsBackupManager.getAssetsZipFileName()
    ): List<String> {
        if (assetsNames.isEmpty()) return emptyList()
        val mainDeviceSuffix = Regex("^backup\\d{4}-\\d{2}-\\d{2}-(.+)\\.zip$", RegexOption.IGNORE_CASE)
            .matchEntire(mainBackupName.trim())
            ?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
        val localSuffix = Regex("^backup_assets-(.+)\\.zip$", RegexOption.IGNORE_CASE)
            .matchEntire(localAssetsFileName.trim())
            ?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }

        fun matchForSuffix(names: List<String>, suffix: String?): List<String> {
            val layeredMatches = mutableListOf<Pair<String, String>>()
            if (suffix != null) {
                val suffixVariants = listOf(suffix, suffix.normalizeFileName()).distinct()
                val layeredRegexes = suffixVariants.map { s ->
                    Regex("^backup_assets_([a-z0-9_]+)-${Regex.escape(s)}\\.zip$", RegexOption.IGNORE_CASE)
                }
                names.forEach { name ->
                    val layerKey = layeredRegexes.firstNotNullOfOrNull { regex ->
                        regex.matchEntire(name)?.groupValues?.getOrNull(1)?.lowercase()
                    }
                    if (layerKey != null) {
                        layeredMatches.add(layerKey to name)
                    }
                }
            } else {
                val layeredRegex = Regex("^backup_assets_([a-z0-9_]+)\\.zip$", RegexOption.IGNORE_CASE)
                names.forEach { name ->
                    val layerKey = layeredRegex.matchEntire(name)?.groupValues?.getOrNull(1)?.lowercase()
                    if (layerKey != null) {
                        layeredMatches.add(layerKey to name)
                    }
                }
            }
            if (layeredMatches.isNotEmpty()) {
                return layeredMatches
                    .distinctBy { it.second.lowercase() }
                    .sortedWith(
                        compareBy<Pair<String, String>>(
                            { AssetLayer.fromKey(it.first)?.ordinal ?: Int.MAX_VALUE },
                            { it.second.lowercase() }
                        )
                    )
                    .map { it.second }
            }
            val legacyCandidates = if (suffix != null) {
                val suffixVariants = listOf(suffix, suffix.normalizeFileName()).distinct()
                buildList {
                    suffixVariants.forEach { s ->
                        add("$ASSETS_BACKUP_PREFIX-$s.zip")
                        add("$ASSETS_BACKUP_PREFIX-$s.zip".normalizeFileName())
                    }
                }.distinct()
            } else {
                listOf("$ASSETS_BACKUP_PREFIX.zip")
            }
            return legacyCandidates
                .firstNotNullOfOrNull { candidate ->
                    names.firstOrNull { it.equals(candidate, ignoreCase = true) }
                }
                ?.let(::listOf)
                ?: emptyList()
        }

        val matched = if (mainDeviceSuffix != null) {
            matchForSuffix(assetsNames, mainDeviceSuffix)
                .ifEmpty { matchForSuffix(assetsNames, null) }
        } else if (localSuffix != null) {
            matchForSuffix(assetsNames, localSuffix)
                .ifEmpty { matchForSuffix(assetsNames, null) }
        } else {
            matchForSuffix(assetsNames, null)
        }
        // 主包名没有设备后缀（onlyLatestBackup 的 backup.zip）时，换设备后本机型号后缀匹配不到旧设备的
        // 分层资源包 → 再按「任意设备后缀」匹配一次，否则字体/封面/主题等资产被静默跳过。
        return matched.ifEmpty { matchLayeredAssetsAnySuffix(assetsNames) }
    }

    private fun matchLayeredAssetsAnySuffix(assetsNames: List<String>): List<String> {
        val layeredRegex = Regex("^backup_assets_([a-z0-9_]+)-.+\\.zip$", RegexOption.IGNORE_CASE)
        return assetsNames
            .mapNotNull { name ->
                layeredRegex.matchEntire(name)?.groupValues?.getOrNull(1)?.lowercase()?.let { it to name }
            }
            .distinctBy { it.first }
            .sortedWith(compareBy<Pair<String, String>>(
                { AssetLayer.fromKey(it.first)?.ordinal ?: Int.MAX_VALUE },
                { it.second.lowercase() }
            ))
            .map { it.second }
    }

    suspend fun lastBackup(): Result<CloudStorageFile?> {
        return kotlin.runCatching {
            backupFiles().maxByOrNull { it.lastModify }
        }
    }

    suspend fun backup(fileName: String) {
        ensureNetwork()
        val targetBackend = storage(S3ContainerScope.MAIN_BACKUP)
        targetBackend.upload(fileName, Backup.zipFilePath)
        deleteOldBackups(targetBackend, fileName)
    }

    suspend fun backupToWebDav(fileName: String) {
        ensureNetwork()
        webDavBackend.upConfig()
        webDavBackend.upload(fileName, Backup.zipFilePath)
        deleteOldBackups(webDavBackend, fileName)
    }

    /**
     * 通过 WebDAV 通道上传资源包（供 S3 满容降级到 WebDAV 时透传调用）。
     */
    suspend fun backupAssetsToWebDav(fileName: String, file: File) {
        ensureNetwork()
        webDavBackend.upConfig()
        webDavBackend.upload(fileName, file)
    }

    /**
     * 上传「资源文件单独备份」包（字体/背景图/头像）。
     * 不做旧备份清理：资源包用稳定文件名覆盖上传，
     * 且主备份的清理逻辑会跳过 backup_assets 包。
     */
    suspend fun backupAssets(fileName: String, file: File) {
        ensureNetwork()
        storage(S3ContainerScope.MAIN_BACKUP).upload(fileName, file)
    }

    /**
     * 单次列表查询远端备份根目录下的非目录文件名集合；无网或列取失败时返回 null。
     */
    suspend fun listRemoteAssetsFileNames(useWebDavFallback: Boolean = false): Set<String>? {
        if (!NetworkUtils.isAvailable()) return null
        val targetBackend = if (useWebDavFallback || type == CloudStorageType.WEBDAV) {
            webDavBackend
        } else {
            storage(S3ContainerScope.MAIN_BACKUP)
        }
        return runCatching {
            targetBackend.listFiles("")
                .filter { !it.isDir }
                .mapTo(hashSetOf()) { it.displayName }
        }.getOrNull()
    }

    /**
     * 资源包是否仍存在于云端。哈希未变化准备跳过上传前调用；
     * 若用户手动删除了云端资源包可自愈补传。
     */
    suspend fun assetsBackupExists(fileName: String, useWebDavFallback: Boolean = false): Boolean =
        listRemoteAssetsFileNames(useWebDavFallback)?.contains(fileName) == true

    /**
     * 清理当前设备在云端的旧版单包与已失效的拆分资源包。
     */
    suspend fun cleanupStaleAssetsBackups(
        deviceSuffix: String?,
        activeLayerKeys: Set<String>,
        useWebDavFallback: Boolean = false,
        remoteNames: Set<String>? = null
    ) {
        val names = remoteNames ?: listRemoteAssetsFileNames(useWebDavFallback) ?: return
        val stale = AssetLayer.findStaleAssetsZipNames(names, deviceSuffix, activeLayerKeys)
        if (stale.isEmpty()) return
        val targetBackend = if (useWebDavFallback || type == CloudStorageType.WEBDAV) {
            webDavBackend
        } else {
            storage(S3ContainerScope.MAIN_BACKUP)
        }
        stale.forEach { name ->
            runCatching {
                targetBackend.delete(name)
            }.onFailure {
                io.legado.app.constant.AppLog.put("清理云端过期资源包失败($name)\n${it.localizedMessage}", it)
            }
        }
    }

    /**
     * 返回用于绑定资源包远端目标（`lastAssetsTarget`）的存储标识键。
     */
    fun assetsStorageKey(useWebDavFallback: Boolean = false): String {
        return if (useWebDavFallback || type == CloudStorageType.WEBDAV) {
            listOf(
                CloudStorageType.WEBDAV.name,
                AppConfig.webDavDir.orEmpty(),
                appCtx.getPrefString(PreferKey.webDavUrl).orEmpty(),
                appCtx.getPrefString(PreferKey.webDavAccount).orEmpty()
            ).joinToString("|")
        } else {
            listOf(
                type.name,
                S3ContainerScope.MAIN_BACKUP.key,
                S3ContainerManager.selectedContainerId(S3ContainerScope.MAIN_BACKUP).orEmpty()
            ).joinToString("|")
        }
    }

    /**
     * 自动删除当前备份目录/容器中之前的旧主包，只保留最新备份（跳过资源包与非 zip 临时文件）
     */
    private suspend fun deleteOldBackups(backend: CloudStorageBackend, fileName: String) {
        if (!AppConfig.webDavDeleteOldBackup) return
        if (!backend.isOk) return
        runCatching {
            backend.listFiles("")
                .filter { !it.isDir && it.displayName.startsWith("backup") }
                .filter { !it.displayName.startsWith(ASSETS_BACKUP_PREFIX, ignoreCase = true) }
                .filter { it.displayName != fileName && it.displayName.endsWith(".zip", ignoreCase = true) }
                .forEach { file ->
                    runCatching {
                        backend.delete(file.displayName)
                    }.onFailure {
                        io.legado.app.constant.AppLog.put(
                            appCtx.getString(R.string.misc_failed_delete_old_cloud_backup, file.displayName, it.localizedMessage), it
                        )
                    }
                }
        }.onFailure {
            io.legado.app.constant.AppLog.put("清理云端旧备份出错\n${it.localizedMessage}", it)
        }
    }

    fun listContainers(): List<S3Container> = S3ContainerManager.listContainers()

    fun saveContainers(containers: List<S3Container>) = S3ContainerManager.saveContainers(containers)

    fun addContainer(container: S3Container): S3Container = S3ContainerManager.addContainer(container)

    fun updateContainer(container: S3Container) = S3ContainerManager.updateContainer(container)

    fun deleteContainer(id: String) = S3ContainerManager.deleteContainer(id)

    suspend fun refreshUsage(containerId: String): S3Container = s3Backend.refreshUsage(containerId)

    fun selectContainer(scope: S3ContainerScope, id: String?) = S3ContainerManager.selectContainer(scope, id)

    fun selectContainer(scope: String, id: String?) = selectContainer(S3ContainerScope.from(scope), id)

    fun selectedContainer(scope: S3ContainerScope = S3ContainerScope.DEFAULT): S3Container? =
        S3ContainerManager.selectedContainer(scope)

    fun selectedContainer(scope: String): S3Container? = selectedContainer(S3ContainerScope.from(scope))

    fun containerDisplayLabel(container: S3Container?): String = S3ContainerManager.displayLabel(container)

    fun containerDisplayLabel(containerId: String?): String = containerDisplayLabel(S3ContainerManager.container(containerId))

    fun cacheStorageKey(): String {
        return when (type) {
            CloudStorageType.WEBDAV -> listOf(
                type.name,
                AppConfig.webDavDir.orEmpty(),
                appCtx.getPrefString(PreferKey.webDavUrl).orEmpty(),
                appCtx.getPrefString(PreferKey.webDavAccount).orEmpty()
            ).joinToString("|")
            CloudStorageType.S3 -> listOf(
                type.name,
                S3ContainerScope.CACHE.key,
                S3ContainerManager.selectedContainerId(S3ContainerScope.CACHE).orEmpty()
            ).joinToString("|")
        }
    }

    suspend fun listThemePackages(isNightTheme: Boolean, containerId: String? = null, scope: String? = null): List<CloudStorageFile> {
        return listZipFiles(getThemeTypePath(isNightTheme), scopedBackend(S3ContainerScope.THEME, containerId, scope))
    }

    suspend fun uploadThemePackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        uploadZip(getThemeTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.THEME, containerId, scope))
    }

    suspend fun downloadThemePackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        downloadZip(getThemeTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.THEME, containerId, scope))
    }

    suspend fun deleteThemePackage(isNightTheme: Boolean, remoteDirName: String, containerId: String? = null, scope: String? = null) {
        deleteZip(getThemeTypePath(isNightTheme), remoteDirName, scopedBackend(S3ContainerScope.THEME, containerId, scope))
    }

    suspend fun listNavigationBarPackages(isNightTheme: Boolean, containerId: String? = null, scope: String? = null): List<CloudStorageFile> {
        return listZipFiles(getNavigationBarTypePath(isNightTheme), scopedBackend(S3ContainerScope.NAVIGATION_BAR, containerId, scope))
    }

    suspend fun uploadNavigationBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        uploadZip(getNavigationBarTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.NAVIGATION_BAR, containerId, scope))
    }

    suspend fun downloadNavigationBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        downloadZip(getNavigationBarTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.NAVIGATION_BAR, containerId, scope))
    }

    suspend fun deleteNavigationBarPackage(isNightTheme: Boolean, remoteDirName: String, containerId: String? = null, scope: String? = null) {
        deleteZip(getNavigationBarTypePath(isNightTheme), remoteDirName, scopedBackend(S3ContainerScope.NAVIGATION_BAR, containerId, scope))
    }

    suspend fun listTopBarPackages(isNightTheme: Boolean, containerId: String? = null, scope: String? = null): List<CloudStorageFile> {
        return listZipFiles(getTopBarTypePath(isNightTheme), scopedBackend(S3ContainerScope.TOP_BAR, containerId, scope))
    }

    suspend fun uploadTopBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        uploadZip(getTopBarTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.TOP_BAR, containerId, scope))
    }

    suspend fun downloadTopBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        downloadZip(getTopBarTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.TOP_BAR, containerId, scope))
    }

    suspend fun deleteTopBarPackage(isNightTheme: Boolean, remoteDirName: String, containerId: String? = null, scope: String? = null) {
        deleteZip(getTopBarTypePath(isNightTheme), remoteDirName, scopedBackend(S3ContainerScope.TOP_BAR, containerId, scope))
    }

    suspend fun listCoverCollectionPackages(isNightTheme: Boolean, containerId: String? = null, scope: String? = null): List<CloudStorageFile> {
        return listZipFiles(getCoverCollectionTypePath(isNightTheme), scopedBackend(S3ContainerScope.COVER_COLLECTION, containerId, scope), emptyOnError = true)
    }

    suspend fun uploadCoverCollectionPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        uploadZip(getCoverCollectionTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.COVER_COLLECTION, containerId, scope))
    }

    suspend fun downloadCoverCollectionPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        downloadZip(getCoverCollectionTypePath(isNightTheme), remoteDirName, zipFile, scopedBackend(S3ContainerScope.COVER_COLLECTION, containerId, scope))
    }

    suspend fun deleteCoverCollectionPackage(isNightTheme: Boolean, remoteDirName: String, containerId: String? = null, scope: String? = null) {
        deleteZip(getCoverCollectionTypePath(isNightTheme), remoteDirName, scopedBackend(S3ContainerScope.COVER_COLLECTION, containerId, scope))
    }

    suspend fun listBubblePackages(containerId: String? = null, scope: String? = null): List<CloudStorageFile> {
        return listZipFiles(BUBBLES_DIR, scopedBackend(S3ContainerScope.BUBBLE, containerId, scope), emptyOnError = true)
    }

    suspend fun uploadBubblePackage(remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        uploadZip(BUBBLES_DIR, remoteDirName, zipFile, scopedBackend(S3ContainerScope.BUBBLE, containerId, scope))
    }

    suspend fun downloadBubblePackage(remoteDirName: String, zipFile: File, containerId: String? = null, scope: String? = null) {
        downloadZip(BUBBLES_DIR, remoteDirName, zipFile, scopedBackend(S3ContainerScope.BUBBLE, containerId, scope))
    }

    suspend fun deleteBubblePackage(remoteDirName: String, containerId: String? = null, scope: String? = null) {
        deleteZip(BUBBLES_DIR, remoteDirName, scopedBackend(S3ContainerScope.BUBBLE, containerId, scope))
    }

    suspend fun listUnifiedPackages(
        kind: PackageKind,
        containerId: String? = null,
        scope: String? = null
    ): List<CloudStorageFile> {
        return listZipFiles(
            getUnifiedPackagePath(kind),
            scopedBackend(S3ContainerScope.UI_PACKAGE, containerId, scope),
            emptyOnError = true
        )
    }

    suspend fun uploadUnifiedPackage(
        kind: PackageKind,
        remoteDirName: String,
        zipFile: File,
        containerId: String? = null,
        scope: String? = null
    ) {
        uploadZip(
            getUnifiedPackagePath(kind),
            remoteDirName,
            zipFile,
            scopedBackend(S3ContainerScope.UI_PACKAGE, containerId, scope)
        )
    }

    suspend fun downloadUnifiedPackage(
        kind: PackageKind,
        remoteDirName: String,
        zipFile: File,
        containerId: String? = null,
        scope: String? = null
    ) {
        downloadZip(
            getUnifiedPackagePath(kind),
            remoteDirName,
            zipFile,
            scopedBackend(S3ContainerScope.UI_PACKAGE, containerId, scope)
        )
    }

    suspend fun deleteUnifiedPackage(
        kind: PackageKind,
        remoteDirName: String,
        containerId: String? = null,
        scope: String? = null
    ) {
        deleteZip(
            getUnifiedPackagePath(kind),
            remoteDirName,
            scopedBackend(S3ContainerScope.UI_PACKAGE, containerId, scope)
        )
    }
    suspend fun uploadCachePackage(fileName: String, zipFile: File) {
        ensureNetwork()
        val target = storage(S3ContainerScope.CACHE)
        target.makeDir(EXPORTS_DIR)
        target.upload(EXPORTS_DIR + normalizeCachePackageFileName(fileName), zipFile, "application/zip")
    }

    suspend fun downloadCachePackage(fileName: String, zipFile: File) {
        ensureNetwork()
        var lastError: Throwable? = null
        cachePackageFileNameCandidates(fileName).forEach { candidate ->
            runCatching {
                storage(S3ContainerScope.CACHE).downloadTo(EXPORTS_DIR + candidate, zipFile, true)
            }.onSuccess {
                return
            }.onFailure {
                lastError = it
            }
        }
        throw lastError ?: NoStackTraceException("Cache package not found")
    }

    suspend fun deleteCachePackage(fileName: String) {
        ensureNetwork()
        storage(S3ContainerScope.CACHE).delete(EXPORTS_DIR + normalizeCachePackageFileName(fileName))
    }

    suspend fun downloadCacheIndex(): CacheCloudIndex {
        if (!NetworkUtils.isAvailable() || !storage(S3ContainerScope.CACHE).isOk) return CacheCloudIndex()
        return kotlin.runCatching {
            val bytes = storage(S3ContainerScope.CACHE).download(EXPORTS_DIR + CacheCloudIndexStore.remoteFileName())
            GSON.fromJsonObject<CacheCloudIndex>(String(bytes)).getOrNull() ?: CacheCloudIndex()
        }.getOrElse { CacheCloudIndex() }
    }

    suspend fun uploadCacheIndex(index: CacheCloudIndex) {
        ensureNetwork()
        val target = storage(S3ContainerScope.CACHE)
        target.makeDir(EXPORTS_DIR)
        target.upload(EXPORTS_DIR + CacheCloudIndexStore.remoteFileName(), GSON.toJson(index).toByteArray(), "application/json")
    }

    /**
     * 从云端 background 目录下载背景图到本地（保留作为老版本云备份恢复兜底）
     */
    suspend fun downBgs(names: Collection<String>): Map<String, File> {
        val fileNames = names
            .mapNotNull { File(it).name.takeIf { name -> name.isNotBlank() } }
            .distinct()
        if (fileNames.isEmpty()) return emptyMap()
        val target = storage(S3ContainerScope.DEFAULT)
        if (!NetworkUtils.isAvailable() || !target.isOk) return emptyMap()
        val bgDir = appCtx.externalFiles.getFile("bg").apply { mkdirs() }
        val restored = linkedMapOf<String, File>()
        fileNames.forEach { fileName ->
            val localFile = bgDir.getFile(fileName)
            if (localFile.exists()) {
                restored[fileName] = localFile
                return@forEach
            }
            runCatching {
                target.downloadTo(BG_DIR + fileName, localFile, true)
                if (localFile.exists()) {
                    restored[fileName] = localFile
                }
            }.onFailure {
                localFile.delete()
                io.legado.app.constant.AppLog.put("恢复背景图片失败 $fileName\n${it.localizedMessage}", it)
            }
        }
        return restored
    }

    /**
     * 从云端 covers 目录下载书架封面到本地（兼容 WebDAV 与 S3，保留作为老版本云备份恢复兜底）
     */
    suspend fun downBookCovers() {
        if (!AppConfig.webDavBackupCover) return
        val target = storage(S3ContainerScope.DEFAULT)
        if (!NetworkUtils.isAvailable() || !target.isOk) return
        val wanted = collectBookCoverRestoreTargets()
        if (wanted.exactNames.isEmpty() && wanted.prefixes.isEmpty()) return
        val coversDir = appCtx.externalFiles.getFile("covers").apply { mkdirs() }
        runCatching {
            target.listFiles(COVERS_DIR).filter { !it.isDir }.forEach { remote ->
                val name = remote.displayName
                val matched = wanted.exactNames.contains(name)
                        || wanted.prefixes.any { name.startsWith(it) }
                if (!matched) return@forEach
                val localFile = coversDir.getFile(name)
                if (localFile.exists()) return@forEach
                runCatching {
                    target.downloadTo(COVERS_DIR + name, localFile, true)
                }.onFailure {
                    localFile.delete()
                    io.legado.app.constant.AppLog.put(
                        appCtx.getString(R.string.misc_failed_download_bookshelf_cover_n, name, it.localizedMessage), it
                    )
                }
            }
        }.onFailure {
            io.legado.app.constant.AppLog.put("恢复书架封面出错\n${it.localizedMessage}", it)
        }
        // 下载完成后改写失效的本地封面路径：书库里的 coverUrl 指向旧设备绝对路径，
        // 文件已还原到 covers/ 目录，不改写界面永远空白。
        normalizeBookCoverPaths()
    }

    internal fun normalizeBookCoverPaths() {
        val coversDir = appCtx.externalFiles.getFile("covers")
        if (!coversDir.isDirectory) return
        appDb.bookDao.all.forEach { book ->
            val display = book.getDisplayCover()
            if (display.isNullOrBlank()
                || display.startsWith("http", true)
                || display.isContentScheme()
            ) return@forEach
            if (File(display).exists()) return@forEach
            val restoredFile = if (book.isLocal) {
                // 本地书封面按 md516(bookUrl) 命名，扩展名可能不同
                LocalBook.findCoverPath(book)
            } else {
                File(coversDir, File(display).name).takeIf { it.isFile }?.absolutePath
            }
            val newCover = restoredFile ?: return@forEach
            if (book.customCoverUrl == display) {
                book.customCoverUrl = newCover
            } else {
                book.coverUrl = newCover
            }
            appDb.bookDao.update(book)
        }
    }

    internal fun hasMissingBookCovers(): Boolean {
        val coversDir = appCtx.externalFiles.getFile("covers")
        return appDb.bookDao.all.any { book ->
            val display = book.getDisplayCover()
            if (book.isLocal) {
                val hasLocal = LocalBook.findCoverPath(book) != null
                !hasLocal && (display.isNullOrBlank() || (
                    !display.startsWith("http", true) &&
                        !display.isContentScheme() &&
                        !File(display).exists()
                    ))
            } else {
                !display.isNullOrBlank() &&
                    !display.startsWith("http", true) &&
                    !display.isContentScheme() &&
                    !File(display).exists() &&
                    !coversDir.getFile(File(display).name).isFile
            }
        }
    }

    internal fun collectBookCoverFiles(): List<File> {
        val files = linkedSetOf<File>()
        val localBookCoverPrefixes = hashSetOf<String>()
        val coversDir = appCtx.externalFiles.getFile("covers")
        appDb.bookDao.all.forEach { book ->
            val cover = book.getDisplayCover()
            if (!cover.isNullOrBlank()
                && !cover.startsWith("http", true)
                && !cover.isContentScheme()
            ) {
                File(cover).takeIf { it.isFile }?.let { files.add(it) }
            }
            if (book.isLocal) {
                localBookCoverPrefixes.add(MD5Utils.md5Encode16(book.bookUrl))
            }
        }
        if (localBookCoverPrefixes.isNotEmpty()) {
            coversDir.listFiles()?.forEach { file ->
                if (file.isFile && localBookCoverPrefixes.any { file.name.startsWith(it) }) {
                    files.add(file)
                }
            }
        }
        return files.toList()
    }

    private fun collectBookCoverRestoreTargets(): CoverRestoreTargets {
        val exactNames = hashSetOf<String>()
        val prefixes = hashSetOf<String>()
        appDb.bookDao.all.forEach { book ->
            val cover = book.getDisplayCover()
            if (!cover.isNullOrBlank()
                && !cover.startsWith("http", true)
                && !cover.isContentScheme()
            ) {
                File(cover).name.takeIf { it.isNotBlank() }?.let { exactNames.add(it) }
            }
            if (book.isLocal) {
                prefixes.add(MD5Utils.md5Encode16(book.bookUrl))
            }
        }
        return CoverRestoreTargets(exactNames, prefixes)
    }

    private data class CoverRestoreTargets(
        val exactNames: Set<String>,
        val prefixes: Set<String>
    )

    suspend fun export(byteArray: ByteArray, fileName: String) {
        val target = storage(S3ContainerScope.DEFAULT)
        if (!NetworkUtils.isAvailable() || !target.isOk) return
        target.upload(EXPORTS_DIR + fileName, byteArray, "text/plain")
    }

    suspend fun export(uri: Uri, fileName: String) {
        val target = storage(S3ContainerScope.DEFAULT)
        if (!NetworkUtils.isAvailable() || !target.isOk) return
        target.upload(EXPORTS_DIR + fileName, uri, "text/plain")
    }

    suspend fun uploadBookProgress(book: Book, toast: Boolean = false, onSuccess: (() -> Unit)? = null) {
        if (!AppConfig.syncBookProgress || !NetworkUtils.isAvailable() || !selectBackend().isOk) return
        try {
            val bookProgress = BookProgress(book)
            val json = GSON.toJson(bookProgress)
            storage(S3ContainerScope.DEFAULT).upload(getProgressPath(book.name, book.author), json.toByteArray(), "application/json")
            val syncedAt = System.currentTimeMillis()
            book.syncTime = syncedAt
            withContext(IO) {
                appDb.bookDao.updateSyncTime(book.bookUrl, syncedAt)
            }
            onSuccess?.invoke()
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            io.legado.app.constant.AppLog.put("上传进度失败\n${e.localizedMessage}", e, toast)
        }
    }

    suspend fun uploadBookProgress(bookProgress: BookProgress, onSuccess: (() -> Unit)? = null) {
        if (!AppConfig.syncBookProgress || !NetworkUtils.isAvailable() || !selectBackend().isOk) return
        val json = GSON.toJson(bookProgress)
        storage(S3ContainerScope.DEFAULT).upload(getProgressPath(bookProgress.name, bookProgress.author), json.toByteArray(), "application/json")
        val syncedAt = System.currentTimeMillis()
        withContext(IO) {
            appDb.bookDao.getBook(bookProgress.name, bookProgress.author)?.let {
                appDb.bookDao.updateSyncTime(it.bookUrl, syncedAt)
            }
        }
        onSuccess?.invoke()
    }

    suspend fun getBookProgressResult(book: Book): ProgressFetchResult {
        val path = getProgressPath(book.name, book.author)
        return try {
            val byteArray = storage(S3ContainerScope.DEFAULT).download(path)
            val json = String(byteArray)
            val progress = if (json.isJson()) {
                GSON.fromJsonObject<BookProgress>(json).getOrNull()
            } else {
                null
            }
            if (progress != null) {
                ProgressFetchResult.Found(progress)
            } else {
                ProgressFetchResult.NotFound
            }
        } catch (_: ObjectNotFoundException) {
            ProgressFetchResult.NotFound
        } catch (e: Throwable) {
            currentCoroutineContext().ensureActive()
            if (e.message?.startsWith("S3 object not found (404)") == true) {
                ProgressFetchResult.NotFound
            } else {
                io.legado.app.constant.AppLog.put("获取书籍进度失败\n${e.localizedMessage}", e)
                ProgressFetchResult.Error(e)
            }
        }
    }

    suspend fun getBookProgress(book: Book): BookProgress? {
        return (getBookProgressResult(book) as? ProgressFetchResult.Found)?.progress
    }

    suspend fun downloadAllBookProgress() {
        if (!NetworkUtils.isAvailable() || !selectBackend().isOk) return
        val files = try {
            storage(S3ContainerScope.DEFAULT).listFiles(BOOK_PROGRESS_DIR)
        } catch (_: ObjectNotFoundException) {
            return
        }
        val map = files.associateBy { it.displayName }
        val candidates = appDb.bookDao.all.mapNotNull { book ->
            val file = map[getProgressFileName(book.name, book.author)] ?: return@mapNotNull null
            if (file.lastModify <= book.syncTime) null else book to file
        }
        if (candidates.isEmpty()) return
        val semaphore = Semaphore(4)
        coroutineScope {
            candidates.forEach { (book, file) ->
                launch(IO) {
                    val fetchResult = semaphore.withPermit {
                        getBookProgressResult(book)
                    }
                    appDb.runInTransaction {
                        val latest = appDb.bookDao.getBook(book.bookUrl) ?: return@runInTransaction
                        if (file.lastModify <= latest.syncTime) return@runInTransaction
                        val syncedAt = maxOf(file.lastModify, System.currentTimeMillis())
                        when (CloudProgressSyncPolicy.decide(latest.durChapterIndex, latest.durChapterPos, fetchResult)) {
                            SyncMergeAction.APPLY_REMOTE_AND_MARK_SYNCED -> {
                                val progress = (fetchResult as ProgressFetchResult.Found).progress
                                appDb.bookDao.updateSyncedProgress(
                                    bookUrl = latest.bookUrl,
                                    durChapterIndex = progress.durChapterIndex,
                                    durChapterPos = progress.durChapterPos,
                                    durChapterTitle = progress.durChapterTitle,
                                    durChapterTime = progress.durChapterTime,
                                    syncTime = syncedAt
                                )
                            }
                            SyncMergeAction.MARK_SYNCED_ONLY -> {
                                appDb.bookDao.updateSyncTime(latest.bookUrl, syncedAt)
                            }
                            SyncMergeAction.RETRY_LATER -> Unit
                        }
                    }
                }
            }
        }
    }

    private suspend fun listZipFiles(
        path: String,
        backend: CloudStorageBackend,
        emptyOnError: Boolean = false
    ): List<CloudStorageFile> {
        if (!NetworkUtils.isAvailable()) {
            if (emptyOnError) return emptyList()
            throw NoStackTraceException("Network unavailable")
        }
        val files = runCatching {
            backend.listFiles(path)
        }.getOrElse {
            if (it is ObjectNotFoundException) {
                emptyList()
            } else {
                throw it
            }
        }
        return files.filter { !it.isDir && it.displayName.endsWith(".zip", ignoreCase = true) }
    }

    private suspend fun uploadZip(path: String, remoteDirName: String, zipFile: File, backend: CloudStorageBackend) {
        ensureNetwork()
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        backend.makeDir(path)
        backend.upload(path + fileName, zipFile)
    }

    private suspend fun downloadZip(path: String, remoteDirName: String, zipFile: File, backend: CloudStorageBackend) {
        ensureNetwork()
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        backend.downloadTo(path + fileName, zipFile, true)
    }

    private suspend fun deleteZip(path: String, remoteDirName: String, backend: CloudStorageBackend) {
        ensureNetwork()
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        backend.delete(path + fileName)
    }

    private fun storage(scope: S3ContainerScope): CloudStorageBackend {
        return if (type == CloudStorageType.S3) {
            S3CloudStorageBackend(scope)
        } else {
            selectBackend()
        }
    }

    private fun scopedBackend(defaultScope: S3ContainerScope, containerId: String?, scope: String?): CloudStorageBackend {
        if (type != CloudStorageType.S3) return selectBackend()
        val targetScope = scope?.let { S3ContainerScope.from(it) } ?: defaultScope
        return S3CloudStorageBackend(targetScope, containerId)
    }

    private suspend fun backupFiles(): List<CloudStorageFile> {
        return if (type == CloudStorageType.S3) {
            scanBackupFiles()
        } else {
            storage(S3ContainerScope.MAIN_BACKUP).listFiles("")
                .filter {
                    !it.isDir &&
                        it.displayName.startsWith("backup") &&
                        !it.displayName.startsWith(ASSETS_BACKUP_PREFIX, ignoreCase = true) &&
                        it.displayName.endsWith(".zip", ignoreCase = true)
                }
        }
    }

    private suspend fun findBackupLocation(fileName: String): S3BackupIndexItem? {
        // 多个容器可能有同名 backup.zip（onlyLatestBackup），取最新的那个，与 findAssetLocation 口径一致
        return scanBackupIndexItems().filter { it.fileName == fileName }.maxByOrNull { it.time }
    }

    private suspend fun scanBackupFiles(): List<CloudStorageFile> {
        return scanBackupIndexItems()
            .sortedByDescending { it.time }
            .distinctBy { it.fileName }
            .map {
                CloudStorageFile(it.fileName, it.fileName, it.size, it.time, false)
            }
    }

    private suspend fun scanBackupIndexItems(): List<S3BackupIndexItem> {
        if (type != CloudStorageType.S3) return emptyList()
        return S3ContainerManager.listContainers().filter { it.enabled }.flatMap { container ->
            runCatching {
                s3Backend.listFiles(container.id, "")
                    .filter {
                        !it.isDir &&
                            it.displayName.startsWith("backup") &&
                            !it.displayName.startsWith(ASSETS_BACKUP_PREFIX, ignoreCase = true) &&
                            it.displayName.endsWith(".zip", ignoreCase = true)
                    }
                    .map { file ->
                        S3BackupIndexItem(file.displayName, file.lastModify, file.size, container.id)
                    }
            }.getOrDefault(emptyList())
        }
    }

    private suspend fun scanAssetsBackupIndexItems(): List<S3BackupIndexItem> {
        if (type != CloudStorageType.S3) return emptyList()
        return S3ContainerManager.listContainers().filter { it.enabled }.flatMap { container ->
            runCatching {
                s3Backend.listFiles(container.id, "")
                    .filter { !it.isDir && AssetsBackupManager.isAssetsZipName(it.displayName) }
                    .map { file ->
                        S3BackupIndexItem(file.displayName, file.lastModify, file.size, container.id)
                    }
            }.getOrDefault(emptyList())
        }
    }

    private suspend fun findAssetLocation(fileName: String): S3BackupIndexItem? {
        return scanAssetsBackupIndexItems()
            .filter { it.fileName == fileName }
            .maxByOrNull { it.time }
    }
    private fun getThemeTypePath(isNightTheme: Boolean): String = THEMES_DIR + if (isNightTheme) "night/" else "day/"
    private fun getNavigationBarTypePath(isNightTheme: Boolean): String = NAVIGATION_BARS_DIR + if (isNightTheme) "night/" else "day/"
    private fun getTopBarTypePath(isNightTheme: Boolean): String = TOP_BARS_DIR + if (isNightTheme) "night/" else "day/"
    private fun getCoverCollectionTypePath(isNightTheme: Boolean): String = COVER_COLLECTIONS_DIR + if (isNightTheme) "night/" else "day/"
    private fun getUnifiedPackagePath(kind: PackageKind): String = UI_PACKAGES_DIR + "${kind.id}/"

    private fun getProgressPath(name: String, author: String): String = BOOK_PROGRESS_DIR + getProgressFileName(name, author)

    private fun getProgressFileName(name: String, author: String): String {
        return UrlUtil.replaceReservedChar("${name}_${author}".normalizeFileName()) + ".json"
    }

    private fun cachePackageFileNameCandidates(fileName: String): List<String> {
        val raw = fileName.trimEnd('/')
        val withZip = if (raw.endsWith(".zip", ignoreCase = true)) raw else "$raw.zip"
        val normalized = normalizeCachePackageFileName(fileName)
        val normalizedWithZip = normalizeCachePackageFileName(withZip)
        return linkedSetOf(withZip, raw, normalized, normalizedWithZip)
            .filter { it.isNotBlank() }
            .toList()
    }

    private fun normalizeCachePackageFileName(fileName: String): String {
        val safeFileName = UrlUtil.replaceReservedChar(
            fileName.trimEnd('/').removeSuffix(".zip").normalizeFileName()
        ).ifBlank { "cache_${System.currentTimeMillis()}" }
        return "$safeFileName.zip"
    }

    private fun ensureNetwork() {
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
    }
}

