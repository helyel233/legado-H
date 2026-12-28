package io.legado.app.ui.widget.compose

import android.graphics.Rect as AndroidRect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.lib.theme.ResolvedThemeTokens
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.glass.ContentGlassBackdropHandle
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.OpticalGlassPolicy
import io.legado.app.ui.glass.findContentBackdropHost
import io.legado.app.ui.glass.opticalGlassRim
import io.legado.app.ui.glass.prepareContentGlassBackdrop
import io.legado.app.ui.glass.rememberGlassAvailability
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.glass.tonalSurfaceSheen

enum class AppSurfaceDomain {
    DIALOG,
    SHEET
}

internal enum class AppSurfaceMode {
    WALLPAPER_GLASS,
    CLEAR,
    CONTENT_GLASS,
    SOLID
}

internal data class AppSurfaceDecision(
    val mode: AppSurfaceMode,
    val shadow: Dp
)

/** 纯函数：只做三态与阴影决策，不依赖 Context/Bitmap，可免 Robolectric 单测。 */
internal fun resolveAppSurfaceDecision(
    domain: AppSurfaceDomain,
    tokens: ResolvedThemeTokens,
    wallpaperGlassAllowed: Boolean,
    clearAllowed: Boolean,
    hasContentBackdropHost: Boolean
): AppSurfaceDecision {
    val scope = tokens.dialog
    val mode = when {
        tokens.env.isEInk -> AppSurfaceMode.SOLID
        scope.usesGlassSampling && wallpaperGlassAllowed -> AppSurfaceMode.WALLPAPER_GLASS
        scope.isClearMode || (!scope.isCustomOverride && clearAllowed) -> AppSurfaceMode.CLEAR
        scope.usesGlassSampling && hasContentBackdropHost -> AppSurfaceMode.CONTENT_GLASS
        else -> AppSurfaceMode.SOLID
    }
    val shadow = when {
        tokens.env.isEInk -> 0.dp
        scope.isCustomOverride -> scope.shadowElevationDp.coerceAtLeast(0).dp
        else -> AppElevationTokens.Overlay
    }
    return AppSurfaceDecision(mode = mode, shadow = shadow)
}

/**
 * 共享表面态（对话框 / 底部抽屉统一材质来源）。
 *
 * 所有权规则：
 * 1. `AppSurfaceState` 拥有 `contentGlass.bitmap`，调用方只读，不得自行 `recycle()`；
 * 2. 在 [rememberAppSurfaceState] 内部使用 `DisposableEffect(contentGlass)` 回收
 *    （key 必须是 `contentGlass`，既不能是 `state` 也不能是 `Unit`）；
 * 3. 使用普通 `@Stable class`（非 `data class`），从编译器层面杜绝 `copy()` 浅拷贝共享位图；
 * 4. [AppSurfaceShell] 的形状完全由 [corners] 与 [AppDialogStyle.panelRadius] 派生，不接受外部 `shape`。
 */
@Stable
class AppSurfaceState internal constructor(
    val domain: AppSurfaceDomain,
    val glassEnabled: Boolean,
    val clearOnly: Boolean,
    internal val contentGlass: ContentGlassBackdropHandle?,
    val shadow: Dp,
    val surfaceColor: Color,
    val style: AppDialogStyle,
    val corners: SurfaceCorners,
    internal val tokens: ResolvedThemeTokens,
    internal val glassSignature: String
) {
    val hasContentGlass: Boolean
        get() = contentGlass != null
}

