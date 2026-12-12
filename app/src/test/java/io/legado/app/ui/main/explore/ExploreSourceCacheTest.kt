package io.legado.app.ui.main.explore

import android.app.Application
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.data.entities.rule.FlexChildStyle
import io.legado.app.help.source.getExploreKindsKey
import io.legado.app.help.source.getExploreKindsVersion
import io.legado.app.help.source.invalidateExploreKinds
import io.legado.app.ui.login.SourceLoginJsExtensions
import io.legado.app.utils.InfoMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ExploreSourceCacheTest {

    @Before
    fun setUpAppCtx() {
        // getExploreKindsKey 走 CacheManager，依赖 splitties appCtx
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun inFlightKindsIdentityChangesWhenSourceOrInvalidationChanges() {
        val oldIdentity = exploreKindsInFlightKey("https://source.test", 100L, 4L)
        assertEquals(oldIdentity, exploreKindsInFlightKey("https://source.test", 100L, 4L))
        assertFalse(oldIdentity == exploreKindsInFlightKey("https://source.test", 101L, 4L))
        assertFalse(oldIdentity == exploreKindsInFlightKey("https://source.test", 100L, 5L))
    }

    @Test
    fun sourceCacheEvictsOldEntriesWhenMoreThanItsBoundAreInserted() {
        val cache = ExploreKindsCache()
        val field = ExploreKindsCache::class.java.getDeclaredField("sourceCache").apply {
            isAccessible = true
        }
        val lru = field.get(cache)
        val put = lru.javaClass.getMethod("put", Any::class.java, Any::class.java)
        val get = lru.javaClass.getMethod("get", Any::class.java)

        repeat(128) { index ->
            put.invoke(lru, "source-$index", BookSource(bookSourceUrl = "source-$index"))
        }

        assertNull(get.invoke(lru, "source-0"))
    }

    @Test
    fun invalidateExploreKindsBumpsVersionForSource() {
        val url = "https://aggregate.example/site-switch-version"
        val before = getExploreKindsVersion(url)

        invalidateExploreKinds(url)

        assertEquals(before + 1L, getExploreKindsVersion(url))
    }

    @Test
    fun evictIfStaleEvictsKindsWhenExploreKindsVersionChangesEvenWithSameLastUpdateTime() {
        val cache = ExploreKindsCache()
        val url = "https://aggregate.example/site-switch-evict"
        val source = BookSource(bookSourceUrl = url, lastUpdateTime = 123456L)

        seedKindsCache(cache, url, source, listOf(ExploreKind("旧站点标签", "https://old.example")))

        // 版本未变化时不应淘汰
        cache.evictIfStale(url, 123456L)
        assertNotNull(cache.getCached(url))
        assertFalse(cache.isStale(url))

        // 源内切换站点触发失效后，即使 lastUpdateTime 未变也必须淘汰缓存
        invalidateExploreKinds(url)
        assertTrue(cache.isStale(url))
        cache.evictIfStale(url, 123456L)
        assertNull(cache.getCached(url))
    }

    @Test
    fun packExploreKindRowsHandlesWrapBeforeBasisOverflowFullRowAndMixedFlow() {
        val fullRow = ExploreKind(
            title = "独占行",
            style = FlexChildStyle(layout_flexBasisPercent = 1.0f)
        )
        val half1 = ExploreKind(
            title = "半行1",
            style = FlexChildStyle(layout_flexBasisPercent = 0.5f)
        )
        val half2 = ExploreKind(
            title = "半行2",
            style = FlexChildStyle(layout_flexBasisPercent = 0.5f)
        )
        val half3 = ExploreKind(
            title = "半行3",
            style = FlexChildStyle(layout_flexBasisPercent = 0.5f)
        )
        val wrapped = ExploreKind(
            title = "强制换行",
            style = FlexChildStyle(layout_flexBasisPercent = 0.3f, layout_wrapBefore = true)
        )
        val plain1 = ExploreKind(title = "自然1")
        val plain2 = ExploreKind(title = "自然2")

        val rows = packExploreKindRows(listOf(fullRow, half1, half2, half3, wrapped, plain1, plain2))

        assertEquals(5, rows.size)
        assertEquals(listOf("独占行"), rows[0].items.map { it.title })
        assertTrue(rows[0].weighted)
        assertEquals(listOf("半行1", "半行2"), rows[1].items.map { it.title })
        assertTrue(rows[1].weighted)
        assertEquals(listOf("半行3"), rows[2].items.map { it.title })
        assertTrue(rows[2].weighted)
        assertEquals(listOf("强制换行"), rows[3].items.map { it.title })
        assertTrue(rows[3].weighted)
        assertEquals(listOf("自然1", "自然2"), rows[4].items.map { it.title })
        assertFalse(rows[4].weighted)
    }

    @Test
    fun jsRefreshExploreInvalidatesKindsVersionAndTriggersCallback() {
        val url = "https://aggregate.example/js-refresh-explore"
        val source = BookSource(bookSourceUrl = url)
        val before = getExploreKindsVersion(url)
        var reUiCalled = 0
        val callback = object : SourceLoginJsExtensions.Callback {
            override fun upUiData(data: Map<String, Any?>?) = Unit
            override fun reUiView(deltaUp: Boolean) {
                reUiCalled += 1
            }
        }
        val extensions = SourceLoginJsExtensions(
            activity = null,
            source = source,
            callback = callback
        )

        extensions.refreshExplore()

        assertEquals(before + 1L, getExploreKindsVersion(url))
        assertEquals(1, reUiCalled)
    }

    @Test
    fun jsReLoginViewInvalidatesKindsVersionAndTriggersCallback() {
        val url = "https://aggregate.example/js-relogin-view"
        val source = BookSource(bookSourceUrl = url)
        val before = getExploreKindsVersion(url)
        var reUiCalled = 0
        val callback = object : SourceLoginJsExtensions.Callback {
            override fun upUiData(data: Map<String, Any?>?) = Unit
            override fun reUiView(deltaUp: Boolean) {
                reUiCalled += 1
            }
        }
        val extensions = SourceLoginJsExtensions(
            activity = null,
            source = source,
            callback = callback
        )

        extensions.reLoginView()

        assertEquals(before + 1L, getExploreKindsVersion(url))
        assertEquals(1, reUiCalled)
    }

    @Test
    fun normalizeExploreActionScriptStripsSupportedWrappers() {
        assertEquals("java.refreshExplore()", normalizeExploreActionScript("@js: java.refreshExplore()"))
        assertEquals("java.refreshExplore()", normalizeExploreActionScript("<js>java.refreshExplore()</js>"))
        assertEquals("java.refreshExplore()", normalizeExploreActionScript("{{java.refreshExplore()}}"))
        assertEquals("java.refreshExplore()", normalizeExploreActionScript("{\\{java.refreshExplore()}}"))
        assertEquals("java.toast('ok')", normalizeExploreActionScript("{java.toast('ok')}"))
        assertEquals("infoMap['平台'] = 'B'", normalizeExploreActionScript("infoMap['平台'] = 'B'"))
    }

    @Test
    fun exploreKindsKeyChangesWhenInfoMapChanges() {
        val url = "https://aggregate.example/infomap-key"
        val source = BookSource(bookSourceUrl = url)
        val infoMap = InfoMap(url)
        ExploreInfoMapStore.exploreInfoMapList.put(url, infoMap)
        try {
            infoMap["平台"] = "A"
            val keyA = source.getExploreKindsKey()
            infoMap["平台"] = "B"
            val keyB = source.getExploreKindsKey()
            assertFalse(keyA == keyB)
        } finally {
            ExploreInfoMapStore.exploreInfoMapList.remove(url)
        }
    }

    @Test
    fun evalJsCanReadAndSaveBoundInfoMap() {
        val url = "https://aggregate.example/infomap-rhino"
        val source = BookSource(bookSourceUrl = url)
        val infoMap = InfoMap(url).apply {
            put("平台", "起点")
        }

        val value = source.evalJS("infoMap.save(); infoMap['平台']") {
            put("infoMap", infoMap)
        }

        assertEquals("起点", value)
        assertTrue(infoMap.needSave)
    }

    private fun seedKindsCache(
        cache: ExploreKindsCache,
        url: String,
        source: BookSource,
        kinds: List<ExploreKind>,
    ) {
        val sourceCache = ExploreKindsCache::class.java.getDeclaredField("sourceCache")
            .apply { isAccessible = true }.get(cache)
        val sourceKinds = ExploreKindsCache::class.java.getDeclaredField("sourceKinds")
            .apply { isAccessible = true }.get(cache)
        @Suppress("UNCHECKED_CAST")
        val sourceKindsVersions = ExploreKindsCache::class.java.getDeclaredField("sourceKindsVersions")
            .apply { isAccessible = true }.get(cache) as MutableMap<String, Long>

        sourceCache.javaClass.getMethod("put", Any::class.java, Any::class.java)
            .invoke(sourceCache, url, source)
        sourceKinds.javaClass.getMethod("put", Any::class.java, Any::class.java)
            .invoke(sourceKinds, url, kinds)
        sourceKindsVersions[url] = getExploreKindsVersion(url)
    }
}
