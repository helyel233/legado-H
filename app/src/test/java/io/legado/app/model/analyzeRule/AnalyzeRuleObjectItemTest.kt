package io.legado.app.model.analyzeRule

import com.google.gson.internal.LinkedTreeMap
import org.htmlunit.corejs.javascript.NativeObject
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyzeRuleObjectItemTest {

    @Test
    fun `LinkedTreeMap supports direct key, jsonpath, js, regex and chained js rules`() {
        val item = LinkedTreeMap<String, Any>().apply {
            put("name", "  第一章 序幕  ")
            put("tags", listOf("玄幻", "连载"))
            put("nested", LinkedTreeMap<String, Any>().apply { put("id", "42") })
        }
        val analyzer = AnalyzeRule().setContent(item, "https://book.test")

        assertEquals("  第一章 序幕  ", analyzer.getString("name"))
        assertEquals("  第一章 序幕  ", analyzer.getString("$.name"))
        assertEquals("42", analyzer.getString("$.nested.id"))
        assertEquals("第一章 序幕", analyzer.getString("$.name@js:result.trim()"))
        assertEquals("第一章 终章", analyzer.getString("name##序幕##终章@js:result.trim()"))
        assertEquals("id=42", analyzer.getString("id={{$.nested.id}}"))
        assertEquals(listOf("玄幻", "连载"), analyzer.getStringList("$.tags[*]"))
        // JSON 列表在 Rhino 里是 Java List（NativeJavaObject），用 Java API 而不是 JS Array 方法
        assertEquals(
            listOf("玄幻-连载"),
            analyzer.getStringList("$.tags[*]@js:result.get(0) + '-' + result.get(1)")
        )
    }

    @Test
    fun `NativeObject supports direct key, js and chained js rules`() {
        val item = NativeObject().apply {
            put("title", this, "  旧标题  ")
            put("path", this, "/ch/1")
        }
        val analyzer = AnalyzeRule().setContent(item, "https://book.test")

        assertEquals("  旧标题  ", analyzer.getString("title"))
        assertEquals("新标题", analyzer.getString("title##旧##新@js:result.trim()"))
        assertEquals("https://book.test/ch/1", analyzer.getString("@js:baseUrl + result.path"))
    }
}
