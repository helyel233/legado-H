package io.legado.app.help.book

import io.legado.app.data.entities.Book
import io.legado.app.model.localBook.LocalBook

object BookRemoveCleanup {

    fun cleanupRemovedBook(
        book: Book,
        deleteOriginal: Boolean = false,
        onLocalDelete: (Book, Boolean) -> Unit,
        onOnlineClearCache: (Book) -> Unit
    ) {
        if (book.isLocal) {
            onLocalDelete(book, deleteOriginal)
        } else {
            onOnlineClearCache(book)
        }
    }

    fun cleanupRemovedBook(book: Book, deleteOriginal: Boolean = false) {
        cleanupRemovedBook(
            book = book,
            deleteOriginal = deleteOriginal,
            onLocalDelete = LocalBook::deleteBook,
            onOnlineClearCache = { runCatching { BookHelp.clearCache(it) } }
        )
    }
}
