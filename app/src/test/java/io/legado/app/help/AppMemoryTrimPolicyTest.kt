package io.legado.app.help

import android.content.ComponentCallbacks2
import org.junit.Assert.assertEquals
import org.junit.Test

class AppMemoryTrimPolicyTest {

    @Test
    fun moderateLevelsDoNotClearActiveMemory() {
        assertEquals(MemoryTrimTier.NONE, AppMemoryTrimPolicy.classify(ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE))
        assertEquals(MemoryTrimTier.MODERATE, AppMemoryTrimPolicy.classify(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW))
        assertEquals(MemoryTrimTier.MODERATE, AppMemoryTrimPolicy.classify(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
    }

    @Test
    fun criticalLevelsUseAggressiveCleanup() {
        assertEquals(MemoryTrimTier.AGGRESSIVE, AppMemoryTrimPolicy.classify(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
        assertEquals(MemoryTrimTier.AGGRESSIVE, AppMemoryTrimPolicy.classify(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND))
        assertEquals(MemoryTrimTier.AGGRESSIVE, AppMemoryTrimPolicy.classify(ComponentCallbacks2.TRIM_MEMORY_COMPLETE))
    }
}
