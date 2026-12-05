package io.legado.app.api.controller

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import com.bumptech.glide.Glide
import io.legado.app.api.ReturnData
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookProgress
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.CacheManager
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.BookRemoveCleanup
import io.legado.app.help.book.ContentProcessor
import io.legado.app.service.relay.RelayContentSanitizer
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.ImageLoader
import io.legado.app.model.BookCover
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadBook
import io.legado.app.model.localBook.LocalBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.utils.GSON
import io.legado.app.utils.cnCompare
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.isSameOrSubFileOf
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.stackTraceStr
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import splitties.init.appCtx
import java.io.File
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.TimeUnit
import io.legado.app.R

object BookController {

    private val defaultCoverCache by lazy {
        Collections.synchronizedMap(WeakHashMap<Drawable, Bitmap>())
    }

    /**
     * 书架所有书籍
     */
    val bookshelf: ReturnData
        get() {
            val books = appDb.bookDao.all
            val returnData = ReturnData()
            return if (books.isEmpty()) {
                returnData.setErrorMsg(appCtx.getString(R.string.svc_no_books_added_yet))
            } else {
                val data = when (AppConfig.bookshelfSort) {
                    1 -> books.sortedByDescending { it.latestChapterTime }
                    2 -> books.sortedWith { o1, o2 ->
                        o1.name.cnCompare(o2.name)
                    }

                    3 -> books.sortedBy { it.order }
                    else -> books.sortedByDescending { it.durChapterTime }
                }
                returnData.setData(data)
            }
        }

    /**
     * 获取封面：仅允许通过书架书籍记录或应用受控封面缓存目录解析，禁止读取任意路径。
     */
    fun getCover(parameters: Map<String, List<String>>): ReturnData {
        val bookUrl = parameters["url"]?.firstOrNull()?.takeIf { it.isNotBlank() }
        if (bookUrl != null) {
            val book = appDb.bookDao.getBook(bookUrl)
                ?: return ReturnData().setErrorMsg(appCtx.getString(R.string.svc_bookurl_invalid))
            return loadCoverBitmap(validateBookCoverPath(book.getDisplayCover()))
        }
        val rawPath = parameters["path"]?.firstOrNull()?.trim()
            ?: return ReturnData().setErrorMsg("invalid cover path")
        val resolved = resolveAllowedCoverPath(rawPath)
            ?: return ReturnData().setErrorMsg("invalid cover path")
        return loadCoverBitmap(resolved)
    }

    /** Resolve a cover only through an existing bookshelf entry; never accepts a raw file path. */
    fun getRelayBookCover(parameters: Map<String, List<String>>): ReturnData {
        val bookUrl = parameters["url"]?.firstOrNull()
            ?: return ReturnData().setErrorMsg(appCtx.getString(R.string.svc_bookurl_empty))
        val book = appDb.bookDao.getBook(bookUrl)
            ?: return ReturnData().setErrorMsg(appCtx.getString(R.string.svc_bookurl_invalid))
        return loadCoverBitmap(validateBookCoverPath(book.getDisplayCover()))
    }

    private fun resolveAllowedCoverPath(rawPath: String): String? {
        if (rawPath.isEmpty()) return null
        val matchedBookCover = appDb.bookDao.all.any { book ->
            book.getDisplayCover() == rawPath ||
                book.coverUrl == rawPath ||
                book.customCoverUrl == rawPath
        }
        if (matchedBookCover) {
            return validateBookCoverPath(rawPath)
        }
        return validateLocalCoverCacheFile(rawPath)
    }

    private fun validateBookCoverPath(coverPath: String?): String? {
        val path = coverPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (path.startsWith("http://", ignoreCase = true) ||
            path.startsWith("https://", ignoreCase = true)
        ) {
            return path
        }
        return validateLocalCoverCacheFile(path)
    }

    private fun validateLocalCoverCacheFile(rawPath: String): String? {
        val filePath = if (rawPath.startsWith("file://", ignoreCase = true)) {
            runCatching { java.net.URI(rawPath).path }.getOrNull() ?: return null
        } else {
            rawPath
        }
        val candidate = File(filePath)
        val allowedDirs = listOf(
            File(appCtx.externalFiles, "covers"),
            File(appCtx.filesDir, "covers"),
            File(appCtx.cacheDir, "covers")
        )
        return candidate.takeIf { file ->
            file.isFile && allowedDirs.any { dir -> file.isSameOrSubFileOf(dir) }
        }?.canonicalPath
    }

