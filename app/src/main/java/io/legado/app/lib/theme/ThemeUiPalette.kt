package io.legado.app.lib.theme

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

data class ThemeUiPalette(
    @param:ColorInt val cardColor: Int,
    @param:ColorInt val mutedColor: Int,
    @param:ColorInt val searchFieldBackgroundColor: Int,
    @param:ColorInt val tabBackgroundColor: Int,
    @param:ColorInt val shelfColor: Int,
    @param:ColorInt val dividerColor: Int,
    val hasCustomCardColor: Boolean,
    val hasCustomMutedColor: Boolean,
    val signature: String
)

private val themeUiColorKeys = listOf(
    PreferKey.themeCardColor,
    PreferKey.themeCardColorN,
    PreferKey.themeMutedColor,
    PreferKey.themeMutedColorN,
    PreferKey.themeSearchFieldBackgroundColor,
    PreferKey.themeSearchFieldBackgroundColorN,
    PreferKey.themeTabBackgroundColor,
    PreferKey.themeTabBackgroundColorN,
    PreferKey.themeShelfColor,
    PreferKey.themeShelfColorN
)
private val themeUiShapeKeys = listOf(
    PreferKey.panelBorderColor,
    PreferKey.panelBorderColorN,
    PreferKey.panelBorderAlpha,
    PreferKey.panelBorderAlphaN,
    PreferKey.panelBgImage,
    PreferKey.panelBgImageN,
    PreferKey.panelBgScaleType,
    PreferKey.panelBgScaleTypeN,
    PreferKey.panelBgTransform,
    PreferKey.panelBgTransformN,
    PreferKey.uiCornerScale,
    PreferKey.uiCornerScaleN,
    PreferKey.uiCornerSearchFollow,
    PreferKey.uiCornerSearchFollowN,
    PreferKey.uiCornerReplyFollow,
    PreferKey.uiCornerReplyFollowN,
    PreferKey.uiLayoutAlpha,
    PreferKey.uiLayoutAlphaN,
    PreferKey.uiCornerEffectLevel,
    PreferKey.dialogAlpha,
    PreferKey.dialogAlphaN,
    PreferKey.themeCardShadow,
    PreferKey.themeCardShadowN,
    PreferKey.themeCardBackgroundBlur,
    PreferKey.themeCardBackgroundBlurN,
    PreferKey.themeExploreGlassBlur,
    PreferKey.themeExploreGlassBlurN,
    PreferKey.bookCoverShadow
)
private val themeUiTypographyKeys = listOf(
    PreferKey.fontScale,
    PreferKey.fontScaleN,
    PreferKey.uiFontPath,
    PreferKey.uiFontPathN,
    PreferKey.titleFontPath,
    PreferKey.titleFontPathN,
    PreferKey.uiFontColor,
    PreferKey.uiFontColorN,
    PreferKey.titleFontColor,
    PreferKey.titleFontColorN
)
private val themeUiDependencyKeySet = (
    themeUiColorKeys + themeUiShapeKeys + themeUiTypographyKeys + listOf(
        PreferKey.themeMode,
        PreferKey.eInkMode,
        PreferKey.activeDayArtPackageId,
        PreferKey.activeNightArtPackageId,
        PreferKey.activeDayParamPackageId,
        PreferKey.activeNightParamPackageId,
        PreferKey.activeDayCoverSlotPackageId,
        PreferKey.activeNightCoverSlotPackageId,
        PreferKey.currentArtPackageId,
        PreferKey.currentParamPackageId,
        PreferKey.currentCoverSlotPackageId,
        PreferKey.coverSlotLocked,
        PreferKey.defaultGroupCover,
        PreferKey.defaultGroupCoverDark,
        PreferKey.coverCollectionTargetDay,
        PreferKey.coverCollectionTargetNight,
        PreferKey.paramPackageDirty,
        PreferKey.paramPackageDirtyN,
        PreferKey.bgImage,
        PreferKey.bgImageN,
        PreferKey.topBarBgImage,
        PreferKey.topBarBgImageN,
        PreferKey.topBarWallpaperAlpha,
        PreferKey.topBarWallpaperAlphaN,
        PreferKey.uiDensityScale,
        PreferKey.scopeOverrideTopBar,
        PreferKey.scopeOverrideBottomBar,
        PreferKey.scopeOverrideBookshelfCard,
        PreferKey.scopeOverrideDialog,
        PreferKey.useLegacyTokenPipeline,
        PreferKey.cPrimary,
        PreferKey.cAccent,
        PreferKey.cBackground,
        PreferKey.cBBackground,
        PreferKey.cNPrimary,
        PreferKey.cNAccent,
        PreferKey.cNBackground,
        PreferKey.cNBBackground
    )
).toSet()

