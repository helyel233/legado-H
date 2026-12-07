package io.legado.app.help.book

import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.config.AppConfig
import java.io.File
import kotlin.math.abs

/**
 * 整书换源时的章节缓存迁移器。
 *
 * 仅处理有本地缓存的在线文本书，严格按「复制到新目录 -> 校验成功 -> 清理旧目录」执行。
 */
internal object SourceChangeCacheMigrator {

    const val MODE_NONE = 0
    const val MODE_INDEX = 1
    const val MODE_TITLE = 2

    private const val MIN_NUM_MATCH_SIMILARITY = 0.5
    private const val IMAGE_FOLDER_NAME = "images"
    private const val NR_SUFFIX = ".nr"

    fun migrate(oldBook: Book, newBook: Book, newChapters: List<BookChapter>): Int {
        val mode = AppConfig.changeSourceMigrateMode
        if (mode == MODE_NONE) return 0
        if (!newBook.canMigrateChapterCache()) return 0
        if (newChapters.isEmpty()) return 0
        if (oldBook.bookUrl == newBook.bookUrl) return 0
        val oldDir = BookHelp.getCacheDir(oldBook)
        if (!oldDir.isDirectory) return 0
        val (cachedChapters, oldTotalCount) = cachedChaptersWithTotal(oldBook)
        if (cachedChapters.isEmpty()) return 0
        val migrated = runCatching {
            migrateFiles(
                oldDir,
                BookHelp.getCacheDir(newBook),
                cachedChapters,
                newChapters,
                mode,
                oldTotalCount,
            )
        }.onFailure {
            AppLog.put("换源迁移缓存失败 ${oldBook.name}\n${it.localizedMessage}", it)
        }.getOrDefault(0)
        if (migrated > 0) {
            CacheManifestHelper.refresh(newBook, newChapters)
            val modeName = if (mode == MODE_INDEX) "序号" else "标题"
            AppLog.putDebug("换源: 按${modeName}迁移了${migrated}个章节的缓存到新书源")
        }
        return migrated
    }

    fun cachedChapters(oldBook: Book): List<CachedChapter> = cachedChaptersWithTotal(oldBook).first

    private fun cachedChaptersWithTotal(oldBook: Book): Pair<List<CachedChapter>, Int> {
        if (!oldBook.canMigrateChapterCache()) return emptyList<CachedChapter>() to 0
        val oldDir = BookHelp.getCacheDir(oldBook)
        if (!oldDir.isDirectory) return emptyList<CachedChapter>() to 0
        val oldFileNames = oldDir.list()?.toHashSet().orEmpty()
        if (oldFileNames.isEmpty()) return emptyList<CachedChapter>() to 0
        val oldChapters = appDb.bookChapterDao.getChapterList(oldBook.bookUrl)
            .filterNot { it.isVolume }
        if (oldChapters.isEmpty()) return emptyList<CachedChapter>() to 0
        val cached = oldChapters.mapIndexedNotNull { realIndex, chapter ->
            val fileName = BookHelp.getChapterCacheFileNames(oldBook, chapter)
                .firstOrNull { oldFileNames.contains(it) }
                ?: return@mapIndexedNotNull null
            CachedChapter(chapter, realIndex, fileName)
        }
        return cached to oldChapters.size
    }

    internal fun migrateFiles(
        oldDir: File,
        newDir: File,
        cachedChapters: List<CachedChapter>,
        newChapters: List<BookChapter>,
        mode: Int,
        oldTotalCount: Int = cachedChapters.maxOfOrNull { it.chapter.index + 1 }
            ?.coerceAtLeast(cachedChapters.size) ?: 0,
    ): Int {
        if (mode == MODE_NONE || cachedChapters.isEmpty()) return 0
        if (oldDir.absolutePath == newDir.absolutePath) return 0
        val plan = buildMatchPlan(cachedChapters, newChapters, mode, oldTotalCount)
        if (plan.isEmpty()) return 0
        if (!newDir.exists() && !newDir.mkdirs()) return 0

        val verifiedSourcesToDelete = ArrayList<File>()
        val writtenTargets = ArrayList<File>()
        var migrated = 0

        plan.forEach { (newChapter, oldFileName) ->
            val source = File(oldDir, oldFileName)
            if (!source.isFile) return@forEach
            val targetName = newChapter.contentCacheFileName()
            val target = File(newDir, targetName)
            if (target.exists()) return@forEach
            if (!copyAndVerify(source, target)) {
                target.delete()
                return@forEach
            }
            writtenTargets.add(target)
            verifiedSourcesToDelete.add(source)
            copyNrFile(source, target)?.let { (oldNr, newNr) ->
                writtenTargets.add(newNr)
                verifiedSourcesToDelete.add(oldNr)
            }
            migrated++
        }

        if (migrated == 0) return 0

        val copiedImages = copyImageFolder(oldDir, newDir)
        copiedImages.forEach { (oldImg, newImg) ->
            writtenTargets.add(newImg)
            verifiedSourcesToDelete.add(oldImg)
        }

        // 先校验所有新目录写入均存在，再清理旧目录已迁移源文件
        check(writtenTargets.all { it.isFile }) { "迁移文件校验失败" }
        verifiedSourcesToDelete.forEach { it.delete() }
        val oldImageDir = File(oldDir, IMAGE_FOLDER_NAME)
        if (oldImageDir.isDirectory && oldImageDir.list().isNullOrEmpty()) {
            oldImageDir.delete()
        }
        if (oldDir.list().isNullOrEmpty()) {
            oldDir.delete()
        }
        return migrated
    }

