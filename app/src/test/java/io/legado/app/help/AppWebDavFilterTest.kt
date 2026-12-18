package io.legado.app.help

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppWebDavFilterTest {

    @Test
    fun acceptsStandardBackupZipArchive() {
        assertTrue(isWebDavBackupArchiveName("backup2026-12-18.zip"))
        assertTrue(isWebDavBackupArchiveName("backup.zip"))
    }

    @Test
    fun rejectsManifestSidecarAndNonZipFiles() {
        assertFalse(isWebDavBackupArchiveName("backup2026-12-18.zip.manifest.json"))
        assertFalse(isWebDavBackupArchiveName("backup2026-12-18.json"))
        assertFalse(isWebDavBackupArchiveName("backup2026-12-18.zip.tmp"))
        assertFalse(isWebDavBackupArchiveName("other2026-12-18.zip"))
        assertFalse(isWebDavBackupArchiveName(""))
    }
}
