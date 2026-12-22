package io.legado.app.ui.book.search

import io.legado.app.data.entities.SearchBook

data class SearchFilterState(
    val exactTitleOnly: Boolean = false,
    val multiSourceOnly: Boolean = false,
    val sourceGroup: String? = null
)

data class PendingSlowSource(
    val sourceUrl: String,
    val sourceName: String,
    val elapsedMs: Long
)

object SearchResultFilterEngine {

    fun apply(
        items: List<SearchBook>,
        query: String,
        state: SearchFilterState,
        sourceGroupsByUrl: Map<String, Set<String>> = emptyMap()
    ): List<SearchBook> {
        if (items.isEmpty()) return items
        val trimmedQuery = query.trim()
        val targetGroup = state.sourceGroup?.trim()?.takeIf { it.isNotEmpty() }
        return items.filter { book ->
            if (state.exactTitleOnly && trimmedQuery.isNotEmpty()) {
                if (!book.name.trim().equals(trimmedQuery, ignoreCase = true)) {
                    return@filter false
                }
            }
            if (state.multiSourceOnly && book.origins.size < 3) {
                return@filter false
            }
            if (targetGroup != null) {
                val matchesGroup = if (sourceGroupsByUrl.isEmpty()) {
                    book.originName == targetGroup
                } else {
                    val origins = buildSet {
                        add(book.origin)
                        addAll(book.origins)
                    }
                    origins.any { url -> sourceGroupsByUrl[url]?.contains(targetGroup) == true }
                }
                if (!matchesGroup) return@filter false
            }
            true
        }
    }
}
