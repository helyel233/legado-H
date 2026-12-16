package io.legado.app.model.localBook

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.InputStream

class TextFileSkipFullyTest {

    private class StingySkipInputStream(
        delegate: InputStream,
        private val maxSkipStep: Long
    ) : FilterInputStream(delegate) {
        override fun skip(n: Long): Long = super.skip(minOf(n, maxSkipStep))
    }

    @Test
    fun skipFullyHandlesPartialSkipAndZeroSkip() {
        val data = ByteArray(100) { it.toByte() }

        StingySkipInputStream(ByteArrayInputStream(data), maxSkipStep = 1L).use { stream ->
            stream.skipFully(37L)
            assertEquals(37, stream.read())
        }

        StingySkipInputStream(ByteArrayInputStream(data), maxSkipStep = 0L).use { stream ->
            stream.skipFully(25L)
            assertEquals(25, stream.read())
        }

        StingySkipInputStream(ByteArrayInputStream(data), maxSkipStep = 1L).use { stream ->
            stream.skipFully(0L)
            assertEquals(0, stream.read())
        }
    }

    @Test
    fun skipFullyStopsCleanlyAtEof() {
        val data = byteArrayOf(1, 2, 3, 4, 5)
        StingySkipInputStream(ByteArrayInputStream(data), maxSkipStep = 0L).use { stream ->
            stream.skipFully(50L)
            assertEquals(-1, stream.read())
        }
    }
}
