package io.legado.app.help.book

import io.legado.app.help.http.dns.DnsScope
import android.graphics.BitmapFactory
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import com.script.rhino.runScriptWithContext
import io.legado.app.constant.AppLog
import io.legado.app.constant.AppPattern
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.book.library.LibraryCloudSync
import io.legado.app.help.review.ReviewSnapshotStore
import io.legado.app.help.review.ReviewWindowPrefetcher
import io.legado.app.help.search.LibrarySearchIndexer
import io.legado.app.help.config.AppConfig
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.ArchiveUtils
import io.legado.app.utils.FileUtils
import io.legado.app.utils.ImageUtils
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.StringUtils
import io.legado.app.utils.SvgUtils
import io.legado.app.utils.UrlUtil
import io.legado.app.utils.createFileIfNotExist
import io.legado.app.utils.exists
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getFile
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.onEachParallel
import io.legado.app.utils.postEvent
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.apache.commons.text.similarity.JaccardSimilarity
import splitties.init.appCtx
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.zip.ZipFile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import io.legado.app.R

@Suppress("unused", "ConstPropertyName")
object BookHelp {
    private val downloadDir: File = appCtx.externalFiles
    private const val cacheFolderName = "book_cache"
    /** 从缓存恢复的章节 url 前缀，见 [recoverChaptersFromCache]。 */
    private const val CACHE_CHAPTER_PREFIX = "cache://"
    /** 带章节序号的缓存文件名：`%05d-{titleMD5}.nb`。（raw string 里用单反斜杠，双写会匹配字面 `\d`） */
    private val indexedCacheFileNameRegex = Regex("""^(\d{5})-([a-fA-F0-9]+)\.nb$""")
    private const val cacheImageFolderName = "images"
    private const val cacheEpubFolderName = "epub"
    private val downloadImages = ConcurrentHashMap<String, Mutex>()

    val cachePath = FileUtils.getPath(downloadDir, cacheFolderName)

    fun clearCache() {
        io.legado.app.model.ReadBook.book?.bookUrl?.let {
            io.legado.app.model.ReadBook.invalidateDirectTextContent(it)
        }
        // 先释放所有书级媒体缓存的 SimpleCache 实例，否则残留实例会让后续探测误判命中
        io.legado.app.help.exoplayer.ExoPlayerHelper.releaseAllBookCaches()
        FileUtils.delete(
            FileUtils.getPath(downloadDir, cacheFolderName)
        )
    }

    fun clearCache(book: Book) {
        io.legado.app.model.ReadBook.invalidateDirectTextContent(book.bookUrl)
        LibrarySearchIndexer.deleteBookAsync(book.bookUrl)
        val filePath = FileUtils.getPath(downloadDir, cacheFolderName, book.getFolderName())
        // 先释放书级媒体缓存的 SimpleCache 实例，否则 media3 会持有目录锁导致删除失败
        io.legado.app.help.exoplayer.ExoPlayerHelper.releaseBookMediaCacheOf(File(filePath))
        FileUtils.delete(filePath)
        ReviewSnapshotStore.clearBookCache(book)
    }

    fun getCacheDir(book: Book): File {
        return downloadDir.getFile(cacheFolderName, book.getFolderName())
    }

