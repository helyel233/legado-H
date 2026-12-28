package io.legado.app.ui.glass

internal enum class ContentGlassPipelineMode {
    GPU_LIQUID,
    ASYNC_SOFTWARE_BLUR,
    SKIP
}

/**
 * Pure-JVM decision policy for content-domain glass backdrop rendering.
 * Keeps `blurDp <= 0f` opt-out semantics intact and prefers API 33+ GPU blur.
 */
internal object ContentGlassPipelinePolicy {

    private const val GPU_LIQUID_MIN_SDK = 33

    fun selectMode(
        sdkInt: Int,
        blurDp: Float,
        softwareBlurRadius: Int
    ): ContentGlassPipelineMode {
        if (blurDp <= 0f || softwareBlurRadius <= 0) return ContentGlassPipelineMode.SKIP
        return if (sdkInt >= GPU_LIQUID_MIN_SDK) {
            ContentGlassPipelineMode.GPU_LIQUID
        } else {
            ContentGlassPipelineMode.ASYNC_SOFTWARE_BLUR
        }
    }

    fun computeGpuBlurSigmaPx(blurDp: Float, density: Float): Float {
        if (blurDp <= 0f || density <= 0f) return 0f
        return blurDp * density
    }
}

internal enum class BlurFinishAction {
    COMMIT_BLURRED,
    DISCARD_AND_RECYCLE_ALL,
    KEEP_EXISTING
}

internal data class ReleaseDecision(
    val firstRelease: Boolean,
    val recyclePendingRawNow: Boolean
)

/**
 * Pure-JVM lifecycle state machine for [ContentGlassBackdropHandle].
 * Encapsulates single-shot AGSL fallback and release-vs-in-flight blur races.
 */
internal class ContentGlassBlurLifecycle {
    private var disposed = false
    private var blurStarted = false
    private var blurInFlight = false
    private var fallbackRequested = false
    private var fallbackLaunched = false

    @Synchronized
    fun isDisposed(): Boolean = disposed

    @Synchronized
    fun requestFallback(hasScope: Boolean): Boolean {
        fallbackRequested = true
        if (disposed || !hasScope || fallbackLaunched) return false
        fallbackLaunched = true
        return true
    }

    @Synchronized
    fun attachScope(): Boolean {
        if (disposed || !fallbackRequested || fallbackLaunched) return false
        fallbackLaunched = true
        return true
    }

    @Synchronized
    fun tryStartBlur(): Boolean {
        if (disposed || blurStarted) return false
        blurStarted = true
        blurInFlight = true
        return true
    }

    @Synchronized
    fun abortBlur(): Boolean {
        blurInFlight = false
        return disposed
    }

    @Synchronized
    fun finishBlur(hasValidBlurred: Boolean): BlurFinishAction {
        blurInFlight = false
        return when {
            disposed -> BlurFinishAction.DISCARD_AND_RECYCLE_ALL
            hasValidBlurred -> BlurFinishAction.COMMIT_BLURRED
            else -> BlurFinishAction.KEEP_EXISTING
        }
    }

    @Synchronized
    fun release(): ReleaseDecision {
        if (disposed) {
            return ReleaseDecision(firstRelease = false, recyclePendingRawNow = false)
        }
        disposed = true
        return ReleaseDecision(firstRelease = true, recyclePendingRawNow = !blurInFlight)
    }
}
