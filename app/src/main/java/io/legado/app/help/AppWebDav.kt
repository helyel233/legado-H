package io.legado.app.help

import android.net.Uri
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookProgress
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.book.CacheCloudIndex
import io.legado.app.help.book.CacheCloudIndexStore
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.SecurePrefs
import io.legado.app.help.storage.Backup
import io.legado.app.help.storage.Restore
import io.legado.app.lib.webdav.Authorization
import io.legado.app.lib.webdav.ObjectNotFoundException
import io.legado.app.lib.webdav.WebDav
import io.legado.app.lib.webdav.WebDavException
import io.legado.app.lib.webdav.WebDavFile
import io.legado.app.model.remote.RemoteBookWebDav
import io.legado.app.utils.AlphanumComparator
import io.legado.app.utils.GSON
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.UrlUtil
import io.legado.app.help.storage.BackupArchiveExtractor
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getPrefString
import io.legado.app.utils.isJson
import io.legado.app.utils.normalizeFileName
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * webDav初始化会访问网络,不要放到主线�?
 */
object AppWebDav {
    private const val defaultWebDavUrl = "https://dav.jianguoyun.com/dav/"
    private val bookProgressUrl get() = "${rootWebDavUrl}bookProgress/"
    private val exportsWebDavUrl get() = "${rootWebDavUrl}books/"
    private val bgWebDavUrl get() = "${rootWebDavUrl}background/"
    private val themesWebDavUrl get() = "${rootWebDavUrl}themes/"
    private val navigationBarsWebDavUrl get() = "${rootWebDavUrl}navigationBars/"
    private val topBarsWebDavUrl get() = "${rootWebDavUrl}topBars/"
    private val coverCollectionsWebDavUrl get() = "${rootWebDavUrl}coverCollections/"

    var authorization: Authorization? = null
        private set

    var defaultBookWebDav: RemoteBookWebDav? = null

    val isOk get() = authorization != null

    val isJianGuoYun get() = rootWebDavUrl.startsWith(defaultWebDavUrl, true)

