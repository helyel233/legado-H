package io.legado.app.ui.book.read

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadFloatingChromePolicyTest {

    @Test
    fun resolveCapsuleSpec_disabledAndEInkFallBackToEdgeDocked() {
        val disabled = ReadFloatingChromePolicy.resolveCapsuleSpec(
            floatingEnabled = false,
            isEInk = false,
            compactWidthDp = 400f,
            defaultPanelRadiusDp = 16f
        )
        assertFalse(disabled.floating)
        assertEquals(0f, disabled.horizontalInsetDp, 0.0001f)
        assertEquals(0f, disabled.verticalLiftDp, 0.0001f)
        assertEquals(16f, disabled.cornerRadiusDp, 0.0001f)

        val eink = ReadFloatingChromePolicy.resolveCapsuleSpec(
            floatingEnabled = true,
            isEInk = true,
            compactWidthDp = 400f,
            defaultPanelRadiusDp = 16f
        )
        assertFalse(eink.floating)
        assertEquals(0f, eink.horizontalInsetDp, 0.0001f)
        assertEquals(0f, eink.verticalLiftDp, 0.0001f)
    }

    @Test
    fun resolveCapsuleSpec_enabledAdaptsInsetToCompactWidthAndFloorsRadius() {
        val narrow = ReadFloatingChromePolicy.resolveCapsuleSpec(
            floatingEnabled = true,
            isEInk = false,
            compactWidthDp = 320f,
            defaultPanelRadiusDp = 12f
        )
        assertTrue(narrow.floating)
        assertEquals(8f, narrow.horizontalInsetDp, 0.0001f)
        assertEquals(8f, narrow.verticalLiftDp, 0.0001f)
        assertEquals(18f, narrow.cornerRadiusDp, 0.0001f)

        val standard = ReadFloatingChromePolicy.resolveCapsuleSpec(
            floatingEnabled = true,
            isEInk = false,
            compactWidthDp = 412f,
            defaultPanelRadiusDp = 24f
        )
        assertTrue(standard.floating)
        assertEquals(12f, standard.horizontalInsetDp, 0.0001f)
        assertEquals(8f, standard.verticalLiftDp, 0.0001f)
        assertEquals(24f, standard.cornerRadiusDp, 0.0001f)
    }

    @Test
    fun resolveCapsuleGlassRect_clampsInsideHostAndPreventsNegativeSize() {
        val normal = ReadFloatingChromePolicy.resolveCapsuleGlassRect(
            hostWidthPx = 1080,
            hostHeightPx = 2400,
            leftPx = 10,
            topPx = 100,
            rightPx = 1070,
            bottomPx = 400,
            insetPx = 12
        )
        assertEquals(22, normal.left)
        assertEquals(112, normal.top)
        assertEquals(1058, normal.right)
        assertEquals(388, normal.bottom)

        val extreme = ReadFloatingChromePolicy.resolveCapsuleGlassRect(
            hostWidthPx = 200,
            hostHeightPx = 100,
            leftPx = -30,
            topPx = 80,
            rightPx = 50,
            bottomPx = 90,
            insetPx = 90
        )
        assertTrue(extreme.left in 0..200)
        assertTrue(extreme.right in extreme.left..200)
        assertTrue(extreme.top in 0..100)
        assertTrue(extreme.bottom in extreme.top..100)
    }

    @Test
    fun resolveLivePeekAlpha_dimsInactiveTilesOnlyOutsideEInk() {
        assertEquals(1f, ReadFloatingChromePolicy.resolveLivePeekAlpha(null, "textSize", false), 0.0001f)
        assertEquals(1f, ReadFloatingChromePolicy.resolveLivePeekAlpha("textSize", "textSize", false), 0.0001f)
        assertEquals(0.08f, ReadFloatingChromePolicy.resolveLivePeekAlpha("textSize", "lineSpacing", false), 0.0001f)
        assertEquals(1f, ReadFloatingChromePolicy.resolveLivePeekAlpha("textSize", "lineSpacing", true), 0.0001f)
    }
}
