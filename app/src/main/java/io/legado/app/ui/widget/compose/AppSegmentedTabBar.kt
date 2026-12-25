package io.legado.app.ui.widget.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.progressiveEdgeFade

enum class AppTabBarMode {
    EqualWidth,
    Scrollable
}

@Composable
fun AppSegmentedTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    mode: AppTabBarMode = AppTabBarMode.EqualWidth,
    palette: LegadoMiuixPalette = rememberAppDialogStyle().toMiuixPalette(),
    enabled: Boolean = true,
    glassSignature: String? = null
) {
    if (tabs.isEmpty()) return
    val context = LocalContext.current
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val outerRadius = palette.actionRadius ?: context.composeActionRadius()
    val outerShape = RoundedCornerShape(outerRadius)
    val innerShape = RoundedCornerShape(resolveSegmentedInnerRadiusDp(outerRadius.value).dp)
    val borderColor = if (isEInk) palette.primaryText else Color(UiCorner.borderLineColor(context))
    val standardStroke = AppStrokeTokens.current(AppStrokeTokens.Standard)
    val emphasisStroke = AppStrokeTokens.current(AppStrokeTokens.Emphasis)
    val colorAnimSpec = AppSpringTokens.current<Color>(AppSpringTier.Snappy)
    val haptic = rememberSemanticHaptic()

    if (mode == AppTabBarMode.Scrollable) {
        val scrollState = rememberScrollState()
        val fadeStart = if (scrollState.canScrollBackward) 8.dp else 0.dp
        val fadeEnd = if (scrollState.canScrollForward) 16.dp else 0.dp
        Row(
            modifier = modifier
                .fillMaxWidth()
                .progressiveEdgeFade(
                    Orientation.Horizontal,
                    startFadeDp = fadeStart,
                    endFadeDp = fadeEnd,
                    enabled = !isEInk && (fadeStart > 0.dp || fadeEnd > 0.dp)
                )
                .horizontalScroll(scrollState)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val targetBg = when {
                    selected && isEInk -> palette.accent
                    selected -> palette.accent.copy(alpha = 0.16f)
                    isEInk -> palette.surface
                    else -> palette.surfaceVariant
                }
                val targetFg = when {
                    !enabled -> palette.secondaryText.copy(alpha = 0.45f)
                    selected && isEInk -> palette.onAccent
                    selected -> palette.accent
                    else -> palette.primaryText
                }
                val targetBorder = when {
                    selected && isEInk -> palette.accent
                    selected -> palette.accent.copy(alpha = 0.65f)
                    else -> borderColor
                }
                val bg by animateColorAsState(targetBg, colorAnimSpec, label = "tabScrollBg")
                val fg by animateColorAsState(targetFg, colorAnimSpec, label = "tabScrollFg")
                val stroke by animateColorAsState(targetBorder, colorAnimSpec, label = "tabScrollStroke")
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = AppLayoutTokens.ControlHeightCompact)
                        .clip(outerShape)
                        .background(bg, outerShape)
                        .border(if (selected) emphasisStroke else standardStroke, stroke, outerShape)
                        .clickable(enabled = enabled, role = Role.Tab) {
                            if (index != selectedIndex) haptic(AppHapticType.Tick)
                            onSelected(index)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = fg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }

    val trackContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val targetBg = when {
                    selected && isEInk -> palette.accent
                    selected -> palette.surface
                    else -> Color.Transparent
                }
                val targetFg = when {
                    !enabled -> palette.secondaryText.copy(alpha = 0.45f)
                    selected && isEInk -> palette.onAccent
                    selected -> palette.accent
                    else -> palette.secondaryText
                }
                val bg by animateColorAsState(targetBg, colorAnimSpec, label = "tabEqBg")
                val fg by animateColorAsState(targetFg, colorAnimSpec, label = "tabEqFg")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = AppLayoutTokens.ControlHeightCompact)
                        .clip(innerShape)
                        .background(bg, innerShape)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    width = if (isEInk) emphasisStroke else standardStroke,
                                    color = if (isEInk) palette.accent else borderColor,
                                    shape = innerShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(enabled = enabled, role = Role.Tab) {
                            if (index != selectedIndex) haptic(AppHapticType.Tick)
                            onSelected(index)
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = fg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (!glassSignature.isNullOrBlank() && !isEInk) {
        val outerRadiusPx = with(LocalDensity.current) { outerRadius.toPx() }
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = outerRadiusPx,
            configSignature = glassSignature,
            requireWallpaperHost = true,
            modifier = modifier
                .fillMaxWidth()
                .clip(outerShape),
            fallback = Modifier
                .background(palette.surfaceVariant, outerShape)
                .border(standardStroke, borderColor, outerShape)
        ) {
            trackContent()
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(outerShape)
                .background(if (isEInk) palette.surface else palette.surfaceVariant, outerShape)
                .border(standardStroke, borderColor, outerShape)
        ) {
            trackContent()
        }
    }
}
