package io.legado.app.ui.widget.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldQuickJumpStateTest {

    @Test
    fun shouldShowFieldQuickJumpBar_returnsFalseWhenEmptyAndTrueWhenNonEmpty() {
        assertFalse(shouldShowFieldQuickJumpBar(emptyList()))
        assertTrue(
            shouldShowFieldQuickJumpBar(
                listOf(QuickJumpFieldItem(id = "bookSourceName", label = "书源名称"))
            )
        )
    }

    @Test
    fun resolveQuickJumpListIndex_appliesHeaderOffsetForBaseTabAndZeroForOtherTabs() {
        val items = listOf(
            QuickJumpFieldItem(id = "bookSourceName", label = "书源名称", hasValue = true),
            QuickJumpFieldItem(id = "bookSourceUrl", label = "书源地址", hasValue = true),
            QuickJumpFieldItem(id = "bookSourceGroup", label = "书源分组", hasValue = false),
        )

        assertEquals(1, resolveQuickJumpListIndex(items, "bookSourceName", headerItemCount = 1))
        assertEquals(3, resolveQuickJumpListIndex(items, "bookSourceGroup", headerItemCount = 1))
        assertEquals(0, resolveQuickJumpListIndex(items, "bookSourceName", headerItemCount = 0))
        assertEquals(2, resolveQuickJumpListIndex(items, "bookSourceGroup", headerItemCount = 0))
        assertEquals(0, resolveQuickJumpListIndex(items, "bookSourceName", headerItemCount = -2))
        assertEquals(-1, resolveQuickJumpListIndex(items, "missingField", headerItemCount = 1))
    }

    @Test
    fun quickJumpFieldItem_preservesHasValueFlag() {
        val filled = QuickJumpFieldItem(id = "ruleSearch", label = "搜索规则", hasValue = true)
        val empty = QuickJumpFieldItem(id = "ruleExplore", label = "发现规则")

        assertTrue(filled.hasValue)
        assertFalse(empty.hasValue)
    }
}