fun Context.themeUiPalette(): ThemeUiPalette {
    val customCardColor = themeColorOrNull(PreferKey.themeCardColor)
    val customMutedColor = themeColorOrNull(PreferKey.themeMutedColor)
    return ThemeUiPalette(
        cardColor = customCardColor ?: themeCardColorOrDefault(),
        mutedColor = customMutedColor ?: themeMutedColorOrDefault(),
        searchFieldBackgroundColor = themeSearchFieldBackgroundColorOrDefault(),
        tabBackgroundColor = themeTabBackgroundColorOrDefault(),
        shelfColor = themeShelfColorOrDefault(),
        dividerColor = themeDividerColorOrDefault(),
        hasCustomCardColor = customCardColor != null,
        hasCustomMutedColor = customMutedColor != null,
        signature = themeUiSignature()
    )
}

/**
 * 进程级签名/色板缓存：
 * themeUiSignature() 约 40 次 SP 读取 + 1 次面板背景图文件 stat，
 * 书架格子/列表项每个都会调用一次，缓存后只有偏好真正变化时才重算。
 * 失效依赖单一全局 SP 监听，与 rememberThemeUiPalette 内的监听使用同一套依赖键。
 */
private object ThemeUiSignatureCache {
    @Volatile
    var signature: String? = null

    @Volatile
    var palette: ThemeUiPalette? = null

    /**
     * 签名同时依赖"当前是否夜间"。themeMode 为"跟随系统"时该值来自 Configuration，
     * 系统切深浅色不一定伴随偏好写入事件，因此读取时额外比对，避免缓存永久陈旧。
     */
    @Volatile
    private var cachedNight: Boolean = false

    private val listenersRegistered = AtomicBoolean(false)

    var batchRevision by mutableIntStateOf(0)
        private set

    fun bumpBatchRevision() {
        batchRevision += 1
    }

    fun ensureListeners(context: Context) {
        if (!listenersRegistered.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (PrefBatchTransaction.isInBatch) {
                return@OnSharedPreferenceChangeListener
            }
            if (key == null || key in themeUiDependencyKeySet ||
                key == ThemeStorePrefKeys.VALUES_CHANGED
            ) {
                invalidate()
            }
        }
        appContext.defaultSharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        ThemeStore.prefs(appContext).registerOnSharedPreferenceChangeListener(listener)
    }

    fun invalidate() {
        synchronized(this) {
            signature = null
            palette = null
            ThemeTokenCompiler.invalidateCache()
        }
    }

    fun cachedSignature(): String? {
        val cached = signature ?: return null
        return cached.takeIf { cachedNight == AppConfig.isNightTheme }
    }

    fun store(signature: String, night: Boolean) {
        this.cachedNight = night
        this.signature = signature
    }
}

fun Context.themeUiSignatureCached(): String {
    ThemeUiSignatureCache.ensureListeners(this)
    val night = AppConfig.isNightTheme
    ThemeUiSignatureCache.cachedSignature()?.let { return it }
    return synchronized(ThemeUiSignatureCache) {
        ThemeUiSignatureCache.cachedSignature() ?: themeUiSignature().also {
            ThemeUiSignatureCache.store(it, night)
        }
    }
}

internal fun ensureThemeUiSignatureListeners(context: Context) {
    ThemeUiSignatureCache.ensureListeners(context)
}

internal fun currentThemeUiBatchRevision(): Int = ThemeUiSignatureCache.batchRevision

internal fun bumpThemeUiBatchRevision() {
    val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull()
    val isMain = mainLooper == null || Looper.myLooper() == mainLooper
    if (isMain) {
        ThemeUiSignatureCache.bumpBatchRevision()
        Snapshot.sendApplyNotifications()
    } else {
        Handler(mainLooper).post {
            ThemeUiSignatureCache.bumpBatchRevision()
            Snapshot.sendApplyNotifications()
        }
    }
}

