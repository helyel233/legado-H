package io.legado.app.help

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure-JVM throttle & single-flight gate for cover thumbnail directory pruning.
 * Prevents concurrent full-directory scans when scrolling saves bursts of thumbnails.
 */
internal class CoverThumbnailTrimGate(
    private val minIntervalMs: Long = 60_000L,
    private val minWritesBetweenTrims: Int = 24,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val running = AtomicBoolean(false)
    private val writesSinceLastTrim = AtomicInteger(0)
    private val lastTrimAtMs = AtomicLong(0L)

    fun tryAcquireAfterWrite(): Boolean {
        val writes = writesSinceLastTrim.incrementAndGet()
        if (writes < minWritesBetweenTrims) return false
        val now = clockMs()
        val last = lastTrimAtMs.get()
        if (last > 0L && now - last < minIntervalMs) return false
        return running.compareAndSet(false, true)
    }

    fun release(didRun: Boolean) {
        if (didRun) {
            writesSinceLastTrim.set(0)
            lastTrimAtMs.set(clockMs())
        }
        running.set(false)
    }

    fun reset() {
        running.set(false)
        writesSinceLastTrim.set(0)
        lastTrimAtMs.set(0L)
    }
}
