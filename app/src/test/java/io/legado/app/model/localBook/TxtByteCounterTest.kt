package io.legado.app.model.localBook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TxtByteCounterTest {

    private val gbk: Charset = Charset.forName("GBK")
    private val gb18030: Charset = Charset.forName("GB18030")

    @Test
    fun byteLengthMatchesToByteArrayAcrossCharsetsAndEdgeCases() {
        val samples = listOf(
            "",
            "ascii 123\r\n",
            "café naïve Ω Ж",
            "第一章 序幕\n正文内容　全角空格",
            "emoji 😀🚀 and CJK 汉字",
            "lone high \uD83D end",
            "lone low \uDE00 end",
            "\uD83D",
            "\uDE00",
            "中".repeat(3000) + "a".repeat(2000) + "😀".repeat(500)
        )
        val charsets = listOf(
            Charsets.UTF_8,
            Charsets.UTF_16LE,
            Charsets.UTF_16BE,
            Charsets.UTF_16,
            gbk,
            gb18030
        )

        for (charset in charsets) {
            val counter = TxtByteCounter(charset)
            for (sample in samples) {
                val expectedFull = sample.toByteArray(charset).size.toLong()
                assertEquals(
                    "charset=${charset.name()} sampleLen=${sample.length}",
                    expectedFull,
                    counter.byteLength(sample)
                )
                if (sample.length >= 4) {
                    val start = 1
                    val end = sample.length - 1
                    val expectedSlice = sample.substring(start, end).toByteArray(charset).size.toLong()
                    assertEquals(
                        "slice charset=${charset.name()}",
                        expectedSlice,
                        counter.byteLength(sample, start, end)
                    )
                }
            }
            assertEquals(0L, counter.byteLength("abc", 2, 2))
            assertEquals(0L, counter.byteLength("abc", 3, 1))
        }
    }

    @Test
    fun charCountMatchesStringDecodeAcrossCharsetsAndMalformedBytes() {
        val text = "第一章\nHello café 😀\n" + "正文测试内容。".repeat(1200)
        val charsets = listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE, gbk, gb18030)

        for (charset in charsets) {
            val counter = TxtByteCounter(charset)
            val bytes = text.toByteArray(charset)
            assertEquals(
                "full charset=${charset.name()}",
                String(bytes, charset).length,
                counter.charCount(bytes, 0, bytes.size)
            )
            val offset = 5
            val len = bytes.size - 10
            assertEquals(
                "slice charset=${charset.name()}",
                String(bytes, offset, len, charset).length,
                counter.charCount(bytes, offset, len)
            )
            assertEquals(0, counter.charCount(bytes, 0, 0))
            assertEquals(0, counter.charCount(bytes, 0, -1))
        }

        val malformedUtf8 = byteArrayOf(0x41, 0xE4.toByte(), 0xB8.toByte(), 0xFF.toByte(), 0x42)
        val utf8Counter = TxtByteCounter(Charsets.UTF_8)
        assertEquals(
            String(malformedUtf8, Charsets.UTF_8).length,
            utf8Counter.charCount(malformedUtf8, 0, malformedUtf8.size)
        )
        // Reuse same counter after malformed input to ensure decoder state resets cleanly
        val cleanBytes = "正常文本".toByteArray(Charsets.UTF_8)
        assertEquals(4, utf8Counter.charCount(cleanBytes, 0, cleanBytes.size))
    }

    @Test
    fun isRangeBlankMatchesSubstringIsBlank() {
        val s = "abc  \t\r\n\u3000def"
        assertTrue(s.isRangeBlank(3, 9))
        assertTrue(s.isRangeBlank(3, 3))
        assertFalse(s.isRangeBlank(2, 9))
        assertFalse(s.isRangeBlank(3, 10))
    }
}
