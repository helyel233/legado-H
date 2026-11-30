package io.legado.app.help.storage

import android.content.Context
import androidx.annotation.StringRes
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.reader.ReaderAssets
import java.util.Locale

enum class AssetLayer(
    val key: String,
    @StringRes val titleRes: Int,
    val optional: Boolean = false,
    val entryRoots: List<String>
) {
    FONTS(
        key = "fonts",
        titleRes = R.string.assets_layer_fonts,
        optional = false,
        entryRoots = listOf(Backup.fontsDirName)
    ),
    UI(
        key = "ui",
        titleRes = R.string.assets_layer_ui,
        optional = false,
        entryRoots = listOf(
            "${Backup.unifiedPackagesDirName}/${UiPackageBackup.UNIFIED_ART}",
            "${Backup.unifiedPackagesDirName}/${UiPackageBackup.UNIFIED_COVER_SLOT}",
            Backup.themePackagesDirName,
            Backup.navigationBarPackagesDirName,
            Backup.topBarPackagesDirName,
            Backup.coverCollectionsDirName,
            Backup.appThemeKitsDirName,
            Backup.advancedTitlePackagesDirName,
            Backup.bubblePackagesDirName,
            ReaderAssets.BACKUP_DIR,
            Backup.readMenuIconsDirName
        )
    ),
    MEDIA(
        key = "media",
        titleRes = R.string.assets_layer_media,
        optional = false,
        entryRoots = listOf(
            PreferKey.bgImage,
            PreferKey.bgImageN,
            PreferKey.bookInfoBgImage,
            PreferKey.bookInfoBgImageN,
            PreferKey.panelBgImage,
            PreferKey.panelBgImageN,
            PreferKey.topBarBgImage,
            PreferKey.topBarBgImageN,
            PreferKey.welcomeImage,
            PreferKey.welcomeImageDark,
            "bg",
            "covers",
            Backup.bookCharacterAvatarsDirName
        )
    ),
    LARGE_MEDIA(
        key = "large_media",
        titleRes = R.string.assets_layer_large_media,
        optional = true,
        entryRoots = listOf(
            Backup.aiImagesDirName,
            Backup.readAloudAudioDirName,
            Backup.illustrationsDirName
        )
    );

    companion object {
        private val SANITIZE_KEY_REGEX = Regex("[^a-z0-9]+")
        private val LAYER_FILE_REGEX = Regex(
            "^backup_assets_([a-z0-9_]+)(?:-.+)?\\.zip$",
            RegexOption.IGNORE_CASE
        )

        val allEntryRoots: Set<String> by lazy {
            entries.flatMap { it.entryRoots }.mapTo(linkedSetOf()) { it.lowercase() }
        }

        private fun normalizeRoot(entryRoot: String): String {
            return entryRoot.trim().replace('\\', '/').trimStart('/').lowercase()
        }

        fun of(entryRoot: String): AssetLayer? {
            val normalized = normalizeRoot(entryRoot)
            if (normalized.isEmpty()) return null
            return entries.firstOrNull { layer ->
                layer.entryRoots.any { root ->
                    val r = root.lowercase()
                    normalized == r || normalized.startsWith("$r/")
                }
            }
        }

        fun canonicalRootOf(entryRoot: String): String? {
            val normalized = normalizeRoot(entryRoot)
            if (normalized.isEmpty()) return null
            for (layer in entries) {
                for (root in layer.entryRoots) {
                    val r = root.lowercase()
                    if (normalized == r || normalized.startsWith("$r/")) {
                        return root
                    }
                }
            }
            return null
        }

        fun fromKey(key: String): AssetLayer? {
            val normalized = key.trim()
            return entries.firstOrNull { it.key.equals(normalized, ignoreCase = true) }
        }

        fun sanitizeRootKey(entryRoot: String): String {
            return entryRoot.lowercase()
                .replace(SANITIZE_KEY_REGEX, "_")
                .trim('_')
        }

        fun extractLayerKey(fileName: String): String? {
            return LAYER_FILE_REGEX.matchEntire(fileName.trim())
                ?.groupValues
                ?.getOrNull(1)
                ?.lowercase()
        }

        fun extractDeviceSuffix(fileName: String): String? {
            val trimmed = fileName.trim()
            val layered = Regex("^backup_assets_[a-z0-9_]+-(.+)\\.zip$", RegexOption.IGNORE_CASE)
                .matchEntire(trimmed)
                ?.groupValues?.getOrNull(1)
            if (!layered.isNullOrBlank()) return layered
            return Regex("^backup_assets-(.+)\\.zip$", RegexOption.IGNORE_CASE)
                .matchEntire(trimmed)
                ?.groupValues?.getOrNull(1)
                ?.takeIf { it.isNotBlank() }
        }

        fun formatSize(bytes: Long): String {
            return if (bytes < 1024L * 1024L) {
                "${(bytes / 1024L).coerceAtLeast(1L)} KB"
            } else {
                "%.1f MB".format(Locale.ROOT, bytes / (1024.0 * 1024.0))
            }
        }

        fun formatAssetLabel(
            context: Context,
            fileName: String,
            sizeBytes: Long? = null
        ): String {
            val layerKey = extractLayerKey(fileName)
            val baseLabel = if (layerKey != null) {
                val layer = fromKey(layerKey)
                when {
                    layer != null -> context.getString(layer.titleRes)
                    layerKey == "covers" -> context.getString(R.string.assets_layer_covers)
                    else -> layerKey
                }
            } else {
                context.getString(R.string.assets_layer_legacy)
            }
            return if (sizeBytes != null && sizeBytes > 0L) {
                "$baseLabel · ${formatSize(sizeBytes)}"
            } else {
                "$baseLabel ($fileName)"
            }
        }

        fun findStaleAssetsZipNames(
            existingNames: Iterable<String>,
            deviceSuffix: String?,
            activeLayerKeys: Set<String>
        ): List<String> {
            val preservedKeys = entries.mapTo(hashSetOf()) { it.key.lowercase() } +
                activeLayerKeys.map { it.lowercase() }
            val trimmedSuffix = deviceSuffix?.trim().orEmpty()
            val (legacyRegex, layeredRegex) = if (trimmedSuffix.isNotEmpty()) {
                val escaped = Regex.escape(trimmedSuffix)
                Regex("^backup_assets-$escaped\\.zip$", RegexOption.IGNORE_CASE) to
                    Regex("^backup_assets_([a-z0-9_]+)-$escaped\\.zip$", RegexOption.IGNORE_CASE)
            } else {
                // 无设备名时分层包的无后缀命名空间被多台设备共享，只清理旧单包，避免删掉其他设备的分层包
                Regex("^backup_assets\\.zip$", RegexOption.IGNORE_CASE) to null
            }
            return existingNames.filter { name ->
                legacyRegex.matches(name) ||
                    (layeredRegex?.matchEntire(name)?.groupValues?.getOrNull(1)?.lowercase()
                        ?.let { it !in preservedKeys } == true)
            }
        }
    }
}
