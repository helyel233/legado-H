package io.legado.app.ui.book.source.manage

import io.legado.app.data.dao.BookSourceDao
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSourceNotInBookshelfFilterTest {

    private val zhLabels = BookSourceFilterLabels(
        enabled = "已启用",
        disabled = "已禁用",
        needLogin = "需要登录",
        noGroup = "未分组",
        enabledExplore = "已启用发现",
        disabledExplore = "已禁用发现",
        notInBookshelf = "未加入书架",
    )

    private val enLabels = BookSourceFilterLabels(
        enabled = "Enabled",
        disabled = "Disabled",
        needLogin = "Need Login",
        noGroup = "Ungrouped",
        enabledExplore = "Discovery Enabled",
        disabledExplore = "Discovery Disabled",
        notInBookshelf = "Not in Bookshelf",
    )

    @Test
    fun resolveFilter_matchesNotInBookshelfInZhAndEn() {
        assertEquals(
            BookSourceBuiltInFilter.NOT_IN_BOOKSHELF,
            resolveBookSourceBuiltInFilter("未加入书架", zhLabels)
        )
        assertEquals(
            BookSourceBuiltInFilter.NOT_IN_BOOKSHELF,
            resolveBookSourceBuiltInFilter("Not in Bookshelf", enLabels)
        )
    }

    @Test
    fun resolveFilter_preservesExistingBuiltInAndGroupFilters() {
        assertEquals(BookSourceBuiltInFilter.ALL, resolveBookSourceBuiltInFilter(null, zhLabels))
        assertEquals(BookSourceBuiltInFilter.ALL, resolveBookSourceBuiltInFilter("", zhLabels))
        assertEquals(BookSourceBuiltInFilter.ENABLED, resolveBookSourceBuiltInFilter("已启用", zhLabels))
        assertEquals(BookSourceBuiltInFilter.DISABLED, resolveBookSourceBuiltInFilter("已禁用", zhLabels))
        assertEquals(BookSourceBuiltInFilter.NEED_LOGIN, resolveBookSourceBuiltInFilter("需要登录", zhLabels))
        assertEquals(BookSourceBuiltInFilter.NO_GROUP, resolveBookSourceBuiltInFilter("未分组", zhLabels))
        assertEquals(BookSourceBuiltInFilter.ENABLED_EXPLORE, resolveBookSourceBuiltInFilter("已启用发现", zhLabels))
        assertEquals(BookSourceBuiltInFilter.DISABLED_EXPLORE, resolveBookSourceBuiltInFilter("已禁用发现", zhLabels))
        assertEquals(BookSourceBuiltInFilter.GROUP, resolveBookSourceBuiltInFilter("group:小说", zhLabels))
        assertEquals(BookSourceBuiltInFilter.SEARCH, resolveBookSourceBuiltInFilter("起点", zhLabels))
        assertEquals(BookSourceBuiltInFilter.SEARCH, resolveBookSourceBuiltInFilter("未加入书架 ", zhLabels))
    }

    @Test
    fun bookSourceDao_exposesNotInBookshelfFlowAndListMethods() {
        val flowMethod = BookSourceDao::class.java.getDeclaredMethod("flowNotInBookshelf")
        assertTrue(Flow::class.java.isAssignableFrom(flowMethod.returnType))

        val allMethod = BookSourceDao::class.java.getDeclaredMethod("getAllNotInBookshelf")
        assertTrue(List::class.java.isAssignableFrom(allMethod.returnType))
    }
}
