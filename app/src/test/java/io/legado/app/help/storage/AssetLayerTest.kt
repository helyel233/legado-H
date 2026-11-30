package io.legado.app.help.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetLayerTest {

    @Test
    fun mapsEntryRootsToExpectedLayers() {
        assertEquals(AssetLayer.FONTS, AssetLayer.of("fonts"))
        assertEquals(AssetLayer.FONTS, AssetLayer.of("/fonts\\a.ttf"))
        assertEquals(AssetLayer.UI, AssetLayer.of("unifiedPackages/art/pkg1"))
        assertEquals(AssetLayer.UI, AssetLayer.of("readMenuIcons"))
        assertEquals(AssetLayer.MEDIA, AssetLayer.of("covers/book1.jpg"))
        assertEquals(AssetLayer.LARGE_MEDIA, AssetLayer.of("ai_images/1.png"))
        assertNull(AssetLayer.of("bookshelf.json"))
    }

    @Test
    fun extractsLayerKeyAndDeviceSuffix() {
        assertEquals("fonts", AssetLayer.extractLayerKey("backup_assets_fonts.zip"))
        assertEquals("large_media", AssetLayer.extractLayerKey("backup_assets_large_media-Pixel-9_Pro.zip"))
        assertNull(AssetLayer.extractLayerKey("backup_assets-PhoneA.zip"))

        assertEquals("Pixel-9_Pro", AssetLayer.extractDeviceSuffix("backup_assets_ui-Pixel-9_Pro.zip"))
        assertEquals("PhoneA", AssetLayer.extractDeviceSuffix("backup_assets-PhoneA.zip"))
        assertNull(AssetLayer.extractDeviceSuffix("backup_assets_fonts.zip"))
        assertNull(AssetLayer.extractDeviceSuffix("backup_assets.zip"))
    }

    @Test
    fun findsOnlyStaleAssetsForCurrentDevice() {
        val existing = listOf(
            "backup_assets-PhoneA.zip",
            "backup_assets_fonts-PhoneA.zip",
            "backup_assets_covers-PhoneA.zip",
            "backup_assets_old_peeled-PhoneA.zip",
            "backup_assets_large_media-PhoneA.zip",
            "backup_assets-PhoneB.zip",
            "backup_assets_old_peeled-PhoneB.zip",
            "backup_assets.zip"
        )
        val stale = AssetLayer.findStaleAssetsZipNames(
            existingNames = existing,
            deviceSuffix = "PhoneA",
            activeLayerKeys = setOf("fonts", "ui", "media", "covers")
        )
        assertEquals(
            listOf("backup_assets-PhoneA.zip", "backup_assets_old_peeled-PhoneA.zip"),
            stale
        )
    }

    @Test
    fun findsStaleAssetsWithoutDeviceSuffix() {
        val existing = listOf(
            "backup_assets.zip",
            "backup_assets_fonts.zip",
            "backup_assets_obsolete.zip",
            "backup_assets-PhoneA.zip"
        )
        // 无设备名时无后缀命名空间被多台设备共享，只清理旧单包，绝不删任何分层包
        val stale = AssetLayer.findStaleAssetsZipNames(
            existingNames = existing,
            deviceSuffix = null,
            activeLayerKeys = setOf("fonts")
        )
        assertEquals(listOf("backup_assets.zip"), stale)
    }
}
