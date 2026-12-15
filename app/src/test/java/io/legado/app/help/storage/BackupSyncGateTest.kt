package io.legado.app.help.storage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupSyncGateTest {

    @Test
    fun `first check is allowed then the next one inside the interval is rejected`() {
        var now = 50_000L
        val gate = BackupSyncGate(nowMs = { now })
        assertTrue(gate.tryAcquire())
        assertFalse(gate.tryAcquire())
        now += BackupSyncGate.DEFAULT_INTERVAL_MS - 1L
        assertFalse(gate.tryAcquire())
        now += 1L
        assertTrue(gate.tryAcquire())
        assertFalse(gate.tryAcquire())
    }

    @Test
    fun `interval is injectable for the boundary test`() {
        var now = 0L
        val gate = BackupSyncGate(minIntervalMs = 1_000L, nowMs = { now })
        assertTrue(gate.tryAcquire())
        now = 999L
        assertFalse(gate.tryAcquire())
        now = 1_000L
        assertTrue(gate.tryAcquire())
    }

    @Test
    fun `clock rollback does not lock the gate`() {
        var now = 10_000L
        val gate = BackupSyncGate(minIntervalMs = 1_000L, nowMs = { now })
        assertTrue(gate.tryAcquire())
        now = 9_000L
        assertTrue(gate.tryAcquire())
        now = 9_999L
        assertFalse(gate.tryAcquire())
    }

    @Test
    fun `MainActivity backup sync consults the gate`() {
        val body = source("src/main/java/io/legado/app/ui/main/MainActivity.kt")
            .substringAfter("private fun backupSync()")
            .substringBefore("override fun onSaveInstanceState")
        assertTrue("mainBackupSyncGate.tryAcquire()" in body)
    }

    private fun source(path: String): String {
        return sequenceOf(File("app/$path"), File(path))
            .firstOrNull(File::isFile)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Missing source: $path")
    }
}
