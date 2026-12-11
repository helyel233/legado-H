package io.legado.app.ui.book.source.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.legado.app.constant.BookSourceType
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.BookInfoRule
import io.legado.app.data.entities.rule.ContentRule
import io.legado.app.data.entities.rule.ExploreRule
import io.legado.app.data.entities.rule.ReviewRule
import io.legado.app.data.entities.rule.SearchRule
import io.legado.app.data.entities.rule.TocRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 书源编辑纯状态层 [BookSourceEditState] 单测：
 * 锁定 6 个 Tab 共 67 字段双向映射、`ruleComplete` 参数、撤销/重做栈、
 * 跨 Tab 焦点隔离、`snapshotProtocol` 校验与未保存变更判定。
 */
class BookSourceEditStateTest {

    private val identityRuleComplete: (String?, String?, Int) -> String? = { rule, _, _ -> rule }

    private fun fullSource() = BookSource().apply {
        bookSourceUrl = "https://book.example"
        bookSourceName = "示例书源"
        bookSourceGroup = "小说,精选"
        bookSourceComment = "备注"
        bookSourceType = BookSourceType.audio
        bookUrlPattern = "https://book.example/\\d+"
        enabled = false
        enabledExplore = false
        enabledCookieJar = false
        eventListener = true
        customButton = true
        loginUrl = "https://book.example/login"
        loginUi = "[{\"name\":\"user\"}]"
        loginCheckJs = "@js:true"
        coverDecodeJs = "@js:cover"
        header = "{\"User-Agent\":\"Legado\"}"
        variableComment = "变量说明"
        concurrentRate = "1000/10"
        jsLib = "@js:lib"
        searchUrl = "https://book.example/search?q={{key}}"
        exploreUrl = "排行::/rank"
        ruleReview = ReviewRule(snapshotProtocol = "idea_comment")
        ruleSearch = SearchRule(
            checkKeyWord = "凡人",
            bookList = "s.list",
            name = "s.name",
            author = "s.author",
            kind = "s.kind",
            wordCount = "s.wordCount",
            lastChapter = "s.lastChapter",
            intro = "s.intro",
            coverUrl = "s.cover",
            bookUrl = "s.url",
        )
        ruleExplore = ExploreRule(
            bookList = "e.list",
            name = "e.name",
            author = "e.author",
            kind = "e.kind",
            wordCount = "e.wordCount",
            lastChapter = "e.lastChapter",
            intro = "e.intro",
            coverUrl = "e.cover",
            bookUrl = "e.url",
        )
        ruleBookInfo = BookInfoRule(
            init = "i.init",
            name = "i.name",
            author = "i.author",
            kind = "i.kind",
            wordCount = "i.wordCount",
            lastChapter = "i.lastChapter",
            intro = "i.intro",
            coverUrl = "i.cover",
            tocUrl = "i.tocUrl",
            canReName = "true",
            downloadUrls = "i.download",
        )
        ruleToc = TocRule(
            preUpdateJs = "@js:pre",
            chapterList = "t.list",
            chapterName = "t.name",
            chapterUrl = "t.url",
            formatJs = "@js:fmt",
            isVolume = "t.vol",
            updateTime = "t.time",
            isVip = "t.vip",
            isPay = "t.pay",
            nextTocUrl = "t.next",
        )
        ruleContent = ContentRule(
            content = "c.content",
            nextContentUrl = "c.next",
            subContent = "c.sub",
            replaceRegex = "##ad##",
            title = "c.title",
            sourceRegex = ".*\\.mp3",
            imageStyle = "FULL",
            imageDecode = "@js:img",
            webJs = "@js:web",
            payAction = "@js:pay",
            callBackJs = "@js:cb",
        )
    }

    @Test
    fun roundTripKeepsAllSixTabsFieldsAndSwitches() {
        val origin = fullSource()
        val state = BookSourceEditState.fromSource(origin)

        assertEquals(67, bookSourceFieldSpecs.size)
        assertEquals(67, state.fields.size)

        val back = state.toBookSource(BookSource(), identityRuleComplete)

        assertTrue("全量往返后 BookSource.equal 应为 true", back.equal(origin))
        assertEquals(BookSourceType.audio, back.bookSourceType)
        assertFalse(back.enabled)
        assertFalse(back.enabledExplore)
        assertEquals(false, back.enabledCookieJar)
        assertTrue(back.eventListener)
        assertTrue(back.customButton)
        assertEquals("idea_comment", back.ruleReview?.snapshotProtocol)
        // 验证搜索/发现/详情同名键（name/author/bookList 等）彼此完全隔离
        assertEquals("s.name", back.ruleSearch?.name)
        assertEquals("e.name", back.ruleExplore?.name)
        assertEquals("i.name", back.ruleBookInfo?.name)
    }

