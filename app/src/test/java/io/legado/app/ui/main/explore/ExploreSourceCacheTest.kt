package io.legado.app.ui.main.explore

import android.app.Application
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.source.getExploreKindsKey
import io.legado.app.help.source.getExploreKindsVersion
import io.legado.app.help.source.invalidateExploreKinds
import io.legado.app.ui.login.SourceLoginJsExtensions
import io.legado.app.utils.InfoMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        val adapter = ExploreAdapter(RuntimeEnvironment.getApplication(), noOpCallBack())
        val field = ExploreAdapter::class.java.getDeclaredField("sourceCache").apply {
            isAccessible = true
        }
        val cache = field.get(adapter)
        val put = cache.javaClass.getMethod("put", Any::class.java, Any::class.java)
        val get = cache.javaClass.getMethod("get", Any::class.java)

        repeat(128) { index ->
            put.invoke(cache, "source-$index", BookSource(bookSourceUrl = "source-$index"))
        }

        assertNull(get.invoke(cache, "source-0"))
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
        val adapter = ExploreAdapter(RuntimeEnvironment.getApplication(), noOpCallBack())
        val url = "https://aggregate.example/site-switch-evict"
        val source = BookSource(bookSourceUrl = url, lastUpdateTime = 123456L)

        val sourceCache = ExploreAdapter::class.java.getDeclaredField("sourceCache")
            .apply { isAccessible = true }.get(adapter)
        val sourceKinds = ExploreAdapter::class.java.getDeclaredField("sourceKinds")
            .apply { isAccessible = true }.get(adapter)
        @Suppress("UNCHECKED_CAST")
        val sourceKindsVersions = ExploreAdapter::class.java.getDeclaredField("sourceKindsVersions")
            .apply { isAccessible = true }.get(adapter) as MutableMap<String, Long>

        sourceCache.javaClass.getMethod("put", Any::class.java, Any::class.java)
            .invoke(sourceCache, url, source)
        sourceKinds.javaClass.getMethod("put", Any::class.java, Any::class.java)
            .invoke(sourceKinds, url, listOf(ExploreKind("旧站点标签", "https://old.example")))
        sourceKindsVersions[url] = getExploreKindsVersion(url)

        val evictIfStale = ExploreAdapter::class.java.getDeclaredMethod(
            "evictIfStale",
            String::class.java,
            Long::class.javaPrimitiveType
        ).apply { isAccessible = true }

        // 版本未变化时不应淘汰
        evictIfStale.invoke(adapter, url, 123456L)
        assertNotNull(sourceKinds.javaClass.getMethod("get", Any::class.java).invoke(sourceKinds, url))

        // 源内切换站点触发失效后，即使 lastUpdateTime 未变也必须淘汰缓存
        invalidateExploreKinds(url)
        evictIfStale.invoke(adapter, url, 123456L)
        assertNull(sourceKinds.javaClass.getMethod("get", Any::class.java).invoke(sourceKinds, url))
    }

    @Test
    fun refreshExpandedIfStaleDetectsStaleExpandedSourceOnlyWhenVersionChanged() {
        val adapter = ExploreAdapter(RuntimeEnvironment.getApplication(), noOpCallBack())
        val url = "https://aggregate.example/site-switch-resume"
        val part = BookSourcePart(bookSourceUrl = url, bookSourceName = "聚合测试源", lastUpdateTime = 100L)
        adapter.setItems(listOf(part))

        ExploreAdapter::class.java.getDeclaredField("exIndex").apply {
            isAccessible = true
            setInt(adapter, 0)
        }
        val sourceKinds = ExploreAdapter::class.java.getDeclaredField("sourceKinds")
            .apply { isAccessible = true }.get(adapter)
        @Suppress("UNCHECKED_CAST")
        val sourceKindsVersions = ExploreAdapter::class.java.getDeclaredField("sourceKindsVersions")
            .apply { isAccessible = true }.get(adapter) as MutableMap<String, Long>

        sourceKinds.javaClass.getMethod("put", Any::class.java, Any::class.java)
            .invoke(sourceKinds, url, listOf(ExploreKind("旧标签", "https://old.example")))
        sourceKindsVersions[url] = getExploreKindsVersion(url)

        assertFalse(adapter.refreshExpandedIfStale())

        invalidateExploreKinds(url)
        assertTrue(adapter.refreshExpandedIfStale())
        assertNull(sourceKinds.javaClass.getMethod("get", Any::class.java).invoke(sourceKinds, url))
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
        ExploreAdapter.exploreInfoMapList.put(url, infoMap)
        try {
            infoMap["平台"] = "A"
            val keyA = source.getExploreKindsKey()
            infoMap["平台"] = "B"
            val keyB = source.getExploreKindsKey()
            assertFalse(keyA == keyB)
        } finally {
            ExploreAdapter.exploreInfoMapList.remove(url)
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

    private fun noOpCallBack() = object : ExploreAdapter.CallBack {
        override val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        override fun scrollTo(pos: Int) = Unit
        override fun openExplore(sourceUrl: String, title: String, exploreUrl: String?) = Unit
        override fun editSource(sourceUrl: String) = Unit
        override fun toTop(source: BookSourcePart) = Unit
        override fun deleteSource(source: BookSourcePart) = Unit
        override fun searchBook(bookSource: BookSourcePart) = Unit
    }
}
