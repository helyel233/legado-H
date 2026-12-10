package io.legado.app.ui.rss.source.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.legado.app.data.entities.RssSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 订阅源编辑表单的纯状态层。
 *
 * 锁的是迁移前 `RssSourceEditActivity.upSourceView/getRssSource` 的映射语义：
 * 4 个 Tab 共 36 个字段 + 4 个基本开关 + 2 个下拉，空白串在写回实体时归 `null`
 * （`sourceName/sourceUrl/sourceIcon` 归 `""`），以及 `ruleComplete` 的分类补全类型。
 */
class RssSourceEditStateTest {

    private fun fullSource() = RssSource().apply {
        sourceName = "name"
        sourceUrl = "https://a.example/source"
        sourceIcon = "https://a.example/icon.png"
        sourceGroup = "group"
        sourceComment = "comment"
        searchUrl = "https://a.example/search?q="
        sortUrl = "https://a.example/sort"
        loginUrl = "https://a.example/login"
        loginUi = "@js:loginUi"
        loginCheckJs = "@js:check"
        coverDecodeJs = "@js:cover"
        header = "@js:header"
        variableComment = "varComment"
        concurrentRate = "1000/10"
        jsLib = "@js:lib"
        startHtml = "<div/>"
        startStyle = "startStyle"
        startJs = "@js:start"
        preloadJs = "@js:preload"
        ruleArticles = "class.articles@a@href"
        ruleNextPage = "next"
        ruleTitle = "title"
        rulePubDate = "pubDate"
        ruleDescription = "desc"
        ruleImage = "img"
        ruleLink = "link"
        ruleContent = "content"
        style = "style"
        injectJs = "@js:inject"
        contentWhitelist = "wl"
        contentBlacklist = "bl"
        shouldOverrideUrlLoading = "@js:override"
        enabled = false
        singleUrl = true
        enabledCookieJar = false
        preload = true
        type = 2
        articleStyle = 3
        enableJs = false
        loadWithBaseUrl = false
        showWebLog = true
        cacheFirst = true
    }

    private val identityRuleComplete: (String?, String?, Int) -> String? = { rule, _, _ -> rule }

    @Test
    fun roundTripKeepsEveryField() {
        val origin = fullSource()
        val state = RssSourceEditState.fromSource(origin)

        val back = state.toRssSource(RssSource(), identityRuleComplete)

        assertTrue("roundTrip 后实体应一致", back.equal(origin))
        assertEquals("https://a.example/source", back.sourceUrl)
        assertEquals("group", back.sourceGroup)
        assertEquals(2, back.type)
        assertEquals(3, back.articleStyle)
        assertFalse(back.enabled)
        assertTrue(back.singleUrl)
        assertEquals(false, back.enabledCookieJar)
        assertTrue(back.preload)
        assertFalse(back.enableJs)
        assertFalse(back.loadWithBaseUrl)
        assertTrue(back.showWebLog)
        assertTrue(back.cacheFirst)
        assertEquals("@js:override", back.shouldOverrideUrlLoading)
    }

    @Test
    fun blankTextBecomesNullExceptNameUrlIcon() {
        val origin = RssSource().apply {
            sourceName = ""
            sourceUrl = ""
            sourceIcon = ""
            sourceComment = ""
            loginUrl = ""
            ruleContent = ""
        }
        val state = RssSourceEditState.fromSource(origin)

        val back = state.toRssSource(RssSource(), identityRuleComplete)

        assertEquals("", back.sourceName)
        assertEquals("", back.sourceUrl)
        assertEquals("", back.sourceIcon)
        assertNull(back.sourceComment)
        assertNull(back.loginUrl)
        assertNull(back.ruleContent)
    }

    @Test
    fun ruleCompleteTypeMatchesTheOriginalMapping() {
        val calls = mutableListOf<Triple<String?, String?, Int>>()
        val recorder: (String?, String?, Int) -> String? = { rule, pre, type ->
            calls.add(Triple(rule, pre, type))
            rule
        }
        val origin = RssSource().apply {
            ruleArticles = "articles"
            ruleNextPage = "next"
            ruleTitle = "title"
            rulePubDate = "pubDate"
            ruleDescription = "desc"
            ruleImage = "img"
            ruleLink = "link"
            ruleContent = "content"
        }
        val state = RssSourceEditState.fromSource(origin)

        state.toRssSource(RssSource(), recorder)

        fun typeOf(rule: String): Int = calls.first { it.first == rule }.third

        // 补全类型：下一页 2、图片 3，其余规则与正文一律默认 1
        assertEquals(2, typeOf("next"))
        assertEquals(3, typeOf("img"))
        assertEquals(1, typeOf("title"))
        assertEquals(1, typeOf("pubDate"))
        assertEquals(1, typeOf("desc"))
        assertEquals(1, typeOf("link"))
        assertEquals(1, typeOf("content"))
        // 列表类规则一律以 ruleArticles 作为补全上下文
        assertTrue(
            calls.filter { it.first in setOf("title", "img") }
                .all { it.second == origin.ruleArticles }
        )
    }

