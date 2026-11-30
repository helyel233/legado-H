package io.legado.app.help

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCloudStorageFilterMatchingAssetsTest {

    private val localName = "backup_assets-ThisDevice.zip"

    @Test
    fun deviceSuffixMainBackupMatchesSameDeviceFirst() {
        assertEquals(
            listOf("backup_assets-PhoneA.zip"),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = listOf("backup_assets-PhoneB.zip", "backup_assets-PhoneA.zip"),
                mainBackupName = "backup2026-11-24-PhoneA.zip",
                localAssetsFileName = localName
            )
        )
    }

    @Test
    fun deviceSuffixFallsBackToDefaultName() {
        assertEquals(
            listOf("backup_assets.zip"),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = listOf("backup_assets.zip"),
                mainBackupName = "backup2026-11-24-PhoneA.zip",
                localAssetsFileName = localName
            )
        )
    }

    @Test
    fun deviceSuffixNeverMatchesOtherDevice() {
        assertEquals(
            emptyList<String>(),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = listOf("backup_assets-PhoneB.zip"),
                mainBackupName = "backup2026-11-24-PhoneA.zip",
                localAssetsFileName = localName
            )
        )
    }

    @Test
    fun noSuffixMainBackupPrefersLocalExpectedName() {
        assertEquals(
            listOf("backup_assets-ThisDevice.zip"),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = listOf("backup_assets.zip", "backup_assets-ThisDevice.zip"),
                mainBackupName = "backup2026-11-24.zip",
                localAssetsFileName = localName
            )
        )
    }

    @Test
    fun noSuffixMainBackupFallsBackToDefaultName() {
        assertEquals(
            listOf("backup_assets.zip"),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = listOf("backup_assets.zip"),
                mainBackupName = "backup.zip",
                localAssetsFileName = localName
            )
        )
    }

    @Test
    fun nothingMatchesReturnsEmpty() {
        assertEquals(
            emptyList<String>(),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = listOf("unrelated.zip"),
                mainBackupName = "backup.zip",
                localAssetsFileName = localName
            )
        )
    }

    @Test
    fun emptyAssetsListReturnsEmpty() {
        assertEquals(
            emptyList<String>(),
            AppCloudStorage.filterMatchingAssets(
                assetsNames = emptyList(),
                mainBackupName = "backup.zip",
                localAssetsFileName = localName
            )
        )
    }
}
