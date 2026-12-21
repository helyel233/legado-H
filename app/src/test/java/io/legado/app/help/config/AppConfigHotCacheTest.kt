package io.legado.app.help.config

import io.legado.app.constant.PreferKey
import io.legado.app.ui.main.ai.AiModelConfig
import io.legado.app.ui.main.ai.AiProviderConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * [AppConfigHotCache] 的失效规则：改键才失效、空 key 全清、加载中途被改不写回。
 */
class AppConfigHotCacheTest {

    @Before
    fun setUp() {
        AppConfigHotCache.clearAll()
    }

    @Test
    fun `scalar is cached until its pref key changes`() {
        var loads = 0
        val loader = { loads++; 12 }
        assertEquals(12, AppConfigHotCache.getBookshelfMargin(loader))
        assertEquals(12, AppConfigHotCache.getBookshelfMargin(loader))
        assertEquals(1, loads)

        AppConfigHotCache.onPrefChanged(PreferKey.bookshelfMargin)
        assertEquals(12, AppConfigHotCache.getBookshelfMargin(loader))
        assertEquals(2, loads)
    }

    @Test
    fun `unrelated key leaves the cache intact`() {
        var loads = 0
        AppConfigHotCache.getBookshelfMargin { loads++; 1 }
        AppConfigHotCache.onPrefChanged("not_a_hot_key")
        AppConfigHotCache.getBookshelfMargin { loads++; 1 }
        assertEquals(1, loads)
    }

    @Test
    fun `null key clears every cached scalar`() {
        AppConfigHotCache.setBookshelfMargin(3)
        AppConfigHotCache.setSearchGroup("g")
        AppConfigHotCache.onPrefChanged(null)
        var loads = 0
        AppConfigHotCache.getBookshelfMargin { loads++; 5 }
        AppConfigHotCache.getSearchGroup { loads++; "h" }
        assertEquals(2, loads)
    }

    @Test
    fun `value changed while loading is not cached`() {
        var loads = 0
        val first = AppConfigHotCache.getBookshelfMargin {
            loads++
            AppConfigHotCache.setBookshelfMargin(7)
            11
        }
        assertEquals(11, first)
        assertEquals(7, AppConfigHotCache.getBookshelfMargin { loads++; 99 })
        assertEquals(1, loads)
    }

    @Test
    fun `ai list cache is immutable and replaced on write`() {
        val written = AppConfigHotCache.putAiProviders(listOf())
        try {
            (written as MutableList<AiProviderConfig>).clear()
            fail("cache list must be immutable")
        } catch (_: UnsupportedOperationException) {
        }
        assertSame(written, AppConfigHotCache.getOrLoadAiProviders { fail("must hit cache"); emptyList() })
    }

    @Test
    fun `model cache is keyed by the valid provider ids`() {
        var loads = 0
        val loader = { loads++; emptyList<AiModelConfig>() }
        val first = AppConfigHotCache.getOrLoadAiModels(setOf("p1"), loader)
        assertSame(first, AppConfigHotCache.getOrLoadAiModels(setOf("p1"), loader))
        assertEquals(1, loads)
        AppConfigHotCache.getOrLoadAiModels(setOf("p2"), loader)
        assertEquals(2, loads)
        AppConfigHotCache.invalidateAiModels()
        AppConfigHotCache.getOrLoadAiModels(setOf("p2"), loader)
        assertEquals(3, loads)
    }
}
