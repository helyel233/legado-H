package io.legado.app.ui.book.bookmark

import io.legado.app.data.entities.Bookmark

enum class BookmarkSortMode {
    TIME_DESC,
    CHAPTER_ASC
}

data class BookmarkBookOption(
    val key: String,
    val label: String,
    val count: Int
)

object AllBookmarkFilter {

    fun bookKey(bookmark: Bookmark): String = "${bookmark.bookName}\u0000${bookmark.bookAuthor}"

    fun extractBooks(bookmarks: List<Bookmark>): List<BookmarkBookOption> {
        if (bookmarks.isEmpty()) return emptyList()
        val counts = LinkedHashMap<String, Pair<String, Int>>()
        for (bookmark in bookmarks) {
            val key = bookKey(bookmark)
            val label = if (bookmark.bookAuthor.isNotBlank()) {
                "${bookmark.bookName} (${bookmark.bookAuthor})"
            } else {
                bookmark.bookName
            }
            val current = counts[key]
            counts[key] = if (current == null) label to 1 else current.first to (current.second + 1)
        }
        return counts.map { (key, pair) ->
            BookmarkBookOption(key = key, label = pair.first, count = pair.second)
        }
    }

    fun apply(
        bookmarks: List<Bookmark>,
        selectedBookKey: String?,
        sortMode: BookmarkSortMode
    ): List<Bookmark> {
        val filtered = if (selectedBookKey.isNullOrEmpty()) {
            bookmarks
        } else {
            bookmarks.filter { bookKey(it) == selectedBookKey }
        }
        return when (sortMode) {
            BookmarkSortMode.TIME_DESC -> filtered.sortedByDescending { it.time }
            BookmarkSortMode.CHAPTER_ASC -> filtered.sortedWith(
                compareBy<Bookmark>({ it.chapterIndex }, { it.chapterPos }, { it.time })
            )
        }
    }
}