/**
 * 批量事务退出后强制重算一次 signature 与 palette 缓存，
 * 对批窗口内跨线程的 SP 写入实现自愈，并通过 [batchRevision] 通知 Compose 订阅者立即同步。
 */
fun Context.recomputeThemeUiSignatureAfterBatch(): String {
    ThemeUiSignatureCache.ensureListeners(this)
    val night = AppConfig.isNightTheme
    val computed = synchronized(ThemeUiSignatureCache) {
        ThemeUiSignatureCache.invalidate()
        themeUiSignature().also {
            ThemeUiSignatureCache.store(it, night)
        }
    }
    bumpThemeUiBatchRevision()
    return computed
}

fun Context.themeUiPaletteCached(): ThemeUiPalette {
    val signature = themeUiSignatureCached()
    ThemeUiSignatureCache.palette?.takeIf { it.signature == signature }?.let { return it }
    return synchronized(ThemeUiSignatureCache) {
        ThemeUiSignatureCache.palette
            ?.takeIf { it.signature == signature }
            ?: themeUiPalette().also { ThemeUiSignatureCache.palette = it }
    }
}

@Composable
fun rememberThemeUiPalette(): ThemeUiPalette {
    val context = LocalContext.current
    // 签名/色板走进程级缓存（见 ThemeUiSignatureCache），
    // 每个调用点只在缓存失效或批事务退出（batchRevision 递增）时才同步最新签名
    val batchRevision = ThemeUiSignatureCache.batchRevision
    var prefRevision by remember(context) {
        mutableIntStateOf(0)
    }
    DisposableEffect(context) {
        val defaultPrefs = context.defaultSharedPreferences
        val themeStorePrefs = ThemeStore.prefs(context)
        val defaultListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (!PrefBatchTransaction.isInBatch &&
                (key == null || key in themeUiDependencyKeySet)
            ) {
                prefRevision += 1
            }
        }
        val themeStoreListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (!PrefBatchTransaction.isInBatch && key == ThemeStorePrefKeys.VALUES_CHANGED) {
                prefRevision += 1
            }
        }
        defaultPrefs.registerOnSharedPreferenceChangeListener(defaultListener)
        themeStorePrefs.registerOnSharedPreferenceChangeListener(themeStoreListener)
        onDispose {
            defaultPrefs.unregisterOnSharedPreferenceChangeListener(defaultListener)
            themeStorePrefs.unregisterOnSharedPreferenceChangeListener(themeStoreListener)
        }
    }
    val signature = remember(context, prefRevision, batchRevision) {
        context.themeUiSignatureCached()
    }
    return remember(context, signature) {
        context.themeUiPaletteCached()
    }
}

