package io.legado.app.help

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.compressPreservingAlpha
import io.legado.app.utils.preferredCoverExtension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

object CoverThumbnailCache {

    private const val thumbWidth = 240
    private const val thumbHeight = 320
    private const val dirName = "cover_thumbs_v2"

    /** 缩略图目录上限（字节）与最长保留天数：原来只增不减，目录会无限膨胀 */
    private const val MAX_CACHE_BYTES = 64L * 1024 * 1024
    private const val MAX_AGE_MS = 60L * 24 * 60 * 60 * 1000
    private const val MAX_INDEX_ENTRIES = 1024

    private sealed interface IndexEntry {
        data class Present(val file: File) : IndexEntry
        data object Missing : IndexEntry
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val trimGate = CoverThumbnailTrimGate()
    private val memoryIndex = ConcurrentHashMap<String, IndexEntry>()

    private fun file(context: Context, key: String?, extension: String): File? {
        if (key.isNullOrBlank()) return null
        val dir = File(context.cacheDir, dirName)
        return File(dir, "${MD5Utils.md5Encode(key)}.$extension")
    }

    private fun putIndex(key: String, entry: IndexEntry) {
        if (memoryIndex.size >= MAX_INDEX_ENTRIES && !memoryIndex.containsKey(key)) {
            synchronized(memoryIndex) {
                if (memoryIndex.size >= MAX_INDEX_ENTRIES && !memoryIndex.containsKey(key)) {
                    val iterator = memoryIndex.keys.iterator()
                    var removed = 0
                    val targetRemove = MAX_INDEX_ENTRIES / 2
                    while (iterator.hasNext() && removed < targetRemove) {
                        iterator.next()
                        iterator.remove()
                        removed++
                    }
                }
            }
        }
        memoryIndex[key] = entry
    }

    /** 纯内存查表，零磁盘 I/O：命中已知缩略图返回 File，未探明或已知缺失返回 null。 */
    fun peekExisting(key: String?): File? {
        if (key.isNullOrBlank()) return null
        return (memoryIndex[key] as? IndexEntry.Present)?.file
    }

    /** 纯内存判负缓存：已探测过磁盘且确认无缩略图时返回 true。 */
    fun isKnownMissing(key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        return memoryIndex[key] === IndexEntry.Missing
    }

    fun invalidateKey(key: String?) {
        if (key.isNullOrBlank()) return
        memoryIndex.remove(key)
    }

    fun clearMemoryIndex() {
        memoryIndex.clear()
    }

    suspend fun existingOnIo(context: Context, key: String?): File? {
        if (key.isNullOrBlank()) return null
        when (val cached = memoryIndex[key]) {
            is IndexEntry.Present -> return cached.file
            IndexEntry.Missing -> return null
            null -> Unit
        }
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            existing(appContext, key)
        }
    }

    fun existing(context: Context, key: String?): File? {
        if (key.isNullOrBlank()) return null
        when (val cached = memoryIndex[key]) {
            is IndexEntry.Present -> return cached.file
            IndexEntry.Missing -> return null
            null -> Unit
        }
        val found = listOf("png", "jpg")
            .asSequence()
            .mapNotNull { file(context, key, it) }
            .firstOrNull { it.exists() && it.length() > 0L }
        putIndex(key, if (found != null) IndexEntry.Present(found) else IndexEntry.Missing)
        return found
    }

    fun saveAsync(context: Context, key: String?, drawable: Drawable) {
        val cacheKey = key
        if (cacheKey.isNullOrBlank()) return
        val source = (drawable as? BitmapDrawable)?.bitmap ?: return
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                saveBitmap(appContext, cacheKey, source)
            }
        }
    }

    fun saveBlocking(context: Context, key: String?, drawable: Drawable) {
        val cacheKey = key
        if (cacheKey.isNullOrBlank()) return
        val source = (drawable as? BitmapDrawable)?.bitmap ?: return
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return
        runCatching {
            saveBitmap(context.applicationContext, cacheKey, source)
        }
    }

    private fun saveBitmap(context: Context, key: String, source: Bitmap) {
        val thumb = Bitmap.createScaledBitmap(source, thumbWidth, thumbHeight, true)
        try {
            val extension = thumb.preferredCoverExtension()
            val target = file(context, key, extension) ?: return
            if (target.exists() && target.length() > 0L) {
                putIndex(key, IndexEntry.Present(target))
                return
            }
            target.parentFile?.mkdirs()
            FileOutputStream(target).use { out ->
                thumb.compressPreservingAlpha(out, 86)
            }
            putIndex(key, IndexEntry.Present(target))
            if (trimGate.tryAcquireAfterWrite()) {
                var didRun = false
                try {
                    trimIfNeeded(target.parentFile)
                    didRun = true
                } finally {
                    trimGate.release(didRun)
                }
            }
        } finally {
            if (thumb !== source) thumb.recycle()
        }
    }

    /**
     * 目录回收：先删超过保留期的旧文件，仍超上限时按最旧优先删到上限内。
     * 全部在 IO 线程（调用方是 IO 协程），失败不影响缓存写入。
     */
    private fun trimIfNeeded(dir: File?) {
        if (dir == null) return
        runCatching {
            val files = dir.listFiles()?.filter { it.isFile } ?: return
            val removable = CoverThumbnailPolicy.selectForRemoval(
                entries = files.map {
                    CoverThumbnailPolicy.Entry(
                        name = it.name,
                        lastModified = it.lastModified(),
                        length = it.length()
                    )
                },
                now = System.currentTimeMillis(),
                maxAgeMs = MAX_AGE_MS,
                maxBytes = MAX_CACHE_BYTES
            )
            if (removable.isEmpty()) return
            val names = removable.toHashSet()
            files.filter { it.name in names }.forEach { it.delete() }
            memoryIndex.entries.removeIf { (_, value) ->
                value is IndexEntry.Present && value.file.name in names
            }
        }
    }
}
