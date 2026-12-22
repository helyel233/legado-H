package io.legado.app.ui.book.searchContent

data class ContentSearchOptions(
    val useRegex: Boolean = false,
    val ignoreCase: Boolean = true,
    val groupByChapter: Boolean = false
)

data class ChapterSearchGroup(
    val chapterIndex: Int,
    val chapterTitle: String,
    val items: List<SearchResult>
)

object ContentSearchFilter {

    fun validateRegex(query: String, useRegex: Boolean): String? {
        if (!useRegex || query.isEmpty()) return null
        return try {
            Regex(query)
            null
        } catch (e: Exception) {
            e.message ?: e::class.simpleName ?: "Invalid regex"
        }
    }

    fun matchPositions(
        content: String,
        query: String,
        options: ContentSearchOptions
    ): List<IntRange> {
        if (query.isEmpty() || content.isEmpty()) return emptyList()
        if (options.useRegex) {
            val regexOptions = if (options.ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
            val regex = try {
                Regex(query, regexOptions)
            } catch (_: Exception) {
                return emptyList()
            }
            val matches = mutableListOf<IntRange>()
            for (match in regex.findAll(content)) {
                if (match.range.first <= match.range.last) {
                    matches.add(match.range)
                }
            }
            return matches
        }
        val matches = mutableListOf<IntRange>()
        var index = content.indexOf(query, 0, ignoreCase = options.ignoreCase)
        while (index >= 0) {
            matches.add(index until (index + query.length))
            index = content.indexOf(query, index + query.length, ignoreCase = options.ignoreCase)
        }
        return matches
    }

    fun groupByChapter(results: List<SearchResult>): List<ChapterSearchGroup> {
        if (results.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Int, Pair<String, MutableList<SearchResult>>>()
        for (item in results) {
            val entry = grouped.getOrPut(item.chapterIndex) {
                item.chapterTitle to mutableListOf()
            }
            entry.second.add(item)
        }
        return grouped.map { (chapterIndex, pair) ->
            ChapterSearchGroup(
                chapterIndex = chapterIndex,
                chapterTitle = pair.first,
                items = pair.second
            )
        }
    }
}
