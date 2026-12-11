package io.legado.app.ui.book.import

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportBookSelectionTest {

    private val items = listOf(
        ImportBookItemUi(id = "dir_1", name = "玄幻", isDir = true, isOnBookShelf = false),
        ImportBookItemUi(id = "book_on_shelf", name = "已在书架.epub", isDir = false, isOnBookShelf = true),
        ImportBookItemUi(id = "book_1", name = "未导入1.txt", isDir = false, isOnBookShelf = false),
        ImportBookItemUi(id = "book_2", name = "未导入2.epub", isDir = false, isOnBookShelf = false),
    )

    @Test
    fun `checkableIds skips directories and books already on shelf`() {
        assertEquals(listOf("book_1", "book_2"), ImportBookSelection.checkableIds(items))
    }

    @Test
    fun `toggleSelection ignores non-checkable items and toggles checkable ones`() {
        var selected = emptySet<String>()
        selected = ImportBookSelection.toggleSelection(selected, items[0])
        selected = ImportBookSelection.toggleSelection(selected, items[1])
        assertEquals(emptySet<String>(), selected)

        selected = ImportBookSelection.toggleSelection(selected, items[2])
        assertEquals(setOf("book_1"), selected)

        selected = ImportBookSelection.toggleSelection(selected, items[2])
        assertEquals(emptySet<String>(), selected)
    }

    @Test
    fun `selectAll selects only checkable items and clears on false`() {
        assertEquals(setOf("book_1", "book_2"), ImportBookSelection.selectAll(items, true))
        assertEquals(emptySet<String>(), ImportBookSelection.selectAll(items, false))
    }

    @Test
    fun `revertSelection inverts only within checkable items`() {
        assertEquals(
            setOf("book_2"),
            ImportBookSelection.revertSelection(items, setOf("book_1", "stale_id")),
        )
        assertEquals(
            setOf("book_1", "book_2"),
            ImportBookSelection.revertSelection(items, emptySet()),
        )
    }

    @Test
    fun `pruneSelection drops stale directories and newly imported items`() {
        val pruned = ImportBookSelection.pruneSelection(
            items,
            setOf("dir_1", "book_on_shelf", "book_1", "deleted_file"),
        )
        assertEquals(setOf("book_1"), pruned)
    }
}
