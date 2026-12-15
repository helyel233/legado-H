package io.legado.app.model

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CacheBookDownloadedMarkContractTest {

    @Test
    fun `success marks the chapter downloaded only for the active ReadBook and clears its failure count`() {
        val source = source("src/main/java/io/legado/app/model/CacheBook.kt")
        val onSuccess = source
            .substringAfter("private fun onSuccess(chapter: BookChapter) {")
            .substringBefore("@Synchronized\n        private fun onPreError")
        assertTrue("if (ReadBook.book?.bookUrl == book.bookUrl)" in onSuccess)
        assertTrue("ReadBook.downloadedChapters.add(chapter.index)" in onSuccess)
        assertTrue("ReadBook.downloadFailChapters.remove(chapter.index)" in onSuccess)
    }

    private fun source(path: String): String {
        return sequenceOf(File("app/$path"), File(path))
            .firstOrNull(File::isFile)
            ?.readText()
            ?.replace("\r\n", "\n")
            ?: error("Missing source: $path")
    }
}
