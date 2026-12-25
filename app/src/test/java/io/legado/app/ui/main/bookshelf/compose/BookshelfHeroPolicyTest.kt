package io.legado.app.ui.main.bookshelf.compose

import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.BookGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookshelfHeroPolicyTest {

    @Test
    fun shouldDisplayOnGroup_respectsBothFlags() {
        assertTrue(BookshelfHeroPolicy.shouldDisplayOnGroup(isAllOrRootGroup = true, enabledByPref = true))
        assertFalse(BookshelfHeroPolicy.shouldDisplayOnGroup(isAllOrRootGroup = false, enabledByPref = true))
        assertFalse(BookshelfHeroPolicy.shouldDisplayOnGroup(isAllOrRootGroup = true, enabledByPref = false))
        assertFalse(BookshelfHeroPolicy.shouldDisplayOnGroup(isAllOrRootGroup = false, enabledByPref = false))
    }

    @Test
    fun pickHeroBook_returnsNullWhenDisabledNonRootOrEmpty() {
        val items = listOf(fakeBookItem(url = "book://1", durChapterTime = 100L))
        assertNull(BookshelfHeroPolicy.pickHeroBook(items, isAllOrRootGroup = false, enabledByPref = true))
        assertNull(BookshelfHeroPolicy.pickHeroBook(items, isAllOrRootGroup = true, enabledByPref = false))
        assertNull(BookshelfHeroPolicy.pickHeroBook(emptyList(), isAllOrRootGroup = true, enabledByPref = true))
        assertNull(
            BookshelfHeroPolicy.pickHeroBook(
                items = listOf(BookshelfFolderItemUi(BookGroup(groupId = 1L, groupName = "Group"))),
                isAllOrRootGroup = true,
                enabledByPref = true
            )
        )
    }

    @Test
    fun pickHeroBook_picksMostRecentlyReadAndPreservesOriginalList() {
        val folder = BookshelfFolderItemUi(BookGroup(groupId = 1L, groupName = "Folder"))
        val older = fakeBookItem(
            url = "book://old",
            durChapterTime = 1_000L,
            durChapterIndex = 9,
            totalChapterNum = 100
        )
        val newest = fakeBookItem(
            url = "book://new",
            durChapterTime = 5_000L,
            durChapterIndex = 24,
            totalChapterNum = 100
        )
        val items = listOf<BookshelfItemUi>(folder, older, newest)

        val hero = BookshelfHeroPolicy.pickHeroBook(items, isAllOrRootGroup = true, enabledByPref = true)

        assertNotNull(hero)
        assertEquals("book://new", hero!!.item.display.bookUrl)
        assertEquals(0.25f, hero.progressFraction, 0.0001f)
        assertEquals("25%", hero.progressPercentText)
        assertEquals(75, hero.remainingChapters)
        assertEquals(3, items.size)
        assertEquals(newest, items[2])
    }

    @Test
    fun pickHeroBook_fallsBackToFirstBookWhenTimestampsAreZero() {
        val first = fakeBookItem(url = "book://first", durChapterTime = 0L, durChapterIndex = 0, totalChapterNum = 0)
        val second = fakeBookItem(url = "book://second", durChapterTime = 0L, durChapterIndex = 0, totalChapterNum = 50)

        val hero = BookshelfHeroPolicy.pickHeroBook(
            items = listOf(first, second),
            isAllOrRootGroup = true,
            enabledByPref = true
        )

        assertNotNull(hero)
        assertEquals("book://first", hero!!.item.display.bookUrl)
        assertEquals(0f, hero.progressFraction, 0.0001f)
        assertEquals("0%", hero.progressPercentText)
        assertEquals(0, hero.remainingChapters)
    }

    private fun fakeBookItem(
        url: String,
        durChapterTime: Long,
        durChapterIndex: Int = 0,
        totalChapterNum: Int = 10
    ): BookshelfBookItemUi {
        val display = BookShelfDisplay(
            bookUrl = url,
            origin = "local",
            originName = "local",
            name = "Book $url",
            author = "Author",
            intro = null,
            customIntro = null,
            customTag = null,
            coverUrl = null,
            customCoverUrl = null,
            type = 0,
            group = 0L,
            latestChapterTitle = "Latest",
            latestChapterTime = 0L,
            lastCheckCount = 0,
            totalChapterNum = totalChapterNum,
            durChapterTitle = "Chapter ${durChapterIndex + 1}",
            durChapterIndex = durChapterIndex,
            durChapterTime = durChapterTime,
            canUpdate = true,
            order = 0,
            readConfig = null
        )
        return BookshelfBookItemUi(
            display = display,
            isUpdating = false,
            unreadCount = 0,
            hasNewChapter = false,
            tags = emptyList(),
            lastUpdateText = null
        )
    }
}
