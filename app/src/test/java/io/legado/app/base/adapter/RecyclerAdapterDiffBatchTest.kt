package io.legado.app.base.adapter

import android.app.Application
import android.content.Context
import android.os.Looper
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.data.entities.BookChapter
import io.legado.app.databinding.ItemTextBinding
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * [RecyclerAdapter] 开启 DiffUtil 与并发快照语义的回归测试：
 *
 * 1. 开启 diff 后，更新单个条目只派发局部变更（`onItemRangeChanged(position = 1, count = 1)`），
 *    不会触发全量重置（`onChanged`）；
 * 2. 并发修改传入的 `synchronizedList` 时，`setItems` 快照拷贝不抛 `ConcurrentModificationException`；
 * 3. 默认未开启 diff（`useDiffUtil == false`）保持全量刷新语义不变。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class RecyclerAdapterDiffBatchTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
    }

    @After
    fun tearDown() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `audited diff adapter dispatches targeted item change when title changes`() {
        val adapter = createAuditedChapterAdapter()
        val initial = listOf(
            BookChapter(url = "https://book.example/c1", bookUrl = "https://book.example", index = 0, title = "Ch 1"),
            BookChapter(url = "https://book.example/c2", bookUrl = "https://book.example", index = 1, title = "Ch 2"),
            BookChapter(url = "https://book.example/c3", bookUrl = "https://book.example", index = 2, title = "Ch 3")
        )
        submitAndAwaitDiff(adapter, initial)

        val observer = RecordingObserver()
        adapter.registerAdapterDataObserver(observer)

        val updated = listOf(
            BookChapter(url = "https://book.example/c1", bookUrl = "https://book.example", index = 0, title = "Ch 1"),
            BookChapter(url = "https://book.example/c2", bookUrl = "https://book.example", index = 1, title = "Ch 2 Revised"),
            BookChapter(url = "https://book.example/c3", bookUrl = "https://book.example", index = 2, title = "Ch 3")
        )
        submitAndAwaitDiff(adapter, updated, observer)

        assertEquals(0, observer.fullResets)
        assertEquals(listOf(1 to 1), observer.changedRanges)
        assertEquals("Ch 2 Revised", adapter.getItem(1)?.title)
    }

    @Test
    fun `setItems snapshots synchronizedList safely under concurrent mutation`() {
        val adapter = createAuditedChapterAdapter()
        val sharedList = Collections.synchronizedList(mutableListOf<BookChapter>())
        repeat(20) { i ->
            sharedList += BookChapter(
                url = "https://book.example/c$i",
                bookUrl = "https://book.example",
                index = i,
                title = "Ch $i"
            )
        }

        val running = AtomicBoolean(true)
        val failure = AtomicReference<Throwable?>(null)
        val executor = Executors.newSingleThreadExecutor()
        val started = CountDownLatch(1)
        try {
            executor.submit {
                started.countDown()
                var nextIdx = 20
                while (running.get()) {
                    try {
                        synchronized(sharedList) {
                            sharedList += BookChapter(
                                url = "https://book.example/c$nextIdx",
                                bookUrl = "https://book.example",
                                index = nextIdx,
                                title = "Ch $nextIdx"
                            )
                            if (sharedList.size > 40) {
                                sharedList.removeAt(0)
                            }
                            nextIdx++
                        }
                    } catch (t: Throwable) {
                        failure.compareAndSet(null, t)
                    }
                }
            }
            assertTrue(started.await(2, TimeUnit.SECONDS))
            repeat(25) {
                adapter.setItems(sharedList)
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            }
            running.set(false)
            assertNull(failure.get())
        } finally {
            running.set(false)
            executor.shutdownNow()
        }
    }

    @Test
    fun `unaudited base adapter keeps full reset behavior`() {
        val plainAdapter = object : RecyclerAdapter<String, ItemTextBinding>(context) {
            override fun getViewBinding(parent: ViewGroup): ItemTextBinding {
                return ItemTextBinding.inflate(inflater, parent, false)
            }

            override fun convert(
                holder: ItemViewHolder,
                binding: ItemTextBinding,
                item: String,
                payloads: MutableList<Any>
            ) = Unit

            override fun registerListener(holder: ItemViewHolder, binding: ItemTextBinding) = Unit
        }
        val plainObserver = RecordingObserver()
        plainAdapter.registerAdapterDataObserver(plainObserver)
        plainAdapter.setItems(listOf("a", "b"))
        assertEquals(1, plainObserver.fullResets)
    }

    private fun createAuditedChapterAdapter(): RecyclerAdapter<BookChapter, ItemTextBinding> {
        return object : RecyclerAdapter<BookChapter, ItemTextBinding>(context) {
            override val useDiffUtil: Boolean = true

            override val diffItemCallback = object : DiffUtil.ItemCallback<BookChapter>() {
                override fun areItemsTheSame(oldItem: BookChapter, newItem: BookChapter): Boolean {
                    return oldItem.url == newItem.url
                }

                override fun areContentsTheSame(oldItem: BookChapter, newItem: BookChapter): Boolean {
                    return oldItem.title == newItem.title && oldItem.index == newItem.index
                }
            }

            override fun getViewBinding(parent: ViewGroup): ItemTextBinding {
                return ItemTextBinding.inflate(inflater, parent, false)
            }

            override fun convert(
                holder: ItemViewHolder,
                binding: ItemTextBinding,
                item: BookChapter,
                payloads: MutableList<Any>
            ) = Unit

            override fun registerListener(holder: ItemViewHolder, binding: ItemTextBinding) = Unit
        }
    }

    private fun <T> submitAndAwaitDiff(
        adapter: RecyclerAdapter<T, *>,
        items: List<T>,
        existingObserver: RecordingObserver? = null
    ) {
        val observer = existingObserver ?: RecordingObserver().also {
            adapter.registerAdapterDataObserver(it)
        }
        val beforeEvents = observer.totalEvents
        adapter.setItems(items)
        val deadline = System.currentTimeMillis() + 3000L
        while (observer.totalEvents == beforeEvents && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (observer.totalEvents == beforeEvents) {
                Thread.sleep(10)
            }
        }
        if (existingObserver == null) {
            adapter.unregisterAdapterDataObserver(observer)
        }
        assertTrue("DiffUtil 结果未在超时前派发", observer.totalEvents > beforeEvents)
    }

    private class RecordingObserver : RecyclerView.AdapterDataObserver() {
        var fullResets = 0
        val changedRanges = mutableListOf<Pair<Int, Int>>()
        var totalEvents = 0

        override fun onChanged() {
            fullResets++
            totalEvents++
        }

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
            changedRanges += positionStart to itemCount
            totalEvents++
        }

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int, payload: Any?) {
            changedRanges += positionStart to itemCount
            totalEvents++
        }

        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
            totalEvents++
        }

        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) {
            totalEvents++
        }

        override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) {
            totalEvents++
        }
    }
}
