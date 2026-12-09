package io.legado.app.ui.book.cache

import io.legado.app.data.entities.Book
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 缓存管理页的检索与排序策略。
 *
 * 这些断言锁的是迁移前 `CacheManageActivity.applyFilters()` 的行为：
 * `searchKey` 先 trim 再大小写不敏感匹配书名 / 作者 / 书源名 / 同名书变体，
 * 排序由 [CacheManageSortMode.comparator] 决定。
 */
class CacheManageFilterTest {

    private fun book(
        name: String,
        author: String = "",
        bookUrl: String = "book://$name",
        durChapterTime: Long = 0L
    ) = Book(
        bookUrl = bookUrl,
        name = name,
        author = author,
        durChapterTime = durChapterTime
    )

    private fun item(
        name: String,
        author: String = "",
        sourceName: String = "源",
        updatedAt: Long = 0L,
        durChapterTime: Long = 0L,
        inBookshelf: Boolean = true,
        variants: List<CacheBookSourceVariant> = emptyList()
    ) = CacheBookItem(
        book = book(name, author, durChapterTime = durChapterTime),
        mode = CacheManageMode.BOOK,
        cacheKey = "cache:$name",
        groupKey = "group:$name",
        sourceKey = "source:$sourceName",
        sourceName = sourceName,
        cachedCount = 1,
        totalChapterCount = 1,
        localCachedCount = 1,
        localUpdatedAt = updatedAt,
        inBookshelf = inBookshelf,
        sourceVariants = variants
    )

    private fun variant(
        name: String,
        author: String,
        sourceName: String,
        durChapterTime: Long = 0L
    ) = CacheBookSourceVariant(
        cacheKey = "cache:$name",
        sourceKey = "source:$sourceName",
        sourceName = sourceName,
        book = book(name, author, durChapterTime = durChapterTime),
        cachedCount = 1,
        totalChapterCount = 1,
        localCachedCount = 1
    )

    @Test
    fun searchKeyIsTrimmedAndMatchedCaseInsensitively() {
        val byName = item(name = "三体", author = "刘慈欣", sourceName = "起点")
        val byAuthor = item(name = "Other", author = "Alice", sourceName = "src-b")
        val bySource = item(name = "Gamma", author = "x", sourceName = "Beta源")
        val byVariant = item(
            name = "Delta",
            author = "y",
            sourceName = "s",
            variants = listOf(variant(name = "中变体", author = "Zed", sourceName = "vsrc"))
        )
        val all = listOf(byName, byAuthor, bySource, byVariant)

        assertEquals(listOf(byName), filterAndSortCacheItems(all, "  三体  ", CacheManageSortMode.RECENT))
        assertEquals(listOf(byAuthor), filterAndSortCacheItems(all, "  ALICE ", CacheManageSortMode.RECENT))
        assertEquals(listOf(bySource), filterAndSortCacheItems(all, "beta源", CacheManageSortMode.RECENT))
        assertEquals(listOf(byVariant), filterAndSortCacheItems(all, "ZED", CacheManageSortMode.RECENT))
        assertEquals(listOf(byVariant), filterAndSortCacheItems(all, "中变体", CacheManageSortMode.RECENT))
        assertEquals(emptyList<CacheBookItem>(), filterAndSortCacheItems(all, "no-such-book", CacheManageSortMode.RECENT))
    }

    @Test
    fun blankSearchKeyRestoresEveryItem() {
        val all = listOf(
            item(name = "A", author = "a1"),
            item(name = "B", author = "b1"),
            item(name = "C", author = "c1")
        )

        assertEquals(all.toSet(), filterAndSortCacheItems(all, "", CacheManageSortMode.RECENT).toSet())
        assertEquals(all.toSet(), filterAndSortCacheItems(all, "   ", CacheManageSortMode.RECENT).toSet())
    }

    @Test
    fun recentSortUsesLatestUpdateThenName() {
        val older = item(name = "旧", updatedAt = 100L)
        val newer = item(name = "新", updatedAt = 300L)
        val middleB = item(name = "b-中", updatedAt = 200L)
        val middleA = item(name = "a-中", updatedAt = 200L)

        val sorted = filterAndSortCacheItems(
            listOf(older, newer, middleB, middleA),
            "",
            CacheManageSortMode.RECENT
        )

        // 更新时间降序；同一时间戳按书名 cnCompare 升序
        assertEquals(listOf(newer, middleA, middleB, older), sorted)
    }

    @Test
    fun lastReadSortUsesBookshelfReadTime() {
        // 书名用 ASCII 前缀，让「读取时间为 0 的两条」的 cnCompare 次序不依赖中文排序规则
        val neverRead = item(name = "z-未读", durChapterTime = 0L)
        val readEarly = item(name = "早读", durChapterTime = 100L)
        val readLate = item(name = "晚读", durChapterTime = 500L)
        // 不在书架的书，其 durChapterTime 不参与 LAST_READ 排序
        val notInShelf = item(
            name = "a-不在书架",
            durChapterTime = 900L,
            inBookshelf = false
        )

        val sorted = filterAndSortCacheItems(
            listOf(neverRead, readEarly, readLate, notInShelf),
            "",
            CacheManageSortMode.LAST_READ
        )

        // 读取时间降序；同为 0 时按书名 cnCompare 升序（"a-不在书架" < "z-未读"）
        assertEquals(listOf(readLate, readEarly, notInShelf, neverRead), sorted)
    }

    @Test
    fun nameSortIsAlphabetical() {
        val c = item(name = "c书")
        val a = item(name = "a书")
        val b = item(name = "b书")

        val sorted = filterAndSortCacheItems(listOf(c, a, b), "", CacheManageSortMode.NAME)

        assertEquals(listOf(a, b, c), sorted)
    }
}
