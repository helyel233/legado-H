package io.legado.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.io.path.createTempDirectory

class FileUtilsAtomicWriteTest {

    @Test
    fun writesNewFileAndLeavesNoTmpFile() {
        val dir = createTempDirectory("fileutils-atomic").toFile()
        try {
            val target = File(dir, "backup.zip")
            FileUtils.writeStreamAtomically(ByteArrayInputStream("hello".toByteArray()), target)
            assertEquals("hello", target.readText())
            assertTrue(dir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun preservesExistingFileWhenStreamFails() {
        val dir = createTempDirectory("fileutils-atomic").toFile()
        try {
            val target = File(dir, "backup.zip").apply { writeText("old-data") }
            val failingStream = object : InputStream() {
                private var readOnce = false
                override fun read(): Int {
                    if (!readOnce) {
                        readOnce = true
                        return 'X'.code
                    }
                    throw IOException("connection reset")
                }
            }
            assertThrows(IOException::class.java) {
                FileUtils.writeStreamAtomically(failingStream, target)
            }
            assertEquals("old-data", target.readText())
            assertTrue(dir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
        } finally {
            dir.deleteRecursively()
        }
    }
}
