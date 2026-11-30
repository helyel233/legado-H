package io.legado.app.help.storage

import io.legado.app.help.storage.Restore.PackageType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory

class RestorePackageTypeTest {

    @Test
    fun fileNamePrefixDecidesAssetsOnly() {
        assertEquals(
            PackageType.ASSETS_ONLY,
            Restore.routePackageType("backup_assets-PhoneA.zip", setOf("whatever"))
        )
        assertEquals(
            PackageType.ASSETS_ONLY,
            Restore.routePackageType("BACKUP_ASSETS.zip", emptySet())
        )
    }

    @Test
    fun coreParamEntryMeansFull() {
        assertEquals(
            PackageType.FULL,
            Restore.routePackageType("backup2026-11-24-PhoneA.zip", setOf("bookshelf.json"))
        )
        assertEquals(
            PackageType.FULL,
            Restore.routePackageType(null, setOf("config.xml"))
        )
    }

    @Test
    fun knownAssetEntryMeansAssetsOnly() {
        assertEquals(
            PackageType.ASSETS_ONLY,
            Restore.routePackageType("unknown.zip", setOf("fonts"))
        )
        assertEquals(
            PackageType.ASSETS_ONLY,
            Restore.routePackageType("unknown.zip", setOf("unifiedPackages/art"))
        )
        assertEquals(
            PackageType.ASSETS_ONLY,
            Restore.routePackageType("unknown.zip", setOf("covers"))
        )
    }

    @Test
    fun unrecognizedEntriesReturnUnknown() {
        assertEquals(
            PackageType.UNKNOWN,
            Restore.routePackageType("unknown.zip", setOf("misc"))
        )
        assertEquals(PackageType.UNKNOWN, Restore.routePackageType("unknown.zip", emptySet()))
        assertEquals(PackageType.UNKNOWN, Restore.routePackageType(null, emptySet()))
    }

    @Test
    fun coreParamWinsOverAssetEntries() {
        // 主包内混有资源目录时必须按全量恢复，不能因为含 fonts 就跳过 DB
        assertEquals(
            PackageType.FULL,
            Restore.routePackageType("backup.zip", setOf("bookshelf.json", "fonts"))
        )
    }

    @Test
    fun peekZipFileClassifiesRealArchives() {
        val dir = createTempDirectory("restore-pkg-test").toFile()
        try {
            val fullZip = writeZip(File(dir, "custom.zip"), listOf("fonts/a.ttf", "bookshelf.json"))
            assertEquals(PackageType.FULL, Restore.peekZipFilePackageType(fullZip))

            val assetsZip = writeZip(
                File(dir, "renamed.zip"),
                listOf("/unifiedPackages\\art\\pkg1\\bg.png")
            )
            assertEquals(PackageType.ASSETS_ONLY, Restore.peekZipFilePackageType(assetsZip))

            val unknownZip = writeZip(File(dir, "other.zip"), listOf("misc/readme.txt"))
            assertEquals(PackageType.UNKNOWN, Restore.peekZipFilePackageType(unknownZip))
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun writeZip(target: File, entryNames: List<String>): File {
        ZipOutputStream(FileOutputStream(target)).use { zos ->
            entryNames.forEach { name ->
                zos.putNextEntry(ZipEntry(name))
                zos.write("x".toByteArray())
                zos.closeEntry()
            }
        }
        return target
    }
}
