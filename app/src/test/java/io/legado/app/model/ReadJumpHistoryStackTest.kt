package io.legado.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadJumpHistoryStackTest {

    @Test
    fun dedupsConsecutiveSameAnchorAndPopsLifo() {
        val stack = ReadJumpHistoryStack(maxSize = 3)
        assertTrue(stack.isEmpty)

        assertTrue(stack.push(ReadJumpAnchor(1, 2, "a")))
        assertFalse(stack.push(ReadJumpAnchor(1, 2, "dup")))
        assertTrue(stack.push(ReadJumpAnchor(1, 5, "b")))
        assertEquals(2, stack.size)

        assertEquals(ReadJumpAnchor(1, 5, "b"), stack.pop())
        assertEquals(ReadJumpAnchor(1, 2, "a"), stack.pop())
        assertNull(stack.pop())
        assertTrue(stack.isEmpty)
    }

    @Test
    fun evictsOldestWhenExceedingMaxSize() {
        val stack = ReadJumpHistoryStack(maxSize = 2)
        stack.push(ReadJumpAnchor(0, 0))
        stack.push(ReadJumpAnchor(1, 0))
        stack.push(ReadJumpAnchor(2, 0))

        assertEquals(2, stack.size)
        assertEquals(ReadJumpAnchor(2, 0), stack.pop())
        assertEquals(ReadJumpAnchor(1, 0), stack.pop())
        assertNull(stack.pop())
    }
}