fun Context.themeUiSignature(): String {
    val themeMode = getPrefString(PreferKey.themeMode, "0")
    val rawPrefs = themeUiColorKeys.joinToString("|") { key ->
        "${key}=${getPrefString(key).orEmpty()}"
    }
    val shapePrefs = listOf(
        "border=${getPrefString(PreferKey.panelBorderColor).orEmpty()}",
        "borderN=${getPrefString(PreferKey.panelBorderColorN).orEmpty()}",
        "borderAlpha=${getPrefInt(PreferKey.panelBorderAlpha, 100)}",
        "borderAlphaN=${getPrefInt(PreferKey.panelBorderAlphaN, 100)}",
        "corner=${getPrefString(ThemeRuntimeKeys.uiCornerScale(), "1").orEmpty()}",
        "searchFollow=${AppConfig.uiCornerSearchFollow}",
        "replyFollow=${AppConfig.uiCornerReplyFollow}",
        "layoutAlpha=${AppConfig.uiLayoutAlpha}",
        "dialogAlpha=${AppConfig.dialogAlpha}",
        "cardShadow=${getPrefInt(ThemeRuntimeKeys.themeCardShadow(), -1)}",
                "cardBackgroundBlur=${getPrefInt(ThemeRuntimeKeys.themeCardBackgroundBlur(), -1)}",
                "exploreGlassBlur=${getPrefInt(ThemeRuntimeKeys.themeExploreGlassBlur(), -1)}",
        "bookCoverShadow=${AppConfig.bookCoverShadow}",
        "fontScale=${getPrefInt(ThemeRuntimeKeys.fontScale(), 0)}",
        "uiFont=${fileStamp(getPrefString(ThemeRuntimeKeys.uiFontPath()).orEmpty())}",
        "titleFont=${fileStamp(getPrefString(ThemeRuntimeKeys.titleFontPath()).orEmpty())}",
        "uiFontColor=${getPrefString(ThemeRuntimeKeys.uiFontColor()).orEmpty()}",
        "titleFontColor=${getPrefString(ThemeRuntimeKeys.titleFontColor()).orEmpty()}",
        "panelImage=${themePanelImageSignature()}",
        "densityScale=${getPrefString(PreferKey.uiDensityScale, "1.0").orEmpty()}",
        "legacyToken=${getPrefBoolean(PreferKey.useLegacyTokenPipeline, false)}",
        "scopeTop=${getPrefString(PreferKey.scopeOverrideTopBar).orEmpty()}",
        "scopeBot=${getPrefString(PreferKey.scopeOverrideBottomBar).orEmpty()}",
        "scopeCard=${getPrefString(PreferKey.scopeOverrideBookshelfCard).orEmpty()}",
        "scopeDlg=${getPrefString(PreferKey.scopeOverrideDialog).orEmpty()}",
        "topBg=${getPrefString(PreferKey.topBarBgImage).orEmpty()}|${getPrefString(PreferKey.topBarBgImageN).orEmpty()}|${getPrefInt(PreferKey.topBarWallpaperAlpha, 100)}|${getPrefInt(PreferKey.topBarWallpaperAlphaN, 100)}"
    ).joinToString("|")
    val computedColors = listOf(
        "card=${themeCardColorOrDefault()}",
        "muted=${themeMutedColorOrDefault()}",
        "search=${themeSearchFieldBackgroundColorOrDefault()}",
        "tab=${themeTabBackgroundColorOrDefault()}",
        "shelf=${themeShelfColorOrDefault()}",
        "divider=${themeDividerColorOrDefault()}"
    ).joinToString("|")
    val activePkgSig = listOf(
        "dArt=${getPrefString(PreferKey.activeDayArtPackageId).orEmpty()}",
        "nArt=${getPrefString(PreferKey.activeNightArtPackageId).orEmpty()}",
        "dParam=${getPrefString(PreferKey.activeDayParamPackageId).orEmpty()}",
        "nParam=${getPrefString(PreferKey.activeNightParamPackageId).orEmpty()}",
        "dCover=${getPrefString(PreferKey.activeDayCoverSlotPackageId).orEmpty()}",
        "nCover=${getPrefString(PreferKey.activeNightCoverSlotPackageId).orEmpty()}",
        "cArt=${getPrefString(PreferKey.currentArtPackageId).orEmpty()}",
        "cParam=${getPrefString(PreferKey.currentParamPackageId).orEmpty()}",
        "cCover=${getPrefString(PreferKey.currentCoverSlotPackageId).orEmpty()}",
        "cLock=${getPrefBoolean(PreferKey.coverSlotLocked, false)}",
        "cTarget=${getPrefString(if (AppConfig.isNightTheme) PreferKey.coverCollectionTargetNight else PreferKey.coverCollectionTargetDay).orEmpty()}",
        "dirty=${getPrefBoolean(if (AppConfig.isNightTheme) PreferKey.paramPackageDirtyN else PreferKey.paramPackageDirty, false)}"
    ).joinToString("|")
    return "mode=$themeMode|night=${AppConfig.isNightTheme}|eInk=${AppConfig.isEInkMode}|themeStore=${ThemeStore.valuesChanged(this)}|$activePkgSig|$rawPrefs|$shapePrefs|$computedColors"
}

fun fileStamp(path: String): String {
    val trimmed = path.trim()
    if (trimmed.isEmpty() ||
        trimmed.startsWith("http", ignoreCase = true) ||
        trimmed.startsWith("content://", ignoreCase = true)
    ) {
        return path
    }
    val file = File(trimmed)
    return if (file.isFile) {
        "$trimmed#${file.length()}:${file.lastModified()}"
    } else {
        path
    }
}

