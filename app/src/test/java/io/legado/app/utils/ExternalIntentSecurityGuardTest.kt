package io.legado.app.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.io.path.createTempDirectory

class ExternalIntentSecurityGuardTest {

    @Test
    fun blocksPrivateDirItselfNestedChildTraversalAndSymlink() {
        val root = createTempDirectory("intent-guard").toFile()
        try {
            val privateDir = File(root, "files").apply { mkdirs() }
            val siblingDir = File(root, "files_backup").apply { mkdirs() }
            val publicDir = File(root, "public").apply { mkdirs() }
            val secretFile = File(privateDir, "sub/token.json").apply {
                parentFile?.mkdirs()
                writeText("{}")
            }
            val siblingFile = File(siblingDir, "book.txt").apply { writeText("ok") }
            val traversal = File(publicDir, "../files/sub/token.json")

            val privateDirs = listOf(privateDir)
            assertTrue(ExternalIntentSecurityGuard.isPathInsidePrivateDirs(privateDir, privateDirs))
            assertTrue(ExternalIntentSecurityGuard.isPathInsidePrivateDirs(secretFile, privateDirs))
            assertTrue(ExternalIntentSecurityGuard.isPathInsidePrivateDirs(traversal, privateDirs))
            assertFalse(ExternalIntentSecurityGuard.isPathInsidePrivateDirs(siblingFile, privateDirs))

            val symlink = File(publicDir, "leak.json").toPath()
            if (runCatching { Files.createSymbolicLink(symlink, secretFile.toPath()) }.isSuccess) {
                assertTrue(ExternalIntentSecurityGuard.isPathInsidePrivateDirs(symlink.toFile(), privateDirs))
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun enforcesUtf8ByteLimitAcrossAsciiCjkAndEmoji() {
        assertTrue(ExternalIntentSecurityGuard.isTextPayloadWithinLimit(null, maxBytes = 8))
        assertTrue(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("", maxBytes = 8))
        assertTrue(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("12345678", maxBytes = 8))
        assertFalse(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("123456789", maxBytes = 8))

        // 3 bytes per BMP CJK char
        assertTrue(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("中文", maxBytes = 6))
        assertFalse(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("中文字", maxBytes = 8))

        // 4 bytes per surrogate-pair emoji (2 UTF-16 chars)
        assertTrue(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("😀😀", maxBytes = 8))
        assertFalse(ExternalIntentSecurityGuard.isTextPayloadWithinLimit("😀😀a", maxBytes = 8))
    }
}
