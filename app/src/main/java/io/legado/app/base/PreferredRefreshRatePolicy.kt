package io.legado.app.base

import kotlin.math.abs

object PreferredRefreshRatePolicy {

    private const val REFRESH_RATE_EPSILON = 0.01f

    fun shouldApply(
        targetModeId: Int,
        targetRefreshRate: Float,
        currentModeId: Int,
        currentRefreshRate: Float
    ): Boolean {
        if (targetModeId != currentModeId) return true
        if (!targetRefreshRate.isFinite() || !currentRefreshRate.isFinite()) return true
        return abs(targetRefreshRate - currentRefreshRate) > REFRESH_RATE_EPSILON
    }
}