private fun Context.themePanelImageSignature(): String {
    val imageKey = if (AppConfig.isNightTheme) PreferKey.panelBgImageN else PreferKey.panelBgImage
    val scaleKey = if (AppConfig.isNightTheme) PreferKey.panelBgScaleTypeN else PreferKey.panelBgScaleType
    val transformKey = if (AppConfig.isNightTheme) PreferKey.panelBgTransformN else PreferKey.panelBgTransform
    val path = getPrefString(imageKey).orEmpty()
    val mode = getPrefString(scaleKey).orEmpty()
    val transform = getPrefString(transformKey).orEmpty()
    val fileKey = fileStamp(path)
    return "$fileKey|$mode|$transform|${UiCorner.layoutAlpha()}"
}

@ColorInt
fun Context.themeCardColorOrDefault(): Int {
    themeColorOrNull(PreferKey.themeCardColor)?.let { return it }
    // 使用 ThemeStore.backgroundColor 跳过壁纸透明旁路，确保开启壁纸时也能派生出实色主题卡片
    return SurfaceHierarchyDerivation.deriveCardColor(
        backgroundArgb = ThemeStore.backgroundColor(this),
        isNight = AppConfig.isNightTheme,
        isEInk = AppConfig.isEInkMode
    )
}

@ColorInt
fun Context.themeMutedColorOrDefault(): Int {
    themeColorOrNull(PreferKey.themeMutedColor)?.let { return it }
    return SurfaceHierarchyDerivation.deriveSlotColor(
        cardArgb = themeCardColorOrDefault(),
        accentArgb = accentColor,
        isNight = AppConfig.isNightTheme,
        isEInk = AppConfig.isEInkMode
    )
}

@ColorInt
fun Context.themeSearchFieldBackgroundColorOrDefault(): Int {
    return themeColorOrNull(PreferKey.themeSearchFieldBackgroundColor)
        ?: themeMutedColorOrDefault()
}

@ColorInt
fun Context.themeSearchFieldBackgroundColorOrNull(): Int? {
    return themeColorOrNull(PreferKey.themeSearchFieldBackgroundColor)
}

@ColorInt
fun Context.themeTabBackgroundColorOrDefault(): Int {
    return themeColorOrNull(PreferKey.themeTabBackgroundColor)
        ?: themeMutedColorOrDefault()
}

@ColorInt
fun Context.themeShelfColorOrDefault(): Int {
    return themeColorOrNull(PreferKey.themeShelfColor) ?: backgroundColor
}

@ColorInt
fun Context.themeDividerColorOrDefault(): Int {
    if (!hasCustomThemeSurfaceColors()) {
        return ContextCompat.getColor(this, R.color.bg_divider_line)
    }
    val surface = themeCardColorOrDefault()
    val edge = if (ColorUtils.isColorLight(surface)) Color.BLACK else Color.WHITE
    return ColorUtils.withAlpha(edge, if (ColorUtils.isColorLight(surface)) 0.10f else 0.16f)
}

fun Context.hasCustomThemeSurfaceColors(): Boolean {
    return themeColorOrNull(PreferKey.themeCardColor) != null ||
        themeColorOrNull(PreferKey.themeMutedColor) != null
}

@ColorInt
fun Context.themeColorOrDefault(key: String, @ColorRes defaultColor: Int): Int {
    return themeColorOrNull(key) ?: ContextCompat.getColor(this, defaultColor)
}

@ColorInt
fun Context.themeColorOrNull(key: String): Int? {
    return getPrefString(ThemeRuntimeKeys.activeColorKey(key)).toThemeColorIntOrNull()
}

@ColorInt
private fun String?.toThemeColorIntOrNull(): Int? {
    val raw = this?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val normalized = raw.normalizedThemeColorString() ?: return null
    return runCatching {
        normalized.toColorInt()
    }.getOrNull()?.let {
        Color.rgb(Color.red(it), Color.green(it), Color.blue(it))
    }
}

private fun String.normalizedThemeColorString(): String? {
    val value = trim()
    val withoutPrefix = value
        .removePrefix("#")
        .removePrefix("0x")
        .removePrefix("0X")
    val isHex = withoutPrefix.isNotEmpty() && withoutPrefix.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    if (!isHex) {
        return value
    }
    val argb = when (withoutPrefix.length) {
        3 -> "FF" + withoutPrefix.map { "$it$it" }.joinToString("")
        4 -> withoutPrefix.map { "$it$it" }.joinToString("")
        6 -> "FF$withoutPrefix"
        8 -> withoutPrefix
        else -> return null
    }
    return "#${argb.uppercase()}"
}