    @Test
    fun ruleCompleteReceivesExpectedPreRuleAndTypeAcrossTabs() {
        val calls = mutableListOf<Triple<String?, String?, Int>>()
        val recorder: (String?, String?, Int) -> String? = { rule, pre, type ->
            calls.add(Triple(rule, pre, type))
            rule
        }
        val origin = fullSource()
        val state = BookSourceEditState.fromSource(origin)

        state.toBookSource(BookSource(), recorder)

        fun callOf(rule: String): Triple<String?, String?, Int> =
            calls.first { it.first == rule }

        // 搜索
        assertEquals(Triple("s.name", "s.list", 1), callOf("s.name"))
        assertEquals(Triple("s.cover", "s.list", 3), callOf("s.cover"))
        assertEquals(Triple("s.url", "s.list", 2), callOf("s.url"))
        assertTrue("checkKeyWord 不应走 ruleComplete", calls.none { it.first == "凡人" })

        // 发现
        assertEquals(Triple("e.name", "e.list", 1), callOf("e.name"))
        assertEquals(Triple("e.cover", "e.list", 3), callOf("e.cover"))
        assertEquals(Triple("e.url", "e.list", 2), callOf("e.url"))

        // 详情
        assertEquals(Triple("i.name", "i.init", 1), callOf("i.name"))
        assertEquals(Triple("i.cover", "i.init", 3), callOf("i.cover"))
        assertEquals(Triple("i.tocUrl", "i.init", 2), callOf("i.tocUrl"))
        assertEquals(Triple("i.download", "i.init", 1), callOf("i.download"))

        // 目录
        assertEquals(Triple("t.name", "t.list", 1), callOf("t.name"))
        assertEquals(Triple("t.url", "t.list", 2), callOf("t.url"))
        assertEquals(Triple("t.next", "t.list", 2), callOf("t.next"))

        // 正文
        assertEquals(Triple("c.content", null, 1), callOf("c.content"))
        assertEquals(Triple("c.next", null, 2), callOf("c.next"))
        assertEquals(Triple("c.sub", null, 1), callOf("c.sub"))
        assertEquals(Triple("c.title", null, 1), callOf("c.title"))
    }

    @Test
    fun insertUndoRedoAndTabFocusIsolationWork() {
        val searchNameId = BookSourceEditState.fieldId(BookSourceEditState.TAB_SEARCH, "name")
        val exploreNameId = BookSourceEditState.fieldId(BookSourceEditState.TAB_EXPLORE, "name")
        var state = BookSourceEditState.fromSource(BookSource())

        state = state.updateField(searchNameId, TextFieldValue("ab", selection = TextRange(1)))
        state = state.insertTextAtFocus(searchNameId, "@text")
        assertEquals("a@textb", state.text(searchNameId))
        assertEquals(TextRange(6), state.fields.getValue(searchNameId).selection)

        state = state.updateField(exploreNameId, TextFieldValue("exp"))
        // 切换 Tab 必须清空当前焦点，避免快捷条误写其他 Tab 字段
        state = state.selectTab(BookSourceEditState.TAB_INFO)
        assertNull(state.focusedFieldKey)
        assertFalse(state.canUndoFocused())

        // 回到 searchNameId 撤销，仅回退该字段且不影响 exploreNameId
        state = state.focus(searchNameId).undoFocused()
        assertEquals("ab", state.text(searchNameId))
        assertEquals("exp", state.text(exploreNameId))

        state = state.redoFocused()
        assertEquals("a@textb", state.text(searchNameId))
    }

    @Test
    fun editingAnyFieldTriggersUnsavedGuardAndRejectsUnknownProtocol() {
        val origin = fullSource()
        var state = BookSourceEditState.fromSource(origin)

        assertTrue(state.toBookSource(BookSource(), identityRuleComplete).equal(origin))

        val tocNextId = BookSourceEditState.fieldId(BookSourceEditState.TAB_TOC, "nextTocUrl")
        state = state.updateField(tocNextId, TextFieldValue("t.next.v2"))
        assertFalse(
            "修改任意字段后应与原书源不等以触发未保存提示",
            state.toBookSource(BookSource(), identityRuleComplete).equal(origin)
        )

        val protoId = BookSourceEditState.fieldId(BookSourceEditState.TAB_BASE, "snapshotProtocol")
        val badState = state.updateField(protoId, TextFieldValue("unknown_proto"))
        try {
            badState.toBookSource(BookSource(), identityRuleComplete)
            fail("未知 snapshotProtocol 应抛出 IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("unknown_proto"))
        }
    }
}
