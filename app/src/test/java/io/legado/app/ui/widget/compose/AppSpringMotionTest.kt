package io.legado.app.ui.widget.compose

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSpringMotionTest {

    @Test
    fun resolveParams_matches_expressive_spring_tiers() {
        val snappy = AppSpringTokens.resolveParams(AppSpringTier.Snappy, disabled = false)!!
        assertEquals(0.85f, snappy.dampingRatio, 0.0001f)
        assertEquals(900f, snappy.stiffness, 0.0001f)

        val expressive = AppSpringTokens.resolveParams(AppSpringTier.Expressive, disabled = false)!!
        assertEquals(0.68f, expressive.dampingRatio, 0.0001f)
        assertEquals(520f, expressive.stiffness, 0.0001f)

        val gentle = AppSpringTokens.resolveParams(AppSpringTier.Gentle, disabled = false)!!
        assertEquals(0.90f, gentle.dampingRatio, 0.0001f)
        assertEquals(320f, gentle.stiffness, 0.0001f)
    }

    @Test
    fun disabled_returns_null_params_and_snap_spec() {
        for (tier in AppSpringTier.entries) {
            assertNull(AppSpringTokens.resolveParams(tier, disabled = true))
            val spec = AppSpringTokens.spec<Float>(tier, disabled = true)
            assertTrue(spec is SnapSpec<Float>)
            val activeSpec = AppSpringTokens.spec<Float>(tier, disabled = false)
            assertTrue(activeSpec is SpringSpec<Float>)
        }
    }
}
