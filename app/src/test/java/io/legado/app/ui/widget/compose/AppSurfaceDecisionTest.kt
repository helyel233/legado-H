package io.legado.app.ui.widget.compose

import androidx.compose.ui.unit.dp
import io.legado.app.help.config.pkg.UiScope
import io.legado.app.lib.theme.AppearanceEnv
import io.legado.app.lib.theme.GlassTokenRef
import io.legado.app.lib.theme.ResolvedScopeTokens
import io.legado.app.lib.theme.ResolvedThemeTokens
import io.legado.app.lib.theme.ThemeTokenColors
import io.legado.app.lib.theme.ThemeTokenCorners
import io.legado.app.ui.main.GlassMaterialPreset
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 锁定弹窗/底抽屉三态表面决策（AppSurfaceShell 的材质与阴影来源）：
 * 墨水屏优先实底、玻璃采样档、CLEAR 档、内容玻璃回退与阴影规则。
 * 纯 JVM 测试，不依赖 Robolectric。
 */
class AppSurfaceDecisionTest {

    private fun tokens(
        isEInk: Boolean = false,
        materialMode: String = GlassMaterialPreset.SOLID,
        isCustomOverride: Boolean = false,
        shadowElevationDp: Int = 6
    ) = ResolvedThemeTokens(
        env = AppearanceEnv(
            isNight = false,
            isEInk = isEInk,
            hasUsableWallpaper = true,
            hardwareBlurSupported = true
        ),
        colors = ThemeTokenColors(
            primaryArgb = 0, onPrimaryArgb = 0, accentArgb = 0, onAccentArgb = 0,
            backgroundArgb = 0, bottomBarArgb = 0, bottomBarTextArgb = 0, cardArgb = 0,
            mutedArgb = 0, dividerArgb = 0, borderArgb = null,
            primaryTextArgb = 0, secondaryTextArgb = 0, titleTextArgb = 0, dangerArgb = 0
        ),
        corners = ThemeTokenCorners(16f, 12f, 48f),
        wallpaperVisible = true,
        glassRef = GlassTokenRef(GlassMaterialPreset.GLASS, 3, null, "sig"),
        paletteSignature = "palette",
        signature = "tokens",
        scopeOverrides = mapOf(
            UiScope.DIALOG to ResolvedScopeTokens(
                scope = UiScope.DIALOG,
                materialMode = materialMode,
                panelRadiusDp = 16f,
                actionRadiusDp = 12f,
                panelRadiusPx = 48f,
                alphaPercent = 100,
                shadowElevationDp = shadowElevationDp,
                blurRadiusDp = 0f,
                borderAlphaPercent = 100,
                isCustomOverride = isCustomOverride
            )
        )
    )

    private fun decide(
        tokens: ResolvedThemeTokens,
        wallpaperGlassAllowed: Boolean = false,
        clearAllowed: Boolean = false,
        hasContentBackdropHost: Boolean = false,
        domain: AppSurfaceDomain = AppSurfaceDomain.DIALOG
    ) = resolveAppSurfaceDecision(
        domain = domain,
        tokens = tokens,
        wallpaperGlassAllowed = wallpaperGlassAllowed,
        clearAllowed = clearAllowed,
        hasContentBackdropHost = hasContentBackdropHost
    )

    @Test
    fun `e ink always falls back to solid with zero shadow`() {
        val d = decide(
            tokens(isEInk = true, materialMode = GlassMaterialPreset.GLASS),
            wallpaperGlassAllowed = true,
            clearAllowed = true,
            hasContentBackdropHost = true
        )
        assertEquals(AppSurfaceMode.SOLID, d.mode)
        assertEquals(0.dp, d.shadow)
    }

    @Test
    fun `glass sampling with wallpaper allowed picks wallpaper glass`() {
        val d = decide(tokens(materialMode = GlassMaterialPreset.FROSTED), wallpaperGlassAllowed = true)
        assertEquals(AppSurfaceMode.WALLPAPER_GLASS, d.mode)
        assertEquals(14.dp, d.shadow)
    }

    @Test
    fun `clear scope keeps clear even when wallpaper glass was allowed`() {
        // CLEAR 不是玻璃采样档，走 isClearMode 分支
        val d = decide(tokens(materialMode = GlassMaterialPreset.CLEAR), wallpaperGlassAllowed = true)
        assertEquals(AppSurfaceMode.CLEAR, d.mode)
    }

    @Test
    fun `solid scope follows context clear allowance`() {
        val d = decide(tokens(), clearAllowed = true)
        assertEquals(AppSurfaceMode.CLEAR, d.mode)
    }

    @Test
    fun `glass sampling without wallpaper falls back to content glass when host exists`() {
        val d = decide(
            tokens(materialMode = GlassMaterialPreset.GLASS),
            hasContentBackdropHost = true
        )
        assertEquals(AppSurfaceMode.CONTENT_GLASS, d.mode)
    }

    @Test
    fun `glass sampling without wallpaper and host ends solid`() {
        val d = decide(tokens(materialMode = GlassMaterialPreset.GLASS))
        assertEquals(AppSurfaceMode.SOLID, d.mode)
        assertEquals(14.dp, d.shadow)
    }

    @Test
    fun `custom override shadow elevation is respected`() {
        val d = decide(
            tokens(materialMode = GlassMaterialPreset.FROSTED, isCustomOverride = true, shadowElevationDp = 6),
            hasContentBackdropHost = true
        )
        assertEquals(AppSurfaceMode.CONTENT_GLASS, d.mode)
        assertEquals(6.dp, d.shadow)
    }

    @Test
    fun `negative custom shadow is clamped to zero`() {
        // SOLID 档 + 自定义覆写：clearAllowed 分支被 isCustomOverride 挡住，落 SOLID
        val d = decide(
            tokens(materialMode = GlassMaterialPreset.SOLID, isCustomOverride = true, shadowElevationDp = -3),
            clearAllowed = true
        )
        assertEquals(AppSurfaceMode.SOLID, d.mode)
        assertEquals(0.dp, d.shadow)
    }

    @Test
    fun `domain does not change the decision yet`() {
        // SHEET 域当前与 DIALOG 同策略（1D 试点引入 AppSheetFrame 时才会分化）；此用例锁定该语义
        val t = tokens(materialMode = GlassMaterialPreset.GLASS)
        val dialog = decide(t, hasContentBackdropHost = true, domain = AppSurfaceDomain.DIALOG)
        val sheet = decide(t, hasContentBackdropHost = true, domain = AppSurfaceDomain.SHEET)
        assertEquals(dialog, sheet)
    }
}
