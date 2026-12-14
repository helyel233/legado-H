package io.legado.app.base

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferredRefreshRatePolicyTest {

    @Test
    fun skipsWhenModeAndRefreshRateMatchWithinEpsilon() {
        assertFalse(PreferredRefreshRatePolicy.shouldApply(2, 120.0f, 2, 120.0f))
        assertFalse(PreferredRefreshRatePolicy.shouldApply(2, 120.005f, 2, 120.0f))
        assertFalse(PreferredRefreshRatePolicy.shouldApply(0, 0f, 0, 0f))
    }

    @Test
    fun appliesWhenModeOrRefreshRateChanges() {
        assertTrue(PreferredRefreshRatePolicy.shouldApply(2, 120f, 1, 120f))
        assertTrue(PreferredRefreshRatePolicy.shouldApply(2, 120f, 2, 60f))
        assertTrue(PreferredRefreshRatePolicy.shouldApply(2, 120.02f, 2, 120.0f))
    }

    @Test
    fun appliesWhenRefreshRateIsNonFinite() {
        assertTrue(PreferredRefreshRatePolicy.shouldApply(2, Float.NaN, 2, 120f))
        assertTrue(PreferredRefreshRatePolicy.shouldApply(2, 120f, 2, Float.POSITIVE_INFINITY))
    }
}
