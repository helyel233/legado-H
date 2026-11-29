package io.legado.app.lib.cloud

import org.junit.Assert.assertEquals
import org.junit.Test

class S3CloudStoragePaginationTest {

    @Test
    fun collectsAllPagesUntilTokenNull() {
        val pages = mapOf(
            null to (listOf("a", "b") to "t1"),
            "t1" to (listOf("c") to "t2"),
            "t2" to (listOf("d") to null)
        )
        val items = S3CloudStorageBackend.paginate { token -> pages.getValue(token) }
        assertEquals(listOf("a", "b", "c", "d"), items)
    }

    @Test
    fun stopsOnRepeatedContinuationToken() {
        var calls = 0
        val items = S3CloudStorageBackend.paginate {
            calls++
            listOf("item-$calls") to "stuck-token"
        }
        assertEquals(2, calls)
        assertEquals(listOf("item-1", "item-2"), items)
    }

    @Test
    fun stopsAtMaxPagesLimit() {
        var calls = 0
        val items = S3CloudStorageBackend.paginate(maxPages = 3) {
            calls++
            listOf("p$calls") to "token-$calls"
        }
        assertEquals(3, calls)
        assertEquals(listOf("p1", "p2", "p3"), items)
    }
}
