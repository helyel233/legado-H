package io.legado.app.ui.book.read

import io.legado.app.data.entities.BookIllustration
import io.legado.app.help.illustration.IllustrationAnchor
import io.legado.app.help.review.SyntheticParaContent
import io.legado.app.help.review.SyntheticReviewEntry
import io.legado.app.ui.book.read.page.entities.ReviewButton
import io.legado.app.ui.book.read.page.entities.TextChapter

internal data class SelectedParagraphForImage(
    val contentIndex: Int,
    val text: String
)

internal data class SelectedReviewEntry(
    val button: ReviewButton,
    val syntheticPara: SyntheticParaContent?,
    /** 段评实际走的是哪一段（跨段选区取首段） */
    val paraNum: Int,
    /** 选区是否跨了多段：跨段时菜单里要标出看的是哪一段 */
    val spansParagraphs: Boolean
)

internal enum class SelectionImagePromptError {
    EPUB_UNSUPPORTED,
    MISSING_PROVIDER,
    NO_SELECTION
}

internal sealed interface SelectionImageRequest {
    data class Ready(
        val prompt: String,
        val paragraphIndex: Int,
        val paragraphText: String
    ) : SelectionImageRequest

    data class Rejected(val error: SelectionImagePromptError) : SelectionImageRequest
}

internal object ReadBookSelectionAuxPolicy {

    /**
     * 段评菜单只对应选区起始段落；跨段选区沿用“取第一段”语义。
     * 优先用书源注入的评论泡（含零评论收纳泡）；完全没有泡的段落由
     * [SyntheticReviewEntry.resolve] 借同章锚点泡合成入口，走同一条 click 链路。
     */
    fun resolveReviewEntry(
        chapter: TextChapter,
        startParaNum: Int,
        endParaNum: Int,
        hasReviewAction: (ReviewButton) -> Boolean
    ): SelectedReviewEntry? {
        if (startParaNum <= 0 || endParaNum <= 0) return null
        val targetNum = minOf(startParaNum, endParaNum)
        val spansParagraphs = startParaNum != endParaNum
        chapter.paragraphs
            .getOrNull(targetNum - 1)
            ?.hiddenReviewButtons
            ?.firstOrNull(hasReviewAction)
            ?.let { button ->
                // 收纳泡自带原始 src（快照即本段），同样回填段落原文，
                // 修复零评论段发评时页面用评论内容充当 para_content 的错文
                val syntheticPara = SyntheticReviewEntry.parsePara(button.click)?.let { para ->
                    SyntheticReviewEntry.paragraphContent(chapter, targetNum)?.let { content ->
                        SyntheticParaContent(para, content)
                    }
                }
                return SelectedReviewEntry(button, syntheticPara, targetNum, spansParagraphs)
            }
        val synthesized = SyntheticReviewEntry.resolve(chapter, targetNum) ?: return null
        return SelectedReviewEntry(
            synthesized.button,
            SyntheticParaContent(
                synthesized.para,
                synthesized.paraContent,
                snapshotFallbackAllowed = false
            ),
            targetNum,
            spansParagraphs
        )
    }

    fun resolveIllustrationAnchor(
        chapter: TextChapter,
        startParaNum: Int,
        endParaNum: Int
    ): IllustrationAnchor? {
        if (startParaNum <= 0 || endParaNum <= 0) return null
        val chapterParagraphs = chapter.paragraphs
        val lastParaNum = chapterParagraphs.lastOrNull()?.num ?: return null
        val frontNum = minOf(startParaNum, endParaNum)
        if (frontNum == lastParaNum) {
            // 第一段已是章末：插入该章末尾
            val paragraph = chapterParagraphs.getOrNull(frontNum - 1) ?: return null
            return IllustrationAnchor(
                anchorType = BookIllustration.ANCHOR_CHAPTER_END,
                anchorPos = -1,
                frontParagraph = paragraph.text,
                backParagraph = ""
            )
        }
        val frontParagraph = chapterParagraphs.getOrNull(frontNum - 1) ?: return null
        val backParagraph = chapterParagraphs.getOrNull(frontNum) ?: return null
        val anchorPos = frontParagraph.lastLine.chapterPosition +
            frontParagraph.lastLine.charSize +
            if (frontParagraph.isParagraphEnd) 1 else 0
        return IllustrationAnchor(
            anchorType = BookIllustration.ANCHOR_BETWEEN_PARAGRAPHS,
            anchorPos = anchorPos,
            frontParagraph = frontParagraph.text,
            backParagraph = backParagraph.text
        )
    }

    fun resolveSelectedParagraphForImage(
        chapter: TextChapter,
        paragraphNum: Int,
        isTitleLine: Boolean
    ): SelectedParagraphForImage? {
        if (paragraphNum <= 0 || isTitleLine) return null
        val paragraphs = chapter.getParagraphs(pageSplit = false)
        val paragraph = paragraphs.firstOrNull { it.realNum == paragraphNum }
            ?: return null
        if (paragraph.firstLine.isTitle) return null
        val contentIndex = paragraph.sourceIndex.takeIf { it >= 0 } ?: return null
        return SelectedParagraphForImage(
            contentIndex = contentIndex,
            text = paragraph.text
        )
    }

    fun resolveImageGenerationRequest(
        epubCoreActive: Boolean,
        hasImageProvider: Boolean,
        paragraph: SelectedParagraphForImage?,
        selectedText: String
    ): SelectionImageRequest {
        if (epubCoreActive) {
            return SelectionImageRequest.Rejected(SelectionImagePromptError.EPUB_UNSUPPORTED)
        }
        if (!hasImageProvider) {
            return SelectionImageRequest.Rejected(SelectionImagePromptError.MISSING_PROVIDER)
        }
        if (paragraph == null) {
            return SelectionImageRequest.Rejected(SelectionImagePromptError.NO_SELECTION)
        }
        val prompt = selectedText.trim().ifBlank { paragraph.text.trim() }
        if (prompt.isBlank()) {
            return SelectionImageRequest.Rejected(SelectionImagePromptError.NO_SELECTION)
        }
        return SelectionImageRequest.Ready(
            prompt = prompt,
            paragraphIndex = paragraph.contentIndex,
            paragraphText = paragraph.text
        )
    }
}
