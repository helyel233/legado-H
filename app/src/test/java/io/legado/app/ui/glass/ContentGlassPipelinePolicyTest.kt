package io.legado.app.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentGlassPipelinePolicyTest {

    @Test
    fun selectModeSkipsWhenBlurDisabledAndSplitsAtApi33() {
        assertEquals(ContentGlassPipelineMode.SKIP, ContentGlassPipelinePolicy.selectMode(34, 0f, 12))
        assertEquals(ContentGlassPipelineMode.SKIP, ContentGlassPipelinePolicy.selectMode(34, 10f, 0))
        assertEquals(ContentGlassPipelineMode.GPU_LIQUID, ContentGlassPipelinePolicy.selectMode(33, 12f, 8))
        assertEquals(ContentGlassPipelineMode.GPU_LIQUID, ContentGlassPipelinePolicy.selectMode(35, 12f, 8))
        assertEquals(ContentGlassPipelineMode.ASYNC_SOFTWARE_BLUR, ContentGlassPipelinePolicy.selectMode(32, 12f, 8))
    }

    @Test
    fun computeGpuBlurSigmaPxHandlesNonPositiveInputs() {
        assertEquals(0f, ContentGlassPipelinePolicy.computeGpuBlurSigmaPx(0f, 2f), 0f)
        assertEquals(0f, ContentGlassPipelinePolicy.computeGpuBlurSigmaPx(10f, 0f), 0f)
        assertEquals(24f, ContentGlassPipelinePolicy.computeGpuBlurSigmaPx(12f, 2f), 0.001f)
    }

    @Test
    fun liquidFallbackTriggersAtMostOnceAndRespectsDisposed() {
        val deferred = ContentGlassBlurLifecycle()
        assertFalse(deferred.requestFallback(hasScope = false))
        assertTrue(deferred.attachScope())
        assertFalse(deferred.attachScope())
        assertFalse(deferred.requestFallback(hasScope = true))

        val disposedBeforeAttach = ContentGlassBlurLifecycle()
        assertFalse(disposedBeforeAttach.requestFallback(hasScope = false))
        assertTrue(disposedBeforeAttach.release().firstRelease)
        assertFalse(disposedBeforeAttach.attachScope())
        assertFalse(disposedBeforeAttach.requestFallback(hasScope = true))
    }

    @Test
    fun releaseDuringInFlightBlurDefersRawRecycleUntilFinish() {
        val lifecycle = ContentGlassBlurLifecycle()
        assertTrue(lifecycle.tryStartBlur())
        assertFalse(lifecycle.tryStartBlur())

        val release = lifecycle.release()
        assertTrue(release.firstRelease)
        assertFalse(release.recyclePendingRawNow)
        assertFalse(lifecycle.release().firstRelease)

        assertEquals(
            BlurFinishAction.DISCARD_AND_RECYCLE_ALL,
            lifecycle.finishBlur(hasValidBlurred = true)
        )
    }

    @Test
    fun releaseWhenIdleRecyclesRawImmediatelyAndBlocksSubsequentBlur() {
        val lifecycle = ContentGlassBlurLifecycle()
        val release = lifecycle.release()
        assertTrue(release.firstRelease)
        assertTrue(release.recyclePendingRawNow)
        assertFalse(lifecycle.tryStartBlur())
    }
}
