package io.legado.app.ui.book.manga

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class MangaRatiosTest {

    @Before
    fun setUp() {
        MangaRatios.clear()
    }

    @After
    fun tearDown() {
        MangaRatios.clear()
    }

    @Test
    fun bookRatio_returnsDefaultWhenEmptyOrNullBook() {
        assertEquals(MangaRatios.DEFAULT_RATIO, MangaRatios.bookRatio(null), 0.0001f)
        assertEquals(MangaRatios.DEFAULT_RATIO, MangaRatios.bookRatio("book://a"), 0.0001f)
    }

    @Test
    fun put_recordsRatioAndComputesBookAverageWithoutDoubleCounting() {
        MangaRatios.put("https://img/1.jpg", "book://a", 1000, 1500)
        MangaRatios.put("https://img/2.jpg", "book://a", 1000, 2500)
        // 重复 URL 不重复累加到平均值
        MangaRatios.put("https://img/1.jpg", "book://a", 1000, 1500)

        assertEquals(1.5f, MangaRatios.get("https://img/1.jpg")!!, 0.0001f)
        assertEquals(2.5f, MangaRatios.get("https://img/2.jpg")!!, 0.0001f)
        assertEquals(2.0f, MangaRatios.bookRatio("book://a"), 0.0001f)
    }

    @Test
    fun put_ignoresInvalidDimensionsAndOutOfRangeRatios() {
        MangaRatios.put("https://img/zero.jpg", "book://a", 0, 100)
        MangaRatios.put("https://img/neg.jpg", "book://a", 100, -50)
        MangaRatios.put("https://img/tiny.jpg", "book://a", 1000, 50)
        MangaRatios.put("https://img/huge.jpg", "book://a", 100, 2500)

        assertNull(MangaRatios.get("https://img/zero.jpg"))
        assertNull(MangaRatios.get("https://img/neg.jpg"))
        assertNull(MangaRatios.get("https://img/tiny.jpg"))
        assertNull(MangaRatios.get("https://img/huge.jpg"))
        assertEquals(MangaRatios.DEFAULT_RATIO, MangaRatios.bookRatio("book://a"), 0.0001f)
    }

    @Test
    fun bookRatio_clampsExtremeValidRatiosAndClearsProperly() {
        MangaRatios.put("https://img/tall.jpg", "book://tall", 100, 1000)
        assertEquals(6.0f, MangaRatios.bookRatio("book://tall"), 0.0001f)

        MangaRatios.put("https://img/wide.jpg", "book://wide", 1000, 200)
        assertEquals(0.3f, MangaRatios.bookRatio("book://wide"), 0.0001f)

        MangaRatios.clear()
        assertNull(MangaRatios.get("https://img/tall.jpg"))
        assertEquals(MangaRatios.DEFAULT_RATIO, MangaRatios.bookRatio("book://tall"), 0.0001f)
    }

    @Test
    fun put_evictsLeastRecentlyUsedEntriesBeyondMaxEntries() {
        for (i in 0 until MangaRatios.MAX_ENTRIES) {
            MangaRatios.put("https://img/$i.jpg", "book://lru", 1000, 1500)
        }
        // 访问 0.jpg 使其成为最近使用项，下一条溢出应淘汰 1.jpg
        assertNotNull(MangaRatios.get("https://img/0.jpg"))
        MangaRatios.put("https://img/overflow.jpg", "book://lru", 1000, 1500)

        assertNotNull(MangaRatios.get("https://img/0.jpg"))
        assertNull(MangaRatios.get("https://img/1.jpg"))
        assertNotNull(MangaRatios.get("https://img/overflow.jpg"))
    }
}
