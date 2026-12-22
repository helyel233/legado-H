package io.legado.app.ui.book.toc


import android.app.Application
import android.net.Uri
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.BookSessionLoadCoordinator
import io.legado.app.help.book.removeType
import io.legado.app.help.search.LibrarySearchIndexer
import io.legado.app.model.ReadBook
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.FileDoc
import io.legado.app.utils.GSON
import io.legado.app.utils.createFileIfNotExist
import io.legado.app.utils.openOutputStream
import io.legado.app.utils.postEvent
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.writeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import splitties.init.appCtx

class TocViewModel(application: Application) : BaseViewModel(application) {
    var bookUrl: String = ""
    var bookData = MutableLiveData<Book>()
    private var healthCheckJob: Job? = null
    private val _tocIssues = MutableStateFlow<List<TocIssue>>(emptyList())
    val tocIssues = _tocIssues.asStateFlow()

    fun runHealthCheck(book: Book, chapters: List<BookChapter>) {
        healthCheckJob?.cancel()
        val targetUrl = book.bookUrl
        healthCheckJob = viewModelScope.launch(Dispatchers.IO) {
            val cacheSizes = BookHelp.getChapterCacheByteSizes(book, chapters)
            val issues = TocHealthAnalyzer.analyze(chapters, cacheSizes)
            if (targetUrl == bookUrl) {
                _tocIssues.value = issues
            }
        }
    }

    fun changeToSource(
        oldBook: Book,
        source: BookSource,
        newBook: Book,
        toc: List<BookChapter>,
        onComplete: (String?) -> Unit
    ) {
        execute {
            oldBook.migrateTo(newBook, toc)
            newBook.removeType(BookType.updateError)
            appDb.runInTransaction {
                if (ReadBook.book?.bookUrl == oldBook.bookUrl) {
                    ReadBook.book = null
                }
                appDb.bookDao.replace(oldBook, newBook)
                appDb.bookChapterDao.replaceByBook(newBook.bookUrl, toc)
            }
            bookUrl = newBook.bookUrl
            bookData.postValue(newBook)
            postEvent(EventBus.SOURCE_CHANGED, newBook.bookUrl)
            newBook.bookUrl
        }.onSuccess { updatedUrl ->
            onComplete(updatedUrl)
        }.onError {
            AppLog.put(it.localizedMessage, it, true)
            onComplete(null)
        }
    }

    fun replaceChapterContent(book: Book, chapter: BookChapter, content: String, onDone: () -> Unit) {
        execute {
            val source = appDb.bookSourceDao.getBookSource(book.origin)
            if (source != null) {
                BookHelp.saveContent(source, book, chapter, content)
            } else {
                BookHelp.saveText(book, chapter, content)
                postEvent(EventBus.SAVE_CONTENT, Pair(book, chapter))
            }
        }.onSuccess {
            context.toastOnUi(R.string.save_success)
            onDone()
        }.onError {
            AppLog.put(it.localizedMessage, it, true)
        }
    }

    fun initBook(bookUrl: String) {
        this.bookUrl = bookUrl
        execute {
            BookSessionLoadCoordinator.default.awaitPendingPersist(bookUrl)
            appDb.bookDao.getBook(bookUrl)?.let {
                bookData.postValue(it)
            }
        }
    }

    fun upBookTocRule(book: Book, complete: (Throwable?) -> Unit) {
        execute {
            appDb.bookDao.update(book)
            LocalBook.getChapterList(book).let {
                appDb.runInTransaction {
                    appDb.bookChapterDao.replaceByBook(book.bookUrl, it)
                    appDb.bookDao.update(book)
                }
                //重新分章后章节偏移全变了，已建的全文索引是旧偏移的产物，作废等重新读到时重建
                LibrarySearchIndexer.deleteBookAsync(book.bookUrl)
                ReadBook.onChapterListUpdated(book)
                bookData.postValue(book)
            }
        }.onSuccess {
            complete.invoke(null)
        }.onError {
            complete.invoke(it)
        }
    }

    fun reverseToc(success: (book: Book) -> Unit) {
        execute {
            bookData.value?.apply {
                setReverseToc(!getReverseToc())
                val toc = appDb.bookChapterDao.getChapterList(bookUrl)
                val newToc = toc.reversed()
                newToc.forEachIndexed { index, bookChapter ->
                    bookChapter.index = index
                }
                appDb.bookChapterDao.insert(*newToc.toTypedArray())
            }
        }.onSuccess {
            it?.let(success)
        }
    }

    fun saveBookmark(treeUri: Uri) {
        execute {
            val book = bookData.value
                ?: throw NoStackTraceException(context.getString(R.string.no_book))
            val fileName = "bookmark-${book.name} ${book.author}.json"
            val doc = FileDoc.fromUri(treeUri, true)
            doc.createFileIfNotExist(fileName).writeText(
                GSON.toJson(
                    appDb.bookmarkDao.getByBook(book.name, book.author)
                )
            )
        }.onError {
            AppLog.put("导出失败\n${it.localizedMessage}", it, true)
        }.onSuccess {
            context.toastOnUi(appCtx.getString(R.string.export_success))
        }
    }

    fun saveBookmarkMd(treeUri: Uri) {
        execute {
            val book = bookData.value
                ?: throw NoStackTraceException(context.getString(R.string.no_book))
            val fileName = "bookmark-${book.name} ${book.author}.md"
            val treeDoc = FileDoc.fromUri(treeUri, true)
            val fileDoc = treeDoc.createFileIfNotExist(fileName)
                .openOutputStream()
                .getOrThrow()
            fileDoc.use { outputStream ->
                outputStream.write("## ${book.name} ${book.author}\n\n".toByteArray())
                appDb.bookmarkDao.getByBook(book.name, book.author).forEach {
                    outputStream.write("#### ${it.chapterName}\n\n".toByteArray())
                    outputStream.write(appCtx.getString(R.string.misc_original_n_n_n, it.bookText).toByteArray())
                    outputStream.write(appCtx.getString(R.string.misc_summary_n_n_n, it.content).toByteArray())
                }
            }
        }.onError {
            AppLog.put("导出失败\n${it.localizedMessage}", it, true)
        }.onSuccess {
            context.toastOnUi(appCtx.getString(R.string.export_success))
        }
    }

}
