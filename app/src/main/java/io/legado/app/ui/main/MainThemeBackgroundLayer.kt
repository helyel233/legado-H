package io.legado.app.ui.main

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.legado.app.constant.PreferKey
import io.legado.app.constant.Theme
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.pkg.WallpaperTransform
import io.legado.app.ui.widget.compose.ComposeThemeImageLayer
import io.legado.app.ui.widget.compose.ComposeThemeImageCrop
import io.legado.app.ui.widget.compose.ComposeThemeImageState
import io.legado.app.utils.FileUtils
import io.legado.app.utils.ImageTypeUtils
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Composable
fun MainThemeBackgroundLayer(
    version: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val signature = remember(version, context) {
        MainThemeBackgroundState.signature(context)
    }
    var state by remember(signature) {
        mutableStateOf(MainThemeBackgroundMetaCache.peek(signature))
    }
    LaunchedEffect(signature, version) {
        state = MainThemeBackgroundMetaCache.resolveOnIo(context, signature)
    }
    val current = state
    ComposeThemeImageLayer(
        state = ComposeThemeImageState(
            file = current?.file,
            animated = (current?.animated == true) && (current.blur == 0),
            crop = current?.crop,
            transform = current?.transform,
            fallbackColor = current?.fallbackColor ?: signature.fallbackColor,
            fileLength = current?.fileLength,
            fileLastModified = current?.fileLastModified
        ),
        modifier = modifier
    )
}

internal fun Context.scheduleMainThemeBackgroundFileCheck(
    scope: CoroutineScope,
    signature: MainThemeBackgroundSignature,
    onChanged: () -> Unit
) {
    val appContext = applicationContext
    scope.launch {
        if (MainThemeBackgroundMetaCache.checkChangedOnIo(appContext, signature)) {
            onChanged()
        }
    }
}

data class MainThemeBackgroundFileMeta(
    val file: File?,
    val fileLength: Long,
    val fileLastModified: Long,
    val animated: Boolean
)

object MainThemeBackgroundMetaCache {

    private val cache = ConcurrentHashMap<String, MainThemeBackgroundFileMeta>()

    private fun cacheKey(signature: MainThemeBackgroundSignature): String {
        return "${signature.themeMode.name}|${signature.eInkMode}|${signature.rawPath.orEmpty()}"
    }

    fun peek(context: Context): MainThemeBackgroundState? {
        return peek(MainThemeBackgroundState.signature(context))
    }

    fun peek(signature: MainThemeBackgroundSignature): MainThemeBackgroundState? {
        if (signature.eInkMode || signature.rawPath.isNullOrBlank()) {
            return MainThemeBackgroundState.fromMeta(
                signature = signature,
                meta = MainThemeBackgroundFileMeta(null, 0L, 0L, false)
            )
        }
        val meta = cache[cacheKey(signature)] ?: return null
        return MainThemeBackgroundState.fromMeta(signature, meta)
    }

    fun prewarm(context: Context) {
        val appContext = context.applicationContext
        val signature = MainThemeBackgroundState.signature(appContext)
        val meta = probeMetaBlocking(appContext, signature)
        cache[cacheKey(signature)] = meta
    }

    suspend fun resolveOnIo(
        context: Context,
        signature: MainThemeBackgroundSignature
    ): MainThemeBackgroundState {
        if (signature.eInkMode || signature.rawPath.isNullOrBlank()) {
            return MainThemeBackgroundState.fromMeta(
                signature = signature,
                meta = MainThemeBackgroundFileMeta(null, 0L, 0L, false)
            )
        }
        val appContext = context.applicationContext
        val meta = withContext(Dispatchers.IO) {
            probeMetaBlocking(appContext, signature)
        }
        cache[cacheKey(signature)] = meta
        return MainThemeBackgroundState.fromMeta(signature, meta)
    }

    suspend fun checkChangedOnIo(
        context: Context,
        signature: MainThemeBackgroundSignature
    ): Boolean {
        if (signature.eInkMode || signature.rawPath.isNullOrBlank()) return false
        val key = cacheKey(signature)
        val previous = cache[key]
        val appContext = context.applicationContext
        val latest = withContext(Dispatchers.IO) {
            probeMetaBlocking(appContext, signature)
        }
        cache[key] = latest
        return previous != null && previous != latest
    }

    fun clear() {
        cache.clear()
    }

    internal fun probeMetaBlocking(
        context: Context,
        signature: MainThemeBackgroundSignature
    ): MainThemeBackgroundFileMeta {
        val rawPath = signature.rawPath?.takeIf { it.isNotBlank() }
            ?: return MainThemeBackgroundFileMeta(null, 0L, 0L, false)
        val imageKey = when (signature.themeMode) {
            Theme.Light -> PreferKey.bgImage
            Theme.Dark -> PreferKey.bgImageN
            else -> return MainThemeBackgroundFileMeta(null, 0L, 0L, false)
        }
        val resolvedPath = MainThemeBackgroundState.resolveBackgroundPathOnIo(context, imageKey, rawPath)
        val file = resolvedPath?.let(::File)?.takeIf { it.isFile && it.canRead() }
            ?: return MainThemeBackgroundFileMeta(null, 0L, 0L, false)
        return MainThemeBackgroundFileMeta(
            file = file,
            fileLength = file.length(),
            fileLastModified = file.lastModified(),
            animated = ImageTypeUtils.isAnimatedImage(file)
        )
    }
}

