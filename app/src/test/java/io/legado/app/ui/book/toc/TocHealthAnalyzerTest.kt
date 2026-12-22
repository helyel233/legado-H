package io.legado.app.ui.book.toc

import io.legado.app.data.entities.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TocHealthAnalyzerTest {

    @Test
    fun parseChapterNumber_supportsArabicAndChineseAndSkipsVolumes() {
        assertEquals(12, TocHealthAnalyzer.parseChapterNumber("第12章 开始"))
        assertEquals(105, TocHealthAnalyzer.parseChapterNumber("第一百零五章 归途"))
        assertNull(TocHealthAnalyzer.parseChapterNumber("第一卷 序幕"))
        assertNull(TocHealthAnalyzer.parseChapterNumber("番外：第3章"))
    }

    @Test
    fun analyze_detectsGapDuplicateAndShortCache() {
        val chapters = listOf(
            BookChapter(index = 0, title = "第1章 起"),
            BookChapter(index = 1, title = "第1章 起"),
            BookChapter(index = 2, title = "第4章 承")
        )
        val issues = TocHealthAnalyzer.analyze(
            chapters = chapters,
            cachedByteSizes = mapOf(0 to 1200L, 2 to 120L)
        )
        assertTrue(issues.any { it.chapterIndex == 1 && it.type == TocIssueType.DUPLICATE_TITLE })
        assertTrue(issues.any { it.chapterIndex == 2 && it.type == TocIssueType.MISSING_GAP })
        assertTrue(issues.any { it.chapterIndex == 2 && it.type == TocIssueType.SHORT_CACHED })
    }
}