    init {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            // 主线程首次触达时异步初始化，避免阻塞等待网络导致 ANR
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                upConfig()
            }
        } else {
            runBlocking {
                upConfig()
            }
        }
    }

    private val rootWebDavUrl: String
        get() {
            val configUrl = appCtx.getPrefString(PreferKey.webDavUrl)?.trim()
            var url = if (configUrl.isNullOrEmpty()) defaultWebDavUrl else configUrl
            if (!url.endsWith("/")) url = "${url}/"
            AppConfig.webDavDir?.trim()?.let {
                if (it.isNotEmpty()) {
                    url = "${url}${it}/"
                }
            }
            return url
        }

    private val ensuredDirs: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

    private suspend fun ensureDir(authorization: Authorization, vararg dirUrls: String) {
        dirUrls.forEach { dirUrl ->
            if (ensuredDirs.contains(dirUrl)) return@forEach
            if (WebDav(dirUrl, authorization).makeAsDir()) {
                ensuredDirs.add(dirUrl)
            }
        }
    }

    suspend fun upConfig() {
        val account = appCtx.getPrefString(PreferKey.webDavAccount)
        val password = SecurePrefs.read(PreferKey.webDavPassword)
        if (account.isNullOrEmpty() || password.isNullOrEmpty()) {
            authorization = null
            defaultBookWebDav = null
            ensuredDirs.clear()
            return
        }
        val mAuthorization = Authorization(account, password)
        try {
            checkAuthorization(mAuthorization)
            ensuredDirs.clear()
            if (WebDav(rootWebDavUrl, mAuthorization).makeAsDir()) {
                ensuredDirs.add(rootWebDavUrl)
            }
            val rootBooksUrl = "${rootWebDavUrl}books/"
            defaultBookWebDav = RemoteBookWebDav(rootBooksUrl, mAuthorization)
            authorization = mAuthorization
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: WebDavException) {
            authorization = null
            defaultBookWebDav = null
            ensuredDirs.clear()
        } catch (e: Throwable) {
            AppLog.put("刷新 WebDAV 配置失败，保留既有凭证\n${e.localizedMessage}", e)
        }
    }

    @Throws(WebDavException::class)
    private suspend fun checkAuthorization(authorization: Authorization) {
        if (!WebDav(rootWebDavUrl, authorization).check()) {
            SecurePrefs.remove(PreferKey.webDavPassword)
            appCtx.toastOnUi(R.string.webdav_application_authorization_error)
            throw WebDavException(appCtx.getString(R.string.webdav_application_authorization_error))
        }
    }

    @Throws(Exception::class)
    suspend fun getBackupNames(): ArrayList<String> {
        val names = arrayListOf<String>()
        authorization?.let {
            var files = WebDav(rootWebDavUrl, it).listFiles()
            files = files.sortedWith { o1, o2 ->
                AlphanumComparator.compare(o1.displayName, o2.displayName)
            }.reversed()
            files.forEach { webDav ->
                val name = webDav.displayName
                // 只列出备份包本身，排除同名清单文件（.zip.manifest.json）
                if (isWebDavBackupArchiveName(name)) {
                    names.add(name)
                }
            }
        } ?: throw NoStackTraceException("webDav没有配置")
        return names
    }

    @Throws(WebDavException::class)
    suspend fun restoreWebDav(name: String) {
        val currentAuth = authorization ?: return
        Restore.restoreLocked(
            path = Backup.backupPath,
            assetsOnly = null,
            sourceFileName = name
        ) {
            val webDav = WebDav(rootWebDavUrl + name, currentAuth)
            webDav.downloadTo(Backup.zipFilePath, true)
            BackupArchiveExtractor.extract(File(Backup.zipFilePath), File(Backup.backupPath))
        }
    }

    suspend fun hasBackUp(backUpName: String): Boolean {
        authorization?.let {
            val url = "$rootWebDavUrl${backUpName}"
            return WebDav(url, it).exists()
        }
        return false
    }

    suspend fun lastBackUp(): Result<WebDavFile?> {
        return kotlin.runCatching {
            authorization?.let {
                var lastBackupFile: WebDavFile? = null
                WebDav(rootWebDavUrl, it).listFiles().reversed().forEach { webDavFile ->
                    // 只认备份包本身，排除同名清单文件（.zip.manifest.json）
                    if (isWebDavBackupArchiveName(webDavFile.displayName)) {
                        if (lastBackupFile == null
                            || webDavFile.lastModify > lastBackupFile.lastModify
                        ) {
                            lastBackupFile = webDavFile
                        }
                    }
                }
                lastBackupFile
            }
        }
    }

    /**
     * webDav备份
     * @param fileName 备份文件�?
     */
    @Throws(Exception::class)
    suspend fun backUpWebDav(fileName: String) {
        if (!NetworkUtils.isAvailable()) return
        authorization?.let {
            val putUrl = "$rootWebDavUrl$fileName"
            WebDav(putUrl, it).upload(Backup.zipFilePath)
        }
    }

    suspend fun listThemePackages(isNightTheme: Boolean): List<WebDavFile> {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val dirUrl = getThemeTypeUrl(isNightTheme)
        return try {
            WebDav(dirUrl, authorization).listFiles()
                .filter { !it.isDir && it.displayName.endsWith(".zip", ignoreCase = true) }
        } catch (_: ObjectNotFoundException) {
            emptyList()
        }
    }

    suspend fun uploadThemePackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        val typeUrl = getThemeTypeUrl(isNightTheme)
        ensureDir(authorization, themesWebDavUrl, typeUrl)
        WebDav(typeUrl + fileName, authorization).upload(zipFile)
    }

    suspend fun uploadCachePackage(fileName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val safeFileName = normalizeCachePackageFileName(fileName)
        ensureDir(authorization, exportsWebDavUrl)
        WebDav(exportsWebDavUrl + safeFileName, authorization)
            .upload(zipFile, "application/zip")
    }

    suspend fun downloadCachePackage(fileName: String, zipFile: File) {
        val currentAuthorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        zipFile.parentFile?.mkdirs()
        var lastError: Throwable? = null
        cachePackageFileNameCandidates(fileName).forEach { candidate ->
            runCatching {
                WebDav(exportsWebDavUrl + candidate, currentAuthorization)
                    .downloadTo(zipFile.absolutePath, true)
            }.onSuccess {
                return
            }.onFailure {
                lastError = it
            }
        }
        throw lastError ?: NoStackTraceException("Cache package not found")
    }


    suspend fun deleteCachePackage(fileName: String) {
        val currentAuthorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        WebDav(exportsWebDavUrl + normalizeCachePackageFileName(fileName), currentAuthorization).delete()
    }

    suspend fun downloadCacheIndex(): CacheCloudIndex {
        val authorization = authorization ?: return CacheCloudIndex()
        if (!NetworkUtils.isAvailable()) return CacheCloudIndex()
        return kotlin.runCatching {
            val bytes = WebDav(
                exportsWebDavUrl + CacheCloudIndexStore.remoteFileName(),
                authorization
            ).download()
            GSON.fromJsonObject<CacheCloudIndex>(String(bytes)).getOrNull() ?: CacheCloudIndex()
        }.getOrElse { CacheCloudIndex() }
    }

    suspend fun uploadCacheIndex(index: CacheCloudIndex) {
        val currentAuthorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        ensureDir(currentAuthorization, exportsWebDavUrl)
        WebDav(exportsWebDavUrl + CacheCloudIndexStore.remoteFileName(), currentAuthorization)
            .upload(GSON.toJson(index).toByteArray(), "application/json")
    }

    suspend fun downloadThemePackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        zipFile.parentFile?.mkdirs()
        WebDav(getThemeTypeUrl(isNightTheme) + fileName, authorization)
            .downloadTo(zipFile.absolutePath, true)
    }

    suspend fun deleteThemePackage(isNightTheme: Boolean, remoteDirName: String) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        WebDav(getThemeTypeUrl(isNightTheme) + fileName, authorization).delete()
    }

    suspend fun listNavigationBarPackages(isNightTheme: Boolean): List<WebDavFile> {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val dirUrl = getNavigationBarTypeUrl(isNightTheme)
        return try {
            WebDav(dirUrl, authorization).listFiles()
                .filter { !it.isDir && it.displayName.endsWith(".zip", ignoreCase = true) }
        } catch (_: ObjectNotFoundException) {
            emptyList()
        }
    }

    suspend fun uploadNavigationBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        val typeUrl = getNavigationBarTypeUrl(isNightTheme)
        ensureDir(authorization, navigationBarsWebDavUrl, typeUrl)
        WebDav(typeUrl + fileName, authorization).upload(zipFile)
    }

    suspend fun downloadNavigationBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        zipFile.parentFile?.mkdirs()
        WebDav(getNavigationBarTypeUrl(isNightTheme) + fileName, authorization)
            .downloadTo(zipFile.absolutePath, true)
    }

    suspend fun deleteNavigationBarPackage(isNightTheme: Boolean, remoteDirName: String) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        WebDav(getNavigationBarTypeUrl(isNightTheme) + fileName, authorization).delete()
    }

    suspend fun listTopBarPackages(isNightTheme: Boolean): List<WebDavFile> {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val dirUrl = getTopBarTypeUrl(isNightTheme)
        return try {
            WebDav(dirUrl, authorization).listFiles()
                .filter { !it.isDir && it.displayName.endsWith(".zip", ignoreCase = true) }
        } catch (_: ObjectNotFoundException) {
            emptyList()
        }
    }

    suspend fun uploadTopBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        val typeUrl = getTopBarTypeUrl(isNightTheme)
        ensureDir(authorization, topBarsWebDavUrl, typeUrl)
        WebDav(typeUrl + fileName, authorization).upload(zipFile)
    }

    suspend fun downloadTopBarPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        zipFile.parentFile?.mkdirs()
        WebDav(getTopBarTypeUrl(isNightTheme) + fileName, authorization)
            .downloadTo(zipFile.absolutePath, true)
    }

    suspend fun deleteTopBarPackage(isNightTheme: Boolean, remoteDirName: String) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        WebDav(getTopBarTypeUrl(isNightTheme) + fileName, authorization).delete()
    }
    private fun getThemeTypeUrl(isNightTheme: Boolean): String {
        return themesWebDavUrl + if (isNightTheme) "night/" else "day/"
    }

    private fun getNavigationBarTypeUrl(isNightTheme: Boolean): String {
        return navigationBarsWebDavUrl + if (isNightTheme) "night/" else "day/"
    }

    private fun getTopBarTypeUrl(isNightTheme: Boolean): String {
        return topBarsWebDavUrl + if (isNightTheme) "night/" else "day/"
    }

    suspend fun listCoverCollectionPackages(isNightTheme: Boolean): List<WebDavFile> {
        val authorization = authorization ?: return emptyList()
        if (!NetworkUtils.isAvailable()) return emptyList()
        val dirUrl = getCoverCollectionTypeUrl(isNightTheme)
        return try {
            WebDav(dirUrl, authorization).listFiles()
                .filter { !it.isDir && it.displayName.endsWith(".zip", ignoreCase = true) }
        } catch (_: ObjectNotFoundException) {
            emptyList()
        }
    }

    suspend fun uploadCoverCollectionPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        val typeUrl = getCoverCollectionTypeUrl(isNightTheme)
        ensureDir(authorization, coverCollectionsWebDavUrl, typeUrl)
        WebDav(typeUrl + fileName, authorization).upload(zipFile)
    }

    suspend fun downloadCoverCollectionPackage(isNightTheme: Boolean, remoteDirName: String, zipFile: File) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        zipFile.parentFile?.mkdirs()
        WebDav(getCoverCollectionTypeUrl(isNightTheme) + fileName, authorization)
            .downloadTo(zipFile.absolutePath, true)
    }

    suspend fun deleteCoverCollectionPackage(isNightTheme: Boolean, remoteDirName: String) {
        val authorization = authorization ?: throw NoStackTraceException("WebDAV not configured")
        if (!NetworkUtils.isAvailable()) throw NoStackTraceException("Network unavailable")
        val fileName = "${remoteDirName.trimEnd('/').removeSuffix(".zip")}.zip"
        WebDav(getCoverCollectionTypeUrl(isNightTheme) + fileName, authorization).delete()
    }

    private fun getCoverCollectionTypeUrl(isNightTheme: Boolean): String {
        return coverCollectionsWebDavUrl + if (isNightTheme) "night/" else "day/"
    }

    /**
     * 获取云端所有背景名�?
     */
    private suspend fun getAllBgWebDavFiles(): Result<List<WebDavFile>> {
        return kotlin.runCatching {
            if (!NetworkUtils.isAvailable())
                throw NoStackTraceException("Network unavailable")
            authorization.let {
                it ?: throw NoStackTraceException("WebDAV not configured")
                try {
                    WebDav(bgWebDavUrl, it).listFiles()
                } catch (_: ObjectNotFoundException) {
                    emptyList()
                }
            }
        }
    }

    /**
     * 上传背景图片
     */
    suspend fun upBgs(files: Array<File>) {
        val authorization = authorization ?: return
        if (!NetworkUtils.isAvailable()) return
        val bgWebDavFiles = getAllBgWebDavFiles().getOrThrow()
            .map { it.displayName }
            .toSet()
        val missing = files.filter { !bgWebDavFiles.contains(it.name) && it.exists() }
        if (missing.isEmpty()) return
        ensureDir(authorization, bgWebDavUrl)
        missing.forEach {
            WebDav("$bgWebDavUrl${it.name}", authorization)
                .upload(it)
        }
    }

    /**
     * 下载背景图片
     */
    suspend fun downBgs() {
        val authorization = authorization ?: return
        if (!NetworkUtils.isAvailable()) return
        val bgWebDavFiles = getAllBgWebDavFiles().getOrThrow()
            .map { it.displayName }
            .toSet()
    }

    @Suppress("unused")
    suspend fun exportWebDav(byteArray: ByteArray, fileName: String) {
        if (!NetworkUtils.isAvailable()) return
        try {
            authorization?.let {
                // 如果导出的本地文件存�?开始上�?
                ensureDir(it, exportsWebDavUrl)
                val putUrl = exportsWebDavUrl + fileName
                WebDav(putUrl, it).upload(byteArray, "text/plain")
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            AppLog.put("WebDav导出失败\n${e.localizedMessage}", e, true)
        }
    }

    suspend fun exportWebDav(uri: Uri, fileName: String) {
        if (!NetworkUtils.isAvailable()) return
        try {
            authorization?.let {
                // 如果导出的本地文件存�?开始上�?
                ensureDir(it, exportsWebDavUrl)
                val putUrl = exportsWebDavUrl + fileName
                WebDav(putUrl, it).upload(uri, "text/plain")
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            AppLog.put("WebDav导出失败\n${e.localizedMessage}", e, true)
        }
    }

    suspend fun uploadBookProgress(
        book: Book,
        toast: Boolean = false,
        onSuccess: (() -> Unit)? = null
    ) {
        val authorization = authorization ?: return
        if (!AppConfig.syncBookProgress) return
        if (!NetworkUtils.isAvailable()) return
        try {
            val bookProgress = BookProgress(book)
            val json = GSON.toJson(bookProgress)
            ensureDir(authorization, bookProgressUrl)
            val url = getProgressUrl(book.name, book.author)
            WebDav(url, authorization).upload(json.toByteArray(), "application/json")
            val syncedAt = System.currentTimeMillis()
            book.syncTime = syncedAt
            withContext(Dispatchers.IO) {
                appDb.bookDao.updateSyncTime(book.bookUrl, syncedAt)
            }
            onSuccess?.invoke()
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            AppLog.put("上传进度失败\n${e.localizedMessage}", e, toast)
        }
    }

    suspend fun uploadBookProgress(bookProgress: BookProgress, onSuccess: (() -> Unit)? = null) {
        try {
            val authorization = authorization ?: return
            if (!AppConfig.syncBookProgress) return
            if (!NetworkUtils.isAvailable()) return
            val json = GSON.toJson(bookProgress)
            ensureDir(authorization, bookProgressUrl)
            val url = getProgressUrl(bookProgress.name, bookProgress.author)
            WebDav(url, authorization).upload(json.toByteArray(), "application/json")
            val syncedAt = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                appDb.bookDao.getBook(bookProgress.name, bookProgress.author)?.let {
                    appDb.bookDao.updateSyncTime(it.bookUrl, syncedAt)
                }
            }
            onSuccess?.invoke()
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            AppLog.put("上传进度失败\n${e.localizedMessage}", e)
        }
    }

    private fun getProgressUrl(name: String, author: String): String {
        return bookProgressUrl + getProgressFileName(name, author)
    }

    private fun getProgressFileName(name: String, author: String): String {
        return UrlUtil.replaceReservedChar("${name}_${author}".normalizeFileName()) + ".json"
    }

    suspend fun getBookProgressResult(book: Book): ProgressFetchResult {
        val authorization = authorization
            ?: return ProgressFetchResult.Error(NoStackTraceException("WebDAV not configured"))
        val url = getProgressUrl(book.name, book.author)
        return try {
            val byteArray = WebDav(url, authorization).download()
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
            AppLog.put("获取书籍进度失败\n${e.localizedMessage}", e)
            ProgressFetchResult.Error(e)
        }
    }

    /**
     * 获取书籍进度
     */
    suspend fun getBookProgress(book: Book): BookProgress? {
        return (getBookProgressResult(book) as? ProgressFetchResult.Found)?.progress
    }

    suspend fun downloadAllBookProgress() {
        val authorization = authorization ?: return
        if (!NetworkUtils.isAvailable()) return
        val bookProgressFiles = try {
            WebDav(bookProgressUrl, authorization).listFiles()
        } catch (_: ObjectNotFoundException) {
            return
        }
        val map = hashMapOf<String, WebDavFile>()
        bookProgressFiles.forEach {
            map[it.displayName] = it
        }
        val candidates = appDb.bookDao.all.mapNotNull { book ->
            val progressFileName = getProgressFileName(book.name, book.author)
            val webDavFile = map[progressFileName] ?: return@mapNotNull null
            if (webDavFile.lastModify <= book.syncTime) null else book to webDavFile
        }
        if (candidates.isEmpty()) return
        val semaphore = Semaphore(4)
        coroutineScope {
            candidates.forEach { (book, webDavFile) ->
                launch(Dispatchers.IO) {
                    val fetchResult = semaphore.withPermit {
                        getBookProgressResult(book)
                    }
                    appDb.runInTransaction {
                        val latest = appDb.bookDao.getBook(book.bookUrl) ?: return@runInTransaction
                        if (webDavFile.lastModify <= latest.syncTime) return@runInTransaction
                        val syncedAt = maxOf(webDavFile.lastModify, System.currentTimeMillis())
                        when (CloudProgressSyncPolicy.decide(latest.durChapterIndex, latest.durChapterPos, fetchResult)) {
                            SyncMergeAction.APPLY_REMOTE_AND_MARK_SYNCED -> {
                                val bookProgress = (fetchResult as ProgressFetchResult.Found).progress
                                appDb.bookDao.updateSyncedProgress(
                                    bookUrl = latest.bookUrl,
                                    durChapterIndex = bookProgress.durChapterIndex,
                                    durChapterPos = bookProgress.durChapterPos,
                                    durChapterTitle = bookProgress.durChapterTitle,
                                    durChapterTime = bookProgress.durChapterTime,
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
}

internal fun isWebDavBackupArchiveName(name: String): Boolean =
    name.startsWith("backup") && name.endsWith(".zip")