    /**
     * 目录加载失败时，从缓存文件反推出一份可阅读的章节记录。
     *
     * 缓存有两种命名：`%05d-{titleMD5}.nb`（带序号，可直接还原顺序）与
     * `c-{内容键MD5}.nb`（稳定命名，文件名不含序号，按缓存写入顺序兜底排序）。
     * 恢复出的章节 url 形如 `cache://{bookUrl}/{缓存文件名}`，读取正文时直接定位该文件，
     * 不再按标题或 url 反推，避免离线时读不到已缓存的正文。
     *
     * @return 恢复的章节列表，没有任何缓存时返回空列表
     */
    fun recoverChaptersFromCache(book: Book): List<BookChapter> {
        val cacheDir = getCacheDir(book)
        if (!cacheDir.isDirectory) return emptyList()
        val files = cacheDir.listFiles { file ->
            file.isFile && file.name.endsWith(".nb")
        }?.toList() ?: return emptyList()
        // 优先用带序号的命名：文件名里的序号就是真实章节顺序
        val indexed = ArrayList<Pair<Int, File>>()
        val stable = ArrayList<File>()
        files.forEach { file ->
            val match = indexedCacheFileNameRegex.matchEntire(file.name)
            if (match != null) {
                match.groupValues[1].toIntOrNull()?.let { indexed.add(it to file) }
            } else if (file.name.startsWith("c-")) {
                stable.add(file)
            }
        }
        val ordered: List<Pair<Int, File>> = if (indexed.isNotEmpty()) {
            indexed.sortedBy { it.first }
        } else {
            // 稳定命名不含序号，退化为按缓存写入顺序（修改时间）排序
            stable.sortedBy { it.lastModified() }.mapIndexed { i, file -> i to file }
        }
        return ordered.map { (index, file) ->
            BookChapter(
                url = "$CACHE_CHAPTER_PREFIX${book.bookUrl}/${file.name}",
                title = readCachedChapterTitle(file) ?: appCtx.getString(R.string.misc_chapter_5, index + 1),
                baseUrl = book.tocUrl.ifEmpty { book.bookUrl },
                bookUrl = book.bookUrl,
                index = index
            )
        }
    }

    /** 缓存正文首行通常是章节标题；过长的首行多半是正文而非标题，直接放弃。 */
    private fun readCachedChapterTitle(file: File): String? = runCatching {
        file.bufferedReader().useLines { lines ->
            lines.firstOrNull { it.isNotBlank() }?.trim()?.takeIf { it.length <= 60 }
        }
    }.getOrNull()

    fun updateCacheFolder(oldBook: Book, newBook: Book) {
        val oldFolderName = oldBook.getFolderNameNoCache()
        val newFolderName = newBook.getFolderNameNoCache()
        if (oldFolderName == newFolderName) return
        val oldFolderPath = FileUtils.getPath(
            downloadDir,
            cacheFolderName,
            oldFolderName
        )
        val newFolderPath = FileUtils.getPath(
            downloadDir,
            cacheFolderName,
            newFolderName
        )
        // 先释放旧目录的媒体缓存实例再移动，否则 media3 会持有目录锁导致移动失败
        io.legado.app.help.exoplayer.ExoPlayerHelper.releaseBookMediaCacheOf(File(oldFolderPath))
        FileUtils.move(oldFolderPath, newFolderPath)
    }

    /**
     * 清除已删除书的缓存 解压缓存
     */
    suspend fun clearInvalidCache() {
        withContext(IO) {
            val bookFolderNames = hashSetOf<String>()
            val originNames = hashSetOf<String>()
            appDb.bookDao.all.forEach {
                clearComicCache(it)
                bookFolderNames.add(it.getFolderName())
                if (it.isEpub) originNames.add(it.originName)
            }
            downloadDir.getFile(cacheFolderName)
                .listFiles()?.forEach { bookFile ->
                    if (!bookFolderNames.contains(bookFile.name)
                        && !CacheManifestHelper.hasManifest(bookFile)
                    ) {
                        // 孤儿目录可能还有书级媒体缓存实例持有目录锁，删除前先释放
                        io.legado.app.help.exoplayer.ExoPlayerHelper.releaseBookMediaCacheOf(bookFile)
                        FileUtils.delete(bookFile.absolutePath)
                    }
                }
            downloadDir.getFile(cacheEpubFolderName)
                .listFiles()?.forEach { epubFile ->
                    if (!originNames.contains(epubFile.name)) {
                        FileUtils.delete(epubFile.absolutePath)
                    }
                }
            FileUtils.delete(ArchiveUtils.TEMP_PATH)
            val filesDir = appCtx.filesDir
            FileUtils.delete("$filesDir/shareBookSource.json")
            FileUtils.delete("$filesDir/shareRssSource.json")
            FileUtils.delete("$filesDir/books.json")
        }
    }

