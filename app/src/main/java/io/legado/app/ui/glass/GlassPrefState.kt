package io.legado.app.ui.glass

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.legado.app.constant.PreferKey
import io.legado.app.ui.main.explore.EXPLORE_GLASS_PREF_KEYS
import io.legado.app.utils.defaultSharedPreferences

internal val GLASS_RELEVANT_PREF_KEYS: Set<String> = EXPLORE_GLASS_PREF_KEYS + setOf(
    PreferKey.bgImage,
    PreferKey.bgImageN,
    PreferKey.bgImageBlurring,
    PreferKey.bgImageNBlurring,
    PreferKey.bgImageCrop,
    PreferKey.bgImageNCrop,
    PreferKey.bgImageTransform,
    PreferKey.bgImageTransformN,
    PreferKey.topBarBgImage,
    PreferKey.topBarBgImageN,
    PreferKey.panelBgImage,
    PreferKey.panelBgImageN,
    PreferKey.themeMode,
    PreferKey.eInkMode,
    PreferKey.uiCornerScale,
    PreferKey.uiCornerScaleN,
    PreferKey.uiCornerEffectLevel,
    PreferKey.uiLayoutAlpha,
    PreferKey.uiLayoutAlphaN,
    PreferKey.dialogAlpha,
    PreferKey.dialogAlphaN,
    PreferKey.panelBorderColor,
    PreferKey.panelBorderColorN,
    PreferKey.panelBorderAlpha,
    PreferKey.panelBorderAlphaN,
    PreferKey.scopeOverrideTopBar,
    PreferKey.scopeOverrideBottomBar,
    PreferKey.scopeOverrideBookshelfCard,
    PreferKey.scopeOverrideDialog,
    PreferKey.useLegacyTokenPipeline,
    PreferKey.activeDayArtPackageId,
    PreferKey.activeNightArtPackageId,
    PreferKey.activeDayParamPackageId,
    PreferKey.activeNightParamPackageId,
    PreferKey.currentArtPackageId,
    PreferKey.currentParamPackageId,
    PreferKey.paramPackageDirty,
    PreferKey.paramPackageDirtyN,
    PreferKey.bottomBarEffectMode
)

/** Process-level single listener for glass/wallpaper/theme/e-ink/corner preference changes. */
internal object GlassPrefState {

    var version by mutableIntStateOf(0)
        private set

    @Volatile private var registered = false

    // Keep a strong reference because SharedPreferencesImpl stores listeners in a WeakHashMap.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        onPreferenceChanged(key)
    }

    fun ensureRegistered(context: Context) {
        if (registered) return
        synchronized(this) {
            if (registered) return
            context.applicationContext.defaultSharedPreferences
                .registerOnSharedPreferenceChangeListener(listener)
            registered = true
        }
    }

    internal fun isRelevantKey(key: String?): Boolean =
        key == null || key in GLASS_RELEVANT_PREF_KEYS

    internal fun onPreferenceChanged(key: String?) {
        if (!isRelevantKey(key)) return
        val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull()
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            version += 1
        } else {
            Handler(mainLooper).post { version += 1 }
        }
    }
}
