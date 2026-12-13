package io.legado.app.ui.main

import io.legado.app.R

internal object MainBottomBarPolicy {

    internal const val ID_BOOKSHELF = 0
    internal const val ID_EXPLORE = 1
    internal const val ID_RSS = 2
    internal const val ID_READ_RECORD = 3
    internal const val ID_MY = 4
    internal const val ID_HOMEPAGE = 5

    enum class LayoutMode {
        FLOATING,
        STANDARD,
        SIDEBAR,
    }

    fun fromConfigValue(value: String?): LayoutMode = when (value) {
        "sidebar" -> LayoutMode.SIDEBAR
        "standard" -> LayoutMode.STANDARD
        else -> LayoutMode.FLOATING
    }

    fun resolveEffectMode(
        isCustomOverride: Boolean,
        materialMode: String,
        exploreGlassMode: String,
    ): String = if (isCustomOverride) materialMode else exploreGlassMode

    fun isLiquidOrFrostedGlassActive(
        isEInkMode: Boolean,
        layoutMode: LayoutMode,
        effectMode: String,
    ): Boolean {
        if (isEInkMode || layoutMode == LayoutMode.SIDEBAR) return false
        return effectMode == GlassMaterialPreset.GLASS ||
            effectMode == GlassMaterialPreset.FROSTED
    }

    fun menuIdForPosition(
        position: Int,
        realPositions: Array<Int>,
        rssMerged: Boolean,
    ): Int {
        return when (realPositions[position]) {
            ID_BOOKSHELF -> R.id.menu_bookshelf
            ID_HOMEPAGE -> R.id.menu_homepage
            ID_EXPLORE -> R.id.menu_discovery
            ID_RSS -> if (rssMerged) {
                R.id.menu_discovery
            } else {
                R.id.menu_rss
            }
            ID_READ_RECORD -> R.id.menu_read_record
            else -> R.id.menu_my_config
        }
    }

    fun positionForFragmentId(
        fragmentId: Int,
        realPositions: Array<Int>,
        bottomMenuCount: Int,
    ): Int {
        return realPositions.take(bottomMenuCount).indexOf(fragmentId)
    }
}
