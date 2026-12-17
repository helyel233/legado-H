package io.legado.app.ui.main.ai.compose

import android.app.Application
import androidx.compose.ui.graphics.Color
import io.legado.app.lib.theme.AppearanceEnv
import io.legado.app.lib.theme.GlassTokenRef
import io.legado.app.lib.theme.ResolvedThemeTokens
import io.legado.app.lib.theme.ThemeTokenColors
import io.legado.app.lib.theme.ThemeTokenCorners
import io.legado.app.ui.main.GlassMaterialPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric 单测（`ColorUtils.blendColors` 依赖 android.graphics.Color）：
 * 锁住 [resolveAiComposeColors] 在日间 / 夜间 / 墨水屏模式下
 * 从 [ResolvedThemeTokens] 派生色槽，且墨水屏模式强制 alpha = 1f。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class AiComposeThemeTokensTest {

    @Test
    fun resolveAiComposeColors_dayMode_derivesFromResolvedTokens() {
        val tokens = sampleTokens(isNight = false, isEInk = false)
        val colors = resolveAiComposeColors(tokens)

        assertEquals(Color(tokens.colors.accentArgb), colors.accent)
        assertEquals(Color(tokens.colors.backgroundArgb), colors.pageBackground)
        assertEquals(Color(tokens.colors.cardArgb), colors.cardSurface)
        assertEquals(Color(tokens.colors.primaryTextArgb), colors.primaryText)
        assertEquals(Color(tokens.colors.secondaryTextArgb), colors.secondaryText)
        assertEquals(Color(tokens.colors.dangerArgb), colors.danger)
        assertEquals(Color(tokens.colors.mutedArgb), colors.processSurface)
        assertNotEquals(colors.cardSurface, colors.userBubble)
    }

    @Test
    fun resolveAiComposeColors_nightMode_differsFromDayAndPreservesTokenSlots() {
        val day = resolveAiComposeColors(sampleTokens(isNight = false, isEInk = false))
        val night = resolveAiComposeColors(sampleTokens(isNight = true, isEInk = false))

        assertNotEquals(day.pageBackground, night.pageBackground)
        assertNotEquals(day.cardSurface, night.cardSurface)
        assertNotEquals(day.userBubble, night.userBubble)
    }

    @Test
    fun resolveAiComposeColors_eInkMode_forcesOpaqueSurfacesAndNoTintBlend() {
        val tokens = sampleTokens(
            isNight = false,
            isEInk = true,
            cardArgb = 0x80FFFFFF.toInt(),
            backgroundArgb = 0x80F5F5F5.toInt()
        )
        val colors = resolveAiComposeColors(tokens)

        assertEquals(1f, colors.background.alpha, 0.001f)
        assertEquals(1f, colors.pageBackground.alpha, 0.001f)
        assertEquals(1f, colors.cardSurface.alpha, 0.001f)
        assertEquals(1f, colors.composerSurface.alpha, 0.001f)
        assertEquals(1f, colors.userBubble.alpha, 0.001f)
        assertEquals(1f, colors.assistantBubble.alpha, 0.001f)
        assertEquals(1f, colors.processSurface.alpha, 0.001f)
        assertEquals(1f, colors.toolSurface.alpha, 0.001f)
        assertEquals(colors.cardSurface, colors.userBubble)
        assertEquals(colors.cardSurface, colors.composerSurface)
        assertEquals(Color(tokens.colors.primaryTextArgb), colors.userText)
    }

    private fun sampleTokens(
        isNight: Boolean,
        isEInk: Boolean,
        backgroundArgb: Int = if (isNight) 0xFF121212.toInt() else 0xFFF5F5F5.toInt(),
        cardArgb: Int = if (isNight) 0xFF1E1E1E.toInt() else 0xFFFFFFFF.toInt()
    ): ResolvedThemeTokens {
        return ResolvedThemeTokens(
            env = AppearanceEnv(
                isNight = isNight,
                isEInk = isEInk,
                hasUsableWallpaper = false,
                hardwareBlurSupported = !isEInk
            ),
            colors = ThemeTokenColors(
                primaryArgb = 0xFF212121.toInt(),
                onPrimaryArgb = 0xFFFFFFFF.toInt(),
                accentArgb = 0xFF1E88E5.toInt(),
                onAccentArgb = 0xFFFFFFFF.toInt(),
                backgroundArgb = backgroundArgb,
                bottomBarArgb = cardArgb,
                bottomBarTextArgb = if (isNight) 0xFFEEEEEE.toInt() else 0xFF212121.toInt(),
                cardArgb = cardArgb,
                mutedArgb = if (isNight) 0xFF2A2A2A.toInt() else 0xFFEEEEEE.toInt(),
                dividerArgb = 0x1F000000,
                borderArgb = 0x33000000,
                primaryTextArgb = if (isNight) 0xFFEEEEEE.toInt() else 0xFF212121.toInt(),
                secondaryTextArgb = if (isNight) 0xFFAAAAAA.toInt() else 0xFF757575.toInt(),
                titleTextArgb = if (isNight) 0xFFFFFFFF.toInt() else 0xFF111111.toInt(),
                dangerArgb = 0xFFF44336.toInt()
            ),
            corners = ThemeTokenCorners(
                panelRadiusDp = 12f,
                actionRadiusDp = 8f,
                panelRadiusPx = 36f
            ),
            wallpaperVisible = false,
            glassRef = GlassTokenRef(
                mode = GlassMaterialPreset.SOLID,
                level = 0,
                strokeColorArgb = null,
                signature = "solid|0"
            ),
            paletteSignature = "ai-test-$isNight-$isEInk",
            signature = "ai-sig-$isNight-$isEInk"
        )
    }
}
