package io.legado.app.help.storage

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupSideEffectContractTest {

    @Test
    fun `main activity only runs exit cleanup and auto backup when really finishing`() {
        val onDestroy = source("src/main/java/io/legado/app/ui/main/MainActivity.kt")
            .substringAfter("override fun onDestroy() {")
            .substringBefore("override fun recreate() {")
        val finishingBlock = onDestroy.substringAfter("if (isFinishing) {")
        assertTrue("BookHelp.clearInvalidCache()" in finishingBlock)
        assertTrue("Backup.autoBack(this)" in finishingBlock)
    }

    @Test
    fun `auto backup fast returns on skip with a single Chinese log line`() {
        val autoBack = source("src/main/java/io/legado/app/help/storage/Backup.kt")
            .substringAfter("fun autoBack(context: Context) {")
            .substringBefore("fun autoBackupOnShelfChangeIfNeeded(")
        val beforeCoroutine = autoBack.substringBefore("Coroutine.async(")
        assertTrue("if (!shouldBackup()) {" in beforeCoroutine)
        assertTrue("AppLog.put(\"自动备份跳过: 今日已备份\")" in beforeCoroutine)
        assertTrue("return" in beforeCoroutine)
        assertTrue("Auto backup skipped" !in autoBack)
        assertTrue("auto backup skipped by interval" !in autoBack)
    }

    private fun source(path: String): String {
        return sequenceOf(File("app/$path"), File(path))
            .firstOrNull(File::isFile)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Missing source: $path")
    }
}
