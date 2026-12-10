package io.legado.app.ui.rss.article

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 文章排版样式的列数策略。
 *
 * 锁的是 `RssArticleFeedPane` 里原本内联在网格分支中的 `when (articleStyle)`：
 * 0/1 走单列列表（不进网格），2 双列，3 横屏三列/竖屏双列，4 三列。
 */
class RssArticleLayoutPolicyTest {

    @Test
    fun singleColumnStylesStaySingleColumn() {
        assertEquals(1, rssArticleGridColumns(0, isLandscape = false))
        assertEquals(1, rssArticleGridColumns(0, isLandscape = true))
        assertEquals(1, rssArticleGridColumns(1, isLandscape = false))
        assertEquals(1, rssArticleGridColumns(1, isLandscape = true))
    }

    @Test
    fun twoColumnStyleIgnoresOrientation() {
        assertEquals(2, rssArticleGridColumns(2, isLandscape = false))
        assertEquals(2, rssArticleGridColumns(2, isLandscape = true))
    }

    @Test
    fun styleThreeIsTwoColumnsPortraitAndThreeLandscape() {
        assertEquals(2, rssArticleGridColumns(3, isLandscape = false))
        assertEquals(3, rssArticleGridColumns(3, isLandscape = true))
    }

    @Test
    fun styleFourIsAlwaysThreeColumns() {
        assertEquals(3, rssArticleGridColumns(4, isLandscape = false))
        assertEquals(3, rssArticleGridColumns(4, isLandscape = true))
    }

    @Test
    fun unknownStyleFallsBackToOneColumn() {
        assertEquals(1, rssArticleGridColumns(-1, isLandscape = false))
        assertEquals(1, rssArticleGridColumns(99, isLandscape = true))
    }
}
