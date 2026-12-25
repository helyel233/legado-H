package io.legado.app.ui.widget.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.legado.app.lib.theme.ResolvedLayoutTokens
import io.legado.app.lib.theme.ResolvedThemeTokens
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface

/**
 * 全 App Compose 共享的运行时视觉 Token 快照。
 * 由 [LegadoComposeTheme] 统一注入；未包裹时为 null。
 */
val LocalLegadoTokens = staticCompositionLocalOf<ResolvedThemeTokens?> { null }

/**
 * 动态布局密度与空间基准 Token（由 @layout densityScale 编译产出）。
 */
val LocalLayoutTokens = staticCompositionLocalOf<ResolvedLayoutTokens> {
    ResolvedLayoutTokens.fromDensityScale(1f)
}

/** 系统减弱动画状态（由 [LegadoComposeTheme] 随 ON_RESUME 刷新，避免控件级重复 Binder 查询）。 */
val LocalReducedMotion = staticCompositionLocalOf<Boolean?> { null }

/**
 * 统一的 Compose 主题契约（颜色 / 圆角 / 字体 / 运行时 Token）。
 *
 * - 支持 Compose 页面零 `recreate()` 实时热更；
 * - 常规屏通过 [animateColorAsState] 平滑过渡，墨水屏强制 `0ms` 直切（E-Ink 红线）。
 * - 幂等守卫：若外层已经注入过 [LocalLegadoTokens]，则直接透传 [content]。
 */
@Composable
fun LegadoComposeTheme(content: @Composable () -> Unit) {
    if (LocalLegadoTokens.current != null) {
        content()
        return
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reducedMotion by remember(context) { mutableStateOf(isSystemReducedMotion(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reducedMotion = isSystemReducedMotion(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val tokens = rememberResolvedThemeTokens()
    val bodyFamily = remember(context, tokens.paletteSignature) { FontFamily(context.uiTypeface()) }
    val titleFamily = remember(context, tokens.paletteSignature) { FontFamily(context.titleTypeface()) }
    val targetColorScheme = remember(tokens.signature) { tokens.toMaterialColorScheme() }
    val animatedColorScheme = animateColorScheme(
        target = targetColorScheme,
        durationMs = tokens.transitionDurationMs(AppMotionTokens.NormalMs)
    )
    val shapes = remember(tokens.corners) { tokens.toMaterialShapes() }
    val themedTypography = remember(bodyFamily, titleFamily) {
        AppTypography.create(bodyFamily, titleFamily)
    }
    MaterialTheme(
        colorScheme = animatedColorScheme,
        shapes = shapes,
        typography = themedTypography
    ) {
        CompositionLocalProvider(
            LocalLegadoTokens provides tokens,
            LocalLayoutTokens provides tokens.layout,
            LocalReducedMotion provides reducedMotion,
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = bodyFamily)
        ) {
            content()
        }
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme, durationMs: Int): ColorScheme {
    if (durationMs <= 0) return target
    val spec = remember(durationMs) { tween<Color>(durationMillis = durationMs) }
    val primary by animateColorAsState(target.primary, animationSpec = spec, label = "themePrimary")
    val onPrimary by animateColorAsState(target.onPrimary, animationSpec = spec, label = "themeOnPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, animationSpec = spec, label = "themePrimaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, animationSpec = spec, label = "themeOnPrimaryContainer")
    val background by animateColorAsState(target.background, animationSpec = spec, label = "themeBackground")
    val onBackground by animateColorAsState(target.onBackground, animationSpec = spec, label = "themeOnBackground")
    val surface by animateColorAsState(target.surface, animationSpec = spec, label = "themeSurface")
    val onSurface by animateColorAsState(target.onSurface, animationSpec = spec, label = "themeOnSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, animationSpec = spec, label = "themeSurfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, animationSpec = spec, label = "themeOnSurfaceVariant")
    val outline by animateColorAsState(target.outline, animationSpec = spec, label = "themeOutline")
    val outlineVariant by animateColorAsState(target.outlineVariant, animationSpec = spec, label = "themeOutlineVariant")
    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = surfaceVariant,
        onSecondaryContainer = onSurface,
        tertiary = primary,
        onTertiary = onPrimary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant
    )
}
