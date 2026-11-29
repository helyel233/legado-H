package io.legado.app.web.utils

import android.content.res.AssetManager
import android.text.TextUtils
import fi.iki.elonen.NanoHTTPD
import splitties.init.appCtx
import java.io.File
import java.io.IOException


class AssetsWeb(rootPath: String) {
    private val assetManager: AssetManager = appCtx.assets
    private var rootPath = "web"

    init {
        if (!TextUtils.isEmpty(rootPath)) {
            this.rootPath = rootPath
        }
    }

    @Throws(IOException::class)
    fun getResponse(path: String): NanoHTTPD.Response {
        val assetPath = normalizeAssetPath(rootPath, path)
        val inputStream = assetManager.open(assetPath)
        return NanoHTTPD.newChunkedResponse(
            NanoHTTPD.Response.Status.OK,
            getMimeType(assetPath),
            inputStream
        )
    }

    companion object {
        /** 放在 companion 里，单测可以直接调，不用构造会摸 appCtx.assets 的实例。 */
        internal fun getMimeType(path: String): String {
            val dotIndex = path.lastIndexOf('.')
            val slashIndex = maxOf(path.lastIndexOf('/'), path.lastIndexOf(File.separatorChar))
            if (dotIndex < 0 || dotIndex < slashIndex) {
                return "application/octet-stream"
            }
            val suffix = path.substring(dotIndex)
            return when {
                suffix.equals(".html", ignoreCase = true)
                        || suffix.equals(".htm", ignoreCase = true) -> "text/html"
                suffix.equals(".js", ignoreCase = true) -> "text/javascript"
                suffix.equals(".css", ignoreCase = true) -> "text/css"
                suffix.equals(".ico", ignoreCase = true) -> "image/x-icon"
                suffix.equals(".jpg", ignoreCase = true) -> "image/jpg"
                else -> "text/html"
            }
        }

        @Throws(IOException::class)
        internal fun normalizeAssetPath(root: String, path: String): String {
            val normalized = path.replace('\\', '/')
            if (normalized.split('/').any { it == ".." }) {
                throw IOException("Invalid asset path")
            }
            return (root + "/" + normalized.trimStart('/')).replace("/+".toRegex(), File.separator)
        }
    }
}