    private fun copyAndVerify(source: File, target: File): Boolean {
        return runCatching {
            source.copyTo(target, overwrite = false)
            target.isFile && target.length() == source.length()
        }.getOrDefault(false)
    }

    private fun copyNrFile(source: File, target: File): Pair<File, File>? {
        val oldNrFile = File(source.parentFile, source.name.substringBeforeLast('.') + NR_SUFFIX)
        if (!oldNrFile.isFile) return null
        val newNrFile = File(target.parentFile, target.name.substringBeforeLast('.') + NR_SUFFIX)
        if (newNrFile.exists()) return null
        if (!copyAndVerify(oldNrFile, newNrFile)) {
            newNrFile.delete()
            return null
        }
        return oldNrFile to newNrFile
    }

    private fun copyImageFolder(oldDir: File, newDir: File): List<Pair<File, File>> {
        val oldImageDir = File(oldDir, IMAGE_FOLDER_NAME)
        if (!oldImageDir.isDirectory) return emptyList()
        val newImageDir = File(newDir, IMAGE_FOLDER_NAME)
        if (!newImageDir.exists() && !newImageDir.mkdirs()) return emptyList()
        val copied = ArrayList<Pair<File, File>>()
        oldImageDir.listFiles()?.forEach { image ->
            if (!image.isFile) return@forEach
            val target = File(newImageDir, image.name)
            if (target.exists()) return@forEach
            if (copyAndVerify(image, target)) {
                copied.add(image to target)
            } else {
                target.delete()
            }
        }
        return copied
    }

    private fun buildMatchPlan(
        cachedChapters: List<CachedChapter>,
        newChapters: List<BookChapter>,
        mode: Int,
        oldTotalCount: Int,
    ): List<Pair<BookChapter, String>> {
        val realNewChapters = newChapters.filterNot { it.isVolume }
        if (realNewChapters.isEmpty()) return emptyList()
        if (mode == MODE_INDEX) return buildIndexPlan(cachedChapters, realNewChapters)
        val cachedCount = cachedChapters.size
        val oldSpan = oldTotalCount.coerceAtLeast(cachedCount)
        val newSize = realNewChapters.size
        val byPureName = HashMap<String, MutableList<CachedChapter>>(cachedCount)
        val byChapterNum = HashMap<Int, MutableList<CachedChapter>>(cachedCount)
        cachedChapters.forEach { cached ->
            val pureName = ChapterTitleMatcher.pureName(cached.chapter.title)
            if (pureName.isNotEmpty()) {
                byPureName.getOrPut(pureName) { arrayListOf() }.add(cached)
            }
            val chapterNum = ChapterTitleMatcher.chapterNum(cached.chapter.title)
            if (chapterNum > 0) {
                byChapterNum.getOrPut(chapterNum) { arrayListOf() }.add(cached)
            }
        }
        val plan = ArrayList<Pair<BookChapter, String>>(realNewChapters.size)
        val usedFileNames = HashSet<String>(cachedCount)
        realNewChapters.forEach { newChapter ->
            val expectIndex = (newChapter.index.toLong() * oldSpan / newSize).toInt()
            val pureName = ChapterTitleMatcher.pureName(newChapter.title)
            val sameName = byPureName[pureName]
                ?.filterNot { it.fileName in usedFileNames }
                ?.pickClosest(expectIndex)
            val sameNum = if (sameName != null) {
                null
            } else {
                val chapterNum = ChapterTitleMatcher.chapterNum(newChapter.title)
                if (chapterNum <= 0) {
                    null
                } else {
                    byChapterNum[chapterNum]
                        ?.filter {
                            it.fileName !in usedFileNames &&
                                ChapterTitleMatcher.similarity(
                                    it.chapter.title,
                                    newChapter.title,
                                ) >= MIN_NUM_MATCH_SIMILARITY
                        }
                        ?.pickClosest(expectIndex)
                }
            }
            val matched = sameName ?: sameNum ?: return@forEach
            usedFileNames.add(matched.fileName)
            plan.add(newChapter to matched.fileName)
        }
        return plan
    }

    private fun buildIndexPlan(
        cachedChapters: List<CachedChapter>,
        realNewChapters: List<BookChapter>,
    ): List<Pair<BookChapter, String>> {
        val byRealIndex = HashMap<Int, CachedChapter>(cachedChapters.size)
        cachedChapters.forEach { cached ->
            byRealIndex.putIfAbsent(cached.realIndex, cached)
        }
        val plan = ArrayList<Pair<BookChapter, String>>(cachedChapters.size)
        realNewChapters.forEachIndexed { index, newChapter ->
            val cached = byRealIndex[index] ?: return@forEachIndexed
            plan.add(newChapter to cached.fileName)
        }
        return plan
    }

    private fun List<CachedChapter>.pickClosest(expectIndex: Int): CachedChapter? =
        minByOrNull { abs(it.chapter.index - expectIndex) }

    internal data class CachedChapter(
        val chapter: BookChapter,
        val realIndex: Int,
        val fileName: String,
    )
}

internal fun Book.canMigrateChapterCache(): Boolean =
    !isLocal && !isImage && !isAudio && !isVideo && !isWebFile
