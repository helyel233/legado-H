package io.legado.app.help.review

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewSnapshotRefreshPolicyTest {

    @Test
    fun refusesToReplaceFullSnapshotWithFewerCardsOrMissingReplies() {
        val existing = """
            <div class="comment-card" data-comment-id="1">
              first <div class="reply-item">reply</div>
            </div>
            <div class="comment-card" data-comment-id="2">second</div>
        """.trimIndent()

        assertFalse(
            ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                existingHtml = existing,
                refreshedCardCount = 1,
                refreshedReplyItemCount = 1,
                cacheReplies = true,
            )
        )
        assertFalse(
            ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                existingHtml = existing,
                refreshedCardCount = 2,
                refreshedReplyItemCount = 0,
                cacheReplies = true,
            )
        )
        assertTrue(
            ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                existingHtml = existing,
                refreshedCardCount = 2,
                refreshedReplyItemCount = 0,
                cacheReplies = false,
            )
        )
        assertFalse(
            ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                existingHtml = existing,
                refreshedCardCount = 0,
            )
        )
    }

    @Test
    fun countsCardsAndReplies() {
        val initial = """
            <div class="comment-card" data-comment-id="1">
              first <time>2分钟前</time><div class="reply-item">reply</div>
            </div>
        """.trimIndent()

        assertEquals(1 to 1, ReviewSnapshotRefreshPolicy.countCardsAndReplies(initial))
    }

    @Test
    fun sanitizesExecutableAndExternalResourcesAndPreservesStyleMarker() {
        val doc = Jsoup.parse("<html><head></head><body></body></html>")
        doc.head().appendElement("script").text("void 0;")
        doc.head().appendElement("link").attr("rel", "stylesheet").attr("href", "/static/app.css")
        doc.head().appendElement("style")
            .text(".card{background:url(/image.png)}.ico{background:url(data:image/svg+xml,a)}")
        doc.body().appendElement("div").addClass("comment-card").attr("data-comment-id", "1")
            .appendElement("div").addClass("reply-section").text("reply")
        val rawHtml = doc.outerHtml()

        val cleaned = ReviewSnapshotRefreshPolicy.sanitizeForSnapshot(
            html = rawHtml,
            baseUrl = "https://reader.local/book/1/review",
            cacheReplies = true,
            styleMarker = "legado-review-style:0123456789ab",
        )
        val parsed = Jsoup.parse(cleaned)
        assertTrue(parsed.select("script, link").isEmpty())
        val styleCss = parsed.select("style").first()?.data().orEmpty()
        assertTrue(styleCss.contains("background:none"))
        assertTrue(styleCss.contains("url(data:image/svg+xml,a)"))
        assertTrue(cleaned.contains("legado-review-style:0123456789ab"))
        assertEquals(1, parsed.select(".reply-section").size)

        val withoutReplies = ReviewSnapshotRefreshPolicy.sanitizeForSnapshot(
            html = rawHtml,
            baseUrl = "https://reader.local/book/1/review",
            cacheReplies = false,
        )
        assertTrue(Jsoup.parse(withoutReplies).select(".reply-section").isEmpty())
    }

    @Test
    fun sanitizeKeepsStyleCssLiteralAmpersandsAndAngleBrackets() {
        // <style> 是 raw text 元素：里面的 & 若被 HTML 转义成 &amp;，浏览器不会还原，CSS 就坏了
        val html = """<html><head><style>.a > .b { content: "&"; color: red }</style></head>""" +
            """<body><div class="comment-card" data-comment-id="1"></div></body></html>"""
        val cleaned = ReviewSnapshotRefreshPolicy.sanitizeForSnapshot(html, "https://example.com/x")
        assertTrue(cleaned.contains(".a > .b"))
        assertTrue(cleaned.contains("content: \"&\""))
        assertFalse(cleaned.contains("&amp;"))
    }

    @Test
    fun injectsCssContainingDollarSelectorsAndBackslashesLiterally() {
        val html = "<html><head><!--legado-review-style:0123456789ab--></head><body></body></html>"
        val css = """a[href$=".pdf"]::before{content:"\2022";} /* </STYLE> */"""

        val injected = ReviewSnapshotStore.injectStyleCss(html, css)
        assertTrue(injected.contains("""<style>a[href$=".pdf"]::before{content:"\2022";} /* <\/style> */</style>"""))
        assertFalse(injected.contains("legado-review-style:"))

        val removed = ReviewSnapshotStore.injectStyleCss(html, null)
        assertEquals("<html><head></head><body></body></html>", removed)
    }

    @Test
    fun cleanSharedCssStripsExternalUrlsButKeepsDataUri() {
        val raw = "@import url(\"https://example.com/a.css\");" +
            "@font-face { font-family: 'F'; src: url(https://example.com/f.woff2); }" +
            ".icon { background: url(data:image/svg+xml,icon); }" +
            ".bg { background-image: url(\"https://example.com/bg.png\"); }"

        val cleaned = cleanSharedCss(raw)

        assertFalse(cleaned.contains("@import"))
        assertFalse(cleaned.contains("@font-face"))
        assertFalse(cleaned.contains("bg.png"))
        assertTrue(cleaned.contains("url(data:image/svg+xml,icon)"))
        assertTrue(cleaned.contains("background-image: none;"))
    }

    @Test
    fun isLegacyEngineFlagsOnlyBlankAndWeb() {
        assertTrue(ReviewSnapshotStore.isLegacyEngine(null))
        assertTrue(ReviewSnapshotStore.isLegacyEngine(""))
        assertTrue(ReviewSnapshotStore.isLegacyEngine("web"))
        assertFalse(ReviewSnapshotStore.isLegacyEngine(ReviewSnapshotStore.ENGINE_WEB_V3))
        assertFalse(ReviewSnapshotStore.isLegacyEngine("data"))
    }
}
