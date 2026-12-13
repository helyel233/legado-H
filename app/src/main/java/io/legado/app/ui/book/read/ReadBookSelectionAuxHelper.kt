package io.legado.app.ui.book.read

import io.legado.app.R
import io.legado.app.help.book.BookImgClick
import io.legado.app.help.illustration.IllustrationAnchor
import io.legado.app.help.review.SyntheticParaContent
import io.legado.app.ui.book.read.page.PageView
import io.legado.app.ui.book.read.page.entities.ReviewButton
import io.legado.app.ui.book.read.page.entities.TextChapter

internal class ReadBookSelectionAuxHelper(private val host: Host) {

    internal interface Host {
        val isEpubCoreActive: Boolean
        val selectedText: String
        val hasBook: Boolean
        val currentTextChapter: TextChapter?
        val curPage: PageView
        val hasImageProvider: Boolean
        fun showToast(resId: Int)
        fun showSelectionImageDialog(prompt: String, paragraphIndex: Int, paragraphText: String)
    }

    var selectedReviewButton: ReviewButton? = null
        private set
    var selectedSyntheticPara: SyntheticParaContent? = null
        private set

    /**
     * 跨段选区时段评实际会打开哪一段（首段）；单段选区为 null。
     * 菜单里据此显示「段评·第 N 段」，避免用户以为打开的是末段评论。
     */
    var selectedReviewCrossParaNum: Int? = null
        private set
    var illustrationAnchor: IllustrationAnchor? = null
        private set

    val supportsReview: Boolean
        get() = selectedReviewButton != null

    val supportsIllustration: Boolean
        get() = illustrationAnchor != null

    fun clearSelectionState(clearIllustration: Boolean = true) {
        selectedReviewButton = null
        selectedSyntheticPara = null
        selectedReviewCrossParaNum = null
        if (clearIllustration) {
            illustrationAnchor = null
        }
    }

    fun refreshForNativeSelection() {
        illustrationAnchor = computeIllustrationAnchor()
        val reviewEntry = findSelectedReviewEntry()
        selectedReviewButton = reviewEntry?.button
        selectedSyntheticPara = reviewEntry?.syntheticPara
        selectedReviewCrossParaNum = reviewEntry
            ?.takeIf { it.spansParagraphs }
            ?.paraNum
    }

    fun generateImageBySelection() {
        val paragraph = if (!host.isEpubCoreActive && host.hasImageProvider) {
            currentSelectedParagraphForImage()
        } else {
            null
        }
        when (
            val request = ReadBookSelectionAuxPolicy.resolveImageGenerationRequest(
                epubCoreActive = host.isEpubCoreActive,
                hasImageProvider = host.hasImageProvider,
                paragraph = paragraph,
                selectedText = host.selectedText
            )
        ) {
            is SelectionImageRequest.Rejected -> {
                val resId = when (request.error) {
                    SelectionImagePromptError.EPUB_UNSUPPORTED -> R.string.ai_image_insert_failed
                    SelectionImagePromptError.MISSING_PROVIDER -> R.string.ai_missing_config
                    SelectionImagePromptError.NO_SELECTION -> R.string.ai_image_no_selection
                }
                host.showToast(resId)
            }

            is SelectionImageRequest.Ready -> {
                host.showSelectionImageDialog(
                    prompt = request.prompt,
                    paragraphIndex = request.paragraphIndex,
                    paragraphText = request.paragraphText
                )
            }
        }
    }

    private fun findSelectedReviewEntry(): SelectedReviewEntry? {
        val chapter = host.currentTextChapter ?: return null
        val (startParaNum, endParaNum) = selectedParagraphRange() ?: return null
        return ReadBookSelectionAuxPolicy.resolveReviewEntry(
            chapter = chapter,
            startParaNum = startParaNum,
            endParaNum = endParaNum,
            hasReviewAction = { button -> BookImgClick.hasAction(button.src, button.click) }
        )
    }

    private fun computeIllustrationAnchor(): IllustrationAnchor? {
        if (!host.hasBook) return null
        val chapter = host.currentTextChapter ?: return null
        val (startParaNum, endParaNum) = selectedParagraphRange() ?: return null
        return ReadBookSelectionAuxPolicy.resolveIllustrationAnchor(
            chapter = chapter,
            startParaNum = startParaNum,
            endParaNum = endParaNum
        )
    }

    private fun selectedParagraphRange(): Pair<Int, Int>? {
        val pageView = host.curPage
        val startPos = pageView.selectStartPos
        val endPos = pageView.selectEndPos
        if (!startPos.isSelected() || !endPos.isSelected()) return null
        val startPage = pageView.relativePage(startPos.relativePagePos)
        val endPage = pageView.relativePage(endPos.relativePagePos)
        val startParaNum = startPage.getLine(startPos.lineIndex).paragraphNum
        val endParaNum = endPage.getLine(endPos.lineIndex).paragraphNum
        return startParaNum to endParaNum
    }

    private fun currentSelectedParagraphForImage(): SelectedParagraphForImage? {
        val textChapter = host.currentTextChapter ?: return null
        val selectStartPos = host.curPage.selectStartPos
        if (!selectStartPos.isSelected()) return null
        val page = host.curPage.selectedStartPage() ?: return null
        val line = page.getLine(selectStartPos.lineIndex)
        return ReadBookSelectionAuxPolicy.resolveSelectedParagraphForImage(
            chapter = textChapter,
            paragraphNum = line.paragraphNum,
            isTitleLine = line.isTitle
        )
    }
}
