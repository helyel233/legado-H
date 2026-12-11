package io.legado.app.ui.main.homepage

import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.domain.model.HomepageModuleType

sealed interface HomepageManagePage {
    data object SetList : HomepageManagePage

    data class SetDetail(val setUrl: String, val setName: String) : HomepageManagePage

    data object BrowseSources : HomepageManagePage

    data object BrowseRssSources : HomepageManagePage

    data class SourceDetail(
        val sourceUrl: String,
        val sourceName: String,
        val setId: String?,
        val sourceType: String,
    ) : HomepageManagePage

    data class CustomSetAdd(val setId: String, val setName: String) : HomepageManagePage
}

data class HomepageDiscoverState(
    val loading: Boolean = false,
    val kinds: List<ExploreKind> = emptyList(),
    val selectedKindKeys: Set<String> = emptySet(),
    val selectedTypeKey: String = HomepageModuleType.Grid.key,
)

data class HomepageManageSheetState(
    val pageStack: List<HomepageManagePage> = listOf(HomepageManagePage.SetList),
    val sourceDetailTab: Int = 0,
    val searchQuery: String = "",
    val discoverState: HomepageDiscoverState = HomepageDiscoverState(),
) {
    val currentPage: HomepageManagePage
        get() = pageStack.lastOrNull() ?: HomepageManagePage.SetList

    val canPop: Boolean
        get() = pageStack.size > 1

    val showSearchBar: Boolean
        get() = currentPage is HomepageManagePage.BrowseSources ||
            currentPage is HomepageManagePage.BrowseRssSources ||
            currentPage is HomepageManagePage.CustomSetAdd

    val showSourceTabs: Boolean
        get() = currentPage is HomepageManagePage.SourceDetail

    val showFooter: Boolean
        get() = currentPage is HomepageManagePage.SetList
}

object HomepageModuleManageReducer {

    fun resolveSetId(setUrl: String): String {
        return if (HomepageViewModel.isCustomSetUrl(setUrl)) {
            HomepageViewModel.customSetIdFromUrl(setUrl)
        } else {
            setUrl
        }
    }

    fun effectiveSourceSetId(page: HomepageManagePage.SourceDetail): String {
        return page.setId ?: when (page.sourceType) {
            "rss" -> "rss_${page.sourceUrl}"
            else -> "src_${page.sourceUrl}"
        }
    }

    fun pushPage(
        state: HomepageManageSheetState,
        page: HomepageManagePage,
        manageState: HomepageManageUiState,
    ): HomepageManageSheetState {
        val nextTab = if (page is HomepageManagePage.SourceDetail) {
            val effectiveSetId = effectiveSourceSetId(page)
            val joinedCount = manageState.allJoinedModules.count {
                it.sourceUrl == page.sourceUrl && it.customSetId == effectiveSetId
            }
            // 未加入任何模块的新源默认直接进「发现」页签勾选添加，减少一次切 Tab
            if (joinedCount > 0) 0 else 1
        } else {
            state.sourceDetailTab
        }
        return state.copy(
            pageStack = state.pageStack + page,
            searchQuery = "",
            sourceDetailTab = nextTab,
            discoverState = if (page is HomepageManagePage.SourceDetail) {
                HomepageDiscoverState()
            } else {
                state.discoverState
            }
        )
    }

    fun popPage(state: HomepageManageSheetState): HomepageManageSheetState? {
        if (state.pageStack.size <= 1) return null
        return state.copy(
            pageStack = state.pageStack.dropLast(1),
            searchQuery = ""
        )
    }

    fun updateSearchQuery(state: HomepageManageSheetState, query: String): HomepageManageSheetState {
        return state.copy(searchQuery = query)
    }

    fun selectSourceDetailTab(state: HomepageManageSheetState, tab: Int): HomepageManageSheetState {
        return state.copy(sourceDetailTab = tab.coerceIn(0, 1))
    }

    fun kindKey(kind: ExploreKind): String = kind.url ?: kind.title

    fun toggleDiscoverKind(state: HomepageDiscoverState, key: String): HomepageDiscoverState {
        val next = state.selectedKindKeys.toMutableSet()
        if (!next.add(key)) {
            next.remove(key)
        }
        return state.copy(selectedKindKeys = next)
    }

    fun selectAllDiscoverKinds(state: HomepageDiscoverState): HomepageDiscoverState {
        return state.copy(selectedKindKeys = state.kinds.map(::kindKey).toSet())
    }

    fun clearDiscoverKinds(state: HomepageDiscoverState): HomepageDiscoverState {
        return state.copy(selectedKindKeys = emptySet())
    }

    fun selectDiscoverModuleType(state: HomepageDiscoverState, typeKey: String): HomepageDiscoverState {
        return state.copy(selectedTypeKey = typeKey)
    }

    fun selectedDiscoverKinds(state: HomepageDiscoverState): List<ExploreKind> {
        return state.kinds.filter { kindKey(it) in state.selectedKindKeys }
    }

    fun filterSources(
        sources: List<HomepageSourceManageUi>,
        query: String,
    ): List<HomepageSourceManageUi> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return sources
        return sources.filter {
            it.sourceName.lowercase().contains(q) ||
                (it.sourceGroup?.lowercase()?.contains(q) == true)
        }
    }

    fun filterCopyableModules(
        modules: List<HomepageModuleManageUi>,
        targetSetId: String,
        query: String,
    ): List<HomepageModuleManageUi> {
        val q = query.trim().lowercase()
        return modules.filter { mod ->
            mod.customSetId != targetSetId && (
                q.isEmpty() ||
                    mod.title.lowercase().contains(q) ||
                    mod.sourceName.lowercase().contains(q)
                )
        }
    }

    fun moveItemBy(ids: List<String>, index: Int, delta: Int): List<String> {
        if (index !in ids.indices) return ids
        val targetIndex = index + delta
        if (targetIndex !in ids.indices || targetIndex == index) return ids
        val mutable = ids.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(targetIndex, moved)
        return mutable
    }

    fun moveSet(sets: List<HomepageSourceManageUi>, index: Int, delta: Int): List<String> {
        return moveItemBy(sets.map { it.sourceUrl }, index, delta)
    }

    fun moveModule(modules: List<HomepageModuleManageUi>, index: Int, delta: Int): List<String> {
        return moveItemBy(modules.map { it.id }, index, delta)
    }
}
