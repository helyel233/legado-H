package io.legado.app.ui.book.changesource

import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.book.ChapterNumberParser

enum class ChangeSourceSortMode {
    RECOMMENDED,
    FASTEST,
    LATEST_CHAPTER
}

data class SourceChapterPreviewState(
    val searchBook: SearchBook,
    val sourceName: String,
    val chapterTitle: String,
    val snippet: String,
    val loading: Boolean,
    val error: String?
)

object ChangeSourceScorer {
    private const val MAX_VALID_RESPOND_MS = 180_000
    private val normalizeRegex = Regex("""[\s:：,，。.、\-_（）()【】\[\]《》<>!！?？;；'"‘’“”]""")

    fun rank(
        items: List<SearchBook>,
        currentLatestTitle: String?,
        mode: ChangeSourceSortMode
    ): List<SearchBook> {
        if (items.size <= 1) return items
        return when (mode) {
            ChangeSourceSortMode.RECOMMENDED -> {
                val targetNorm = currentLatestTitle?.let(::normalize).orEmpty()
                val targetNum = currentLatestTitle?.let(ChapterNumberParser::extract)
                items.withIndex().sortedWith(
                    compareByDescending<IndexedValue<SearchBook>> { (_, book) ->
                        val title = book.latestChapterTitle.orEmpty()
                        val norm = normalize(title)
                        when {
                            targetNorm.isNotEmpty() && norm == targetNorm -> 3
                            targetNorm.isNotEmpty() && (norm.contains(targetNorm) || targetNorm.contains(norm)) -> 2
                            targetNum != null && ChapterNumberParser.extract(title) == targetNum -> 1
                            else -> 0
                        }
                    }.thenBy { (_, book) ->
                        validRespondTimeOrMax(book.respondTime)
                    }.thenBy { (idx, _) -> idx }
                ).map { it.value }
            }

            ChangeSourceSortMode.FASTEST -> {
                items.sortedWith(
                    compareBy<SearchBook> { validRespondTimeOrMax(it.respondTime) }
                        .thenBy { it.originOrder }
                )
            }

            ChangeSourceSortMode.LATEST_CHAPTER -> {
                items.sortedWith(
                    compareByDescending<SearchBook> {
                        ChapterNumberParser.extract(it.latestChapterTitle.orEmpty()) ?: -1
                    }.thenByDescending {
                        !it.latestChapterTitle.isNullOrBlank()
                    }.thenBy { it.originOrder }
                )
            }
        }
    }

    fun matchChapterIndex(
        chapters: List<BookChapter>,
        targetTitle: String,
        fallbackIndex: Int
    ): Int {
        if (chapters.isEmpty()) return -1
        val clampedFallback = fallbackIndex.coerceIn(0, chapters.lastIndex)
        val trimmedTarget = targetTitle.trim()
        if (trimmedTarget.isEmpty()) return clampedFallback

        val exactIdx = chapters.indexOfFirst { it.title.trim() == trimmedTarget }
        if (exactIdx >= 0) return exactIdx

        val targetNorm = normalize(trimmedTarget)
        if (targetNorm.isNotEmpty()) {
            val normExactIdx = chapters.indexOfFirst { normalize(it.title) == targetNorm }
            if (normExactIdx >= 0) return normExactIdx

            val substringMatch = chapters.withIndex()
                .filter { (_, ch) ->
                    val norm = normalize(ch.title)
                    norm.isNotEmpty() && (norm.contains(targetNorm) || targetNorm.contains(norm))
                }
                .minByOrNull { (idx, _) -> kotlin.math.abs(idx - clampedFallback) }
            if (substringMatch != null) return substringMatch.index
        }

        return clampedFallback
    }

    private fun validRespondTimeOrMax(respondTime: Int): Int {
        return if (respondTime in 1 until MAX_VALID_RESPOND_MS) respondTime else Int.MAX_VALUE
    }

    private fun normalize(text: String): String {
        return text.trim().lowercase().replace(normalizeRegex, "")
    }
}
