package io.legado.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainTabRetentionPolicyTest {

    @Test
    fun resolveOffscreenLimit_respectsLowMemoryAndTabBounds() {
        assertEquals(1, MainTabRetentionPolicy.resolveOffscreenLimit(tabCount = 4, lowMemory = true))
        assertEquals(1, MainTabRetentionPolicy.resolveOffscreenLimit(tabCount = 1, lowMemory = false))
        assertEquals(1, MainTabRetentionPolicy.resolveOffscreenLimit(tabCount = 2, lowMemory = false))
        assertEquals(2, MainTabRetentionPolicy.resolveOffscreenLimit(tabCount = 3, lowMemory = false))
        assertEquals(2, MainTabRetentionPolicy.resolveOffscreenLimit(tabCount = 6, lowMemory = false))
    }

    @Test
    fun isLowMemoryTrimLevel_ignoresRoutineBackgroundAndTriggersUnderPressure() {
        assertFalse(MainTabRetentionPolicy.isLowMemoryTrimLevel(5))  // TRIM_MEMORY_RUNNING_MODERATE
        assertTrue(MainTabRetentionPolicy.isLowMemoryTrimLevel(10))  // TRIM_MEMORY_RUNNING_LOW
        assertTrue(MainTabRetentionPolicy.isLowMemoryTrimLevel(15))  // TRIM_MEMORY_RUNNING_CRITICAL
        assertFalse(MainTabRetentionPolicy.isLowMemoryTrimLevel(20)) // TRIM_MEMORY_UI_HIDDEN
        assertFalse(MainTabRetentionPolicy.isLowMemoryTrimLevel(40)) // TRIM_MEMORY_BACKGROUND
        assertTrue(MainTabRetentionPolicy.isLowMemoryTrimLevel(60))  // TRIM_MEMORY_MODERATE
        assertTrue(MainTabRetentionPolicy.isLowMemoryTrimLevel(80))  // TRIM_MEMORY_COMPLETE
    }

    @Test
    fun resolveBookshelfPosition_returnsIndexWithinVisibleTabsOrZero() {
        val slots = arrayOf(1, 2, 3, 4)
        assertEquals(1, MainTabRetentionPolicy.resolveBookshelfPosition(slots, 3, idBookshelf = 2))
        assertEquals(0, MainTabRetentionPolicy.resolveBookshelfPosition(slots, 2, idBookshelf = 4))
    }

    @Test
    fun resolveTabFragmentId_mapsBookshelfStyleAndPassesThroughOthers() {
        assertEquals(11, MainTabRetentionPolicy.resolveTabFragmentId(2, 0, 2, 11, 12))
        assertEquals(12, MainTabRetentionPolicy.resolveTabFragmentId(2, 1, 2, 11, 12))
        assertEquals(3, MainTabRetentionPolicy.resolveTabFragmentId(3, 1, 2, 11, 12))
    }

    @Test
    fun resolveHomePagePosition_matchesTargetFallsBackToDiscoveryOrFallback() {
        val visible = listOf(10, 20, 30, 40) // homepage, explore, rss, my
        assertEquals(0, MainTabRetentionPolicy.resolveHomePagePosition("homepage", visible, 1, 20, 10, 20, 30, 40))
        assertEquals(2, MainTabRetentionPolicy.resolveHomePagePosition("rss", visible, 1, 20, 10, 20, 30, 40))
        assertEquals(3, MainTabRetentionPolicy.resolveHomePagePosition("my", visible, 1, 20, 10, 20, 30, 40))
        // rss hidden -> falls back to discoveryNavTarget (20 -> index 1)
        assertEquals(1, MainTabRetentionPolicy.resolveHomePagePosition("rss", listOf(10, 20, 40), 0, 20, 10, 20, 30, 40))
        // unknown -> fallbackPosition
        assertEquals(1, MainTabRetentionPolicy.resolveHomePagePosition("bookshelf", visible, 1, 20, 10, 20, 30, 40))
    }
}
