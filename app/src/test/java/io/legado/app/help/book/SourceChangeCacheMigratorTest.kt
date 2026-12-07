package io.legado.app.help.book

import io.legado.app.data.entities.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SourceChangeCacheMigratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `mode none leaves old cache untouched`() {
        val oldDir = tempFolder.newFolder("old_none")
        val newDir = tempFolder.newFolder("new_none")
        val oldChapter = chapter(0, "第一章 初见", "old-0")
        val oldFile = File(oldDir, oldChapter.contentCacheFileName()).apply { writeText("hello") }
        val cached = listOf(SourceChangeCacheMigrator.CachedChapter(oldChapter, 0, oldFile.name))
        val newChapters = listOf(chapter(0, "第一章 初见", "new-0"))

        val count = SourceChangeCacheMigrator.migrateFiles(
            oldDir,
            newDir,
            cached,
            newChapters,
            SourceChangeCacheMigrator.MODE_NONE,
        )

        assertEquals(0, count)
        assertTrue(oldFile.isFile)
        assertTrue(newDir.list().isNullOrEmpty())
    }

    @Test
    fun `mode index migrates content nr sidecar and images then cleans old files`() {
        val oldDir = tempFolder.newFolder("old_idx")
        val newDir = tempFolder.newFolder("new_idx")
        val oldChapter = chapter(0, "第1章 开始", "old-0")
        val oldFile = File(oldDir, oldChapter.contentCacheFileName()).apply { writeText("content-0") }
        val oldNr = File(oldDir, oldFile.name.substringBeforeLast('.') + ".nr").apply { writeText("nr-0") }
        val oldImgDir = File(oldDir, "images").apply { mkdirs() }
        val oldImg = File(oldImgDir, "a.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val newChapter = chapter(0, "完全不同的标题", "new-0")
        val count = SourceChangeCacheMigrator.migrateFiles(
            oldDir,
            newDir,
            listOf(SourceChangeCacheMigrator.CachedChapter(oldChapter, 0, oldFile.name)),
            listOf(newChapter),
            SourceChangeCacheMigrator.MODE_INDEX,
        )

        assertEquals(1, count)
        val newFile = File(newDir, newChapter.contentCacheFileName())
        val newNr = File(newDir, newFile.name.substringBeforeLast('.') + ".nr")
        val newImg = File(File(newDir, "images"), "a.jpg")
        assertEquals("content-0", newFile.readText())
        assertEquals("nr-0", newNr.readText())
        assertTrue(newImg.isFile)
        assertFalse(oldFile.exists())
        assertFalse(oldNr.exists())
        assertFalse(oldImg.exists())
    }

    @Test
    fun `mode title picks closest duplicate title using old total chapter count`() {
        val oldDir = tempFolder.newFolder("old_title")
        val newDir = tempFolder.newFolder("new_title")
        val earlyOld = chapter(10, "番外", "old-10")
        val lateOld = chapter(505, "番外", "old-505")
        val earlyFile = File(oldDir, earlyOld.contentCacheFileName()).apply { writeText("early-extra") }
        val lateFile = File(oldDir, lateOld.contentCacheFileName()).apply { writeText("late-extra") }

        val newChapters = (0 until 1000).map { i ->
            val title = if (i == 505) "番外" else "第${i + 1}章 章节$i"
            chapter(i, title, "new-$i")
        }

        val count = SourceChangeCacheMigrator.migrateFiles(
            oldDir = oldDir,
            newDir = newDir,
            cachedChapters = listOf(
                SourceChangeCacheMigrator.CachedChapter(earlyOld, 10, earlyFile.name),
                SourceChangeCacheMigrator.CachedChapter(lateOld, 505, lateFile.name),
            ),
            newChapters = newChapters,
            mode = SourceChangeCacheMigrator.MODE_TITLE,
            oldTotalCount = 1000,
        )

        assertEquals(1, count)
        val migratedTarget = File(newDir, newChapters[505].contentCacheFileName())
        assertEquals("late-extra", migratedTarget.readText())
        assertTrue(earlyFile.isFile)
        assertFalse(lateFile.exists())
    }

    @Test
    fun `mode title does not reuse one cached chapter for multiple identical new titles`() {
        val oldDir = tempFolder.newFolder("old_repeated_title")
        val newDir = tempFolder.newFolder("new_repeated_title")
        val oldChapter = chapter(1, "番外", "old-extra")
        val oldFile = File(oldDir, oldChapter.contentCacheFileName()).apply { writeText("extra-content") }
        val newChapters = listOf(
            chapter(0, "番外", "new-extra-0"),
            chapter(1, "番外", "new-extra-1"),
        )

        val count = SourceChangeCacheMigrator.migrateFiles(
            oldDir = oldDir,
            newDir = newDir,
            cachedChapters = listOf(
                SourceChangeCacheMigrator.CachedChapter(oldChapter, 1, oldFile.name),
            ),
            newChapters = newChapters,
            mode = SourceChangeCacheMigrator.MODE_TITLE,
            oldTotalCount = 2,
        )

        assertEquals(1, count)
        assertEquals(
            1,
            newChapters.count { File(newDir, it.contentCacheFileName()).isFile },
        )
    }

    @Test
    fun `pureSimilarity does not double strip numeric prefixes`() {
        val pureA = ChapterTitleMatcher.pureName("第一章 1.序幕")
        val pureB = ChapterTitleMatcher.pureName("第1章 1.序幕")
        assertEquals("1序幕", pureA)
        assertEquals(1.0, ChapterTitleMatcher.pureSimilarity(pureA, pureB), 1e-6)
    }

    private fun chapter(index: Int, title: String, url: String) = BookChapter(
        url = "https://example.com/$url",
        title = title,
        bookUrl = "https://example.com/book",
        index = index,
    )
}
