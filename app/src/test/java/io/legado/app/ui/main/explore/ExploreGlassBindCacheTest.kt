package io.legado.app.ui.main.explore

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreGlassBindCacheTest {

    @Test
    fun sameSignatureWithBackgroundSkipsRebinding() {
        assertFalse(shouldRebindGlassBackground("same", "same", true))
    }

    @Test
    fun changedSignatureRebindsBackground() {
        assertTrue(shouldRebindGlassBackground("old", "new", true))
    }

    @Test
    fun missingBackgroundRebindsEvenWithSameSignature() {
        assertTrue(shouldRebindGlassBackground("same", "same", false))
    }
}
