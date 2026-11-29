package io.legado.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadServiceFileNameTest {

    @Test
    fun keepsNormalFileName() {
        assertEquals("book.epub", DownloadService.sanitizeDownloadFileName("book.epub"))
        assertEquals("book.v1..2.epub", DownloadService.sanitizeDownloadFileName("book.v1..2.epub"))
    }

    @Test
    fun stripsUnixAndWindowsPathTraversal() {
        assertEquals("evil.apk", DownloadService.sanitizeDownloadFileName("../../evil.apk"))
        assertEquals("evil.apk", DownloadService.sanitizeDownloadFileName("..\\..\\evil.apk"))
        assertEquals("passwd", DownloadService.sanitizeDownloadFileName("/etc/passwd"))
    }

    @Test
    fun stripsNullBytesAndFallsBackWhenEmptyOrDot() {
        assertEquals("ab.txt", DownloadService.sanitizeDownloadFileName("a\u0000b.txt"))
        assertEquals("download", DownloadService.sanitizeDownloadFileName(""))
        assertEquals("download", DownloadService.sanitizeDownloadFileName("   "))
        assertEquals("download", DownloadService.sanitizeDownloadFileName("."))
        assertEquals("download", DownloadService.sanitizeDownloadFileName(".."))
        assertEquals("download", DownloadService.sanitizeDownloadFileName("../../"))
        assertEquals("download", DownloadService.sanitizeDownloadFileName("foo/.."))
    }
}
