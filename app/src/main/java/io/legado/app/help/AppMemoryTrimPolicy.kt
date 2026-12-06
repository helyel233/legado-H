package io.legado.app.help

import android.content.ComponentCallbacks2

enum class MemoryTrimTier {
    NONE,
    MODERATE,
    AGGRESSIVE
}

object AppMemoryTrimPolicy {

    fun classify(level: Int): MemoryTrimTier = when {
        level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> MemoryTrimTier.AGGRESSIVE
        level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> MemoryTrimTier.MODERATE
        else -> MemoryTrimTier.NONE
    }
}
