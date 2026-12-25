package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.OpticalGlassPolicy
import io.legado.app.ui.glass.rememberGlassAvailability
import io.legado.app.ui.glass.tonalSurfaceSheen
import io.legado.app.ui.main.GlassMaterialPreset

@Composable
fun AppBottomActionBar(
    modifier: Modifier = Modifier,
    glassSignature: String? = LocalAppManagementGlassSignature.current,
    includeNavigationBarsPadding: Boolean = true,
    showTopDivider: Boolean = true,
    containerColor: Color? = null,
    horizontalPadding: Dp = AppLayoutTokens.currentPageHorizontal(),
    verticalPadding: Dp = 8.dp,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val bottomScope = tokens.bottomBar
    val isEInk = tokens.env.isEInk
    val baseBorder = Color(UiCorner.borderLineColor(context))
    val strokeAlphaFraction = if (!isEInk && bottomScope.isCustomOverride) {
        bottomScope.borderAlphaFraction
    } else {
        1f
    }
    val dividerColor = baseBorder.copy(alpha = baseBorder.alpha * strokeAlphaFraction)
    val baseBg = containerColor ?: Color(tokens.colors.cardArgb)
    val barBgColor = when {
        isEInk -> baseBg
        bottomScope.isClearMode && containerColor == null ->
            Color(GlassMaterialPreset.clearSurfaceColor(tokens.colors.cardArgb))
        bottomScope.isCustomOverride && containerColor == null ->
            baseBg.copy(alpha = baseBg.alpha * bottomScope.alphaFraction)
        else -> baseBg
    }
    val glassAvailable = rememberGlassAvailability(bottomScope.materialMode, isEInk) {
        !isEInk && bottomScope.usesGlassSampling && GlassSurface.isAvailable(GlassSamplingDomain.WALLPAPER, context)
    }
    val glassActive = !glassSignature.isNullOrBlank() && glassAvailable
    val topOpticalAlpha = if (!showTopDivider) {
        0f
    } else if (glassActive) {
        OpticalGlassPolicy.resolveRimSpec(
            glassActive = true,
            isDark = tokens.env.isNight,
            isEInk = isEInk
        ).topLeftAlpha * 0.5f
    } else {
        OpticalGlassPolicy.resolveTonalSheenAlpha(
            isDark = tokens.env.isNight,
            glassActive = bottomScope.isClearMode,
            isEInk = isEInk
        )
    }

    val barInner: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showTopDivider && !glassActive && topOpticalAlpha <= 0f) {
                HorizontalDivider(
                    thickness = AppStrokeTokens.current(AppStrokeTokens.Standard),
                    color = dividerColor
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (includeNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                horizontalArrangement = horizontalArrangement,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }

    if (glassActive) {
        val panelStrokeAlpha = if (topOpticalAlpha > 0f) 0f else strokeAlphaFraction
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = 0f,
            configSignature = "$glassSignature|bot=${bottomScope.materialMode}:${bottomScope.alphaPercent}|sa=$panelStrokeAlpha",
            strokeAlphaFraction = panelStrokeAlpha,
            modifier = modifier
                .fillMaxWidth()
                .tonalSurfaceSheen(RectangleShape, topOpticalAlpha),
            fallback = Modifier.background(barBgColor)
        ) {
            barInner()
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(barBgColor)
                .tonalSurfaceSheen(RectangleShape, topOpticalAlpha)
        ) {
            barInner()
        }
    }
}
