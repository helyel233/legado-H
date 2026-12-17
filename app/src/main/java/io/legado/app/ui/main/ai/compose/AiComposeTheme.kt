package io.legado.app.ui.main.ai.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.lib.theme.ResolvedThemeTokens
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.utils.ColorUtils

@Immutable
data class AiComposeColors(
    val accent: Color,
    val background: Color,
    val pageBackground: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val cardSurface: Color,
    val composerSurface: Color,
    val composerStroke: Color,
    val userBubble: Color,
    val userBubbleStroke: Color,
    val userText: Color,
    val assistantBubble: Color,
    val assistantBubbleStroke: Color,
    val processSurface: Color,
    val toolSurface: Color,
    val stroke: Color,
    val danger: Color
)

@Immutable
data class AiComposeMetrics(
    val cardRadius: Dp,
    val chipRadius: Dp,
    val strokeWidth: Dp
)

@Immutable
data class AiComposeStyle(
    val colors: AiComposeColors,
    val metrics: AiComposeMetrics
)

fun resolveAiComposeColors(tokens: ResolvedThemeTokens): AiComposeColors {
    val c = tokens.colors
    val isEInk = tokens.env.isEInk
    val baseIsLight = !tokens.env.isNight
    val accent = c.accentArgb
    val pageBackground = c.backgroundArgb
    val cardSurface = c.cardArgb
    val composerSurface = if (isEInk) {
        cardSurface
    } else {
        ColorUtils.blendColors(cardSurface, accent, if (baseIsLight) 0.06f else 0.10f)
    }
    val assistantBubble = cardSurface
    val userBubble = if (isEInk) {
        cardSurface
    } else {
        ColorUtils.blendColors(cardSurface, accent, if (baseIsLight) 0.18f else 0.28f)
    }
    val userText = when {
        isEInk -> Color(c.primaryTextArgb)
        ColorUtils.isColorLight(userBubble) -> {
            if (ColorUtils.isColorLight(c.primaryTextArgb)) Color.Black else Color(c.primaryTextArgb)
        }
        else -> {
            if (ColorUtils.isColorLight(c.onAccentArgb)) Color(c.onAccentArgb) else Color.White
        }
    }
    val processSurface = if (isEInk) cardSurface else c.mutedArgb
    val toolSurface = if (isEInk) {
        cardSurface
    } else {
        ColorUtils.blendColors(cardSurface, accent, if (baseIsLight) 0.10f else 0.14f)
    }
    val stroke = Color(c.borderArgb ?: c.dividerArgb)
    fun solid(argb: Int): Color = Color(argb).let { if (isEInk) it.copy(alpha = 1f) else it }
    return AiComposeColors(
        accent = Color(accent),
        background = solid(pageBackground),
        pageBackground = solid(pageBackground),
        primaryText = Color(c.primaryTextArgb),
        secondaryText = Color(c.secondaryTextArgb),
        cardSurface = solid(cardSurface),
        composerSurface = solid(composerSurface),
        composerStroke = stroke,
        userBubble = solid(userBubble),
        userBubbleStroke = stroke,
        userText = userText,
        assistantBubble = solid(assistantBubble),
        assistantBubbleStroke = stroke,
        processSurface = solid(processSurface),
        toolSurface = solid(toolSurface),
        stroke = stroke,
        danger = Color(c.dangerArgb)
    )
}

@Stable
fun aiComposeStyle(tokens: ResolvedThemeTokens): AiComposeStyle = AiComposeStyle(
    colors = resolveAiComposeColors(tokens),
    metrics = AiComposeMetrics(
        cardRadius = tokens.corners.panelRadiusDp.dp,
        chipRadius = tokens.corners.actionRadiusDp.dp,
        strokeWidth = 1.dp
    )
)

@Composable
fun rememberAiComposeStyle(): AiComposeStyle {
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    return remember(tokens.signature) { aiComposeStyle(tokens) }
}
