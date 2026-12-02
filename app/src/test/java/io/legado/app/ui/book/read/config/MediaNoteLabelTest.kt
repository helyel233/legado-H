package io.legado.app.ui.book.read.config

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 锁住逐条备注标题的编号规则：图片序号只在图片之间连续，音频不占号。
 */
class MediaNoteLabelTest {

    @Test
    fun `全图片时序号连续`() {
        val labels = mediaNoteLabels(listOf("jpg", "png", "webp"))

        assertEquals(listOf(1 to false, 2 to false, 3 to false), labels)
    }

    @Test
    fun `音频不占图片序号`() {
        val labels = mediaNoteLabels(listOf("jpg", "mp3", "png"))

        // 音频按自身下标 + 1 编号；第二张图仍是「配图 2」
        assertEquals(listOf(1 to false, 2 to true, 2 to false), labels)
    }

    @Test
    fun `只有音频时不产生图片序号`() {
        val labels = mediaNoteLabels(listOf("mp3", "m4a"))

        assertEquals(listOf(1 to true, 2 to true), labels)
    }
}
