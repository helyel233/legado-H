package io.legado.app.model.localBook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [EpubFileRegexes] 的转义与缓存：标签是书名原文，不能当正则用。
 */
class EpubFileRegexesTest {

    @Test
    fun `label line matches both chinese and ascii colons`() {
        val regex = EpubFileRegexes.labelLineRegex("Chapter 1")
        assertEquals("Body", regex.matchEntire("  Chapter 1：Body")?.groupValues?.get(1))
        assertEquals("Body", regex.matchEntire("Chapter 1: Body")?.groupValues?.get(1))
    }

    @Test
    fun `label is escaped and not treated as a regex`() {
        val regex = EpubFileRegexes.labelLineRegex("1.2 (上)")
        assertTrue(regex.matches("1.2 (上)：内容"))
        assertFalse(regex.matches("1x2 (上)：内容"))
    }

    @Test
    fun `same label is compiled once`() {
        assertSame(EpubFileRegexes.labelLineRegex("相同标签"), EpubFileRegexes.labelLineRegex("相同标签"))
    }

    @Test
    fun `author edge comma cleanup matches old behaviour`() {
        assertEquals("张三", ", 张三".replace(EpubFileRegexes.AUTHOR_EDGE_COMMA_REGEX, ""))
        assertEquals("张三", "张三, ".replace(EpubFileRegexes.AUTHOR_EDGE_COMMA_REGEX, ""))
        assertEquals("张, 三", "张, 三".replace(EpubFileRegexes.AUTHOR_EDGE_COMMA_REGEX, ""))
    }

    @Test
    fun `case insensitive chapter regex accepts upper case`() {
        assertTrue(EpubFileRegexes.QYNMN_NUM_IGNORE_CASE_REGEX.matches("QYNMN12"))
        assertTrue(EpubFileRegexes.CHAPTER_NUM_OPT_IGNORE_CASE_REGEX.matches("CHAPTER"))
    }
}
