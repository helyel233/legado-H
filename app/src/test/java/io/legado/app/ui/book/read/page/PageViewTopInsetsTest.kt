package io.legado.app.ui.book.read.page

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 阅读页顶部系统栏占位与刘海屏顶边距计算的单元测试。
 */
class PageViewTopInsetsTest {

    @Test
    fun `全屏显示状态栏时使用可见状态栏高度`() {
        assertEquals(108, resolveTopSystemBarHeight(false, false, 108, 108, 0))
    }

    @Test
    fun `全屏隐藏状态栏时忽略状态栏高度`() {
        assertEquals(0, resolveTopSystemBarHeight(true, false, 108, 108, 0))
    }

    @Test
    fun `悬浮小窗按 captionBar 避让且不受隐藏状态栏影响`() {
        assertEquals(72, resolveTopSystemBarHeight(false, true, 0, 108, 72))
        assertEquals(72, resolveTopSystemBarHeight(true, true, 0, 108, 72))
    }

    @Test
    fun `多窗口下避让可见的 statusBars`() {
        assertEquals(108, resolveTopSystemBarHeight(true, true, 108, 108, 0))
        assertEquals(72, resolveTopSystemBarHeight(true, true, 72, 108, 0))
    }

    @Test
    fun `分屏下方窗口无顶部占位`() {
        assertEquals(0, resolveTopSystemBarHeight(false, true, 0, 108, 0))
    }

    @Test
    fun `恢复全屏过渡期 statusBars 暂为 0 时回退到稳定高度`() {
        assertEquals(108, resolveTopSystemBarHeight(false, false, 0, 108, 0))
    }

    @Test
    fun `刘海屏顶边距扣除已占用的顶部系统栏高度且不为负`() {
        assertEquals(96, resolveCutoutTopPadding(96, 0))
        assertEquals(0, resolveCutoutTopPadding(96, 108))
        assertEquals(24, resolveCutoutTopPadding(96, 72))
        assertEquals(0, resolveCutoutTopPadding(-10, 0))
    }
}
