package io.legado.app.help.source

import io.legado.app.data.entities.RssSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpmlCodecTest {

    @Test
    fun looksLikeOpmlDetectsBomAndCase() {
        assertTrue(OpmlCodec.looksLikeOpml("\uFEFF  <OPML version=\"2.0\"></OPML>"))
        assertFalse(OpmlCodec.looksLikeOpml("<html><body>not opml</body></html>"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsDoctype() {
        OpmlCodec.parse("<!DOCTYPE opml SYSTEM \"local.dtd\"><opml/>")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsEntity() {
        OpmlCodec.parse("<opml><!ENTITY x \"y\"></opml>")
    }

    @Test
    fun encodePreservesMultiGroupViaCategoryAndEscapesXml() {
        val sources = listOf(
            RssSource(
                sourceUrl = "local-feed-1.xml",
                sourceName = "Example & News",
                sourceGroup = "科技,周刊"
            ),
            RssSource(
                sourceUrl = "local-feed-2.xml",
                sourceName = "Single",
                sourceGroup = "阅读"
            ),
            RssSource(
                sourceUrl = "local-feed-3.xml",
                sourceName = "Ungrouped",
                sourceGroup = null
            )
        )
        // shortcut: plain JVM tests stub out XmlPullParserFactory; verify full parse() round-trip on device/Robolectric.
        val xml = OpmlCodec.encode(sources)
        assertTrue(xml.contains("<outline text=\"科技\" title=\"科技\">"))
        assertTrue(xml.contains("text=\"Example &amp; News\""))
        assertTrue(xml.contains("xmlUrl=\"local-feed-1.xml\" category=\"科技,周刊\""))
        assertTrue(xml.contains("<outline text=\"阅读\" title=\"阅读\">"))
        assertFalse(xml.contains("xmlUrl=\"local-feed-2.xml\" category="))
        assertEquals(1, Regex("xmlUrl=\"local-feed-3.xml\"").findAll(xml).count())
    }
}
