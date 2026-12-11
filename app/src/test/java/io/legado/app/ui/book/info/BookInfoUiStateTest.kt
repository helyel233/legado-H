package io.legado.app.ui.book.info

import io.legado.app.help.config.BookInfoComponentItem
import io.legado.app.help.config.BookInfoComponentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookInfoUiStateTest {

    @Test
    fun `layoutMode switches between portrait single column and landscape two column`() {
        assertEquals(
            BookInfoLayoutMode.PORTRAIT_SINGLE_COLUMN,
            BookInfoLayoutPolicy.layoutMode(isLandscape = false)
        )
        assertEquals(
            BookInfoLayoutMode.LANDSCAPE_TWO_COLUMN,
            BookInfoLayoutPolicy.layoutMode(isLandscape = true)
        )
    }

    @Test
    fun `visibleComponents filters disabled items and ACTIONS while preserving order`() {
        val items = listOf(
            BookInfoComponentItem(BookInfoComponentType.CATALOG, enabled = true),
            BookInfoComponentItem(BookInfoComponentType.ACTIONS, enabled = true),
            BookInfoComponentItem(BookInfoComponentType.META, enabled = false),
            BookInfoComponentItem(BookInfoComponentType.HEADER, enabled = true),
            BookInfoComponentItem(BookInfoComponentType.CATALOG, enabled = true),
        )
        assertEquals(
            listOf(BookInfoComponentType.CATALOG, BookInfoComponentType.HEADER),
            BookInfoLayoutPolicy.visibleComponents(items)
        )
    }

    @Test
    fun `visibleComponents falls back to default order when none enabled`() {
        val disabled = listOf(
            BookInfoComponentItem(BookInfoComponentType.HEADER, enabled = false),
            BookInfoComponentItem(BookInfoComponentType.ACTIONS, enabled = true),
        )
        assertEquals(
            BookInfoLayoutPolicy.defaultComponentOrder,
            BookInfoLayoutPolicy.visibleComponents(emptyList())
        )
        assertEquals(
            BookInfoLayoutPolicy.defaultComponentOrder,
            BookInfoLayoutPolicy.visibleComponents(disabled)
        )
    }

    @Test
    fun `splitLandscapeComponents separates header and meta into left column`() {
        val visible = listOf(
            BookInfoComponentType.META,
            BookInfoComponentType.AI_IMAGES,
            BookInfoComponentType.HEADER,
            BookInfoComponentType.DETAIL,
            BookInfoComponentType.CATALOG,
        )
        val (left, right) = BookInfoLayoutPolicy.splitLandscapeComponents(visible)
        assertEquals(listOf(BookInfoComponentType.META, BookInfoComponentType.HEADER), left)
        assertEquals(
            listOf(
                BookInfoComponentType.AI_IMAGES,
                BookInfoComponentType.DETAIL,
                BookInfoComponentType.CATALOG
            ),
            right
        )
    }

    @Test
    fun `splitLandscapeComponents handles one-sided visible list without empty left column`() {
        val onlyRight = listOf(BookInfoComponentType.DETAIL, BookInfoComponentType.CATALOG)
        val (left, right) = BookInfoLayoutPolicy.splitLandscapeComponents(onlyRight)
        assertEquals(listOf(BookInfoComponentType.DETAIL), left)
        assertEquals(listOf(BookInfoComponentType.CATALOG), right)
    }

    @Test
    fun `resolveBookKind follows priority order across book media and storage types`() {
        assertEquals(
            BookInfoBookKind.WEB_FILE,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = false,
                isLocalTxt = false,
                isWebFile = true,
                isAudio = true,
                isImage = false,
                isVideo = false
            )
        )
        assertEquals(
            BookInfoBookKind.VIDEO,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = false,
                isLocalTxt = false,
                isWebFile = false,
                isAudio = false,
                isImage = false,
                isVideo = true
            )
        )
        assertEquals(
            BookInfoBookKind.AUDIO,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = true,
                isLocalTxt = false,
                isWebFile = false,
                isAudio = true,
                isImage = false,
                isVideo = false
            )
        )
        assertEquals(
            BookInfoBookKind.MANGA,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = false,
                isLocalTxt = false,
                isWebFile = false,
                isAudio = false,
                isImage = true,
                isVideo = false
            )
        )
        assertEquals(
            BookInfoBookKind.LOCAL_TEXT,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = true,
                isLocalTxt = true,
                isWebFile = false,
                isAudio = false,
                isImage = false,
                isVideo = false
            )
        )
        assertEquals(
            BookInfoBookKind.LOCAL_OTHER,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = true,
                isLocalTxt = false,
                isWebFile = false,
                isAudio = false,
                isImage = false,
                isVideo = false
            )
        )
        assertEquals(
            BookInfoBookKind.WEB_TEXT,
            BookInfoLayoutPolicy.resolveBookKind(
                isLocal = false,
                isLocalTxt = false,
                isWebFile = false,
                isAudio = false,
                isImage = false,
                isVideo = false
            )
        )
    }

    @Test
    fun `buildActionMatrix reflects web book in bookshelf vs local txt book`() {
        val webMatrix = BookInfoLayoutPolicy.buildActionMatrix(
            inBookshelf = true,
            hasBookSource = true,
            hasSourceLogin = true,
            hasCustomButton = true,
            isLocal = false,
            isLocalTxt = false
        )
        assertTrue(webMatrix.showEditMenu)
        assertTrue(webMatrix.showCustomButton)
        assertTrue(webMatrix.showLoginMenu)
        assertTrue(webMatrix.showSourceVariableMenu)
        assertTrue(webMatrix.showBookVariableMenu)
        assertTrue(webMatrix.showAllowUpdateMenu)
        assertFalse(webMatrix.showSplitLongChapterMenu)
        assertFalse(webMatrix.showUploadMenu)
        assertTrue(webMatrix.showAutoTaskMenu)
        assertTrue(webMatrix.showChangeSource)
        assertTrue(webMatrix.canEditSource)

        val localTxtMatrix = BookInfoLayoutPolicy.buildActionMatrix(
            inBookshelf = false,
            hasBookSource = false,
            hasSourceLogin = false,
            hasCustomButton = false,
            isLocal = true,
            isLocalTxt = true
        )
        assertFalse(localTxtMatrix.showEditMenu)
        assertFalse(localTxtMatrix.showCustomButton)
        assertFalse(localTxtMatrix.showLoginMenu)
        assertFalse(localTxtMatrix.showSourceVariableMenu)
        assertFalse(localTxtMatrix.showBookVariableMenu)
        assertFalse(localTxtMatrix.showAllowUpdateMenu)
        assertTrue(localTxtMatrix.showSplitLongChapterMenu)
        assertTrue(localTxtMatrix.showUploadMenu)
        assertFalse(localTxtMatrix.showAutoTaskMenu)
        assertFalse(localTxtMatrix.showChangeSource)
        assertFalse(localTxtMatrix.canEditSource)
    }

    @Test
    fun `filterCatalogChapters hides chapters under collapsed volume and ignores collapse during search`() {
        val chapters = listOf(
            BookInfoCatalogRowUi(index = 0, title = "第一卷", isVolume = true),
            BookInfoCatalogRowUi(index = 1, title = "第一章 起风了"),
            BookInfoCatalogRowUi(index = 2, title = "第二章 进城"),
            BookInfoCatalogRowUi(index = 3, title = "第二卷", isVolume = true),
            BookInfoCatalogRowUi(index = 4, title = "第三章 风雨"),
        )
        val collapsed = BookInfoLayoutPolicy.filterCatalogChapters(
            chapters = chapters,
            query = "",
            collapsedVolumeIndexes = setOf(0)
        )
        assertEquals(listOf(0, 3, 4), collapsed.map { it.index })
        assertTrue(collapsed.first().isCollapsed)

        val searched = BookInfoLayoutPolicy.filterCatalogChapters(
            chapters = chapters,
            query = "风",
            collapsedVolumeIndexes = setOf(0)
        )
        assertEquals(listOf(1, 4), searched.map { it.index })
    }

    @Test
    fun `buildTocPreviewWindow centers around current chapter and clamps at boundaries`() {
        val chapters = (0 until 100).map { BookInfoCatalogRowUi(index = it, title = "第${it}章") }

        val middle = BookInfoLayoutPolicy.buildTocPreviewWindow(chapters, currentChapterIndex = 50, windowSize = 30)
        assertEquals(30, middle.size)
        assertEquals(35, middle.first().index)
        assertEquals(64, middle.last().index)

        val tail = BookInfoLayoutPolicy.buildTocPreviewWindow(chapters, currentChapterIndex = 98, windowSize = 30)
        assertEquals(30, tail.size)
        assertEquals(70, tail.first().index)
        assertEquals(99, tail.last().index)

        val unknown = BookInfoLayoutPolicy.buildTocPreviewWindow(chapters, currentChapterIndex = -1, windowSize = 30)
        assertEquals(0, unknown.first().index)
        assertEquals(29, unknown.last().index)
    }

    @Test
    fun `shouldRenderAsHtmlIntro detects explicit prefix and html tags without false positives on Chinese brackets`() {
        assertTrue(BookInfoLayoutPolicy.shouldRenderAsHtmlIntro("<usehtml><b>hi</b>"))
        assertTrue(BookInfoLayoutPolicy.shouldRenderAsHtmlIntro("第一段<br>第二段"))
        assertTrue(BookInfoLayoutPolicy.shouldRenderAsHtmlIntro("<p>简介正文</p>"))
        assertTrue(BookInfoLayoutPolicy.shouldRenderAsHtmlIntro("空格&nbsp;测试"))
        assertFalse(BookInfoLayoutPolicy.shouldRenderAsHtmlIntro("这是一本<奇幻>题材的纯文本简介"))
    }

    @Test
    fun `formatOriginDisplay and formatLatestDisplay handle local and webFile states`() {
        assertEquals("本地书籍", BookInfoLayoutPolicy.formatOriginDisplay("  ", isLocal = true, localLabel = "本地书籍"))
        assertEquals("起点中文", BookInfoLayoutPolicy.formatOriginDisplay(" 起点中文 ", isLocal = false, localLabel = "本地书籍"))
        assertEquals("下载中", BookInfoLayoutPolicy.formatLatestDisplay("第100章", isWebFile = true, downloadingLabel = "下载中"))
        assertEquals("第100章", BookInfoLayoutPolicy.formatLatestDisplay(" 第100章 ", isWebFile = false, downloadingLabel = "下载中"))
    }
}
