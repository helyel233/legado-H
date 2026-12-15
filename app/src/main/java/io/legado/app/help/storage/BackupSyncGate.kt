package io.legado.app.help.storage

internal class BackupSyncGate(
    private val minIntervalMs: Long = DEFAULT_INTERVAL_MS,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private var lastCheckAtMs: Long = NEVER

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowMs()
        if (lastCheckAtMs != NEVER && now >= lastCheckAtMs && now - lastCheckAtMs < minIntervalMs) return false
        lastCheckAtMs = now
        return true
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 5 * 60_000L
        private const val NEVER = Long.MIN_VALUE
    }
}

internal val mainBackupSyncGate = BackupSyncGate()
