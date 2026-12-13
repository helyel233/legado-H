package io.legado.app.ui.main

import io.legado.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainBottomBarPolicyTest {

    @Test
    fun `fromConfigValue maps known modes and defaults unknown or null to FLOATING`() {
        assertEquals(MainBottomBarPolicy.LayoutMode.SIDEBAR, MainBottomBarPolicy.fromConfigValue("sidebar"))
        assertEquals(MainBottomBarPolicy.LayoutMode.STANDARD, MainBottomBarPolicy.fromConfigValue("standard"))
        assertEquals(MainBottomBarPolicy.LayoutMode.FLOATING, MainBottomBarPolicy.fromConfigValue("floating"))
        assertEquals(MainBottomBarPolicy.LayoutMode.FLOATING, MainBottomBarPolicy.fromConfigValue("unknown"))
        assertEquals(MainBottomBarPolicy.LayoutMode.FLOATING, MainBottomBarPolicy.fromConfigValue(null))
    }

    @Test
    fun `resolveEffectMode respects custom override`() {
        assertEquals(
            "solid",
            MainBottomBarPolicy.resolveEffectMode(
                isCustomOverride = true,
                materialMode = "solid",
                exploreGlassMode = GlassMaterialPreset.GLASS
            )
        )
        assertEquals(
            GlassMaterialPreset.FROSTED,
            MainBottomBarPolicy.resolveEffectMode(
                isCustomOverride = false,
                materialMode = "solid",
                exploreGlassMode = GlassMaterialPreset.FROSTED
            )
        )
    }

    @Test
    fun `isLiquidOrFrostedGlassActive disables glass in eInk sidebar or non-glass modes`() {
        assertTrue(
            MainBottomBarPolicy.isLiquidOrFrostedGlassActive(
                isEInkMode = false,
                layoutMode = MainBottomBarPolicy.LayoutMode.FLOATING,
                effectMode = GlassMaterialPreset.GLASS
            )
        )
        assertTrue(
            MainBottomBarPolicy.isLiquidOrFrostedGlassActive(
                isEInkMode = false,
                layoutMode = MainBottomBarPolicy.LayoutMode.STANDARD,
                effectMode = GlassMaterialPreset.FROSTED
            )
        )
        assertFalse(
            MainBottomBarPolicy.isLiquidOrFrostedGlassActive(
                isEInkMode = true,
                layoutMode = MainBottomBarPolicy.LayoutMode.FLOATING,
                effectMode = GlassMaterialPreset.GLASS
            )
        )
        assertFalse(
            MainBottomBarPolicy.isLiquidOrFrostedGlassActive(
                isEInkMode = false,
                layoutMode = MainBottomBarPolicy.LayoutMode.SIDEBAR,
                effectMode = GlassMaterialPreset.GLASS
            )
        )
        assertFalse(
            MainBottomBarPolicy.isLiquidOrFrostedGlassActive(
                isEInkMode = false,
                layoutMode = MainBottomBarPolicy.LayoutMode.FLOATING,
                effectMode = GlassMaterialPreset.CLEAR
            )
        )
    }

    @Test
    fun `menuIdForPosition maps all tabs and respects rssMerged`() {
        val positions = arrayOf(
            MainBottomBarPolicy.ID_HOMEPAGE,
            MainBottomBarPolicy.ID_BOOKSHELF,
            MainBottomBarPolicy.ID_EXPLORE,
            MainBottomBarPolicy.ID_RSS,
            MainBottomBarPolicy.ID_READ_RECORD,
            MainBottomBarPolicy.ID_MY
        )
        assertEquals(R.id.menu_homepage, MainBottomBarPolicy.menuIdForPosition(0, positions, rssMerged = false))
        assertEquals(R.id.menu_bookshelf, MainBottomBarPolicy.menuIdForPosition(1, positions, rssMerged = false))
        assertEquals(R.id.menu_discovery, MainBottomBarPolicy.menuIdForPosition(2, positions, rssMerged = false))
        assertEquals(R.id.menu_rss, MainBottomBarPolicy.menuIdForPosition(3, positions, rssMerged = false))
        assertEquals(R.id.menu_discovery, MainBottomBarPolicy.menuIdForPosition(3, positions, rssMerged = true))
        assertEquals(R.id.menu_read_record, MainBottomBarPolicy.menuIdForPosition(4, positions, rssMerged = false))
        assertEquals(R.id.menu_my_config, MainBottomBarPolicy.menuIdForPosition(5, positions, rssMerged = false))
    }

    @Test
    fun `positionForFragmentId only searches within visible bottomMenuCount`() {
        val positions = arrayOf(
            MainBottomBarPolicy.ID_BOOKSHELF,
            MainBottomBarPolicy.ID_EXPLORE,
            MainBottomBarPolicy.ID_MY
        )
        assertEquals(1, MainBottomBarPolicy.positionForFragmentId(MainBottomBarPolicy.ID_EXPLORE, positions, 2))
        assertEquals(-1, MainBottomBarPolicy.positionForFragmentId(MainBottomBarPolicy.ID_MY, positions, 2))
    }
}
