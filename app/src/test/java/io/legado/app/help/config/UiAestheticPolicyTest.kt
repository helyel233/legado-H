package io.legado.app.help.config

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiAestheticPolicyTest {

    @Test
    fun eInk_forces_optical_motion_haptics_coverCraft_and_floatingCapsule_off() {
        val prefs = UiAestheticUserPrefs(
            tactileHaptics = true,
            bookshelfHeroSpotlight = true,
            readerFloatingCapsule = true
        )
        val effective = UiAestheticPolicy.resolveEffective(
            prefs = prefs,
            isEInk = true,
            reducedMotion = false
        )
        assertFalse(effective.opticalGlassRim)
        assertFalse(effective.tactileMotion)
        assertFalse(effective.tactileHaptics)
        assertFalse(effective.bookCoverCraft)
        assertTrue(effective.bookshelfHeroSpotlight)
        assertFalse(effective.readerFloatingCapsule)
    }

    @Test
    fun reducedMotion_disables_tactileMotion_only() {
        val prefs = UiAestheticUserPrefs(
            tactileHaptics = true,
            bookshelfHeroSpotlight = true,
            readerFloatingCapsule = false
        )
        val effective = UiAestheticPolicy.resolveEffective(
            prefs = prefs,
            isEInk = false,
            reducedMotion = true
        )
        assertTrue(effective.opticalGlassRim)
        assertFalse(effective.tactileMotion)
        assertTrue(effective.tactileHaptics)
        assertTrue(effective.bookCoverCraft)
        assertTrue(effective.bookshelfHeroSpotlight)
        assertFalse(effective.readerFloatingCapsule)
    }

    @Test
    fun normalMode_respects_user_toggles_and_enables_zeroSwitch_aesthetics() {
        val prefs = UiAestheticUserPrefs(
            tactileHaptics = false,
            bookshelfHeroSpotlight = false,
            readerFloatingCapsule = true
        )
        val effective = UiAestheticPolicy.resolveEffective(
            prefs = prefs,
            isEInk = false,
            reducedMotion = false
        )
        assertTrue(effective.opticalGlassRim)
        assertTrue(effective.tactileMotion)
        assertFalse(effective.tactileHaptics)
        assertTrue(effective.bookCoverCraft)
        assertFalse(effective.bookshelfHeroSpotlight)
        assertTrue(effective.readerFloatingCapsule)
    }
}
