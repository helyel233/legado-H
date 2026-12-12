package io.legado.app.ui.main.homepage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomepageModulePriorityTest {

    @Test
    fun `initial load priority in mixed mode honors visible ids and falls back to first 3`() {
        assertEquals(
            HomepageLoadScheduler.PRIORITY_VISIBLE,
            HomepageModulePriority.resolveInitialLoadPriority(
                layoutMode = 0,
                moduleId = "m0",
                moduleSetId = null,
                activeSetId = null,
                visibleIds = emptySet(),
                index = 2,
            ),
        )
        assertEquals(
            HomepageLoadScheduler.PRIORITY_PRELOAD,
            HomepageModulePriority.resolveInitialLoadPriority(
                layoutMode = 0,
                moduleId = "m3",
                moduleSetId = null,
                activeSetId = null,
                visibleIds = emptySet(),
                index = 3,
            ),
        )
        assertEquals(
            HomepageLoadScheduler.PRIORITY_VISIBLE,
            HomepageModulePriority.resolveInitialLoadPriority(
                layoutMode = 0,
                moduleId = "m5",
                moduleSetId = null,
                activeSetId = null,
                visibleIds = setOf("m5"),
                index = 5,
            ),
        )
        assertEquals(
            HomepageLoadScheduler.PRIORITY_PRELOAD,
            HomepageModulePriority.resolveInitialLoadPriority(
                layoutMode = 0,
                moduleId = "m0",
                moduleSetId = null,
                activeSetId = null,
                visibleIds = setOf("m5"),
                index = 0,
            ),
        )
    }

    @Test
    fun `initial load priority in source tab mode prioritizes active set only`() {
        assertEquals(
            HomepageLoadScheduler.PRIORITY_VISIBLE,
            HomepageModulePriority.resolveInitialLoadPriority(
                layoutMode = 1,
                moduleId = "m0",
                moduleSetId = "setA",
                activeSetId = "setA",
                visibleIds = emptySet(),
                index = 10,
            ),
        )
        assertEquals(
            HomepageLoadScheduler.PRIORITY_PRELOAD,
            HomepageModulePriority.resolveInitialLoadPriority(
                layoutMode = 1,
                moduleId = "m0",
                moduleSetId = "setB",
                activeSetId = "setA",
                visibleIds = setOf("m0"),
                index = 0,
            ),
        )
    }

    @Test
    fun `extractVisibleModuleIds maps infinite grid row keys back to module ids and filters unknown`() {
        val rowKey = HomepageModulePriority.infiniteGridRowKey("mod_inf", 4)
        assertEquals("mod_inf" to 4, HomepageModulePriority.parseInfiniteGridRowKey(rowKey))
        assertNull(HomepageModulePriority.parseInfiniteGridRowKey("mod_plain"))

        val ids = HomepageModulePriority.extractVisibleModuleIds(
            visibleKeys = listOf("mod_1", rowKey, "header_unknown", 42),
            knownModuleIds = setOf("mod_1", "mod_inf"),
        )
        assertEquals(setOf("mod_1", "mod_inf"), ids)
    }

    @Test
    fun `infinite grid load more triggers only near end and prevents same-batch loop`() {
        // 刚露进屏幕前几行，不触发
        assertFalse(
            HomepageModulePriority.shouldTriggerInfiniteGridLoadMore(
                lastVisibleRowIndex = 0,
                totalRows = 6,
                totalBooks = 18,
                hasMore = true,
                isLoadingMore = false,
                lastTriggeredBookCount = null,
            ),
        )
        // 滚到最后 2 行内，触发一次
        assertTrue(
            HomepageModulePriority.shouldTriggerInfiniteGridLoadMore(
                lastVisibleRowIndex = 4,
                totalRows = 6,
                totalBooks = 18,
                hasMore = true,
                isLoadingMore = false,
                lastTriggeredBookCount = null,
            ),
        )
        // 同批书数已触发过，不得重复触发（防重启监听死循环）
        assertFalse(
            HomepageModulePriority.shouldTriggerInfiniteGridLoadMore(
                lastVisibleRowIndex = 5,
                totalRows = 6,
                totalBooks = 18,
                hasMore = true,
                isLoadingMore = false,
                lastTriggeredBookCount = 18,
            ),
        )
        // 新一批书加载完成后，再次滚到新末尾才允许触发
        assertTrue(
            HomepageModulePriority.shouldTriggerInfiniteGridLoadMore(
                lastVisibleRowIndex = 10,
                totalRows = 12,
                totalBooks = 36,
                hasMore = true,
                isLoadingMore = false,
                lastTriggeredBookCount = 18,
            ),
        )
    }

    @Test
    fun `grid display shows local expand bar when books exceed 6 even without remote hasMore`() {
        val collapsedLocal = HomepageModulePriority.resolveGridDisplay(
            totalBooks = 12,
            isMoreShown = false,
            hasMore = false,
            isLoadingMore = false,
        )
        assertEquals(6, collapsedLocal.visibleCount)
        assertTrue(collapsedLocal.showLoadMoreBar)
        assertTrue(collapsedLocal.hasHiddenLocal)
        assertFalse(collapsedLocal.shouldRequestRemote)

        val expandedLocal = HomepageModulePriority.resolveGridDisplay(
            totalBooks = 12,
            isMoreShown = true,
            hasMore = false,
            isLoadingMore = false,
        )
        assertEquals(12, expandedLocal.visibleCount)
        assertFalse(expandedLocal.showLoadMoreBar)
        assertFalse(expandedLocal.shouldRequestRemote)

        val withRemote = HomepageModulePriority.resolveGridDisplay(
            totalBooks = 12,
            isMoreShown = false,
            hasMore = true,
            isLoadingMore = false,
        )
        assertEquals(6, withRemote.visibleCount)
        assertTrue(withRemote.showLoadMoreBar)
        assertTrue(withRemote.shouldRequestRemote)
    }
}
