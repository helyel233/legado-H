package io.legado.app.ui.association

import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ContentRule
import io.legado.app.data.entities.rule.SearchRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSourceDiffEngineTest {

    private fun baseSource(name: String, searchList: String, contentRule: String): BookSource =
        BookSource(
            bookSourceUrl = "https://example.com",
            bookSourceName = name,
            bookSourceGroup = "小说",
            header = "{}",
            ruleSearch = SearchRule(bookList = searchList),
            ruleContent = ContentRule(content = contentRule)
        )

    @Test
    fun diff_reportsOnlyChangedSections() {
        val local = baseSource("Old", ".list-a", ".content-a")
        val incoming = baseSource("New", ".list-a", ".content-b")
        val sections = BookSourceDiffEngine.diff(local, incoming).map { it.section }.toSet()
        assertEquals(setOf(SourceDiffSection.BASIC, SourceDiffSection.CONTENT), sections)
    }

    @Test
    fun merge_keepLocalRulesUpdateMeta_preservesRules() {
        val local = baseSource("Old", ".local-search", ".local-content")
        val incoming = baseSource("New", ".new-search", ".new-content").apply {
            bookSourceGroup = "新分组"
            lastUpdateTime = 12345L
        }
        val merged = BookSourceDiffEngine.merge(
            local = local,
            incoming = incoming,
            policy = SourceMergePolicy.KEEP_LOCAL_RULES_UPDATE_META
        )
        assertEquals("New", merged.bookSourceName)
        assertEquals("新分组", merged.bookSourceGroup)
        assertEquals(12345L, merged.lastUpdateTime)
        assertEquals(".local-search", merged.ruleSearch?.bookList)
        assertEquals(".local-content", merged.ruleContent?.content)
    }

    @Test
    fun merge_selectiveSections_copiesOnlySelected() {
        val local = baseSource("Old", ".local-search", ".local-content")
        val incoming = baseSource("New", ".new-search", ".new-content")
        val merged = BookSourceDiffEngine.merge(
            local = local,
            incoming = incoming,
            policy = SourceMergePolicy.SELECTIVE_SECTIONS,
            selectedSections = setOf(SourceDiffSection.SEARCH)
        )
        assertEquals("Old", merged.bookSourceName)
        assertEquals(".new-search", merged.ruleSearch?.bookList)
        assertEquals(".local-content", merged.ruleContent?.content)
        assertTrue(BookSourceDiffEngine.diff(merged, local).any { it.section == SourceDiffSection.SEARCH })
    }
}
