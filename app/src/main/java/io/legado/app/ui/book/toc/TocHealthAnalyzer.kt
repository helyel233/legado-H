package io.legado.app.ui.book.toc

import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.ChapterNumberParser

enum class TocIssueType {
    MISSING_GAP,
    DUPLICATE_TITLE,
    SHORT_CACHED
}

data class TocIssue(
    val chapterIndex: Int,
    val type: TocIssueType,
    val detail: String
)

object TocHealthAnalyzer {
    const val DEFAULT_SHORT_BYTES = 600L

    private val volumeRegex = Regex("""^(第[零〇一二两三四五六七八九十百千万0-9]+卷|卷[零〇一二两三四五六七八九十百千万0-9]+)""")
    private val nonNumberedKeywords = listOf(
        "序章", "楔子", "番外", "后记", "感言", "请假", "尾声", "前言", "引子", "上架", "正文卷"
    )

    fun parseChapterNumber(title: String): Int? {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return null
        if (volumeRegex.containsMatchIn(trimmed)) return null
        if (nonNumberedKeywords.any { trimmed.contains(it) }) return null
        return ChapterNumberParser.extract(trimmed)
    }

    fun analyze(
        chapters: List<BookChapter>,
        cachedByteSizes: Map<Int, Long>,
        shortByteThreshold: Long = DEFAULT_SHORT_BYTES
    ): List<TocIssue> {
        if (chapters.isEmpty()) return emptyList()
        val issues = mutableListOf<TocIssue>()
        var prevNum: Int? = null
        var prevTitle: String? = null
        for (chapter in chapters) {
            if (chapter.isVolume) continue
            val currTitle = chapter.title.trim()
            val currNum = parseChapterNumber(currTitle)
            if (prevNum != null && currNum != null && currNum > prevNum + 1) {
                val detail = if (currNum - prevNum == 2) {
                    "缺少第${prevNum + 1}章"
                } else {
                    "缺少第${prevNum + 1}-${currNum - 1}章"
                }
                issues.add(TocIssue(chapter.index, TocIssueType.MISSING_GAP, detail))
            }
            if (currTitle.isNotEmpty() && currTitle == prevTitle) {
                issues.add(TocIssue(chapter.index, TocIssueType.DUPLICATE_TITLE, currTitle))
            }
            val cachedBytes = cachedByteSizes[chapter.index]
            if (cachedBytes != null && cachedBytes < shortByteThreshold) {
                issues.add(TocIssue(chapter.index, TocIssueType.SHORT_CACHED, "${cachedBytes}B"))
            }
            if (currNum != null) prevNum = currNum
            prevTitle = currTitle
        }
        return issues
    }
}
