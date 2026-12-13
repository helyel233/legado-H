package io.legado.app.ui.book.read

import android.app.Application
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookIllustration
import io.legado.app.ui.book.read.page.entities.ReviewButton
import io.legado.app.ui.book.read.page.entities.TextChapter
import io.legado.app.ui.book.read.page.entities.TextLine
import io.legado.app.ui.book.read.page.entities.TextPage
import io.legado.app.ui.book.read.page.entities.column.HiddenReviewColumn
import io.legado.app.ui.book.read.page.entities.column.TextColumn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ReadBookSelectionAuxPolicyTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun `resolveReviewEntry uses hidden review button and normalizes reversed cross-paragraph selection`() {
        val hiddenButton = ReviewButton(
            src = "dp:0,{pclick:10}",
            click = """showcmt("book1","ch1","10","extra")"""
        )
        val chapter = buildChapter(
            line(text = "第一章", paragraphNum = 1, sourceIndex = 0, isTitle = true, chapterPosition = 0),
            line(
                text = "　　第一段正文",
                paragraphNum = 2,
                sourceIndex = 1,
                chapterPosition = 4,
                isParagraphEnd = true,
                hiddenButtons = listOf(hiddenButton)
            ),
            line(text = "第二段正文", paragraphNum = 3, sourceIndex = 2, chapterPosition = 12, isParagraphEnd = true)
        )

        assertNull(ReadBookSelectionAuxPolicy.resolveReviewEntry(chapter, 0, 2) { true })
        assertNull(ReadBookSelectionAuxPolicy.resolveReviewEntry(chapter, 2, -1) { true })

        val entry = ReadBookSelectionAuxPolicy.resolveReviewEntry(
            chapter = chapter,
            startParaNum = 3,
            endParaNum = 2,
            hasReviewAction = { it.click != null }
        )
        assertNotNull(entry)
        assertEquals(hiddenButton, entry!!.button)
        assertEquals(2, entry.paraNum)
        assertTrue(entry.spansParagraphs)
        assertEquals(10, entry.syntheticPara?.para)
        assertEquals("第一段正文", entry.syntheticPara?.text)
        assertTrue(entry.syntheticPara!!.snapshotFallbackAllowed)
    }

    @Test
    fun `resolveReviewEntry synthesizes entry from nearest anchor when paragraph has no hidden button`() {
        val anchorButton = ReviewButton(
            src = "dp:3,{pclick:10}",
            click = """showcmt("book1","ch1","10","extra")"""
        )
        val chapter = buildChapter(
            line(
                text = "第一段",
                paragraphNum = 1,
                sourceIndex = 0,
                chapterPosition = 0,
                isParagraphEnd = true,
                hiddenButtons = listOf(anchorButton)
            ),
            line(text = "第二段无泡", paragraphNum = 2, sourceIndex = 1, chapterPosition = 4, isParagraphEnd = true)
        )

        val entry = ReadBookSelectionAuxPolicy.resolveReviewEntry(
            chapter = chapter,
            startParaNum = 2,
            endParaNum = 2,
            hasReviewAction = { true }
        )
        assertNotNull(entry)
        assertEquals(2, entry!!.paraNum)
        assertFalse(entry.spansParagraphs)
        assertEquals("""showcmt("book1","ch1","11","extra")""", entry.button.click)
        assertEquals(11, entry.syntheticPara?.para)
        assertEquals("第二段无泡", entry.syntheticPara?.text)
        assertFalse(entry.syntheticPara!!.snapshotFallbackAllowed)
    }

    @Test
    fun `resolveIllustrationAnchor handles between-paragraphs offset, reversed selection, and chapter end`() {
        val chapter = buildChapter(
            line(text = "第一段", paragraphNum = 1, sourceIndex = 0, chapterPosition = 10, isParagraphEnd = true),
            line(text = "第二段前半", paragraphNum = 2, sourceIndex = 1, chapterPosition = 20, isParagraphEnd = false),
            line(text = "第三段末段", paragraphNum = 3, sourceIndex = 2, chapterPosition = 30, isParagraphEnd = true)
        )

        assertNull(ReadBookSelectionAuxPolicy.resolveIllustrationAnchor(chapter, 0, 1))
        assertNull(ReadBookSelectionAuxPolicy.resolveIllustrationAnchor(chapter, 1, 0))

        // 反向跨段 (3 -> 1) 应取首段 1；isParagraphEnd = true -> anchorPos = 10 + 3 + 1 = 14
        val betweenWithEnd = ReadBookSelectionAuxPolicy.resolveIllustrationAnchor(chapter, 3, 1)
        assertNotNull(betweenWithEnd)
        assertEquals(BookIllustration.ANCHOR_BETWEEN_PARAGRAPHS, betweenWithEnd!!.anchorType)
        assertEquals(14, betweenWithEnd.anchorPos)
        assertEquals("第一段", betweenWithEnd.frontParagraph)
        assertEquals("第二段前半", betweenWithEnd.backParagraph)

        // isParagraphEnd = false -> 不加换行偏移 1: anchorPos = 20 + 5 = 25
        val betweenNoEnd = ReadBookSelectionAuxPolicy.resolveIllustrationAnchor(chapter, 2, 2)
        assertNotNull(betweenNoEnd)
        assertEquals(BookIllustration.ANCHOR_BETWEEN_PARAGRAPHS, betweenNoEnd!!.anchorType)
        assertEquals(25, betweenNoEnd.anchorPos)

        // 章末段 -> ANCHOR_CHAPTER_END, anchorPos = -1, backParagraph = ""
        val chapterEnd = ReadBookSelectionAuxPolicy.resolveIllustrationAnchor(chapter, 3, 3)
        assertNotNull(chapterEnd)
        assertEquals(BookIllustration.ANCHOR_CHAPTER_END, chapterEnd!!.anchorType)
        assertEquals(-1, chapterEnd.anchorPos)
        assertEquals("第三段末段", chapterEnd.frontParagraph)
        assertEquals("", chapterEnd.backParagraph)
    }

    @Test
    fun `resolveSelectedParagraphForImage filters title lines and negative sourceIndex`() {
        val chapter = buildChapter(
            line(text = "章节标题", paragraphNum = 1, sourceIndex = 0, isTitle = true),
            line(text = "合成段", paragraphNum = 2, sourceIndex = -1, isTitle = false),
            line(text = "有效正文段", paragraphNum = 3, sourceIndex = 5, isTitle = false)
        )

        assertNull(ReadBookSelectionAuxPolicy.resolveSelectedParagraphForImage(chapter, 0, isTitleLine = false))
        assertNull(ReadBookSelectionAuxPolicy.resolveSelectedParagraphForImage(chapter, 3, isTitleLine = true))
        assertNull(ReadBookSelectionAuxPolicy.resolveSelectedParagraphForImage(chapter, 1, isTitleLine = false))
        assertNull(ReadBookSelectionAuxPolicy.resolveSelectedParagraphForImage(chapter, 2, isTitleLine = false))

        val selected = ReadBookSelectionAuxPolicy.resolveSelectedParagraphForImage(chapter, 3, isTitleLine = false)
        assertEquals(SelectedParagraphForImage(contentIndex = 5, text = "有效正文段"), selected)
    }

    @Test
    fun `resolveImageGenerationRequest enforces precedence and falls back from blank selection to paragraph text`() {
        val para = SelectedParagraphForImage(contentIndex = 4, text = "  段落原文  ")

        assertEquals(
            SelectionImageRequest.Rejected(SelectionImagePromptError.EPUB_UNSUPPORTED),
            ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = true,
                hasImageProvider = false,
                paragraph = null,
                selectedText = ""
            )
        )
        assertEquals(
            SelectionImageRequest.Rejected(SelectionImagePromptError.MISSING_PROVIDER),
            ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = false,
                hasImageProvider = false,
                paragraph = para,
                selectedText = "选中文案"
            )
        )
        assertEquals(
            SelectionImageRequest.Rejected(SelectionImagePromptError.NO_SELECTION),
            ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = false,
                hasImageProvider = true,
                paragraph = null,
                selectedText = "选中文案"
            )
        )
        assertEquals(
            SelectionImageRequest.Rejected(SelectionImagePromptError.NO_SELECTION),
            ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = false,
                hasImageProvider = true,
                paragraph = SelectedParagraphForImage(contentIndex = 4, text = "   "),
                selectedText = "  "
            )
        )
        assertEquals(
            SelectionImageRequest.Ready(prompt = "段落原文", paragraphIndex = 4, paragraphText = "  段落原文  "),
            ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = false,
                hasImageProvider = true,
                paragraph = para,
                selectedText = "   "
            )
        )
        assertEquals(
            SelectionImageRequest.Ready(prompt = "选中文案", paragraphIndex = 4, paragraphText = "  段落原文  "),
            ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = false,
                hasImageProvider = true,
                paragraph = para,
                selectedText = "  选中文案  "
            )
        )
    }

    private fun line(
        text: String,
        paragraphNum: Int,
        sourceIndex: Int,
        isTitle: Boolean = false,
        chapterPosition: Int = 0,
        isParagraphEnd: Boolean = false,
        hiddenButtons: List<ReviewButton> = emptyList()
    ): TextLine = TextLine(
        text = text,
        paragraphNum = paragraphNum,
        sourceIndex = sourceIndex,
        chapterPosition = chapterPosition,
        isTitle = isTitle,
        isParagraphEnd = isParagraphEnd
    ).apply {
        addColumn(TextColumn(0f, 100f, text))
        hiddenButtons.forEach { button ->
            addColumn(HiddenReviewColumn(0f, 0f, button))
        }
    }

    private fun buildChapter(vararg lines: TextLine): TextChapter {
        val page = TextPage(text = "p", title = "t").apply {
            lines.forEach(::addLine)
        }
        return TextChapter(
            chapter = BookChapter(url = "https://example.com/ch1", title = "第一章", bookUrl = "https://example.com/book"),
            position = 0,
            title = "第一章",
            chaptersSize = 1,
            sameTitleRemoved = false,
            isVip = false,
            isPay = false,
            effectiveReplaceRules = null
        ).apply {
            @Suppress("UNCHECKED_CAST")
            (pages as MutableList<TextPage>).add(page)
            isCompleted = true
        }
    }
}
