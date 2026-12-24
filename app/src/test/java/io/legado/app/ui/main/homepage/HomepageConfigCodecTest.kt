package io.legado.app.ui.main.homepage

import io.legado.app.data.entities.HomepageCustomSet
import io.legado.app.data.entities.HomepageModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomepageConfigCodecTest {

    @Test
    fun decodeRejectsBlankAndUnsupportedVersionAndMissingArrays() {
        assertTrue(HomepageConfigCodec.decode("   ").isFailure)
        assertTrue(HomepageConfigCodec.decode("""{"version":99,"customSets":[],"modules":[]}""").isFailure)
        assertTrue(HomepageConfigCodec.decode("""{"version":1,"customSets":[]}""").isFailure)
        assertTrue(HomepageConfigCodec.decode("""{"version":1,"modules":[]}""").isFailure)
        assertTrue(HomepageConfigCodec.decode("""[]""").isFailure)
    }

    @Test
    fun encodeAndDecodeRoundTripsAndFiltersBlankIds() {
        val snapshot = HomepageConfigSnapshot(
            version = HomepageConfigCodec.CURRENT_VERSION,
            layoutMode = 1,
            preloadMode = 1,
            customSets = listOf(
                HomepageCustomSet(id = "set_1", name = "精选"),
                HomepageCustomSet(id = "  ", name = "无效")
            ),
            modules = listOf(
                HomepageModule(
                    id = "mod_1",
                    sourceUrl = "book-a",
                    moduleKey = "rank",
                    type = "list",
                    title = "榜单"
                ),
                HomepageModule(
                    id = "mod_bad",
                    sourceUrl = "",
                    moduleKey = "k",
                    type = "list",
                    title = "无源"
                )
            )
        )
        val decoded = HomepageConfigCodec.decode(HomepageConfigCodec.encode(snapshot)).getOrThrow()
        assertEquals(1, decoded.layoutMode)
        assertEquals(1, decoded.preloadMode)
        assertEquals(listOf("set_1"), decoded.customSets.map { it.id })
        assertEquals(listOf("mod_1"), decoded.modules.map { it.id })
    }

    @Test
    fun filterByAvailableSourcesMatchesBookAndRssAndCountsSkipped() {
        val snapshot = HomepageConfigSnapshot(
            modules = listOf(
                HomepageModule(id = "m1", sourceUrl = "book-a", moduleKey = "k1", type = "list", title = "A"),
                HomepageModule(id = "m2", sourceUrl = "rss-b", moduleKey = "k2", type = "list", title = "B"),
                HomepageModule(id = "m3", sourceUrl = "missing-c", moduleKey = "k3", type = "list", title = "C")
            )
        )
        val (valid, skipped) = HomepageConfigCodec.filterByAvailableSources(
            snapshot = snapshot,
            bookSourceUrls = setOf("book-a"),
            rssSourceUrls = setOf("rss-b")
        )
        assertEquals(listOf("m1", "m2"), valid.map { it.id })
        assertEquals(1, skipped)
    }
}
