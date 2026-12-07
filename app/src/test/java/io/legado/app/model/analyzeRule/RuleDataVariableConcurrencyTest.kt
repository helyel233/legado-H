package io.legado.app.model.analyzeRule

import android.app.Application
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class RuleDataVariableConcurrencyTest {

    @Before
    fun initializeAppContext() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun `concurrent putVariable on Book preserves all keys and valid json`() {
        val book = Book(bookUrl = "https://example.com/book/1", name = "Test")
        val threads = 8
        val perThread = 50
        val executor = Executors.newFixedThreadPool(threads)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(threads)
        val failure = AtomicReference<Throwable?>(null)

        repeat(threads) { t ->
            executor.submit {
                try {
                    startLatch.await()
                    repeat(perThread) { i ->
                        book.putVariable("t${t}_k$i", "v_${t}_$i")
                    }
                } catch (e: Throwable) {
                    failure.compareAndSet(null, e)
                } finally {
                    doneLatch.countDown()
                }
            }
        }
        startLatch.countDown()
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS))
        executor.shutdownNow()

        failure.get()?.let { throw it }
        assertEquals(threads * perThread, book.variableMap.size)
        val reparsed = parseVariableMap(book.variable)
        assertEquals(book.variableMap, reparsed)
    }

    @Test
    fun `parseVariableMap ignores json null values instead of throwing NPE`() {
        val map = parseVariableMap("""{"valid":"ok","empty":null}""")
        assertEquals(1, map.size)
        assertEquals("ok", map["valid"])
        assertFalse(map.containsKey("empty"))
    }

    @Test
    fun `BookChapter putVariable returns false when removing absent key`() {
        val chapter = BookChapter(url = "https://example.com/c/1", bookUrl = "https://example.com/b/1")
        assertFalse(chapter.putVariable("lyric", null))
        assertTrue(chapter.putVariable("lyric", "line1"))
        assertTrue(chapter.putVariable("lyric", null))
        assertFalse(chapter.putVariable("lyric", null))
    }
}
