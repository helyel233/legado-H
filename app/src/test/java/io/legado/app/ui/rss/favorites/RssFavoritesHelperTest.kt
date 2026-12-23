package io.legado.app.ui.rss.favorites

import io.legado.app.data.entities.RssStar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RssFavoritesHelperTest {

    @Test
    fun filterStarsMatchesAllTokensCaseInsensitively() {
        val stars = listOf(
            RssStar(
                origin = "blog-a",
                link = "blog-a/post-1",
                title = "Kotlin Coroutines Guide",
                group = "Tech"
            ),
            RssStar(
                origin = "news-b",
                link = "news-b/post-2",
                title = "Daily Digest",
                group = "News"
            )
        )
        val filtered = RssFavoritesHelper.filterStars(stars, "kotlin tech")
        assertEquals(1, filtered.size)
        assertEquals("blog-a/post-1", filtered[0].link)
    }

    @Test
    fun exportToMarkdownEscapesTitleBracketsAndLinkParensAndSpaces() {
        val star = RssStar(
            origin = "Wiki",
            link = "wiki/Foo (bar)",
            title = "Foo [draft]",
            group = "Ref",
            pubDate = "2026-12-23"
        )
        val md = RssFavoritesHelper.exportToMarkdown(listOf(star), "My Stars")
        assertTrue(md.startsWith("# My Stars\n"))
        assertTrue(md.contains("[Foo \\[draft\\]](wiki/Foo%20%28bar%29)"))
    }
}
