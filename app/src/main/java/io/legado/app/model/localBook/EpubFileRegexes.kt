package io.legado.app.model.localBook

/**
 * Precompiled regexes and bounded LRU cache for [EpubFile].
 * Extracted to keep `EpubFile.kt` within `file_size_baseline.json`.
 */
internal object EpubFileRegexes {

    private const val MAX_DYNAMIC_CACHE = 128

    val INVALID_FILE_NAME_REGEX = Regex("[\\\\/:*?\"<>|]")
    val AUTHOR_EDGE_COMMA_REGEX = Regex("^, |, $")
    val WHITESPACE_REGEX = Regex("\\s+")
    val CHAPTER_RANGE_REGEX = Regex("chapter\\s*\\d+\\s*-\\s*\\d+")
    val SECTION_NUM_REGEX = Regex("section\\d+")
    val QYNMN_NUM_REGEX = Regex("qynmn\\d+")
    val CHAPTER_NUM_OPT_REGEX = Regex("chapter\\d*")
    val QYNMN_NUM_IGNORE_CASE_REGEX = Regex("qynmn\\d+", RegexOption.IGNORE_CASE)
    val SECTION_NUM_IGNORE_CASE_REGEX = Regex("section\\d+", RegexOption.IGNORE_CASE)
    val CHAPTER_NUM_OPT_IGNORE_CASE_REGEX = Regex("chapter\\d*", RegexOption.IGNORE_CASE)

    private val labelLineCache = object : LinkedHashMap<String, Regex>(MAX_DYNAMIC_CACHE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Regex>?): Boolean =
            size > MAX_DYNAMIC_CACHE
    }

    fun labelLineRegex(label: String): Regex = synchronized(labelLineCache) {
        labelLineCache[label] ?: Regex("^\\s*${Regex.escape(label)}\\s*[：:]\\s*(.*)$").also {
            labelLineCache[label] = it
        }
    }
}
