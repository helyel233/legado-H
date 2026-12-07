package io.legado.app.utils

import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * 外部 Intent 入口安全校验：拦截指向应用私有数据目录的 file:// 访问，并限制外部文本/URL 体积。
 */
object ExternalIntentSecurityGuard {

    const val MAX_EXTERNAL_TEXT_BYTES = 1024 * 1024

    fun isTextPayloadWithinLimit(
        text: String?,
        maxBytes: Int = MAX_EXTERNAL_TEXT_BYTES
    ): Boolean {
        if (text.isNullOrEmpty()) return true
        if (text.length > maxBytes) return false
        if (text.length * 3 <= maxBytes) return true
        return text.toByteArray(Charsets.UTF_8).size <= maxBytes
    }

    fun isPathInsidePrivateDirs(file: File, privateDirs: Collection<File>): Boolean {
        val targetCanonical = runCatching { file.canonicalFile }.getOrNull() ?: return true
        for (dir in privateDirs) {
            val dirCanonical = runCatching { dir.canonicalFile }.getOrNull() ?: continue
            if (targetCanonical == dirCanonical ||
                targetCanonical.path.startsWith(dirCanonical.path + File.separator)
            ) {
                return true
            }
        }
        return false
    }

    fun collectAppPrivateDirs(context: Context): List<File> {
        val dirs = linkedSetOf<File>()
        context.applicationInfo?.dataDir?.takeIf { it.isNotBlank() }?.let { dirs.add(File(it)) }
        context.filesDir?.let { dirs.add(it) }
        context.cacheDir?.let { dirs.add(it) }
        context.noBackupFilesDir?.let { dirs.add(it) }
        context.codeCacheDir?.let { dirs.add(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.dataDir?.let { dirs.add(it) }
        }
        return dirs.toList()
    }

    fun isBlockedFileUri(context: Context, uri: Uri?): Boolean {
        if (uri == null || !uri.scheme.equals("file", ignoreCase = true)) return false
        val rawPath = uri.path
        if (rawPath.isNullOrBlank()) return true
        return isPathInsidePrivateDirs(File(rawPath), collectAppPrivateDirs(context))
    }

    fun isBlockedFileUrlString(context: Context, rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (!trimmed.startsWith("file:", ignoreCase = true)) return false
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return true
        return isBlockedFileUri(context, parsed)
    }
}