    //清除已经看过的漫画数据
    private fun clearComicCache(book: Book) {
        //只处理漫画
        //为0的时候，不清除已缓存数据
        if (!book.isImage || AppConfig.imageRetainNum == 0) {
            return
        }
        //向前保留设定数量，向后保留预下载数量
        val startIndex = book.durChapterIndex - AppConfig.imageRetainNum
        val endIndex = book.durChapterIndex + AppConfig.preDownloadNum
        val chapterList = appDb.bookChapterDao.getChapterList(book.bookUrl, startIndex, endIndex)
        val imgNames = hashSetOf<String>()
        //获取需要保留章节的图片信息
        chapterList.forEach {
            val content = getContent(book, it)
            if (content != null) {
                val matcher = AppPattern.imgPattern.matcher(content)
                while (matcher.find()) {
                    val src = matcher.group(1) ?: continue
                    if (AppPattern.isVirtualImageSrc(src)) continue
                    val mSrc = NetworkUtils.getAbsoluteURL(it.url, src)
                    imgNames.add("${MD5Utils.md5Encode16(mSrc)}.${getImageSuffix(mSrc)}")
                }
            }
        }
        downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            cacheImageFolderName
        ).listFiles()?.forEach { imgFile ->
            if (!imgNames.contains(imgFile.name)) {
                imgFile.delete()
            }
        }
    }

    suspend fun saveContent(
        bookSource: BookSource,
        book: Book,
        bookChapter: BookChapter,
        content: String
    ) {
        try {
            saveText(book, bookChapter, content)
            LibraryCloudSync.enqueueUpload(book, bookChapter, content)
            //saveImages(bookSource, book, bookChapter, content)
            postEvent(EventBus.SAVE_CONTENT, Pair(book, bookChapter))
            ReviewWindowPrefetcher.onChapterSaved(book, bookChapter)
        } catch (e: Exception) {
            e.printStackTrace()
            AppLog.put("保存正文失败 ${book.name} ${bookChapter.title}", e)
        }
    }

    fun saveText(
        book: Book,
        bookChapter: BookChapter,
        content: String
    ) {
        if (content.isEmpty()) return
        if (EpubContentCachePolicy.isFailurePayload(book.isEpub, content)) {
            delContent(book, bookChapter)
            AppLog.put(
                "拒绝缓存 EPUB 错误正文: book=${book.name}, chapter=${bookChapter.index}:${bookChapter.title}"
            )
            return
        }
        //保存文本：唯一临时文件 + rename 原子替换——预取、缓存下载、阅读加载可能
        //同时写同一章，直接 writeText 或共享 .tmp 会截断/交错，读到残缺正文
        writeTextAtomically(getPrimaryContentFile(book, bookChapter), content)
        // 同步全库搜索索引（异步，不影响保存路径）
        LibrarySearchIndexer.indexChapterAsync(book, bookChapter, content)
        // 清理旧的 index 型文件，避免重复占用和命中过期缓存
        getLegacyContentFile(book, bookChapter)
            ?.takeIf { it.absolutePath != getPrimaryContentFile(book, bookChapter).absolutePath }
            ?.delete()
        if (book.isOnLineTxt && AppConfig.tocCountWords) {
            val wordCount = StringUtils.wordCountFormat(content.length)
            bookChapter.wordCount = wordCount
            appDb.bookChapterDao.upWordCount(bookChapter.bookUrl, bookChapter.url, wordCount)
        }
    }

    /**
     * 原子写正文：先写同目录临时文件再 rename 覆盖。
     * 多个写入者（预取/缓存下载/阅读加载）同时写同一章时，直接 writeText
     * 会让读者看到截断或交错的内容；rename 在应用私有目录内是原子的。
     * rename 失败（跨分区/文件系统不支持）时回退直接写，保证功能可用。
     */
    private fun writeTextAtomically(file: File, content: String) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val prefix = "${file.name}.".let { if (it.length < 3) "tmp$it" else it }
        var tmp: File? = null
        try {
            tmp = File.createTempFile(prefix, ".tmp", parent)
            tmp.writeText(content)
            if (!tmp.renameTo(file)) {
                file.writeText(content)
            }
        } catch (_: Exception) {
            file.writeText(content)
        } finally {
            tmp?.let {
                if (it.exists()) {
                    it.delete()
                }
            }
        }
    }

    fun ensureLegacyContentAlias(
        book: Book,
        bookChapter: BookChapter,
        content: String? = null,
        suffix: String = "nb"
    ) {
        val legacyFile = getLegacyContentFile(book, bookChapter, suffix) ?: return
        if (legacyFile.exists() && legacyFile.length() > 0) return
        val sourceFile = getContentFileCandidates(book, bookChapter, suffix)
            .firstOrNull { it.exists() && it.length() > 0 }
        legacyFile.parentFile?.mkdirs()
        if (sourceFile != null && sourceFile.absolutePath != legacyFile.absolutePath) {
            kotlin.runCatching {
                sourceFile.copyTo(legacyFile, overwrite = true)
            }
            return
        }
        if (!content.isNullOrEmpty()) {
            legacyFile.createFileIfNotExist().writeText(content)
        }
    }

    fun flowImages(bookChapter: BookChapter, content: String): Flow<String> {
        return flow {
            val matcher = AppPattern.imgPattern.matcher(content)
            while (matcher.find()) {
                val src = matcher.group(1) ?: continue
                if (AppPattern.isVirtualImageSrc(src)) continue
                val mSrc = NetworkUtils.getAbsoluteURL(bookChapter.url, src)
                emit(mSrc)
            }
        }
    }

    suspend fun saveImages(
        bookSource: BookSource,
        book: Book,
        bookChapter: BookChapter,
        content: String,
        concurrency: Int = AppConfig.threadCount
    ) = coroutineScope {
        flowImages(bookChapter, content).onEachParallel(concurrency) { mSrc ->
            saveImage(bookSource, book, mSrc, bookChapter)
        }.collect()
    }

    suspend fun saveImage(
        bookSource: BookSource?,
        book: Book,
        src: String,
        chapter: BookChapter? = null
    ) {
        if (AppPattern.isVirtualImageSrc(src)) {
            return
        }
        if (isImageExist(book, src)) {
            return
        }
        val mutex = synchronized(this) {
            downloadImages.getOrPut(src) { Mutex() }
        }
        mutex.lock()
        try {
            if (isImageExist(book, src)) {
                return
            }
            val analyzeUrl = AnalyzeUrl(
                dnsScope = DnsScope.IMAGE,
                mUrl = src, source = bookSource, coroutineContext = currentCoroutineContext()
            )
            val bytes = analyzeUrl.getByteArrayAwait()
            //某些图片被加密，需要进一步解密
            runScriptWithContext {
                ImageUtils.decode(
                    src, bytes, isCover = false, bookSource, book
                )
            }?.let {
                if (!checkImage(it)) {
                    // 如果部分图片失效，每次进入正文都会花很长时间再次获取图片数据
                    // 所以无论如何都要将数据写入到文件里
                    // throw NoStackTraceException("数据异常")
                    AppLog.put("${book.name} ${chapter?.title} 图片 $src 下载错误 数据异常")
                }
                writeImage(book, src, it)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val msg = "${book.name} ${chapter?.title} 图片 $src 下载失败\n${e.localizedMessage}"
            AppLog.put(msg, e)
        } finally {
            downloadImages.remove(src)
            mutex.unlock()
        }
    }

    fun getImage(book: Book, src: String): File {
        return downloadDir.getFile(
            cacheFolderName,
            book.getFolderName(),
            cacheImageFolderName,
            "${MD5Utils.md5Encode16(src)}.${getImageSuffix(src)}"
        )
    }

    @Synchronized
    fun writeImage(book: Book, src: String, bytes: ByteArray) {
        getImage(book, src).createFileIfNotExist().writeBytes(bytes)
    }

    @Synchronized
    fun isImageExist(book: Book, src: String): Boolean {
        return getImage(book, src).exists()
    }

    fun getImageSuffix(src: String): String {
        return UrlUtil.getSuffix(src, "jpg")
    }

    @Throws(IOException::class, FileNotFoundException::class)
    fun getEpubFile(book: Book): ZipFile {
        val uri = book.getLocalUri()
        if (uri.isContentScheme()) {
            FileUtils.createFolderIfNotExist(downloadDir, cacheEpubFolderName)
            val path = FileUtils.getPath(downloadDir, cacheEpubFolderName, book.originName)
            val file = File(path)
            val doc = DocumentFile.fromSingleUri(appCtx, uri)
                ?: throw IOException("文件不存在")
            if (!file.exists() || doc.lastModified() > book.latestChapterTime) {
                LocalBook.getBookInputStream(book).use { inputStream ->
                    FileOutputStream(file).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
            }
            return ZipFile(file)
        }
        return ZipFile(uri.path)
    }

    /**
     * 获取本地书籍文件的ParcelFileDescriptor
     *
     * @param book
     * @return
     */
    @Throws(IOException::class, FileNotFoundException::class)
    fun getBookPFD(book: Book): ParcelFileDescriptor? {
        val uri = book.getLocalUri()
        return if (uri.isContentScheme()) {
            appCtx.contentResolver.openFileDescriptor(uri, "r")
        } else {
            ParcelFileDescriptor.open(File(uri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    fun getChapterFiles(book: Book): HashSet<String> {
        val fileNames = hashSetOf<String>()
        if (book.isLocalTxt) {
            return fileNames
        }
        FileUtils.createFolderIfNotExist(
            downloadDir,
            subDirs = arrayOf(cacheFolderName, book.getFolderName())
        ).list()?.let {
            fileNames.addAll(it)
        }
        return fileNames
    }

    fun getChapterCacheFileNames(
        book: Book,
        chapter: BookChapter,
        suffix: String = "nb"
    ): Set<String> {
        return getContentFileCandidates(book, chapter, suffix)
            .mapTo(linkedSetOf()) { it.name }
    }

    /**
     * 检测该章节是否下载
     */
    fun hasContent(book: Book, bookChapter: BookChapter): Boolean {
        return if (book.isLocalTxt ||
            (bookChapter.isVolume && bookChapter.url.startsWith(bookChapter.title))
        ) {
            true
        } else {
            getContentFileCandidates(book, bookChapter).any { it.exists() }
        }
    }

    /**
     * 检测图片是否下载
     */
    fun hasImageContent(book: Book, bookChapter: BookChapter): Boolean {
        if (!hasContent(book, bookChapter)) {
            return false
        }
        var ret = true
        val op = BitmapFactory.Options()
        op.inJustDecodeBounds = true
        getContent(book, bookChapter)?.let {
            val matcher = AppPattern.imgPattern.matcher(it)
            while (matcher.find()) {
                val src = matcher.group(1)!!
                if (AppPattern.isVirtualImageSrc(src)) continue
                val image = AiImageGalleryManager.resolveImageFile(src) ?: getImage(book, src)
                if (!image.exists()) {
                    ret = false
                    continue
                }
                BitmapFactory.decodeFile(image.absolutePath, op)
                if (op.outWidth < 1 && op.outHeight < 1) {
                    if (SvgUtils.getSize(image.absolutePath) != null) {
                        continue
                    }
                    ret = false
                    image.delete()
                }
            }
        }
        return ret
    }

    private fun checkImage(bytes: ByteArray): Boolean {
        val op = BitmapFactory.Options()
        op.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        if (op.outWidth < 1 && op.outHeight < 1) {
            return SvgUtils.getSize(ByteArrayInputStream(bytes)) != null
        }
        return true
    }

    /**
     * 读取章节内容
     */
    fun getContent(book: Book, bookChapter: BookChapter): String? {
        val primaryFile = getPrimaryContentFile(book, bookChapter)
        val candidates = getContentFileCandidates(book, bookChapter)
        val file = candidates.firstOrNull { it.exists() }
        if (file != null) {
            // 命中内存缓存就不必再读盘：翻章、排版重算、滚动预览会反复读同一章
            val cacheKey = ChapterContentCache.keyOf(file)
            val string = ChapterContentCache.get(cacheKey)
                ?: file.readText().also { ChapterContentCache.put(cacheKey, it) }
            if (EpubContentCachePolicy.isFailurePayload(book.isEpub, string)) {
                candidates.forEach { cached -> cached.delete() }
                AppLog.put(
                    "已删除 EPUB 错误正文缓存: book=${book.name}, " +
                        "chapter=${bookChapter.index}:${bookChapter.title}"
                )
            } else {
                if (string.isEmpty()) {
                    return null
                }
                if (file.absolutePath != primaryFile.absolutePath) {
                    primaryFile.parentFile?.mkdirs()
                    kotlin.runCatching {
                        file.copyTo(primaryFile, overwrite = true)
                        file.delete()
                    }
                }
                val needRefreshEpubContent = EpubContentCachePolicy.needsRendererRefresh(
                    isEpub = book.isEpub,
                    adaptSpecialStyle = AppConfig.adaptSpecialStyle,
                    useEpubCore = AppConfig.useEpubCore,
                    content = string
                )
                if (needRefreshEpubContent) {
                    val epubContent = LocalBook.getContent(book, bookChapter)
                    if (epubContent != null) {
                        saveText(book, bookChapter, epubContent)
                        return epubContent
                    }
                }
                return string
            }
        }
        if (book.isLocal) {
            val string = LocalBook.getContent(book, bookChapter)
            if (string != null && book.isEpub) {
                saveText(book, bookChapter, string)
            }
            return string
        }
        return null
    }

    /**
     * 删除章节内容
     */
    fun delContent(book: Book, bookChapter: BookChapter) {
        io.legado.app.model.ReadBook.invalidateDirectTextContent(book.bookUrl)
        LibrarySearchIndexer.deleteChapterAsync(book.bookUrl, bookChapter.index)
        val candidates = getContentFileCandidates(book, bookChapter)
        candidates.forEach {
            if (it.exists()) it.delete()
        }
        // 文件已删，仅精确驱逐该章节对应的内存缓存，避免误伤同书或他书的其余已缓存章节
        ChapterContentCache.removeAll(candidates)
    }

    /**
     * 删除单章缓存。漫画会一并删除正文中引用的图片缓存。
     */
    fun delChapterCache(book: Book, bookChapter: BookChapter) {
        if (book.isImage) {
            delChapterImages(book, bookChapter)
        }
        delContent(book, bookChapter)
    }

    private fun delChapterImages(book: Book, bookChapter: BookChapter) {
        val content = getContent(book, bookChapter) ?: return
        val matcher = AppPattern.imgPattern.matcher(content)
        while (matcher.find()) {
            val src = matcher.group(1) ?: continue
            if (AppPattern.isVirtualImageSrc(src)) continue
            if (AiImageGalleryManager.imageIdFromUri(src) != null) continue
            val mSrc = NetworkUtils.getAbsoluteURL(bookChapter.url, src)
            getImage(book, mSrc).takeIf { it.exists() }?.delete()
        }
    }

    /**
     * 设置是否禁用正文的去除重复标题,针对单个章节
     */
    fun setRemoveSameTitle(book: Book, bookChapter: BookChapter, removeSameTitle: Boolean) {
        val file = getPrimaryContentFile(book, bookChapter, "nr")
        val contentProcessor = ContentProcessor.get(book)
        if (removeSameTitle) {
            contentProcessor.removeSameTitleCache.remove(file.name)
            getContentFileCandidates(book, bookChapter, "nr").forEach {
                contentProcessor.removeSameTitleCache.remove(it.name)
                it.delete()
            }
        } else {
            file.createFileIfNotExist()
            contentProcessor.removeSameTitleCache.add(file.name)
        }
    }

    fun remapContentCache(book: Book, oldChapters: List<BookChapter>, newChapters: List<BookChapter>) {
        if (book.isLocal || oldChapters.isEmpty() || newChapters.isEmpty()) return
        val oldByUrlKey = oldChapters
            .filter { !it.isVolume && it.url.isNotBlank() }
            .associateBy { it.contentCacheIdentity() }
        val oldByTitle = oldChapters
            .groupBy { it.title.trim() }
            .mapValues { (_, value) -> value.singleOrNull() }
        newChapters.forEach { newChapter ->
            val oldChapter = oldByUrlKey[newChapter.contentCacheIdentity()]
                ?: oldByTitle[newChapter.title.trim()]
                ?: return@forEach
            migrateChapterCacheFiles(book, oldChapter, newChapter, "nb")
            migrateChapterCacheFiles(book, oldChapter, newChapter, "nr")
        }
    }

    private fun migrateChapterCacheFiles(
        book: Book,
        oldChapter: BookChapter,
        newChapter: BookChapter,
        suffix: String
    ) {
        val target = getPrimaryContentFile(book, newChapter, suffix)
        if (target.exists()) return
        val candidates = linkedSetOf<File>()
        getLegacyContentFile(book, oldChapter, suffix)?.let(candidates::add)
        getStableContentFile(book, oldChapter, suffix)?.let(candidates::add)
        val source = candidates.firstOrNull { it.exists() } ?: return
        target.parentFile?.mkdirs()
        kotlin.runCatching {
            source.copyTo(target, overwrite = true)
            if (source.absolutePath != target.absolutePath) {
                source.delete()
            }
        }
    }

    internal fun readStoredContent(book: Book, chapter: BookChapter): String? {
        val file = getContentFileCandidates(book, chapter).firstOrNull { it.isFile } ?: return null
        return file.readText().takeIf { it.isNotEmpty() }
    }

    private fun getContentFileCandidates(book: Book, chapter: BookChapter, suffix: String = "nb"): List<File> {
        val files = linkedSetOf<File>()
        getPrimaryContentFile(book, chapter, suffix).let(files::add)
        getLegacyContentFile(book, chapter, suffix)?.let(files::add)
        return files.toList()
    }

    private fun getPrimaryContentFile(book: Book, chapter: BookChapter, suffix: String = "nb"): File {
        // 从缓存恢复的章节：url 里带着缓存文件名，直接定位，不必再按标题或 url 反推
        if (chapter.url.startsWith(CACHE_CHAPTER_PREFIX)) {
            val fileName = chapter.url.substringAfterLast('/')
            if (fileName.isNotBlank()) {
                return downloadDir.getFile(cacheFolderName, book.getFolderName(), fileName)
            }
        }
        return if (book.isLocal) {
            downloadDir.getFile(cacheFolderName, book.getFolderName(), chapter.getFileName(suffix))
        } else {
            getStableContentFile(book, chapter, suffix)
                ?: downloadDir.getFile(cacheFolderName, book.getFolderName(), chapter.getFileName(suffix))
        }
    }

    private fun getLegacyContentFile(book: Book, chapter: BookChapter, suffix: String = "nb"): File? {
        return if (book.isLocal) {
            null
        } else {
            downloadDir.getFile(cacheFolderName, book.getFolderName(), chapter.getFileName(suffix))
        }
    }

    private fun getStableContentFile(book: Book, chapter: BookChapter, suffix: String = "nb"): File? {
        return if (book.isLocal) {
            null
        } else {
            downloadDir.getFile(cacheFolderName, book.getFolderName(), chapter.contentCacheFileName(suffix))
        }
    }

    /**
     * 获取是否去除重复标题
     */
    fun removeSameTitle(book: Book, bookChapter: BookChapter): Boolean {
        return getContentFileCandidates(book, bookChapter, "nr").none { it.exists() }
    }

    /**
     * 格式化书名
     */
    fun formatBookName(name: String): String {
        return name
            .replace(AppPattern.nameRegex, "")
            .trim { it <= ' ' }
    }

    /**
     * 格式化作者
     */
    fun formatBookAuthor(author: String): String {
        return author
            .replace(AppPattern.authorRegex, "")
            .trim { it <= ' ' }
    }

    private val jaccardSimilarity by lazy {
        JaccardSimilarity()
    }

    /**
     * 根据目录名获取当前章节
     */
    fun getDurChapter(
        oldDurChapterIndex: Int,
        oldDurChapterName: String?,
        newChapterList: List<BookChapter>,
        oldChapterListSize: Int = 0
    ): Int {
        if (oldDurChapterIndex <= 0) return 0
        if (newChapterList.isEmpty()) return oldDurChapterIndex
        val oldChapterNum = getChapterNum(oldDurChapterName)
        val oldName = getPureChapterName(oldDurChapterName)
        val newChapterSize = newChapterList.size
        val durIndex =
            if (oldChapterListSize <= 0) {
                oldDurChapterIndex.coerceIn(0, newChapterSize - 1)
            } else {
                (oldDurChapterIndex.toLong() * newChapterSize / oldChapterListSize)
                    .toInt()
                    .coerceIn(0, newChapterSize - 1)
            }
        val min = max(0, min(oldDurChapterIndex, durIndex) - 10)
        val max = min(newChapterSize - 1, max(oldDurChapterIndex, durIndex) + 10)
        var nameSim = 0.0
        var newIndex = 0
        var newNum = 0
        if (oldName.isNotEmpty()) {
            for (i in min..max) {
                val newName = getPureChapterName(newChapterList[i].title)
                val temp = jaccardSimilarity.apply(oldName, newName)
                if (temp > nameSim) {
                    nameSim = temp
                    newIndex = i
                }
            }
        }
        if (nameSim < 0.96 && oldChapterNum > 0) {
            for (i in min..max) {
                val temp = getChapterNum(newChapterList[i].title)
                if (temp == oldChapterNum) {
                    newNum = temp
                    newIndex = i
                    break
                } else if (abs(temp - oldChapterNum) < abs(newNum - oldChapterNum)) {
                    newNum = temp
                    newIndex = i
                }
            }
        }
        return if (nameSim > 0.96 || abs(newNum - oldChapterNum) < 1) {
            newIndex
        } else {
            min(max(0, newChapterList.size - 1), oldDurChapterIndex)
        }
    }

    fun getDurChapter(
        oldBook: Book,
        newChapterList: List<BookChapter>
    ): Int {
        return oldBook.run {
            getDurChapter(durChapterIndex, durChapterTitle, newChapterList, totalChapterNum)
        }
    }

    private val chapterNamePattern1 by lazy {
        Pattern.compile(
            ".*?第([\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)[章节篇回集话]"
        )
    }

    @Suppress("RegExpSimplifiable")
    private val chapterNamePattern2 by lazy {
        Pattern.compile(
            "^(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+[,:、])*([\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)(?:[,:、]|\\.[^\\d])"
        )
    }

    private val regexA by lazy {
        return@lazy "\\s".toRegex()
    }

    private fun getChapterNum(chapterName: String?): Int {
        chapterName ?: return -1
        val chapterName1 = StringUtils.fullToHalf(chapterName).replace(regexA, "")
        return StringUtils.stringToInt(
            (
                    chapterNamePattern1.matcher(chapterName1).takeIf { it.find() }
                        ?: chapterNamePattern2.matcher(chapterName1).takeIf { it.find() }
                    )?.group(1)
                ?: "-1"
        )
    }

    private val regexOther by lazy {
        // 所有非字母数字中日韩文字 CJK区+扩展A-F区
        @Suppress("RegExpDuplicateCharacterInClass")
        return@lazy "[^\\w\\u4E00-\\u9FEF〇\\u3400-\\u4DBF\\u20000-\\u2A6DF\\u2A700-\\u2EBEF]".toRegex()
    }

    @Suppress("RegExpUnnecessaryNonCapturingGroup", "RegExpSimplifiable")
    private val regexB by lazy {
        //章节序号，排除处于结尾的状况，避免将章节名替换为空字串
        return@lazy "^.*?第(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)[章节篇回集话](?!$)|^(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+[,:、])*(?:[\\d零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+)(?:[,:、](?!$)|\\.(?=[^\\d]))".toRegex()
    }

    private val regexC by lazy {
        //前后附加内容，整个章节名都在括号中时只剔除首尾括号，避免将章节名替换为空字串
        return@lazy "(?!^)(?:[〖【《〔\\[{(][^〖【《〔\\[{()〕》】〗\\]}]+)?[)〕》】〗\\]}]$|^[〖【《〔\\[{(](?:[^〖【《〔\\[{()〕》】〗\\]}]+[〕》】〗\\]})])?(?!$)".toRegex()
    }

    private fun getPureChapterName(chapterName: String?): String {
        return if (chapterName == null) "" else StringUtils.fullToHalf(chapterName)
            .replace(regexA, "")
            .replace(regexB, "")
            .replace(regexC, "")
            .replace(regexOther, "")
    }

}
