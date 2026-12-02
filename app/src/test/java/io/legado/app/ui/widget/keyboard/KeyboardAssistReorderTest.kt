package io.legado.app.ui.widget.keyboard

import io.legado.app.data.entities.KeyboardAssist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * 锁住辅助按键的调序与 serialNo 重编：算错一位就会把错误顺序静默写库。
 */
class KeyboardAssistReorderTest {

    private fun assist(key: String, serialNo: Int) =
        KeyboardAssist(key = key, value = key, serialNo = serialNo)

    private fun List<KeyboardAssist>.keys() = map { it.key }

    @Test
    fun `中间项上移后重编 serialNo`() {
        val source = listOf(assist("a", 1), assist("b", 2), assist("c", 3))

        val result = reorderAssists(source, from = 1, to = 0)

        assertEquals(listOf("b", "a", "c"), result.keys())
        assertEquals(listOf(1, 2, 3), result.map { it.serialNo })
    }

    @Test
    fun `末项移到首位`() {
        val source = listOf(assist("a", 1), assist("b", 2), assist("c", 3))

        val result = reorderAssists(source, from = 2, to = 0)

        assertEquals(listOf("c", "a", "b"), result.keys())
        assertEquals(listOf(1, 2, 3), result.map { it.serialNo })
    }

    @Test
    fun `越界或原地不动时返回同一列表`() {
        val source = listOf(assist("a", 1), assist("b", 2))

        assertSame(source, reorderAssists(source, from = 0, to = 5))
        assertSame(source, reorderAssists(source, from = 1, to = 1))
        assertSame(source, reorderAssists(source, from = -1, to = 0))
    }
}
