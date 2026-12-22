package io.legado.app.help.book

/** Shared chapter number extraction for TOC health analysis and change-source ranking. */
internal object ChapterNumberParser {
    private val arabicChapterRegex = Regex("""第\s*(\d{1,6})\s*[章回节話话]""")
    private val leadingNumberRegex = Regex("""^(\d{1,5})[\s.、:：-]+""")
    private val chineseChapterRegex = Regex("""第\s*([零〇一二两三四五六七八九十百千万]+)\s*[章回节話话]""")

    private val chineseDigits = mapOf(
        '零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2,
        '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7,
        '八' to 8, '九' to 9
    )

    fun extract(title: String): Int? {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return null
        arabicChapterRegex.find(trimmed)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        leadingNumberRegex.find(trimmed)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        chineseChapterRegex.find(trimmed)?.groupValues?.get(1)?.let { return parseChineseNumber(it) }
        return null
    }

    private fun parseChineseNumber(text: String): Int? {
        if (text.isEmpty()) return null
        if (text.all { it in chineseDigits }) {
            return text.fold(0) { acc, ch -> acc * 10 + (chineseDigits[ch] ?: 0) }
        }
        var total = 0
        var section = 0
        var number = 0
        for (ch in text) {
            val d = chineseDigits[ch]
            if (d != null) {
                number = d
                continue
            }
            when (ch) {
                '十' -> {
                    section += (if (number == 0) 1 else number) * 10
                    number = 0
                }
                '百' -> {
                    section += (if (number == 0) 1 else number) * 100
                    number = 0
                }
                '千' -> {
                    section += (if (number == 0) 1 else number) * 1000
                    number = 0
                }
                '万' -> {
                    section = (section + number).let { if (it == 0) 1 else it }
                    total += section * 10000
                    section = 0
                    number = 0
                }
                else -> return null
            }
        }
        return total + section + number
    }
}
