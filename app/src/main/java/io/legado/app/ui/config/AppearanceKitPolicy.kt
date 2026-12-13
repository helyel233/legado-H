package io.legado.app.ui.config

import io.legado.app.help.config.pkg.CoverSlotApplyMode
import io.legado.app.help.config.pkg.CoverSlotApplyTarget
import io.legado.app.help.config.pkg.PackageKind
import io.legado.app.help.config.pkg.ParamStylePreset
import io.legado.app.help.config.pkg.UnifiedPackageManifest
import io.legado.app.help.config.pkg.UnifiedPackageRepository
import io.legado.app.utils.normalizeFileName
import java.util.Locale

internal object AppearanceKitPolicy {

    fun sanitizePickedCoverFileName(
        rawName: String,
        fallbackExt: String,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val leaf = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
        val lastDot = leaf.lastIndexOf('.')
        val rawStem = if (lastDot > 0) leaf.substring(0, lastDot) else leaf
        val rawExt = if (lastDot > 0 && lastDot < leaf.length - 1) {
            leaf.substring(lastDot + 1).lowercase(Locale.ROOT)
        } else {
            ""
        }
        val cleanStem = rawStem
            .normalizeFileName()
            .trim('.', ' ')
            .takeIf { it.isNotBlank() && it != "." && it != ".." }
            ?: "cover_asset_$nowMs"
        val cleanExt = rawExt
            .filter { it in 'a'..'z' || it in '0'..'9' }
            .takeIf { it.length in 1..6 }
            ?: fallbackExt
        return cleanStem to cleanExt
    }

    fun resolveAssetExtension(
        lastPathSegment: String?,
        mimeType: String?,
        fallback: String
    ): String {
        val fromPath = lastPathSegment
            ?.substringAfterLast('/', "")
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() && it.length <= 6 }
        if (fromPath != null) return fromPath
        val mime = mimeType.orEmpty().lowercase(Locale.ROOT)
        return when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("bmp") -> "bmp"
            mime.contains("gif") -> "gif"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            mime.contains("ttf") -> "ttf"
            mime.contains("otf") -> "otf"
            mime.contains("ttc") -> "ttc"
            else -> fallback
        }
    }

    fun resolveStudioFontLabel(
        path: String,
        sourceKind: ArtFontSourceKind,
        familyName: String?,
        displayName: String
    ): String {
        if (path.isBlank() || sourceKind == ArtFontSourceKind.DEFAULT) {
            return "系统默认"
        }
        return familyName?.trim()?.takeIf { it.isNotBlank() }
            ?: displayName.trim().takeIf { it.isNotBlank() }
            ?: "系统默认"
    }

    fun buildPackageMetaSummary(
        manifest: UnifiedPackageManifest,
        builtinDefaultCoverSlotId: String = UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID
    ): String {
        return when (manifest.kind) {
            PackageKind.ART -> {
                val art = manifest.art
                val w = art?.dayWallpapers ?: art?.nightWallpapers
                val hasBg = !w?.main.isNullOrBlank() || !w?.topBar.isNullOrBlank() || !w?.welcome.isNullOrBlank()
                val fontCount = listOfNotNull(
                    (art?.dayTypography ?: art?.nightTypography)?.uiFontPath,
                    (art?.dayTypography ?: art?.nightTypography)?.titleFontPath
                ).count { it.isNotBlank() }
                buildString {
                    append("12色板")
                    if (hasBg) append(" · 含壁纸/启动图")
                    if (fontCount > 0) append(" · ${fontCount}项字体")
                }
            }
            PackageKind.COVER_SLOT -> {
                val slot = manifest.coverSlot
                if (manifest.id == builtinDefaultCoverSlotId) {
                    return "系统原生默认封面 · 无自定义图集"
                }
                val targetText = when (
                    CoverSlotApplyTarget.normalize(slot?.applyTarget, defaultValue = CoverSlotApplyTarget.LEGACY_FALLBACK)
                ) {
                    CoverSlotApplyTarget.GROUPS -> "分组封面"
                    CoverSlotApplyTarget.BOTH -> "分组+书籍"
                    else -> "书籍封面"
                }
                val modeText = when (CoverSlotApplyMode.normalize(slot?.applyMode)) {
                    CoverSlotApplyMode.SEQUENCE -> "顺序"
                    CoverSlotApplyMode.MIXED -> "混合"
                    CoverSlotApplyMode.FALLBACK_ONLY -> "仅兜底"
                    else -> "随机"
                }
                val coverCount = slot?.covers?.size ?: 0
                val fallbacks = listOfNotNull(
                    slot?.dayDefaultCoverPath?.takeIf { it.isNotBlank() }?.let { "日默认" },
                    slot?.nightDefaultCoverPath?.takeIf { it.isNotBlank() }?.let { "夜默认" },
                    slot?.groupCoverPath?.takeIf { it.isNotBlank() }?.let { "分组默认" }
                )
                buildString {
                    append("目标: $targetText · 模式: $modeText · 图集 ${coverCount} 张")
                    if (fallbacks.isNotEmpty()) {
                        append(" · ${fallbacks.joinToString("/")}")
                    }
                }
            }
            else -> {
                val g = manifest.param?.surfaceGlobal
                val modeLabel = ParamStylePreset.resolveSummaryLabel(g)
                val corner = String.format(Locale.US, "%.1fx", g?.cornerBaseScale ?: 1f)
                val alpha = "${g?.surfaceAlpha ?: 100}%"
                "$modeLabel · 圆角 $corner · 不透明度 $alpha"
            }
        }
    }
}
