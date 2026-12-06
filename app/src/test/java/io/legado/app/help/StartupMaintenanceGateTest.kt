package io.legado.app.help

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupMaintenanceGateTest {

    @Test
    fun neverRunRunsImmediately() {
        assertTrue(StartupMaintenanceGate.shouldRun(0L, 1000L))
    }

    @Test
    fun intervalUnder24HoursIsSkipped() {
        val now = 25L * 60 * 60 * 1000
        assertFalse(
            StartupMaintenanceGate.shouldRun(
                lastRunAtMs = now - 60L * 60 * 1000,
                nowMs = now
            )
        )
    }

    @Test
    fun intervalAtLeast24HoursRuns() {
        val now = 48L * 60 * 60 * 1000
        assertTrue(
            StartupMaintenanceGate.shouldRun(
                lastRunAtMs = now - StartupMaintenanceGate.DEFAULT_INTERVAL_MS,
                nowMs = now
            )
        )
    }

    @Test
    fun clockRollbackRunsToAvoidStarvation() {
        assertTrue(StartupMaintenanceGate.shouldRun(2000L, 1000L))
    }
}
