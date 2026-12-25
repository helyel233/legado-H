package io.legado.app.ui.widget.compose

import android.view.HapticFeedbackConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppHapticAndSkeletonPolicyTest {

    @Test
    fun haptic_shouldTrigger_respects_eInk_and_pref() {
        assertFalse(AppHapticPolicy.shouldTrigger(isEInk = true, enabledByPref = true))
        assertFalse(AppHapticPolicy.shouldTrigger(isEInk = false, enabledByPref = false))
        assertTrue(AppHapticPolicy.shouldTrigger(isEInk = false, enabledByPref = true))
    }

    @Test
    fun haptic_resolveConstant_downgrades_confirm_below_api_30() {
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, AppHapticPolicy.resolveConstant(AppHapticType.Tick, 33))
        assertEquals(HapticFeedbackConstants.KEYBOARD_TAP, AppHapticPolicy.resolveConstant(AppHapticType.Tap, 33))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, AppHapticPolicy.resolveConstant(AppHapticType.Threshold, 33))
        assertEquals(HapticFeedbackConstants.CONFIRM, AppHapticPolicy.resolveConstant(AppHapticType.Confirm, 30))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, AppHapticPolicy.resolveConstant(AppHapticType.Confirm, 29))
    }

    @Test
    fun skeleton_pulse_spec_is_calm_and_static_in_eInk() {
        val normal = AppSkeletonPolicy.resolvePulseSpec(isEInk = false)
        assertTrue(normal.animated)
        assertEquals(0.38f, normal.minAlpha, 0.0001f)
        assertEquals(0.72f, normal.maxAlpha, 0.0001f)
        assertEquals(1400, normal.durationMs)

        val eInk = AppSkeletonPolicy.resolvePulseSpec(isEInk = true)
        assertFalse(eInk.animated)
        assertEquals(0.18f, eInk.minAlpha, 0.0001f)
        assertEquals(0.18f, eInk.maxAlpha, 0.0001f)
        assertEquals(0, eInk.durationMs)
    }
}