data class MainThemeBackgroundState(
    val file: File?,
    val animated: Boolean,
    val blur: Int,
    val crop: ComposeThemeImageCrop?,
    val transform: WallpaperTransform?,
    val fallbackColor: Int,
    val fileLength: Long = 0L,
    val fileLastModified: Long = 0L
) {
    companion object {
        fun signature(context: Context): MainThemeBackgroundSignature {
            val fallbackColor = ThemeConfig.getFallbackBackgroundColor(context)
            val themeMode = ThemeConfig.getTheme()
            if (AppConfig.isEInkMode) {
                return MainThemeBackgroundSignature(
                    themeMode = themeMode,
                    rawPath = null,
                    resolvedPath = null,
                    fileLength = 0L,
                    fileLastModified = 0L,
                    blur = 0,
                    crop = null,
                    transform = null,
                    fallbackColor = fallbackColor,
                    eInkMode = true
                )
            }
            val imageKey = when (themeMode) {
                Theme.Light -> PreferKey.bgImage
                Theme.Dark -> PreferKey.bgImageN
                else -> return MainThemeBackgroundSignature(
                    themeMode = themeMode,
                    rawPath = null,
                    resolvedPath = null,
                    fileLength = 0L,
                    fileLastModified = 0L,
                    blur = 0,
                    crop = null,
                    transform = null,
                    fallbackColor = fallbackColor,
                    eInkMode = false
                )
            }
            val blurKey = when (themeMode) {
                Theme.Light -> PreferKey.bgImageBlurring
                Theme.Dark -> PreferKey.bgImageNBlurring
                else -> null
            }
            val cropKey = when (themeMode) {
                Theme.Light -> PreferKey.bgImageCrop
                Theme.Dark -> PreferKey.bgImageNCrop
                else -> null
            }
            val transformKey = when (themeMode) {
                Theme.Light -> PreferKey.bgImageTransform
                Theme.Dark -> PreferKey.bgImageTransformN
                else -> null
            }
            val rawPath = context.getPrefString(imageKey)?.takeIf { it.isNotBlank() }
            return MainThemeBackgroundSignature(
                themeMode = themeMode,
                rawPath = rawPath,
                resolvedPath = rawPath,
                fileLength = 0L,
                fileLastModified = 0L,
                blur = blurKey?.let { context.getPrefInt(it, 0) } ?: 0,
                crop = ThemeConfig.normalizeBackgroundCrop(cropKey?.let { context.getPrefString(it) }),
                transform = transformKey?.let { context.getPrefString(it) }?.takeIf { it.isNotBlank() },
                fallbackColor = fallbackColor,
                eInkMode = false
            )
        }

        internal fun fromMeta(
            signature: MainThemeBackgroundSignature,
            meta: MainThemeBackgroundFileMeta
        ): MainThemeBackgroundState {
            return MainThemeBackgroundState(
                file = meta.file,
                animated = meta.animated,
                blur = signature.blur,
                crop = signature.crop.toComposeCrop(),
                transform = WallpaperTransform.decode(signature.transform),
                fallbackColor = signature.fallbackColor,
                fileLength = meta.fileLength,
                fileLastModified = meta.fileLastModified
            )
        }

        private fun String?.toComposeCrop(): ComposeThemeImageCrop? {
            val normalized = ThemeConfig.normalizeBackgroundCrop(this) ?: return null
            val parts = normalized.split(',').mapNotNull { it.toFloatOrNull() }
            if (parts.size != 4) return null
            return ComposeThemeImageCrop(parts[0], parts[1], parts[2], parts[3])
        }

        internal fun resolveBackgroundPathOnIo(context: Context, imageKey: String, path: String): String? {
            if (!path.startsWith("http", ignoreCase = true)) return path
            val name = urlToBackgroundFileName(path)
            val filePath = FileUtils.getPath(context.externalFiles, imageKey, name)
            return filePath.takeIf { FileUtils.exist(it) }
        }

        private fun urlToBackgroundFileName(url: String): String {
            val suffix = when {
                url.contains(".9.png", ignoreCase = true) -> ".9.png"
                url.contains(".png", ignoreCase = true) -> ".png"
                url.contains(".gif", ignoreCase = true) -> ".gif"
                url.contains("webp", ignoreCase = true) -> ".webp"
                else -> ".jpg"
            }
            return MD5Utils.md5Encode16(url) + suffix
        }
    }
}

data class MainThemeBackgroundSignature(
    val themeMode: Theme,
    val rawPath: String?,
    val resolvedPath: String?,
    val fileLength: Long,
    val fileLastModified: Long,
    val blur: Int,
    val crop: String?,
    val transform: String? = null,
    val fallbackColor: Int,
    val eInkMode: Boolean
)
