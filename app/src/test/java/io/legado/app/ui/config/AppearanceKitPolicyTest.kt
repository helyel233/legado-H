package io.legado.app.ui.config

import io.legado.app.help.config.pkg.ArtPackagePayload
import io.legado.app.help.config.pkg.ArtTypographySpec
import io.legado.app.help.config.pkg.ArtWallpapersSpec
import io.legado.app.help.config.pkg.CoverSlotApplyMode
import io.legado.app.help.config.pkg.CoverSlotApplyTarget
import io.legado.app.help.config.pkg.CoverSlotPackagePayload
import io.legado.app.help.config.pkg.PackageKind
import io.legado.app.help.config.pkg.ParamPackagePayload
import io.legado.app.help.config.pkg.SurfaceGlobalParams
import io.legado.app.help.config.pkg.UnifiedPackageManifest
import io.legado.app.help.config.pkg.UnifiedPackageRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceKitPolicyTest {

    @Test
    fun `sanitizePickedCoverFileName strips path separators and rejects dot stems or invalid extensions`() {
        assertEquals(
            "my_cover" to "png",
            AppearanceKitPolicy.sanitizePickedCoverFileName("/sdcard/DCIM/my_cover.PNG", "jpg", nowMs = 100L)
        )
        assertEquals(
            "win_cover" to "webp",
            AppearanceKitPolicy.sanitizePickedCoverFileName("C:\\temp\\win_cover.webp", "jpg", nowMs = 100L)
        )
        assertEquals(
            "cover_asset_42" to "jpg",
            AppearanceKitPolicy.sanitizePickedCoverFileName("..\\.", "jpg", nowMs = 42L)
        )
        assertEquals(
            "cover_asset_99" to "png",
            AppearanceKitPolicy.sanitizePickedCoverFileName("   ", "png", nowMs = 99L)
        )
    }

    @Test
    fun `resolveAssetExtension prefers path extension then mime type then fallback`() {
        assertEquals("webp", AppearanceKitPolicy.resolveAssetExtension("primary:Pictures/a.WEBP", "image/png", "jpg"))
        assertEquals("png", AppearanceKitPolicy.resolveAssetExtension("document/1234", "image/png", "jpg"))
        assertEquals("jpg", AppearanceKitPolicy.resolveAssetExtension(null, "image/jpeg", "dat"))
        assertEquals("ttf", AppearanceKitPolicy.resolveAssetExtension("font_item", "font/ttf", "font"))
        assertEquals("otf", AppearanceKitPolicy.resolveAssetExtension("font_item", "application/x-font-otf", "font"))
        assertEquals("dat", AppearanceKitPolicy.resolveAssetExtension("primary:a.toolongext", "application/octet-stream", "dat"))
    }

    @Test
    fun `resolveStudioFontLabel falls back cleanly from familyName to displayName to system default`() {
        assertEquals(
            "系统默认",
            AppearanceKitPolicy.resolveStudioFontLabel("", ArtFontSourceKind.LOCAL_FILE, "Noto", "noto.ttf")
        )
        assertEquals(
            "系统默认",
            AppearanceKitPolicy.resolveStudioFontLabel("assets/a.ttf", ArtFontSourceKind.DEFAULT, "Noto", "noto.ttf")
        )
        assertEquals(
            "Source Han Sans",
            AppearanceKitPolicy.resolveStudioFontLabel("assets/a.ttf", ArtFontSourceKind.PACKAGE_EMBEDDED, " Source Han Sans ", "a.ttf")
        )
        assertEquals(
            "a.ttf",
            AppearanceKitPolicy.resolveStudioFontLabel("assets/a.ttf", ArtFontSourceKind.PACKAGE_EMBEDDED, "   ", " a.ttf ")
        )
        assertEquals(
            "系统默认",
            AppearanceKitPolicy.resolveStudioFontLabel("assets/a.ttf", ArtFontSourceKind.LOCAL_FILE, null, "  ")
        )
    }

    @Test
    fun `buildPackageMetaSummary formats ART, COVER_SLOT, builtin default, and PARAM manifests`() {
        val artManifest = UnifiedPackageManifest(
            kind = PackageKind.ART,
            id = "art_1",
            name = "美术包",
            art = ArtPackagePayload(
                dayWallpapers = ArtWallpapersSpec(main = "assets/bg.jpg"),
                dayTypography = ArtTypographySpec(uiFontPath = "assets/ui.ttf", titleFontPath = "")
            )
        )
        assertEquals("12色板 · 含壁纸/启动图 · 1项字体", AppearanceKitPolicy.buildPackageMetaSummary(artManifest))

        val builtinCover = UnifiedPackageManifest(
            kind = PackageKind.COVER_SLOT,
            id = UnifiedPackageRepository.BUILTIN_DEFAULT_COVER_SLOT_ID,
            name = "原生书架封面"
        )
        assertEquals("系统原生默认封面 · 无自定义图集", AppearanceKitPolicy.buildPackageMetaSummary(builtinCover))

        val customCover = UnifiedPackageManifest(
            kind = PackageKind.COVER_SLOT,
            id = "cover_1",
            name = "自定义封面",
            coverSlot = CoverSlotPackagePayload(
                covers = listOf("a.jpg", "b.jpg"),
                applyTarget = CoverSlotApplyTarget.BOTH,
                applyMode = CoverSlotApplyMode.SEQUENCE,
                dayDefaultCoverPath = "day.jpg",
                groupCoverPath = "group.jpg"
            )
        )
        assertEquals(
            "目标: 分组+书籍 · 模式: 顺序 · 图集 2 张 · 日默认/分组默认",
            AppearanceKitPolicy.buildPackageMetaSummary(customCover)
        )

        val paramManifest = UnifiedPackageManifest(
            kind = PackageKind.PARAM,
            id = "param_1",
            name = "磨砂参数包",
            param = ParamPackagePayload(
                surfaceGlobal = SurfaceGlobalParams(
                    materialMode = "frosted",
                    presetMatched = true,
                    cornerBaseScale = 1.25f,
                    surfaceAlpha = 94
                )
            )
        )
        assertEquals("磨砂 · 圆角 1.3x · 不透明度 94%", AppearanceKitPolicy.buildPackageMetaSummary(paramManifest))
    }
}