@Composable
fun rememberAppSurfaceState(
    domain: AppSurfaceDomain,
    corners: SurfaceCorners = SurfaceCorners.ALL,
    gravity: BackdropCropGravity = BackdropCropGravity.CENTER,
    allowWallpaperGlass: Boolean = true
): AppSurfaceState {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tokens = rememberResolvedThemeTokens()
    val dialogScope = tokens.dialog
    val style = rememberAppDialogStyle()
    val glassSignature = rememberGlassConfigSignature()

    val dialogModeOverride = dialogScope.materialMode.takeIf { dialogScope.isCustomOverride }
    val wallpaperGlassAllowed = rememberGlassAvailability(
        allowWallpaperGlass,
        dialogModeOverride,
        tokens.env.isEInk
    ) {
        allowWallpaperGlass && !tokens.env.isEInk &&
            GlassSurface.dialogGlassAllowed(context, dialogModeOverride)
    }
    val clearAllowed = rememberGlassAvailability(
        dialogModeOverride,
        dialogScope.isCustomOverride,
        tokens.env.isEInk
    ) {
        !tokens.env.isEInk && GlassSurface.dialogClearAllowed(context, dialogModeOverride)
    }
    val backdropHost = remember(context) { context.findContentBackdropHost() }

    val decision = resolveAppSurfaceDecision(
        domain = domain,
        tokens = tokens,
        wallpaperGlassAllowed = wallpaperGlassAllowed,
        clearAllowed = clearAllowed,
        hasContentBackdropHost = backdropHost != null
    )
    val glassEnabled = decision.mode == AppSurfaceMode.WALLPAPER_GLASS
    val clearOnly = decision.mode == AppSurfaceMode.CLEAR

    val contentGlass = remember(
        context,
        domain,
        decision.mode,
        backdropHost,
        dialogScope.materialMode,
        dialogScope.isCustomOverride,
        glassSignature,
        style.panelRadius,
        style.stroke,
        corners,
        gravity,
        density
    ) {
        if (decision.mode != AppSurfaceMode.CONTENT_GLASS || backdropHost == null) {
            return@remember null
        }
        val metrics = context.resources.displayMetrics
        val widthFraction = if (domain == AppSurfaceDomain.DIALOG) 0.88f else 1f
        val heightFraction = if (domain == AppSurfaceDomain.DIALOG) 0.45f else 0.55f
        val contentRimEnabled = OpticalGlassPolicy.resolveRimSpec(
            glassActive = true,
            isDark = tokens.env.isNight,
            isEInk = tokens.env.isEInk
        ).enabled
        prepareContentGlassBackdrop(
            context = context,
            host = backdropHost,
            targetWidthPx = (metrics.widthPixels * widthFraction).toInt().coerceAtLeast(1),
            targetHeightPx = (metrics.heightPixels * heightFraction).toInt().coerceAtLeast(1),
            cornerRadiusPx = with(density) { style.panelRadius.toPx() },
            corners = corners,
            gravity = gravity,
            strokeColor = style.stroke.toArgb(),
            strokeWidthPx = if (contentRimEnabled) 0 else with(density) { 1.dp.roundToPx() }.coerceAtLeast(1),
            modeOverride = dialogScope.materialMode.takeIf { dialogScope.isCustomOverride },
            includeClearShell = false
        )
    }

    val blurScope = rememberCoroutineScope()
    LaunchedEffect(contentGlass, blurScope) {
        contentGlass?.attachFallbackScope(blurScope)
        contentGlass?.completeBlurIfNeeded()
    }

    DisposableEffect(contentGlass) {
        onDispose { contentGlass?.release() }
    }

    val containerSurfaceColor = when {
        glassEnabled || contentGlass != null -> Color.Unspecified
        clearOnly -> style.clearSurface
        else -> style.surface
    }

    return remember(
        domain,
        glassEnabled,
        clearOnly,
        contentGlass,
        decision.shadow,
        containerSurfaceColor,
        style,
        corners,
        tokens,
        glassSignature
    ) {
        AppSurfaceState(
            domain = domain,
            glassEnabled = glassEnabled,
            clearOnly = clearOnly,
            contentGlass = contentGlass,
            shadow = decision.shadow,
            surfaceColor = containerSurfaceColor,
            style = style,
            corners = corners,
            tokens = tokens,
            glassSignature = glassSignature
        )
    }
}

