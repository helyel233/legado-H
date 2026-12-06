package io.legado.app.ui.main.explore

import android.app.Application
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class ExploreSourceCacheTest {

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