    @Test
    fun insertTextAtSelectionPutsCursorAfterInsertedText() {
        var state = RssSourceEditState.fromSource(RssSource())
        state = state.updateField(
            "sourceUrl",
            TextFieldValue("ab", selection = TextRange(1))
        )

        state = state.insertTextAtFocus("sourceUrl", "XY")

        assertEquals("aXYb", state.text("sourceUrl"))
        assertEquals(TextRange(3), state.fields.getValue("sourceUrl").selection)
    }

    @Test
    fun undoAndRedoWalkThePerFieldHistory() {
        var state = RssSourceEditState.fromSource(RssSource())
        state = state.updateField("sourceName", TextFieldValue("one"))
        state = state.updateField("sourceName", TextFieldValue("two"))

        assertEquals("two", state.text("sourceName"))
        assertTrue(state.canUndoFocused())

        state = state.undoFocused()
        assertEquals("one", state.text("sourceName"))
        state = state.undoFocused()
        assertEquals("", state.text("sourceName"))
        assertFalse("已退到最初，不能再撤销", state.canUndoFocused())

        state = state.redoFocused()
        assertEquals("one", state.text("sourceName"))
        state = state.redoFocused()
        assertEquals("two", state.text("sourceName"))
        assertFalse(state.canRedoFocused())
    }

    @Test
    fun writingAfterUndoClearsRedo() {
        var state = RssSourceEditState.fromSource(RssSource())
        state = state.updateField("sourceName", TextFieldValue("one"))
        state = state.undoFocused()
        assertTrue(state.canRedoFocused())

        state = state.updateField("sourceName", TextFieldValue("other"))

        assertFalse("撤销后又写入新内容，redo 栈必须清空", state.canRedoFocused())
    }

    @Test
    fun undoHistoryIsCappedAtThirtySteps() {
        var state = RssSourceEditState.fromSource(RssSource())
        repeat(35) { index ->
            state = state.updateField("sourceName", TextFieldValue("v$index"))
        }

        var undos = 0
        while (state.canUndoFocused()) {
            state = state.undoFocused()
            undos++
            if (undos > 100) break
        }

        assertEquals("撤销栈上限 30 步", 30, undos)
        // 30 次撤销回到第 5 次写入的内容（v4），更早的记录已被淘汰
        assertEquals("v4", state.text("sourceName"))
    }

    @Test
    fun historiesAreIndependentPerField() {
        var state = RssSourceEditState.fromSource(RssSource())
        state = state.updateField("sourceName", TextFieldValue("n1"))
        state = state.updateField("sourceUrl", TextFieldValue("u1"))
        state = state.updateField("sourceName", TextFieldValue("n2"))

        // 焦点在 sourceName
        state = state.undoFocused()
        assertEquals("n1", state.text("sourceName"))
        assertEquals("u1", state.text("sourceUrl"))

        // 切到 sourceUrl 撤销，只影响它自己
        state = state.focus("sourceUrl").undoFocused()
        assertEquals("", state.text("sourceUrl"))
        assertEquals("n1", state.text("sourceName"))
    }

    @Test
    fun editingAnyFieldMarksTheSourceAsChanged() {
        val origin = fullSource()
        var state = RssSourceEditState.fromSource(origin)

        val untouched = state.toRssSource(RssSource(), identityRuleComplete)
        assertTrue(untouched.equal(origin))

        state = state.updateField("sourceComment", TextFieldValue("changed"))
        val changed = state.toRssSource(RssSource(), identityRuleComplete)

        assertFalse("改过字段后必须判定为未保存", changed.equal(origin))
    }

    @Test
    fun selectionOnlyUpdateKeepsCursorWithoutPushingUndo() {
        var state = RssSourceEditState.fromSource(RssSource().apply { sourceUrl = "abcdef" })

        state = state.updateField("sourceUrl", TextFieldValue("abcdef", selection = TextRange(2, 4)))

        assertEquals(TextRange(2, 4), state.fields.getValue("sourceUrl").selection)
        assertEquals("sourceUrl", state.focusedFieldKey)
        assertFalse("仅移动光标/选区不应入撤销栈", state.canUndoFocused())
    }

    @Test
    fun fromSourceClampsOutOfRangeTypeAndArticleStyle() {
        val negative = RssSourceEditState.fromSource(
            RssSource().apply { type = -1; articleStyle = -2 },
            typeCount = 3,
            articleStyleCount = 5
        )
        val overflow = RssSourceEditState.fromSource(
            RssSource().apply { type = 3; articleStyle = 99 },
            typeCount = 3,
            articleStyleCount = 5
        )

        assertEquals(0, negative.type)
        assertEquals(0, negative.articleStyle)
        assertEquals(0, overflow.type)
        assertEquals(0, overflow.articleStyle)
    }
}
