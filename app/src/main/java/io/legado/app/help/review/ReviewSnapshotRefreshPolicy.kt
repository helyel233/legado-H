package io.legado.app.help.review

import org.jsoup.Jsoup

/** 评论后台续载的覆盖保护与快照清洗策略。 */
internal object ReviewSnapshotRefreshPolicy {
    private val FONT_FACE_REGEX = Regex("""@font-face\s*\{[^}]*\}""", RegexOption.IGNORE_CASE)
    private val CSS_IMPORT_REGEX = Regex(
        """@import\s+(?:url\s*\([^)]*\)|["'][^"']*["'])[^;]*;?""",
        RegexOption.IGNORE_CASE,
    )
    private val CSS_URL_REGEX = Regex("""url\s*\([^)]*\)""", RegexOption.IGNORE_CASE)
    private val NON_RESOLVABLE_IMG_SRC_REGEX =
        Regex("""^(?:data:|javascript:|about:|#)""", RegexOption.IGNORE_CASE)
    private const val COMMENT_CARD_SELECTOR = "[data-comment-id], .comment-card"
    private const val REPLY_ITEM_SELECTOR = ".reply-item"

    /** 一次解析同时取出卡片数与回复项数：刷新路径两处都要用，避免同一 HTML parse 两遍。 */
    internal fun countCardsAndReplies(html: String): Pair<Int, Int> {
        val doc = Jsoup.parse(html)
        return doc.select(COMMENT_CARD_SELECTOR).size to doc.select(REPLY_ITEM_SELECTOR).size
    }

    /**
     * 判定后台刷新页是否允许自动切换/覆盖已有快照：
     * - 新页评论卡片数必须 > 0 且不少于旧快照（防止首屏未展开页面截断已抓齐的多页快照）；
     * - 当 [cacheReplies] 为 true 且旧快照含 `.reply-item` 时，若新页不含任何 `.reply-item` 则拒绝覆写，
     *   防止未展开回复层的页面冲掉已展开回复。
     */
    internal fun shouldOverwriteSnapshot(
        existingHtml: String?,
        refreshedCardCount: Int,
        refreshedReplyItemCount: Int = 0,
        cacheReplies: Boolean = false,
    ): Boolean {
        if (refreshedCardCount <= 0) return false
        val existingDoc = existingHtml?.takeIf { it.isNotBlank() }?.let(Jsoup::parse) ?: return true
        val existingCardCount = existingDoc.select(COMMENT_CARD_SELECTOR).size
        if (refreshedCardCount < existingCardCount) return false
        if (cacheReplies) {
            val existingReplyCount = existingDoc.select(REPLY_ITEM_SELECTOR).size
            if (existingReplyCount > 0 && refreshedReplyItemCount == 0) return false
        }
        return true
    }

    /**
     * 清洗后台刷新得到的原始页面 HTML 以便安全回写离线快照库。
     * 清洗规则以 `ReviewSnapshotCapture.buildCleanDomJs` 为准绳：
     * 剥离 script/noscript/iframe、外链样式与字体 preload、@font-face/@import，
     * 可选移除回复层，并将相对 img[src]（排除 data:/javascript:/about:/#）解析为绝对 URL。
     */
    internal fun sanitizeForSnapshot(
        html: String,
        baseUrl: String,
        cacheReplies: Boolean = true,
        styleMarker: String? = null,
    ): String {
        if (html.isBlank()) return html
        val doc = Jsoup.parse(html, baseUrl)
        doc.select("script, noscript, iframe").remove()
        doc.select("link").forEach { link ->
            val rel = link.attr("rel").lowercase()
            val asAttr = link.attr("as").lowercase()
            if (rel.contains("stylesheet") ||
                (rel.contains("preload") && asAttr == "font")
            ) {
                link.remove()
            }
        }
        doc.select("style").forEach { style ->
            val css = style.data().ifBlank { style.html() }
            val cleaned = CSS_IMPORT_REGEX.replace(
                FONT_FACE_REGEX.replace(css, ""),
                ""
            )
            style.html(CSS_URL_REGEX.replace(cleaned, "none"))
        }
        if (!cacheReplies) {
            doc.select(".reply-section").remove()
        }
        doc.select("img[src]").forEach { img ->
            val rawSrc = img.attr("src").trim()
            if (rawSrc.isNotEmpty() && !NON_RESOLVABLE_IMG_SRC_REGEX.containsMatchIn(rawSrc)) {
                val abs = img.absUrl("src").trim()
                if (abs.isNotEmpty()) {
                    img.attr("src", abs)
                }
            }
        }
        if (!styleMarker.isNullOrBlank()) {
            doc.head()?.appendChild(org.jsoup.nodes.Comment(styleMarker.removePrefix("<!--").removeSuffix("-->")))
        }
        return doc.outerHtml()
    }
}
