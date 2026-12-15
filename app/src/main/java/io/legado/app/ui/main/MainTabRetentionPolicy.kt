package io.legado.app.ui.main

object MainTabRetentionPolicy {

    const val MAX_OFFSCREEN_PAGE_LIMIT = 2
    const val LOW_MEMORY_OFFSCREEN_PAGE_LIMIT = 1

    // Mirrors Android ComponentCallbacks2 TRIM_MEMORY_* constants without android.* dependency.
    private const val TRIM_MEMORY_RUNNING_LOW = 10
    private const val TRIM_MEMORY_UI_HIDDEN = 20
    private const val TRIM_MEMORY_MODERATE = 60

    fun resolveOffscreenLimit(tabCount: Int, lowMemory: Boolean): Int {
        if (lowMemory) return LOW_MEMORY_OFFSCREEN_PAGE_LIMIT
        return (tabCount - 1).coerceIn(LOW_MEMORY_OFFSCREEN_PAGE_LIMIT, MAX_OFFSCREEN_PAGE_LIMIT)
    }

    fun isLowMemoryTrimLevel(level: Int): Boolean {
        return level >= TRIM_MEMORY_MODERATE ||
            (level >= TRIM_MEMORY_RUNNING_LOW && level < TRIM_MEMORY_UI_HIDDEN)
    }

    fun resolveBookshelfPosition(
        realPositions: Array<Int>,
        bottomMenuCount: Int,
        idBookshelf: Int
    ): Int = realPositions.take(bottomMenuCount).indexOf(idBookshelf).takeIf { it >= 0 } ?: 0

    fun resolveTabFragmentId(
        slotId: Int,
        bookGroupStyle: Int,
        idBookshelf: Int,
        idBookshelf1: Int,
        idBookshelf2: Int
    ): Int = if (slotId == idBookshelf) {
        if (bookGroupStyle == 1) idBookshelf2 else idBookshelf1
    } else {
        slotId
    }

    fun resolveHomePagePosition(
        defaultHomePage: String?,
        visiblePositions: List<Int>,
        fallbackPosition: Int,
        discoveryNavTarget: Int,
        idHomepage: Int,
        idExplore: Int,
        idRss: Int,
        idMy: Int
    ): Int {
        val target = when (defaultHomePage) {
            "homepage" -> visiblePositions.indexOf(idHomepage).takeIf { it >= 0 }
            "explore" -> visiblePositions.indexOf(idExplore).takeIf { it >= 0 }
                ?: visiblePositions.indexOf(discoveryNavTarget).takeIf { it >= 0 }
            "rss" -> visiblePositions.indexOf(idRss).takeIf { it >= 0 }
                ?: visiblePositions.indexOf(discoveryNavTarget).takeIf { it >= 0 }
            "my" -> visiblePositions.indexOf(idMy).takeIf { it >= 0 }
            else -> fallbackPosition
        }
        return target ?: fallbackPosition
    }
}
