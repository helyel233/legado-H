package io.legado.app.ui.main.explore

import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.data.entities.rule.FlexChildStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreDiscoverTagPolicyTest {

    @Test
    fun `buildTagItems handles leading blank, ignored controls, groups, selects, scripts, blocked actions and dedup`() {
        val fullWidth = FlexChildStyle(layout_flexBasisPercent = 1f)
        val kinds = listOf(
            ExploreKind(title = "", type = ExploreKind.Type.button, style = fullWidth),
            ExploreKind(title = "🔍搜索", type = ExploreKind.Type.button, action = "toSearch()"),
            ExploreKind(title = "关键词", type = ExploreKind.Type.text, action = "setKey()"),
            ExploreKind(title = "🔥 热门：分类", type = ExploreKind.Type.button, style = fullWidth),
            ExploreKind(title = "排序", type = ExploreKind.Type.select, chars = arrayOf("人气", "最新")),
            ExploreKind(title = "玄幻奇幻", url = "https://book.test/xh", viewName = "'玄幻奇幻超长名称'"),
            ExploreKind(title = "玄幻奇幻", url = "https://book.test/xh", viewName = "'玄幻奇幻超长名称'"),
            ExploreKind(title = "空链接", url = "null"),
            ExploreKind(title = "打开网页", url = "java.toast('ok')"),
            ExploreKind(title = "禁用动作", type = ExploreKind.Type.button, action = "blockedAction()"),
            ExploreKind(title = "状态", type = ExploreKind.Type.toggle, action = "toggleStatus()", default = "连载"),
            ExploreKind(title = "◎完本排行◎", type = ExploreKind.Type.url),
            ExploreKind(title = "都市", url = "https://book.test/ds")
        )

        val items = ExploreDiscoverTagPolicy.buildTagItems(
            kinds = kinds,
            blockedActions = setOf("blockedAction()"),
            defaultGroupTitle = "其他",
            defaultDiscoveryTitle = "发现",
            resolveControlText = { kind -> ExploreDiscoverTagPolicy.resolveToggleText(kind, "连载") }
        )

        assertEquals(5, items.size)

        assertEquals(DiscoverTagItem.Role.GlobalSelect, items[0].role)
        assertNull(items[0].group)
        assertEquals("排序", items[0].text)

        assertEquals(DiscoverTagItem.Role.UrlTag, items[1].role)
        assertEquals("热门 分类", items[1].group)
        // limitDiscoverText(6) = take(5) + "..."，与 ExploreFragment 原有截断口径一致
        assertEquals("玄幻奇幻超...", items[1].text)

        assertEquals(DiscoverTagItem.Role.ScriptUrl, items[2].role)
        assertNull(items[2].group)
        assertEquals("java.toast('ok')", items[2].kind.action)

        assertEquals(DiscoverTagItem.Role.Toggle, items[3].role)
        assertEquals("热门 分类", items[3].group)
        assertEquals("连载状态", items[3].text)

        assertEquals(DiscoverTagItem.Role.UrlTag, items[4].role)
        // 分组标题走 resolveGroupTitle，与 ExploreFragment 原行为一致会剥掉装饰符
        assertEquals("完本排行", items[4].group)
        assertEquals("都市", items[4].text)
    }

    @Test
    fun `buildTagItems assigns defaultGroupTitle when no major group is present`() {
        val kinds = listOf(
            ExploreKind(title = "玄幻", url = "https://book.test/1"),
            ExploreKind(title = "科幻", url = "https://book.test/2")
        )

        val items = ExploreDiscoverTagPolicy.buildTagItems(
            kinds = kinds,
            blockedActions = null,
            defaultGroupTitle = "其他",
            defaultDiscoveryTitle = "发现",
            resolveControlText = { it.title }
        )

        assertEquals(2, items.size)
        assertTrue(items.all { it.group == "其他" })
    }

    @Test
    fun `isScriptButtonUrl rejects js prefixes and paged templates while accepting helper calls`() {
        assertTrue(ExploreDiscoverTagPolicy.isScriptButtonUrl("java.startBrowser('https://book.test')"))
        assertTrue(ExploreDiscoverTagPolicy.isScriptButtonUrl("java.toast('ok')"))
        assertTrue(ExploreDiscoverTagPolicy.isScriptButtonUrl("source.setVariable('k')"))

        assertFalse(ExploreDiscoverTagPolicy.isScriptButtonUrl("@js:java.toast('x')"))
        assertFalse(ExploreDiscoverTagPolicy.isScriptButtonUrl("<js>java.toast('x')</js>"))
        assertFalse(ExploreDiscoverTagPolicy.isScriptButtonUrl("https://book.test?page={{page}}"))
        assertFalse(ExploreDiscoverTagPolicy.isScriptButtonUrl("https://book.test/list"))
    }

    @Test
    fun `resolveGroupTitle, resolveTagText, resolveToggleText and normalizedDiscoverUrl cover edge cases`() {
        assertEquals("发现", ExploreDiscoverTagPolicy.resolveGroupTitle(ExploreKind(title = "   ", type = ""), "发现"))
        assertEquals("男频 榜单", ExploreDiscoverTagPolicy.resolveGroupTitle(ExploreKind(title = "🔥男频：榜单"), "发现"))

        assertEquals("短名", ExploreDiscoverTagPolicy.resolveTagText(ExploreKind(title = "原名", viewName = "'短名'")))
        assertEquals("原名", ExploreDiscoverTagPolicy.resolveTagText(ExploreKind(title = "原名", viewName = "不带引号")))
        assertEquals("button", ExploreDiscoverTagPolicy.resolveTagText(ExploreKind(title = "", type = "button")))

        assertEquals("连载状态", ExploreDiscoverTagPolicy.resolveToggleText(ExploreKind(title = "状态"), "连载"))
        assertEquals("状态", ExploreDiscoverTagPolicy.resolveToggleText(ExploreKind(title = "状态"), ""))
        assertEquals("连载", ExploreDiscoverTagPolicy.resolveToggleText(ExploreKind(title = "", type = ""), "连载"))

        assertNull(ExploreKind(url = null).normalizedDiscoverUrl())
        assertNull(ExploreKind(url = "   ").normalizedDiscoverUrl())
        assertNull(ExploreKind(url = "NULL").normalizedDiscoverUrl())
        assertEquals("https://book.test", ExploreKind(url = "  https://book.test  ").normalizedDiscoverUrl())
    }
}
