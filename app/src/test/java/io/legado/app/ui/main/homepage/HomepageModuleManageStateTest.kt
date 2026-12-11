package io.legado.app.ui.main.homepage

import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.domain.model.HomepageModuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomepageModuleManageStateTest {

    @Test
    fun `resolveSetId strips custom prefix and keeps source set ids intact`() {
        assertEquals("cs_1", HomepageModuleManageReducer.resolveSetId("custom://cs_1"))
        assertEquals("src_https://a.test", HomepageModuleManageReducer.resolveSetId("src_https://a.test"))
        assertEquals("rss_https://b.test", HomepageModuleManageReducer.resolveSetId("rss_https://b.test"))
    }

    @Test
    fun `effectiveSourceSetId respects explicit setId and derives prefix by sourceType`() {
        val explicit = HomepageManagePage.SourceDetail("https://a.test", "A", setId = "cs_1", sourceType = "book")
        val book = HomepageManagePage.SourceDetail("https://a.test", "A", setId = null, sourceType = "book")
        val rss = HomepageManagePage.SourceDetail("https://b.test", "B", setId = null, sourceType = "rss")

        assertEquals("cs_1", HomepageModuleManageReducer.effectiveSourceSetId(explicit))
        assertEquals("src_https://a.test", HomepageModuleManageReducer.effectiveSourceSetId(book))
        assertEquals("rss_https://b.test", HomepageModuleManageReducer.effectiveSourceSetId(rss))
    }

    @Test
    fun `pushPage selects discover tab for new source and joined tab for existing source`() {
        val existingModule = sampleModule(
            id = "m1",
            sourceUrl = "https://joined.test",
            customSetId = "src_https://joined.test",
        )
        val manageState = HomepageManageUiState(allJoinedModules = listOf(existingModule))
        val initial = HomepageManageSheetState(searchQuery = "old")

        val newSourceState = HomepageModuleManageReducer.pushPage(
            state = initial,
            page = HomepageManagePage.SourceDetail("https://new.test", "新源", null, "book"),
            manageState = manageState,
        )
        assertEquals(1, newSourceState.sourceDetailTab)
        assertEquals("", newSourceState.searchQuery)
        assertTrue(newSourceState.canPop)
        assertTrue(newSourceState.showSourceTabs)
        assertFalse(newSourceState.showFooter)

        val joinedSourceState = HomepageModuleManageReducer.pushPage(
            state = initial,
            page = HomepageManagePage.SourceDetail("https://joined.test", "已加源", null, "book"),
            manageState = manageState,
        )
        assertEquals(0, joinedSourceState.sourceDetailTab)
    }

    @Test
    fun `popPage returns null on root and clears search query when popping`() {
        val root = HomepageManageSheetState()
        assertNull(HomepageModuleManageReducer.popPage(root))
        assertTrue(root.showFooter)

        val pushed = HomepageModuleManageReducer.pushPage(
            root,
            HomepageManagePage.BrowseSources,
            HomepageManageUiState(),
        )
        assertTrue(pushed.showSearchBar)
        val withQuery = HomepageModuleManageReducer.updateSearchQuery(pushed, "玄幻")
        val popped = HomepageModuleManageReducer.popPage(withQuery)
        assertEquals(HomepageManagePage.SetList, popped?.currentPage)
        assertEquals("", popped?.searchQuery)
        assertFalse(popped?.canPop ?: true)
    }

    @Test
    fun `moveSet and moveModule swap adjacent items and ignore out of bounds moves`() {
        val sets = listOf(
            HomepageSourceManageUi("custom://cs_1", "集1"),
            HomepageSourceManageUi("custom://cs_2", "集2"),
            HomepageSourceManageUi("custom://cs_3", "集3"),
        )
        assertEquals(
            listOf("custom://cs_1", "custom://cs_2", "custom://cs_3"),
            HomepageModuleManageReducer.moveSet(sets, 0, -1),
        )
        assertEquals(
            listOf("custom://cs_1", "custom://cs_2", "custom://cs_3"),
            HomepageModuleManageReducer.moveSet(sets, 2, 1),
        )
        assertEquals(
            listOf("custom://cs_2", "custom://cs_1", "custom://cs_3"),
            HomepageModuleManageReducer.moveSet(sets, 1, -1),
        )

        val modules = listOf(
            sampleModule("m1", "https://a.test", "cs_1"),
            sampleModule("m2", "https://a.test", "cs_1"),
        )
        assertEquals(listOf("m2", "m1"), HomepageModuleManageReducer.moveModule(modules, 0, 1))
        assertEquals(listOf("m1", "m2"), HomepageModuleManageReducer.moveModule(modules, 5, -1))
    }

    @Test
    fun `filterSources and filterCopyableModules match case insensitively and exclude target set`() {
        val sources = listOf(
            HomepageSourceManageUi("u1", "起点读书", sourceGroup = "玄幻"),
            HomepageSourceManageUi("u2", "晋江文学", sourceGroup = "言情"),
        )
        assertEquals(2, HomepageModuleManageReducer.filterSources(sources, "  ").size)
        assertEquals(listOf("u1"), HomepageModuleManageReducer.filterSources(sources, "玄幻").map { it.sourceUrl })
        assertEquals(listOf("u2"), HomepageModuleManageReducer.filterSources(sources, "晋江").map { it.sourceUrl })

        val modules = listOf(
            sampleModule("m1", "u1", "cs_target", title = "热门榜", sourceName = "源A"),
            sampleModule("m2", "u1", "cs_other", title = "新书榜", sourceName = "源A"),
            sampleModule("m3", "u2", "src_u2", title = "完结榜", sourceName = "BetaSource"),
        )
        assertEquals(
            listOf("m2", "m3"),
            HomepageModuleManageReducer.filterCopyableModules(modules, "cs_target", "").map { it.id },
        )
        assertEquals(
            listOf("m3"),
            HomepageModuleManageReducer.filterCopyableModules(modules, "cs_target", "betasource").map { it.id },
        )
    }

    @Test
    fun `discover kind selection toggles selects all clears and preserves order`() {
        val k1 = ExploreKind("玄幻", "https://a.test/xh")
        val k2 = ExploreKind("都市", "https://a.test/ds")
        val k3 = ExploreKind("无链分类", null)
        var state = HomepageDiscoverState(kinds = listOf(k1, k2, k3))

        state = HomepageModuleManageReducer.toggleDiscoverKind(state, HomepageModuleManageReducer.kindKey(k2))
        assertEquals(listOf(k2), HomepageModuleManageReducer.selectedDiscoverKinds(state))

        state = HomepageModuleManageReducer.toggleDiscoverKind(state, HomepageModuleManageReducer.kindKey(k2))
        assertTrue(HomepageModuleManageReducer.selectedDiscoverKinds(state).isEmpty())

        state = HomepageModuleManageReducer.selectAllDiscoverKinds(state)
        assertEquals(listOf(k1, k2, k3), HomepageModuleManageReducer.selectedDiscoverKinds(state))

        state = HomepageModuleManageReducer.selectDiscoverModuleType(state, HomepageModuleType.Ranking.key)
        assertEquals(HomepageModuleType.Ranking.key, state.selectedTypeKey)

        state = HomepageModuleManageReducer.clearDiscoverKinds(state)
        assertTrue(state.selectedKindKeys.isEmpty())
    }

    private fun sampleModule(
        id: String,
        sourceUrl: String,
        customSetId: String?,
        title: String = "模块",
        sourceName: String = "测试源",
    ) = HomepageModuleManageUi(
        id = id,
        sourceUrl = sourceUrl,
        sourceName = sourceName,
        moduleKey = id,
        title = title,
        customSetId = customSetId,
        type = HomepageModuleType.Grid.key,
        originalTitle = title,
    )
}