@Composable
fun AppSurfaceShell(
    state: AppSurfaceState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val style = state.style
    val dialogScope = state.tokens.dialog
    val frameShape: Shape = when (state.corners) {
        SurfaceCorners.NONE -> RectangleShape
        SurfaceCorners.ALL -> RoundedCornerShape(style.panelRadius)
        SurfaceCorners.TOP -> RoundedCornerShape(
            topStart = style.panelRadius,
            topEnd = style.panelRadius
        )
    }
    val shadowModifier = if (state.shadow > 0.dp) {
        Modifier.shadow(state.shadow, frameShape, clip = false)
    } else {
        Modifier
    }

    val isGlassSurface = state.glassEnabled || state.contentGlass != null
    val rimSpec = OpticalGlassPolicy.resolveRimSpec(
        glassActive = isGlassSurface,
        isDark = state.tokens.env.isNight,
        isEInk = state.tokens.env.isEInk
    )
    val rimStroke = AppStrokeTokens.current(AppStrokeTokens.Standard)
    val sheenAlpha = OpticalGlassPolicy.resolveTonalSheenAlpha(
        isDark = state.tokens.env.isNight,
        glassActive = isGlassSurface || state.clearOnly,
        isEInk = state.tokens.env.isEInk
    )

    CompositionLocalProvider(
        LocalLegadoTokens provides state.tokens,
        LocalLayoutTokens provides state.tokens.layout,
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = style.bodyFontFamily),
        LocalMiuixContainerSurfaceColor provides state.surfaceColor
    ) {
        when {
            state.glassEnabled -> {
                // shortcut: GlassPanel 只按四边圆角画描边，1D 引入 SHEET + SurfaceCorners.TOP 且走壁纸玻璃时需透传 corners。
                GlassPanel(
                    domain = GlassSamplingDomain.WALLPAPER,
                    cornerRadiusPx = with(density) { style.panelRadius.toPx() },
                    configSignature = "${state.glassSignature}|dlg=${dialogScope.materialMode}:${dialogScope.alphaPercent}:${dialogScope.panelRadiusDp}",
                    // 独立窗口按屏幕对齐采样；底抽屉如全屏宽度，屏幕对齐与窗口对齐一致。
                    screenAligned = true,
                    modeOverride = dialogScope.materialMode.takeIf { dialogScope.isCustomOverride },
                    strokeAlphaFraction = if (rimSpec.enabled) 0f else 1f,
                    modifier = modifier
                        .clip(frameShape)
                        .opticalGlassRim(frameShape, style.stroke, rimSpec, rimStroke)
                ) {
                    ShellBodyContainer(
                        state = state,
                        shape = frameShape,
                        surfaceColor = Color.Transparent,
                        contentPadding = contentPadding,
                        content = content
                    )
                }
            }
            state.contentGlass != null -> {
                Box(
                    modifier = modifier
                        .then(shadowModifier)
                        .clip(frameShape)
                        .drawBehind {
                            @Suppress("UNUSED_VARIABLE")
                            val frameTick = state.contentGlass.backdropVersion
                            val drawable = state.contentGlass.drawable
                            drawable.bounds = AndroidRect(
                                0,
                                0,
                                size.width.toInt().coerceAtLeast(1),
                                size.height.toInt().coerceAtLeast(1)
                            )
                            drawIntoCanvas { canvas -> drawable.draw(canvas.nativeCanvas) }
                        }
                        .opticalGlassRim(frameShape, style.stroke, rimSpec, rimStroke)
                ) {
                    ShellBodyContainer(
                        state = state,
                        shape = frameShape,
                        surfaceColor = Color.Transparent,
                        contentPadding = contentPadding,
                        content = content
                    )
                }
            }
            else -> {
                ShellBodyContainer(
                    state = state,
                    shape = frameShape,
                    surfaceColor = state.surfaceColor,
                    contentPadding = contentPadding,
                    border = BorderStroke(AppStrokeTokens.Standard, style.stroke),
                    modifier = modifier
                        .then(shadowModifier)
                        .tonalSurfaceSheen(frameShape, sheenAlpha),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun ShellBodyContainer(
    state: AppSurfaceState,
    shape: Shape,
    surfaceColor: Color,
    contentPadding: PaddingValues,
    border: BorderStroke? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = surfaceColor,
        contentColor = state.style.primaryText,
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        CompositionLocalProvider(LocalContentColor provides state.style.primaryText) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}
