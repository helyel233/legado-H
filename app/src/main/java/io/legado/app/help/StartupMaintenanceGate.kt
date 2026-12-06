package io.legado.app.help

object StartupMaintenanceGate {

    const val DEFAULT_INTERVAL_MS: Long = 24L * 60 * 60 * 1000

    fun shouldRun(
        lastRunAtMs: Long,
        nowMs: Long,
        intervalMs: Long = DEFAULT_INTERVAL_MS
    ): Boolean {
        return lastRunAtMs <= 0L || nowMs < lastRunAtMs || nowMs - lastRunAtMs >= intervalMs
    }
}
