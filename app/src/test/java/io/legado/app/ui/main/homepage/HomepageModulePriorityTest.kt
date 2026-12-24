package io.legado.app.ui.main.homepage

import io.legado.app.data.entities.SearchBook
import io.legado.app.domain.model.BookShelfState
import io.legado.app.domain.model.HomepageModuleType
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

    @Test
    fun `filterBooks applies hideInShelf and case-insensitive query`() {
        val items = listOf(
            HomepageBookItemUi(SearchBook(bookUrl = "b1", name = "Kotlin实战", author = "张三", kind = "技术"), BookShelfState.NOT_IN_SHELF),
            HomepageBookItemUi(SearchBook(bookUrl = "b2", name = "Kotlin进阶", author = "李四", kind = "技术"), BookShelfState.IN_SHELF),
            HomepageBookItemUi(SearchBook(bookUrl = "b3", name = "红楼梦", author = "曹雪芹", kind = "古典"), BookShelfState.NOT_IN_SHELF),
            HomepageBookItemUi(SearchBook(bookUrl = "b4", name = "Kotlin同名", author = "王五", kind = "技术"), BookShelfState.SAME_NAME_AUTHOR),
        )
        assertEquals(listOf("b1", "b2", "b3", "b4"), HomepageModulePriority.filterBooks(items, false, "  ").map { it.book.bookUrl })
        assertEquals(listOf("b1"), HomepageModulePriority.filterBooks(items, true, "kotlin").map { it.book.bookUrl })
        assertEquals(listOf("b3"), HomepageModulePriority.filterBooks(items, true, "古典").map { it.book.bookUrl })
    }

    @Test
    fun `findFailedModules reports error modules and selected failed ranking tab only`() {
        val modules = listOf(
            HomepageModuleUi(sourceUrl = "s1", setName = "set", globalId = "m1", type = HomepageModuleType.Waterfall, title = "err", state = ModuleLoadState.Error("fail")),
            HomepageModuleUi(
                sourceUrl = "s1", setName = "set", globalId = "m2", type = HomepageModuleType.Waterfall, title = "rank",
                state = ModuleLoadState.RankingTabs(
                    tabs = listOf(
                        RankingTabData(title = "t0", exploreUrl = "u0", books = emptyList(), errorMessage = null),
                        RankingTabData(title = "t1", exploreUrl = "u1", books = null, errorMessage = "boom"),
                    ),
                    selectedIndex = 1,
                ),
            ),
            HomepageModuleUi(
                sourceUrl = "s1", setName = "set", globalId = "m3", type = HomepageModuleType.Waterfall, title = "rank_ok",
                state = ModuleLoadState.RankingTabs(
                    tabs = listOf(
                        RankingTabData(title = "t0", exploreUrl = "u0", books = emptyList(), errorMessage = null),
                        RankingTabData(title = "t1", exploreUrl = "u1", books = null, errorMessage = "boom"),
                    ),
                    selectedIndex = 0,
                ),
            ),
        )
        assertEquals(listOf("m1" to null, "m2" to 1), HomepageModulePriority.findFailedModules(modules))
    }

    @Test
    fun `resolveSourceHealth distinguishes active disabled and missing`() {
        assertEquals(
            HomepageSourceHealth.ACTIVE,
            HomepageModulePriority.resolveSourceHealth("b1", "book", setOf("b1"), setOf("b1", "b2"), emptySet(), emptySet()),
        )
        assertEquals(
            HomepageSourceHealth.DISABLED,
            HomepageModulePriority.resolveSourceHealth("b2", "book", setOf("b1"), setOf("b1", "b2"), emptySet(), emptySet()),
        )
        assertEquals(
            HomepageSourceHealth.MISSING,
            HomepageModulePriority.resolveSourceHealth("b3", "book", setOf("b1"), setOf("b1", "b2"), emptySet(), emptySet()),
        )
        assertEquals(
            HomepageSourceHealth.ACTIVE,
            HomepageModulePriority.resolveSourceHealth("r1", "rss", emptySet(), emptySet(), setOf("r1"), setOf("r1", "r2")),
        )
        assertEquals(
            HomepageSourceHealth.DISABLED,
            HomepageModulePriority.resolveSourceHealth("r2", "rss", emptySet(), emptySet(), setOf("r1"), setOf("r1", "r2")),
        )
        assertEquals(
            HomepageSourceHealth.MISSING,
            HomepageModulePriority.resolveSourceHealth("r3", "rss", emptySet(), emptySet(), setOf("r1"), setOf("r1", "r2")),
        )
    }

    @Test
    fun `formatCacheAge handles invalid and relative thresholds`() {
        val now = 10L * 86_400_000L
        assertNull(HomepageModulePriority.formatCacheAge(0L, now))
        assertEquals("刚刚", HomepageModulePriority.formatCacheAge(now - 30_000L, now))
        assertEquals("刚刚", HomepageModulePriority.formatCacheAge(now + 10_000L, now))
        assertEquals("5 分钟前", HomepageModulePriority.formatCacheAge(now - 5 * 60_000L, now))
        assertEquals("2 小时前", HomepageModulePriority.formatCacheAge(now - 2 * 3_600_000L, now))
        assertEquals("3 天前", HomepageModulePriority.formatCacheAge(now - 3 * 86_400_000L, now))
    }
}
