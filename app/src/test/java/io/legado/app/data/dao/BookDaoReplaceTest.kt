package io.legado.app.data.dao

import android.app.Application
import androidx.room.Room
import io.legado.app.data.AppDatabase
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookCollection
import io.legado.app.data.entities.BookCollectionItem
import io.legado.app.data.entities.BookIllustration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class BookDaoReplaceTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun book(url: String, origin: String, name: String = "测试书", author: String = "作者") = Book(
        bookUrl = url,
        tocUrl = "$url/toc",
        origin = origin,
        originName = origin,
        name = name,
        author = author
    )

    @Test
    fun `replace with same name and author migrates child rows and allows chapter insert`() {
        val oldBook = book("https://src-a.example/book/1", "https://src-a.example")
        val newBook = book("https://src-b.example/book/2", "https://src-b.example")
        db.bookDao.insert(oldBook)
        db.bookChapterDao.insert(
            BookChapter(url = "https://src-a.example/c/1", title = "旧第一章", bookUrl = oldBook.bookUrl, index = 0)
        )
        val collectionId = 100L
        db.bookCollectionDao.insert(BookCollection(collectionId = collectionId, name = "收藏夹"))
        db.bookCollectionDao.insertItems(listOf(BookCollectionItem(collectionId = collectionId, bookUrl = oldBook.bookUrl)))
        db.bookIllustrationDao.insert(
            BookIllustration(bookUrl = oldBook.bookUrl, chapterIndex = 0, chapterUrl = "c1", imageSrcs = "[\"a.png\"]")
        )

        val newToc = listOf(
            BookChapter(url = "https://src-b.example/c/1", title = "新第一章", bookUrl = newBook.bookUrl, index = 0),
            BookChapter(url = "https://src-b.example/c/2", title = "新第二章", bookUrl = newBook.bookUrl, index = 1)
        )
        db.runInTransaction {
            db.bookDao.replace(oldBook, newBook)
            db.bookChapterDao.replaceByBook(newBook.bookUrl, newToc)
        }

        assertNull(db.bookDao.getBook(oldBook.bookUrl))
        val stored = db.bookDao.getBook(newBook.bookUrl)
        assertNotNull(stored)
        assertEquals(newBook.name, stored?.name)
        assertEquals(2, db.bookChapterDao.getChapterList(newBook.bookUrl).size)
        assertEquals(0, db.bookChapterDao.getChapterList(oldBook.bookUrl).size)
        assertEquals(listOf(newBook.bookUrl), db.bookCollectionDao.allItems().map { it.bookUrl })
        assertEquals(1, db.bookIllustrationDao.getByBook(newBook.bookUrl).size)
    }

    @Test
    fun `upsertWithoutCascade resolves same name and author conflict instead of dropping row`() {
        val oldBook = book("https://src-a.example/book/1", "https://src-a.example")
        val newBook = book("https://src-b.example/book/2", "https://src-b.example")
        db.bookDao.insert(oldBook)

        val newToc = listOf(
            BookChapter(url = "https://src-b.example/c/1", title = "新第一章", bookUrl = newBook.bookUrl, index = 0)
        )
        db.runInTransaction {
            db.bookDao.upsertWithoutCascade(newBook)
            db.bookChapterDao.replaceByBook(newBook.bookUrl, newToc)
        }

        assertNull(db.bookDao.getBook(oldBook.bookUrl))
        assertNotNull(db.bookDao.getBook(newBook.bookUrl))
        assertEquals(1, db.bookChapterDao.getChapterList(newBook.bookUrl).size)
    }
}
