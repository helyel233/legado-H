package io.legado.app.ui.widget.compose

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 锁住多选对话框「勾选数组 -> id 集合」的对位：六处 AI 能力选择共用，
 * 错位会静默丢选中项且不报错。
 */
class IdsOfCheckedTest {

    private data class Item(val id: String)

    private val items = listOf(Item("a"), Item("b"), Item("c"))

    @Test
    fun `全选返回全部 id 且保持列表顺序`() {
        val ids = items.idsOfChecked(booleanArrayOf(true, true, true)) { it.id }
        assertEquals(listOf("a", "b", "c"), ids.toList())
    }

    @Test
    fun `部分勾选只保留选中项`() {
        val ids = items.idsOfChecked(booleanArrayOf(false, true, false)) { it.id }
        assertEquals(listOf("b"), ids.toList())
    }

    @Test
    fun `数组短于列表时缺失项按未勾选处理`() {
        val ids = items.idsOfChecked(booleanArrayOf(true)) { it.id }
        assertEquals(listOf("a"), ids.toList())
    }
}
