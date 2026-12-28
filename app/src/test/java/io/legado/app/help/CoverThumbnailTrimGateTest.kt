package io.legado.app.help

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverThumbnailTrimGateTest {

    @Test
    fun enforcesWriteThresholdCooldownAndSingleFlight() {
        var now = 1_000L
        val gate = CoverThumbnailTrimGate(
            minIntervalMs = 60_000L,
            minWritesBetweenTrims = 3,
            clockMs = { now }
        )

        assertFalse(gate.tryAcquireAfterWrite())
        assertFalse(gate.tryAcquireAfterWrite())
        // Reaches write threshold (3)
        assertTrue(gate.tryAcquireAfterWrite())
        // Single-flight: rejects concurrent caller
        assertFalse(gate.tryAcquireAfterWrite())

        // Failed run does not reset counter or cooldown
        gate.release(didRun = false)
        assertTrue(gate.tryAcquireAfterWrite())

        // Successful run resets counter and sets lastTrimAtMs
        gate.release(didRun = true)
        assertFalse(gate.tryAcquireAfterWrite())
        assertFalse(gate.tryAcquireAfterWrite())
        // Still inside cooldown (now == 1_000L)
        assertFalse(gate.tryAcquireAfterWrite())

        // After cooldown elapses, allowed again
        now += 60_000L
        assertTrue(gate.tryAcquireAfterWrite())
    }
}
