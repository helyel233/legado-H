package io.legado.app.ui.widget.dialog

import io.legado.app.help.IntentData
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 锁住 CodeDialog 的初始正文解析：IntentData.get 读走即删，
 * 转屏重建时必须继续走 ViewModel 缓存，否则编辑器空白、保存会把空正文写回。
 */
class CodeViewModelTest {

    @Test
    fun `首次读取取出 IntentData 并写入缓存`() {
        val key = IntentData.put("abc")
        assertEquals("abc", CodeDialog.CodeViewModel().resolveInitialCode(key))
    }

    @Test
    fun `重建时命中缓存，不会因 IntentData 已消费而清空`() {
        val vm = CodeDialog.CodeViewModel()
        val key = IntentData.put("abc")
        assertEquals("abc", vm.resolveInitialCode(key))
        assertEquals("abc", vm.resolveInitialCode(key))
    }

    @Test
    fun `已有缓存时优先于 IntentData`() {
        val vm = CodeDialog.CodeViewModel()
        vm.code = "typed"
        assertEquals("typed", vm.resolveInitialCode(IntentData.put("abc")))
    }

    @Test
    fun `无缓存且 key 已失效时为空串`() {
        val key = IntentData.put("abc")
        IntentData.get<String>(key)
        assertEquals("", CodeDialog.CodeViewModel().resolveInitialCode(key))
    }
}
