package io.legado.app.help.config

import io.legado.app.constant.PreferKey
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.putPrefBoolean
import splitties.init.appCtx

data class UiAestheticUserPrefs(
    val tactileHaptics: Boolean = true,
    val bookshelfHeroSpotlight: Boolean = true,
    val readerFloatingCapsule: Boolean = false
)

data class EffectiveUiAesthetics(
    val opticalGlassRim: Boolean,
    val tactileMotion: Boolean,
    val tactileHaptics: Boolean,
    val bookCoverCraft: Boolean,
    val bookshelfHeroSpotlight: Boolean,
    val readerFloatingCapsule: Boolean
)

/**
 * 纯 JVM 美学策略解析：光学玻璃高光、弹簧物理与书脊工艺默认直出，
 * 并在 E-Ink 与系统减弱动画下自动降级。
 */
object UiAestheticPolicy {

    fun resolveEffective(
        prefs: UiAestheticUserPrefs,
        isEInk: Boolean,
        reducedMotion: Boolean
    ): EffectiveUiAesthetics {
        if (isEInk) {
            return EffectiveUiAesthetics(
                opticalGlassRim = false,
                tactileMotion = false,
                tactileHaptics = false,
                bookCoverCraft = false,
                bookshelfHeroSpotlight = prefs.bookshelfHeroSpotlight,
                readerFloatingCapsule = false
            )
        }
        return EffectiveUiAesthetics(
            opticalGlassRim = true,
            tactileMotion = !reducedMotion,
            tactileHaptics = prefs.tactileHaptics,
            bookCoverCraft = true,
            bookshelfHeroSpotlight = prefs.bookshelfHeroSpotlight,
            readerFloatingCapsule = prefs.readerFloatingCapsule
        )
    }
}

object UiAestheticPrefs {

    var tactileHaptics: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.uiTactileHaptics, true)
        set(value) = appCtx.putPrefBoolean(PreferKey.uiTactileHaptics, value)

    var bookshelfHeroSpotlight: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.uiBookshelfHeroSpotlight, true)
        set(value) = appCtx.putPrefBoolean(PreferKey.uiBookshelfHeroSpotlight, value)

    var readerFloatingCapsule: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.uiReaderFloatingCapsule, false)
        set(value) = appCtx.putPrefBoolean(PreferKey.uiReaderFloatingCapsule, value)

    fun currentPrefs(): UiAestheticUserPrefs = UiAestheticUserPrefs(
        tactileHaptics = tactileHaptics,
        bookshelfHeroSpotlight = bookshelfHeroSpotlight,
        readerFloatingCapsule = readerFloatingCapsule
    )
}