    private fun loadCoverBitmap(coverPath: String?): ReturnData {
        val returnData = ReturnData()
        val ftBitmap = ImageLoader.loadBitmap(appCtx, coverPath)
            .override(84, 112)
            .centerCrop()
            .submit()
        return try {
            returnData.setData(ftBitmap.get(3, TimeUnit.SECONDS))
        } catch (e: Exception) {
            try {
                val drawable = BookCover.defaultDrawable
                val defaultBitmap = defaultCoverCache[drawable] ?: Glide.with(appCtx)
                    .asBitmap()
                    .load(drawable.toBitmap())
                    .override(84, 112)
                    .centerCrop()
                    .submit()
                    .get()
                    .also { defaultCoverCache[drawable] = it }
                returnData.setData(defaultBitmap)
            } catch (e: Exception) {
                returnData.setErrorMsg(e.localizedMessage ?: "getCover error")
            }
        }
    }

    /**
     * 获取正文图片（拒绝本地绝对路径与 file://，防止越权读取设备文件）
     */
    fun getImg(parameters: Map<String, List<String>>): ReturnData {
        val returnData = ReturnData()
        val bookUrl = parameters["url"]?.firstOrNull()
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_bookurl_empty))
        val src = parameters["path"]?.firstOrNull()?.trim()
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_image_url_empty))
        if (!isAllowedWebImageSrc(src)) {
            return returnData.setErrorMsg(appCtx.getString(R.string.svc_image_path_invalid))
        }
        val width = parameters["width"]?.firstOrNull()?.toIntOrNull()?.takeIf { it > 0 } ?: 640
        val book = appDb.bookDao.getBook(bookUrl)
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_bookurl_invalid))
        val bookSource = appDb.bookSourceDao.getBookSource(book.origin)
        val bitmap = runBlocking {
            ImageProvider.cacheImage(book, src, bookSource)
            ImageProvider.getImage(book, src, width)
        }
        return returnData.setData(bitmap)
    }

    internal fun isAllowedWebImageSrc(src: String): Boolean {
        val value = src.trim()
        if (value.isEmpty()) return false
        if (value.startsWith("/") || value.startsWith("\\")) return false
        if (value.startsWith("file:", ignoreCase = true) ||
            value.startsWith("content:", ignoreCase = true)
        ) {
            return false
        }
        return !value.replace('\\', '/').split('/').any { it == ".." }
    }

    /**
     * 更新目录
     */
    fun refreshToc(parameters: Map<String, List<String>>): ReturnData {
        val returnData = ReturnData()
        try {
            val bookUrl = parameters["url"]?.firstOrNull()
            if (bookUrl.isNullOrEmpty()) {
                return returnData.setErrorMsg(appCtx.getString(R.string.svc_url_parameter_required_please_provide_3))
            }
            val book = appDb.bookDao.getBook(bookUrl)
                ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_book_was_not_found_database))
            if (book.isLocal) {
                val toc = LocalBook.getChapterList(book)
                appDb.runInTransaction {
                    appDb.bookChapterDao.replaceByBook(book.bookUrl, toc)
                    appDb.bookDao.update(book)
                }
                return returnData.setData(toc)
            } else {
                val bookSource = appDb.bookSourceDao.getBookSource(book.origin)
                    ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_no_matching_book_source_found))
                val toc = runBlocking {
                    if (book.tocUrl.isBlank()) {
                        WebBook.getBookInfoAwait(bookSource, book)
                    }
                    WebBook.getChapterListAwait(bookSource, book).getOrThrow()
                }
                appDb.runInTransaction {
                    appDb.bookChapterDao.replaceByBook(book.bookUrl, toc)
                    appDb.bookDao.update(book)
                }
                return returnData.setData(toc)
            }
        } catch (e: Exception) {
            return returnData.setErrorMsg(e.localizedMessage ?: "refresh toc error")
        }
    }

    /**
     * 获取目录
     */
    fun getChapterList(parameters: Map<String, List<String>>): ReturnData {
        val bookUrl = parameters["url"]?.firstOrNull()
        val returnData = ReturnData()
        if (bookUrl.isNullOrEmpty()) {
            return returnData.setErrorMsg(appCtx.getString(R.string.svc_url_parameter_required_please_provide_3))
        }
        val chapterList = appDb.bookChapterDao.getChapterList(bookUrl)
        if (chapterList.isEmpty()) {
            return refreshToc(parameters)
        }
        return returnData.setData(chapterList)
    }

    /**
     * 获取正文
     */
    fun getBookContent(parameters: Map<String, List<String>>): ReturnData {
        val bookUrl = parameters["url"]?.firstOrNull()
        val index = parameters["index"]?.firstOrNull()?.toIntOrNull()
        val returnData = ReturnData()
        if (bookUrl.isNullOrEmpty()) {
            return returnData.setErrorMsg(appCtx.getString(R.string.svc_url_parameter_required_please_provide_3))
        }
        if (index == null) {
            return returnData.setErrorMsg(appCtx.getString(R.string.svc_index_parameter_required_please_provide))
        }
        val book = appDb.bookDao.getBook(bookUrl)
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_not_found))
        val chapter = appDb.bookChapterDao.getChapter(bookUrl, index)
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_not_found))
        var content: String? = BookHelp.getContent(book, chapter)
        if (content != null) {
            val contentProcessor = ContentProcessor.get(book.name, book.origin)
            content = runBlocking {
                contentProcessor.getContent(book, chapter, content, includeTitle = false)
                    .toString()
            }
            return returnData.setData(content)
        }
        val bookSource = appDb.bookSourceDao.getBookSource(book.origin)
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_book_source_not_found))
        try {
            content = runBlocking {
                WebBook.getContentAwait(bookSource, book, chapter).let {
                    val contentProcessor = ContentProcessor.get(book.name, book.origin)
                    contentProcessor.getContent(book, chapter, it, includeTitle = false)
                        .toString()
                }
            }
            returnData.setData(content)
        } catch (e: Exception) {
            returnData.setErrorMsg(e.stackTraceStr)
        }
        return returnData
    }

    fun getRelayBookContent(parameters: Map<String, List<String>>): ReturnData {
        val base = getBookContent(parameters)
        if (!base.isSuccess) return base
        val content = base.data as? String ?: return ReturnData().setErrorMsg(appCtx.getString(R.string.svc_invalid_content_format))
        return ReturnData().setData(RelayContentSanitizer.removeImages(content))
    }

    /**
     * 保存书籍
     */
    suspend fun saveBook(postData: String?): ReturnData {
        val returnData = ReturnData()
        GSON.fromJsonObject<Book>(postData).getOrNull()?.let { book ->
            AppCloudStorage.uploadBookProgress(book)
            book.save()
            return returnData.setData("")
        }
        return returnData.setErrorMsg(appCtx.getString(R.string.wrong_format))
    }

    /**
     * 删除书籍
     */
    fun deleteBook(postData: String?): ReturnData {
        val returnData = ReturnData()
        GSON.fromJsonObject<Book>(postData).getOrNull()?.let { book ->
            book.delete()
            BookRemoveCleanup.cleanupRemovedBook(book, deleteOriginal = false)
            return returnData.setData("")
        }
        return returnData.setErrorMsg(appCtx.getString(R.string.wrong_format))
    }

    /**
     * 保存进度
     */
    suspend fun saveBookProgress(postData: String?): ReturnData {
        val returnData = ReturnData()
        GSON.fromJsonObject<BookProgress>(postData)
            .onFailure { it.printOnDebug() }
            .getOrNull()?.let { bookProgress ->
                appDb.bookDao.getBook(bookProgress.name, bookProgress.author)?.let { book ->
                    book.durChapterIndex = bookProgress.durChapterIndex
                    book.durChapterPos = bookProgress.durChapterPos
                    book.durChapterTitle = bookProgress.durChapterTitle
                    book.durChapterTime = bookProgress.durChapterTime
                    AppCloudStorage.uploadBookProgress(bookProgress) {
                        book.syncTime = System.currentTimeMillis()
                    }
                    appDb.bookDao.update(book)
                    ReadBook.book?.let {
                        if (it.name == bookProgress.name &&
                            it.author == bookProgress.author
                        ) {
                            ReadBook.webBookProgress = bookProgress
                        }
                    }
                    return returnData.setData("")
                }
            }
        return returnData.setErrorMsg(appCtx.getString(R.string.wrong_format))
    }

    /**
     * 添加本地书籍
     */
    fun addLocalBook(
        parameters: Map<String, List<String>>,
        files: Map<String, String>
    ): ReturnData {
        val returnData = ReturnData()
        val fileName = parameters["fileName"]?.firstOrNull()
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_filename_cannot_be_empty))
        val fileData = files["fileData"]
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_filedata_cannot_be_empty))
        kotlin.runCatching {
            val uri = LocalBook.saveBookFile(File(fileData).inputStream(), fileName)
            LocalBook.importFile(uri)
        }.onFailure {
            return when (it) {
                is SecurityException -> returnData.setErrorMsg(appCtx.getString(R.string.svc_please_set_book_storage_location))
                else -> returnData.setErrorMsg(appCtx.getString(R.string.svc_failed_save_book_n, it.localizedMessage))
            }
        }
        return returnData.setData(true)
    }

    /**
     * 保存web阅读界面配置
     */
    fun saveWebReadConfig(postData: String?): ReturnData {
        val returnData = ReturnData()
        postData?.let {
            CacheManager.put("webReadConfig", postData)
        } ?: CacheManager.delete("webReadConfig")
        return returnData.setData("")
    }

    /**
     * 获取web阅读界面配置
     */
    fun getWebReadConfig(): ReturnData {
        val returnData = ReturnData()
        val data = CacheManager.get("webReadConfig")
            ?: return returnData.setErrorMsg(appCtx.getString(R.string.svc_not_configured))
        return returnData.setData(data)
    }

}
