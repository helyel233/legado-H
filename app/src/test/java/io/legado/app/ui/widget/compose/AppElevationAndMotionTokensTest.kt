package io.legado.app.ui.widget.compose

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 锁定阴影与动效基础 Token 的档位顺序、压制归零和负数钳制行为。
 */
class AppElevationAndMotionTokensTest {

    @Test
    fun elevationTiersAreOrderedAndSuppressToZero() {
        assertTrue(AppElevationTokens.Subtle < AppElevationTokens.Card)
        assertTrue(AppElevationTokens.Card < AppElevationTokens.Floating)
        assertTrue(AppElevationTokens.Floating < AppElevationTokens.Overlay)

        assertEquals(AppElevationTokens.Floating, AppElevationTokens.resolve(AppElevationTokens.Floating))
        assertEquals(0.dp, AppElevationTokens.resolve(AppElevationTokens.Floating, suppressed = true))
    }

    @Test
    fun motionDurationClampsNegativeAndDisablesToZero() {
        assertEquals(AppMotionTokens.NormalMs, AppMotionTokens.durationMs(AppMotionTokens.NormalMs))
        assertEquals(0, AppMotionTokens.durationMs(AppMotionTokens.NormalMs, disabled = true))
        assertEquals(0, AppMotionTokens.durationMs(-120))
    }

    @Test
    fun motionTweenSpecPropagatesDurationAndEasing() {
        val normal = AppMotionTokens.tweenSpec<Float>(
            tierMs = AppMotionTokens.PanelMs,
            easing = AppMotionTokens.EmphasizedEasing
        )
        assertEquals(AppMotionTokens.PanelMs, normal.durationMillis)
        assertEquals(AppMotionTokens.EmphasizedEasing, normal.easing)

        val disabled = AppMotionTokens.tweenSpec<Float>(
            tierMs = AppMotionTokens.EmphasisMs,
            disabled = true
        )
        assertEquals(0, disabled.durationMillis)
    }

    @Test
    fun strokeTokensLiftSubStandardToStandardOnEInk() {
        assertTrue(AppStrokeTokens.Hairline < AppStrokeTokens.Standard)
        assertTrue(AppStrokeTokens.Standard < AppStrokeTokens.Emphasis)

        assertEquals(AppStrokeTokens.Hairline, AppStrokeTokens.resolve(AppStrokeTokens.Hairline, isEInk = false))
        assertEquals(AppStrokeTokens.Standard, AppStrokeTokens.resolve(AppStrokeTokens.Hairline, isEInk = true))
        assertEquals(AppStrokeTokens.Standard, AppStrokeTokens.resolve(AppStrokeTokens.Standard, isEInk = true))
        assertEquals(AppStrokeTokens.Emphasis, AppStrokeTokens.resolve(AppStrokeTokens.Emphasis, isEInk = true))
    }
}
