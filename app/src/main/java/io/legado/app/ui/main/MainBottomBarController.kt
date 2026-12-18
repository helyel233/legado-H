package io.legado.app.ui.main

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import com.google.android.material.navigation.NavigationBarView
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.databinding.ActivityMainBinding
import io.legado.app.help.UiPerfMetrics
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.NavigationBarIconConfig
import io.legado.app.help.config.pkg.WallpaperTransform
import io.legado.app.lib.theme.ResolvedScopeTokens
import io.legado.app.lib.theme.ThemeTokenCompiler
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.glass.LiquidGlassSpec
import io.legado.app.ui.glass.applyLiquidGlassSpec
import io.legado.app.ui.glass.contentLiquidGlassSpec
import io.legado.app.ui.main.explore.ExploreGlassBackdrop
import io.legado.app.ui.widget.StableLiquidGlassView
import io.legado.app.ui.widget.compose.ComposeThemeImageLayer
import io.legado.app.ui.widget.compose.ComposeThemeImageState
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.utils.ColorUtils as AppColorUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getPrefString
import splitties.init.appCtx
import java.io.File
import kotlin.math.ceil
import kotlin.math.min

internal class MainBottomBarController(
    private val binding: ActivityMainBinding,
    private val host: Host,
) {

    interface Host {
        val layoutMode: MainBottomBarPolicy.LayoutMode
        val isEInk: Boolean
        val exploreGlassMode: String
        val cornerRadiusPx: Float
        val indicatorCornerRadiusPx: Float
        fun scheduleLiquidGlassSetup(delayMillis: Long)
        fun onIconsSynced(includeSidebar: Boolean)
    }

    private val context: Context
        get() = binding.root.context

    private val resources
        get() = context.resources

    var liquidGlassReady = false

    private val bottomIndicatorWidth by lazy {
        resources.getDimensionPixelSize(R.dimen.main_bottom_indicator_width)
    }

    private val bottomIndicatorAnimator by lazy {
        ValueAnimator().apply {
            duration = 320L
            interpolator = OvershootInterpolator(0.55f)
        }
    }

    internal val bottomGlassPulseInterpolator by lazy { AccelerateDecelerateInterpolator() }

    private val hideBottomIndicatorRunnable = Runnable {
        binding.bottomNavigationIndicatorContainer.animate()
            .alpha(0f)
            .scaleX(0.88f)
            .scaleY(0.88f)
            .setDuration(220L)
            .setInterpolator(bottomGlassPulseInterpolator)
            .start()
    }

    private fun currentBottomScopeTokens(): ResolvedScopeTokens =
        ThemeTokenCompiler.compileFromContext(context).bottomBar

    private val standardBottomBarTopRadius: Float
        get() {
            val scope = currentBottomScopeTokens()
            return if (scope.isCustomOverride) scope.panelRadiusPx.coerceAtLeast(0f) else 0f
        }

    fun resetLiquidGlassReady() {
        liquidGlassReady = false
    }

    fun cancelIndicatorAnimation() {
        bottomIndicatorAnimator.cancel()
        binding.bottomNavigationIndicatorContainer.removeCallbacks(hideBottomIndicatorRunnable)
        binding.bottomNavigationIndicatorContainer.animate().cancel()
    }

    fun applyBottomNavigationShape(
        standardMode: Boolean,
        searchHidden: Boolean,
        bottomNavigationInset: Int,
    ) = binding.run {
        searchButtonContainer.isVisible = !standardMode && !searchHidden
        val horizontalPadding = resources.getDimensionPixelSize(R.dimen.main_bottom_nav_horizontal_padding)
        val standardContentHeight = resources.getDimensionPixelSize(R.dimen.main_bottom_standard_height)
        val floatingContentHeight = resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height)
        val floatingBottomPadding = bottomNavigationInset +
            resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding)
        bottomControls.setPadding(
            if (standardMode) 0 else resources.getDimensionPixelSize(R.dimen.main_bottom_controls_horizontal_padding),
            bottomControls.paddingTop,
            if (standardMode) 0 else resources.getDimensionPixelSize(R.dimen.main_bottom_controls_horizontal_padding),
            if (standardMode) 0 else floatingBottomPadding
        )
        bottomControls.requestLayout()
        bottomNavigationView.labelVisibilityMode = if (standardMode) {
            NavigationBarView.LABEL_VISIBILITY_LABELED
        } else {
            NavigationBarView.LABEL_VISIBILITY_UNLABELED
        }
        if (standardMode) {
            cancelIndicatorAnimation()
            bottomNavigationIndicatorContainer.isVisible = false
        }
        bottomNavigationView.itemIconSize = if (standardMode) {
            resources.getDimensionPixelSize(R.dimen.main_bottom_standard_icon_size)
        } else {
            resources.getDimensionPixelSize(R.dimen.main_bottom_nav_icon_size)
        }
        bottomNavigationView.setPadding(
            horizontalPadding,
            0,
            horizontalPadding,
            if (standardMode) bottomNavigationInset else 0
        )
        bottomNavigationView.minimumHeight = if (standardMode) {
            standardContentHeight + bottomNavigationInset
        } else {
            floatingContentHeight
        }
        bottomNavigationGlass.elevation = if (standardMode) {
            0f
        } else {
            resources.getDimension(R.dimen.main_bottom_bar_elevation)
        }
        applyStandardBottomContainerOutline(
            standardMode = standardMode,
            topRadius = if (host.isEInk) 0f else standardBottomBarTopRadius
        )
        bottomNavigationGlass.layoutParams = bottomNavigationGlass.layoutParams.apply {
            height = if (standardMode) standardContentHeight + bottomNavigationInset else floatingContentHeight
        }
        ConstraintSet().apply {
            clone(bottomControls)
            clear(R.id.bottom_navigation_glass, ConstraintSet.END)
            clear(R.id.bottom_navigation_glass, ConstraintSet.BOTTOM)
            clear(R.id.bottom_navigation_glass, ConstraintSet.TOP)
            if (standardMode) {
                connect(R.id.bottom_navigation_glass, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                setMargin(R.id.bottom_navigation_glass, ConstraintSet.END, 0)
                connect(R.id.bottom_navigation_glass, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                connect(R.id.bottom_navigation_glass, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
            } else if (searchHidden) {
                connect(R.id.bottom_navigation_glass, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                setMargin(R.id.bottom_navigation_glass, ConstraintSet.END, 0)
                connect(R.id.bottom_navigation_glass, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                connect(R.id.bottom_navigation_glass, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
            } else {
                connect(R.id.bottom_navigation_glass, ConstraintSet.END, R.id.search_button_container, ConstraintSet.START)
                setMargin(R.id.bottom_navigation_glass, ConstraintSet.END, resources.getDimensionPixelSize(R.dimen.main_bottom_bar_gap))
                connect(R.id.bottom_navigation_glass, ConstraintSet.BOTTOM, R.id.search_button_container, ConstraintSet.BOTTOM)
                connect(R.id.bottom_navigation_glass, ConstraintSet.TOP, R.id.search_button_container, ConstraintSet.TOP)
            }
            applyTo(bottomControls)
        }
    }

    fun setupLiquidGlass(selectedItemId: Int, pagePosition: Int) {
        UiPerfMetrics.trace(UiPerfMetrics.METRIC_LIQUID_GLASS_SETUP) {
            setupLiquidGlassInternal(selectedItemId, pagePosition)
        }
    }

    private fun setupLiquidGlassInternal(selectedItemId: Int, pagePosition: Int) {
        binding.run {
            val standardMode = host.layoutMode == MainBottomBarPolicy.LayoutMode.STANDARD
            val cornerRadiusPx = host.cornerRadiusPx
            val bottomPillRadius = measuredPillRadius(bottomNavigationGlass, cornerRadiusPx)
            val searchPillRadius = measuredPillRadius(searchButtonContainer, cornerRadiusPx)
            val indicatorPillRadius = measuredPillRadius(
                bottomNavigationIndicatorContainer,
                host.indicatorCornerRadiusPx
            )
            if (host.isEInk) {
                applyStandardBottomContainerOutline(standardMode = standardMode, topRadius = 0f)
                bottomNavigationGlassView.bind(null)
                bottomNavigationGlassView.visibility = View.GONE
                bottomNavigationIndicatorContainer.visibility = View.GONE
                bottomNavigationIndicatorGlassView.bind(null)
                bottomNavigationIndicatorGlassView.visibility = View.GONE
                searchButtonGlassView.bind(null)
                searchButtonGlassView.visibility = View.GONE
                bottomNavigationWallpaper.isVisible = false
                bottomNavigationShellOverlay.visibility = View.VISIBLE
                searchButtonShellOverlay.visibility = if (standardMode) View.GONE else View.VISIBLE
                if (standardMode) {
                    bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                        fillColor = GlassMaterialPreset.solidSurfaceFillColor(context.bottomBackground),
                        topRadius = 0f
                    )
                    applyStandardBottomTopDivider(
                        visible = true,
                        color = UiCorner.borderLineColor(context)
                    )
                } else {
                    bottomNavigationShellOverlay.background = createEInkBottomShellDrawable(
                        cornerRadius = bottomPillRadius,
                        oval = false
                    )
                    applyStandardBottomTopDivider(visible = false)
                }
                searchButtonShellOverlay.background = createEInkBottomShellDrawable(
                    cornerRadius = searchPillRadius,
                    oval = true
                )
                bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
                searchButton.setBackgroundColor(Color.TRANSPARENT)
                syncSearchButtonTint()
                return
            }
            // 材质档位单一事实来源：优先消费 BOTTOM_BAR Scope 覆写，否则与发现页 / 顶栏 / 设置页共用全局档位。
            val bottomScope = currentBottomScopeTokens()
            val isLowRam = ExploreGlassBackdrop.isLowRamDevice(context)
            val effectMode = MainBottomBarPolicy.resolveEffectMode(
                isCustomOverride = bottomScope.isCustomOverride,
                materialMode = bottomScope.materialMode,
                exploreGlassMode = host.exploreGlassMode
            )
            if (standardMode) {
                val topRadius = if (bottomScope.isCustomOverride) bottomScope.panelRadiusPx.coerceAtLeast(0f) else 0f
                val wallpaper = resolveStandardBottomWallpaperFile(AppConfig.isNightTheme)
                val borderColor = bottomBarBorderColor(bottomScope)
                applyStandardBottomContainerOutline(standardMode = true, topRadius = topRadius)
                bottomNavigationIndicatorGlassView.bind(null)
                bottomNavigationIndicatorGlassView.visibility = View.GONE
                searchButtonGlassView.bind(null)
                searchButtonGlassView.visibility = View.GONE
                searchButtonShellOverlay.visibility = View.GONE
                bottomNavigationShellOverlay.isVisible = true
                cancelIndicatorAnimation()
                bottomNavigationIndicatorContainer.isVisible = false
                renderStandardBottomWallpaper(wallpaper, bottomScope)
                bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
                syncSearchButtonTint()
                when (effectMode) {
                    GlassMaterialPreset.CLEAR -> {
                        bottomNavigationGlassView.bind(null)
                        bottomNavigationGlassView.visibility = View.GONE
                        bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                            fillColor = GlassMaterialPreset.clearSurfaceColor(context.bottomBackground),
                            topRadius = topRadius
                        )
                        applyStandardBottomTopDivider(visible = true, color = borderColor)
                    }
                    GlassMaterialPreset.GLASS, GlassMaterialPreset.FROSTED -> {
                        // 低内存不启用液态玻璃，直接回落到实底壳（避免 API 33+ 无 fallbackBoost 时只剩极淡透明壳）。
                        if (wallpaper != null || isLowRam) {
                            bottomNavigationGlassView.bind(null)
                            bottomNavigationGlassView.visibility = View.GONE
                            val fillColor = if (bottomScope.isCustomOverride) {
                                AppColorUtils.withAlpha(context.bottomBackground, bottomScope.alphaFraction)
                            } else {
                                GlassMaterialPreset.solidSurfaceFillColor(context.bottomBackground)
                            }
                            bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                                fillColor = fillColor,
                                topRadius = topRadius
                            )
                            applyStandardBottomTopDivider(
                                visible = true,
                                color = borderColor ?: GlassMaterialPreset.solidShellStroke(
                                    lightBase = AppColorUtils.isColorLight(context.bottomBackground)
                                )
                            )
                        } else {
                            val material = GlassMaterialPreset.current(effectMode)
                            val spec = contentLiquidGlassSpec(
                                params = material,
                                density = resources.displayMetrics.density,
                                sdkInt = Build.VERSION.SDK_INT,
                                sourceAvailable = true,
                                isLowRam = false,
                                isEInk = host.isEInk
                            )
                            val surfaceColor = if (AppColorUtils.isColorLight(context.bottomBackground)) {
                                Color.WHITE
                            } else {
                                Color.rgb(22, 24, 28)
                            }
                            bottomNavigationShellOverlay.background = createStandardLiquidGlassShellDrawable(
                                material = material,
                                topRadius = topRadius
                            )
                            applyStandardBottomTopDivider(
                                visible = true,
                                color = borderColor ?: AppColorUtils.withAlpha(
                                    surfaceColor,
                                    material.shell.stroke.coerceAtMost(GlassMaterialPreset.MAX_STROKE_ALPHA)
                                )
                            )
                            if (spec == null) {
                                bottomNavigationGlassView.bind(null)
                                bottomNavigationGlassView.visibility = View.GONE
                                return
                            }
                            bottomNavigationGlassView.visibility = View.VISIBLE
                            if (!liquidGlassReady || !contentContainer.isLaidOut || !bottomControls.isLaidOut) {
                                contentContainer.doOnPreDraw {
                                    liquidGlassReady = true
                                    host.scheduleLiquidGlassSetup(delayMillis = 32L)
                                }
                                return
                            }
                            setupLiquidGlassView(
                                liquidGlassView = bottomNavigationGlassView,
                                cornerRadius = topRadius,
                                spec = spec,
                                elasticEnabled = false,
                                touchEffectEnabled = false,
                                pixelSafePill = false,
                                topCornersOnly = true
                            )
                        }
                    }
                    else -> {
                        bottomNavigationGlassView.bind(null)
                        bottomNavigationGlassView.visibility = View.GONE
                        val fillColor = if (bottomScope.isCustomOverride) {
                            AppColorUtils.withAlpha(context.bottomBackground, bottomScope.alphaFraction)
                        } else {
                            GlassMaterialPreset.solidSurfaceFillColor(context.bottomBackground)
                        }
                        bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                            fillColor = fillColor,
                            topRadius = topRadius
                        )
                        applyStandardBottomTopDivider(
                            visible = true,
                            color = borderColor ?: GlassMaterialPreset.solidShellStroke(
                                lightBase = AppColorUtils.isColorLight(context.bottomBackground)
                            )
                        )
                    }
                }
                return
            }
            applyStandardBottomContainerOutline(standardMode = false, topRadius = 0f)
            applyStandardBottomTopDivider(visible = false)
            bottomNavigationWallpaper.isVisible = false
            val clearMode = effectMode == GlassMaterialPreset.CLEAR
            // 低内存不启用液态玻璃，直接走实底壳与可见实底指示器。
            val lowRamSolidFallback = !clearMode && effectMode != "solid" && isLowRam
            if (effectMode == "solid" || clearMode || lowRamSolidFallback) {
                // 两者都不绑定 LiquidGlass：CLEAR 若继续走玻璃分支，StableLiquidGlassView
                // 会把 0 折射/0 模糊钳回非零下限，且壳层 alpha=0 →「纯透明 + 折射、无主题色」。
                bottomNavigationGlassView.bind(null)
                bottomNavigationGlassView.visibility = View.GONE
                bottomNavigationIndicatorGlassView.bind(null)
                bottomNavigationIndicatorGlassView.visibility = View.GONE
                searchButtonGlassView.bind(null)
                searchButtonGlassView.visibility = View.GONE
                bottomNavigationShellOverlay.isVisible = true
                searchButtonShellOverlay.isVisible = true
                bottomNavigationIndicatorContainer.isVisible = true
                bottomNavigationIndicatorContainer.alpha = 1f
                bottomNavigationIndicatorContainer.scaleX = 1f
                bottomNavigationIndicatorContainer.scaleY = 1f
                bottomNavigationShellOverlay.background = if (clearMode) {
                    createClearBottomShellDrawable(cornerRadius = bottomPillRadius, oval = false, scope = bottomScope)
                } else {
                    createSolidBottomShellDrawable(
                        cornerRadius = bottomPillRadius,
                        oval = false,
                        forceOpaque = true,
                        scope = bottomScope
                    )
                }
                searchButtonShellOverlay.background = if (clearMode) {
                    createClearBottomShellDrawable(cornerRadius = searchPillRadius, oval = true, scope = bottomScope)
                } else {
                    createSolidBottomShellDrawable(
                        cornerRadius = searchPillRadius,
                        oval = true,
                        forceOpaque = true,
                        scope = bottomScope
                    )
                }
                bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
                searchButton.setBackgroundColor(Color.TRANSPARENT)
                syncSearchButtonTint()
                bottomNavigationIndicatorOverlay.background = if (clearMode) {
                    createClearBottomIndicatorDrawable(indicatorPillRadius)
                } else {
                    createSolidBottomIndicatorDrawable(indicatorPillRadius)
                }
                updateBottomNavigationIndicator(
                    selectedItemId = selectedItemId,
                    pagePosition = pagePosition,
                    animate = false
                )
                return
            }
            bottomNavigationIndicatorContainer.isVisible = true
            bottomNavigationIndicatorContainer.alpha = 0f
            bottomNavigationIndicatorContainer.scaleX = 0.82f
            bottomNavigationIndicatorContainer.scaleY = 0.82f
            bottomNavigationShellOverlay.isVisible = true
            searchButtonShellOverlay.isVisible = true
            bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
            searchButton.setBackgroundResource(R.drawable.bg_main_search_button)
            syncSearchButtonTint()
            // 三档材质的唯一参数来源；与顶栏 / 阅读菜单 / 发现页共用 contentLiquidGlassSpec。
            val material = GlassMaterialPreset.current(effectMode)
            val spec = contentLiquidGlassSpec(
                params = material,
                density = resources.displayMetrics.density,
                sdkInt = Build.VERSION.SDK_INT,
                sourceAvailable = true,
                isLowRam = false,
                isEInk = host.isEInk
            )
            bottomNavigationShellOverlay.background = createLiquidGlassShellDrawable(
                material = material,
                cornerRadius = bottomPillRadius,
                oval = false,
                selected = false,
                scope = bottomScope
            )
            searchButtonShellOverlay.background = createLiquidGlassShellDrawable(
                material = material,
                cornerRadius = searchPillRadius,
                oval = true,
                selected = false,
                scope = bottomScope
            )
            bottomNavigationIndicatorOverlay.background = createLiquidGlassShellDrawable(
                material = material,
                cornerRadius = indicatorPillRadius,
                oval = false,
                selected = true,
                scope = bottomScope
            )
            if (spec == null) {
                bottomNavigationGlassView.bind(null)
                bottomNavigationGlassView.visibility = View.GONE
                bottomNavigationIndicatorGlassView.bind(null)
                bottomNavigationIndicatorGlassView.visibility = View.GONE
                searchButtonGlassView.bind(null)
                searchButtonGlassView.visibility = View.GONE
                updateBottomNavigationIndicator(
                    selectedItemId = selectedItemId,
                    pagePosition = pagePosition,
                    animate = false
                )
                return
            }
            bottomNavigationGlassView.visibility = View.VISIBLE
            bottomNavigationIndicatorGlassView.visibility = View.VISIBLE
            searchButtonGlassView.visibility = View.VISIBLE
            if (!liquidGlassReady || !contentContainer.isLaidOut || !bottomControls.isLaidOut) {
                contentContainer.doOnPreDraw {
                    liquidGlassReady = true
                    host.scheduleLiquidGlassSetup(delayMillis = 32L)
                }
                return
            }
            setupLiquidGlassView(
                liquidGlassView = bottomNavigationGlassView,
                cornerRadius = bottomPillRadius,
                spec = spec,
                elasticEnabled = true,
                touchEffectEnabled = true,
                pixelSafePill = true
            )
            setupLiquidGlassView(
                liquidGlassView = searchButtonGlassView,
                cornerRadius = searchPillRadius,
                spec = spec.copy(dispersion = (spec.dispersion + 0.04f).coerceAtMost(1f)),
                elasticEnabled = true,
                touchEffectEnabled = true,
                pixelSafePill = false
            )
            setupLiquidGlassView(
                liquidGlassView = bottomNavigationIndicatorGlassView,
                cornerRadius = indicatorPillRadius,
                spec = spec.copy(
                    refractionHeightPx = (spec.refractionHeightPx * 0.9f).coerceAtLeast(16f.dpToPx()),
                    refractionOffsetPx = (spec.refractionOffsetPx * 0.72f).coerceAtLeast(46f.dpToPx()),
                    blurPx = (spec.blurPx * 0.78f).coerceAtLeast(5f.dpToPx()),
                    dispersion = (spec.dispersion + 0.08f).coerceAtMost(1f),
                    tintAlpha = (spec.tintAlpha + 0.05f).coerceAtMost(0.28f)
                ),
                elasticEnabled = true,
                touchEffectEnabled = true,
                pixelSafePill = false
            )
        }
    }

    fun syncAiFloatingBallIcon(ball: View) {
        val imageView = (ball as? ViewGroup)?.getChildAt(0) as? ImageView ?: return
        val hasCustomSearchIcon = NavigationBarIconConfig.hasCurrentSingleIcon(NavigationBarIconConfig.EXTRA_SEARCH)
        imageView.setImageDrawable(searchSingleDrawable())
        imageView.imageTintList = if (hasCustomSearchIcon) {
            null
        } else {
            binding.bottomNavigationView.createThemeColorStateList()
        }
    }

    private fun measuredPillRadius(view: View, fallback: Float): Float {
        val width = view.width.takeIf { it > 0 } ?: return fallback
        val height = view.height.takeIf { it > 0 } ?: return fallback
        return min(width, height) / 2f
    }

    fun applyBottomNavigationIcons() = binding.run {
        val hasCustom = NavigationBarIconConfig.applyTo(
            bottomNavigationView.menu,
            context,
            AppConfig.isNightTheme
        )
        if (hasCustom) {
            bottomNavigationView.itemIconTintList = null
            bottomNavigationView.itemTextColor = bottomNavigationView.createThemeColorStateList()
        } else {
            bottomNavigationView.restoreThemeIconTint()
        }
        syncSearchButtonTint(includeSidebar = true)
    }

    private fun syncSearchButtonTint(includeSidebar: Boolean = false) = binding.run {
        val hasCustomSearchIcon = NavigationBarIconConfig.hasCurrentSingleIcon(NavigationBarIconConfig.EXTRA_SEARCH)
        val drawable = searchSingleDrawable()
        searchButtonIcon.setImageDrawable(drawable.copyForImageView())
        sideSearchButton.setImageDrawable(drawable.copyForImageView())
        val tint = if (hasCustomSearchIcon) null else bottomNavigationView.createThemeColorStateList()
        searchButtonIcon.imageTintList = tint
        sideSearchButton.imageTintList = tint
        host.onIconsSynced(includeSidebar)
    }

    private fun searchSingleDrawable(): Drawable? {
        return NavigationBarIconConfig.currentSingleDrawable(context, NavigationBarIconConfig.EXTRA_SEARCH)
            ?: ContextCompat.getDrawable(context, R.drawable.ic_search)
    }

    private fun Drawable?.copyForImageView(): Drawable? {
        return this?.constantState?.newDrawable()?.mutate() ?: this?.mutate()
    }

    /**
     * 实底壳层。[forceOpaque] = true 时填充色钉成 alpha=255 的主题包底栏色（无玻璃档）；
     * false 保留图标包 opacity 的旧半透明口径（AI 悬浮球等非档位表面）。
     */
    fun createSolidBottomShellDrawable(
        cornerRadius: Float,
        oval: Boolean,
        forceOpaque: Boolean = false,
        scope: ResolvedScopeTokens = currentBottomScopeTokens(),
    ): GradientDrawable {
        val config = NavigationBarIconConfig.currentEntry(AppConfig.isNightTheme).config
        // 实底档没有着色器/模糊，底色又与发现页行背景逐值相同；未设置全局描边时必须
        // 补一条对比色兜边，否则底栏浮在同色行上会完全失去轮廓（真机反馈）。
        val borderColor = bottomBarBorderColor(scope) ?: GlassMaterialPreset.solidShellStroke(
            lightBase = AppColorUtils.isColorLight(context.bottomBackground)
        )
        return GlassMaterialPreset.createSolidShellDrawable(
            fillColor = if (forceOpaque) {
                // 无玻璃档 = 完全不透明：底色就是主题包预设的「底栏色」。
                // 图标包 opacity（默认 0.72~0.76）是旧半透明底栏口径，沿用会让壁纸透出。
                GlassMaterialPreset.solidSurfaceFillColor(context.bottomBackground)
            } else {
                GlassMaterialPreset.solidColor(context.bottomBackground, config.opacity)
            },
            borderColor = borderColor,
            cornerRadiusPx = cornerRadius,
            oval = oval,
            strokeWidthPx = 1.dpToPx()
        )
    }

    /**
     * 「透明无玻璃」档的底栏表面：主题包底栏色 + 固定半透明 alpha，零模糊 / 零折射。
     * 与发现页 `clearShellDrawable()`、阅读弹窗的 CLEAR 分支取同一份颜色与 alpha，
     * 避免底栏沦为纯透明或沿用一个只有底栏才有的透明度。
     */
    private fun createClearBottomShellDrawable(
        cornerRadius: Float,
        oval: Boolean,
        scope: ResolvedScopeTokens = currentBottomScopeTokens(),
    ): GradientDrawable = GlassMaterialPreset.createSolidShellDrawable(
        fillColor = GlassMaterialPreset.clearSurfaceColor(context.bottomBackground),
        borderColor = bottomBarBorderColor(scope),
        cornerRadiusPx = cornerRadius,
        oval = oval,
        strokeWidthPx = 1.dpToPx()
    )

    private fun createClearBottomIndicatorDrawable(cornerRadius: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(GlassMaterialPreset.clearSurfaceColor(context.primaryColor))
        }

    private fun applyStandardBottomContainerOutline(standardMode: Boolean, topRadius: Float) {
        val container = binding.bottomNavigationGlass
        if (!standardMode || topRadius <= 0f) {
            container.outlineProvider = ViewOutlineProvider.BACKGROUND
            container.clipToOutline = false
            return
        }
        container.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val extra = ceil(topRadius).toInt()
                outline.setRoundRect(0, 0, view.width, view.height + extra, topRadius)
            }
        }
        container.clipToOutline = true
        container.invalidateOutline()
    }

    private fun applyStandardBottomTopDivider(visible: Boolean, color: Int? = null) {
        val divider = binding.bottomNavigationTopDivider
        divider.isVisible = visible && color != null
        if (visible && color != null) {
            divider.setBackgroundColor(color)
        }
    }

    private fun createStandardFlatBottomShellDrawable(
        fillColor: Int,
        topRadius: Float,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(fillColor)
        if (topRadius > 0f) {
            cornerRadii = floatArrayOf(topRadius, topRadius, topRadius, topRadius, 0f, 0f, 0f, 0f)
        } else {
            cornerRadius = 0f
        }
    }

    private fun createStandardLiquidGlassShellDrawable(
        material: GlassMaterialPreset.Params,
        topRadius: Float,
    ): GradientDrawable {
        val isLight = AppColorUtils.isColorLight(context.bottomBackground)
        val surfaceColor = if (isLight) Color.WHITE else Color.rgb(22, 24, 28)
        val shell = material.shell
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                AppColorUtils.withAlpha(surfaceColor, shell.start.coerceAtMost(GlassMaterialPreset.MAX_SHELL_ALPHA)),
                AppColorUtils.withAlpha(surfaceColor, shell.center.coerceAtMost(GlassMaterialPreset.MAX_SHELL_ALPHA)),
                AppColorUtils.withAlpha(surfaceColor, shell.end.coerceAtMost(GlassMaterialPreset.MAX_SHELL_ALPHA))
            )
        ).apply {
            shape = GradientDrawable.RECTANGLE
            if (topRadius > 0f) {
                cornerRadii = floatArrayOf(topRadius, topRadius, topRadius, topRadius, 0f, 0f, 0f, 0f)
            } else {
                cornerRadius = 0f
            }
        }
    }

    private fun resolveStandardBottomWallpaperFile(isNight: Boolean): File? {
        val artPath = context.getPrefString(
            if (isNight) PreferKey.bottomBarBgImageN else PreferKey.bottomBarBgImage
        )?.takeIf { it.isNotBlank() }
        return artPath?.let(::File)?.takeIf { it.isFile && it.canRead() }
            ?: NavigationBarIconConfig.currentBottomWallpaperPath(isNight)
                ?.let(::File)
                ?.takeIf { it.isFile && it.canRead() }
    }

    private fun renderStandardBottomWallpaper(
        wallpaper: File?,
        bottomScope: ResolvedScopeTokens,
    ) = binding.run {
        val isNight = AppConfig.isNightTheme
        val config = NavigationBarIconConfig.currentEntry(isNight).config
        val alpha = if (bottomScope.isCustomOverride) {
            bottomScope.alphaFraction
        } else {
            standardBottomBarOpacityLevel(config.opacity)
        }
        val transform = WallpaperTransform.decode(
            context.getPrefString(if (isNight) PreferKey.bottomBarBgTransformN else PreferKey.bottomBarBgTransform)
        )
        bottomNavigationWallpaper.isVisible = wallpaper != null
        bottomNavigationWallpaper.setContent {
            LegadoComposeTheme {
                ComposeThemeImageLayer(
                    state = ComposeThemeImageState(
                        file = wallpaper,
                        animated = wallpaper?.extension.equals("gif", ignoreCase = true),
                        alpha = alpha,
                        transform = transform,
                        fallbackColor = Color.TRANSPARENT
                    )
                )
            }
        }
    }

    /** 实底档不透明度；与 GlassMaterialPreset 共用同一换算，避免底栏/发现页漂移。 */
    private fun standardBottomBarOpacityLevel(value: Int): Float =
        GlassMaterialPreset.solidOpacity(value)

    private fun createEInkBottomShellDrawable(cornerRadius: Float, oval: Boolean): GradientDrawable {
        val baseColor = context.bottomBackground
        return GradientDrawable().apply {
            shape = if (oval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!oval) {
                this.cornerRadius = cornerRadius
            }
            setColor(baseColor)
            setStroke(1.dpToPx(), UiCorner.borderLineColor(context))
        }
    }

    private fun createSolidBottomIndicatorDrawable(
        cornerRadius: Float = host.indicatorCornerRadiusPx,
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(context.primaryColor)
        }
    }

    private fun createLiquidGlassShellDrawable(
        material: GlassMaterialPreset.Params,
        cornerRadius: Float,
        oval: Boolean,
        selected: Boolean,
        scope: ResolvedScopeTokens = currentBottomScopeTokens(),
    ): GradientDrawable {
        val baseColor = context.bottomBackground
        val isLight = AppColorUtils.isColorLight(baseColor)
        val surfaceColor = if (isLight) Color.WHITE else Color.rgb(22, 24, 28)
        // 壳层 alpha 直接取材质入口的最终值（已含强度、壳层/描边倍率与 API 33 以下的补偿），
        // selectedBoost 是底栏指示器专属的选中态增强，叠加后仍受同一上限约束。
        val shell = material.shell
        val boost = if (selected) 0.05f else 0f
        fun withBoost(base: Float, max: Float): Float = (base + boost).coerceAtMost(max)
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                AppColorUtils.withAlpha(
                    surfaceColor, withBoost(shell.start, GlassMaterialPreset.MAX_SHELL_ALPHA)
                ),
                AppColorUtils.withAlpha(
                    surfaceColor, withBoost(shell.center, GlassMaterialPreset.MAX_SHELL_ALPHA)
                ),
                AppColorUtils.withAlpha(
                    surfaceColor, withBoost(shell.end, GlassMaterialPreset.MAX_SHELL_ALPHA)
                )
            )
        ).apply {
            shape = if (oval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!oval) {
                setCornerRadius(cornerRadius)
            }
            setStroke(
                1.dpToPx(),
                bottomBarBorderColor(scope) ?: AppColorUtils.withAlpha(
                    surfaceColor, withBoost(shell.stroke, GlassMaterialPreset.MAX_STROKE_ALPHA)
                )
            )
        }
    }

    /**
     * 描边统一色：取主题包「边框线色」（[UiCorner.borderLineColor]，跟随强调色或选色），
     * 与卡片 / 弹窗 / 栏位 / 按钮共用同一份口径，不再单独读底栏包或全局描边键。
     */
    private fun bottomBarBorderColor(scope: ResolvedScopeTokens = currentBottomScopeTokens()): Int? {
        val raw = UiCorner.borderLineColor(appCtx) ?: return null
        return if (!host.isEInk && scope.isCustomOverride) {
            AppColorUtils.withAlpha(raw, scope.borderAlphaFraction)
        } else {
            raw
        }
    }

    private fun setupLiquidGlassView(
        liquidGlassView: StableLiquidGlassView,
        cornerRadius: Float,
        spec: LiquidGlassSpec,
        elasticEnabled: Boolean,
        touchEffectEnabled: Boolean,
        pixelSafePill: Boolean = false,
        topCornersOnly: Boolean = false,
    ) {
        liquidGlassView.bind(binding.contentContainer)
        liquidGlassView.setTopCornersOnly(topCornersOnly)
        liquidGlassView.setCornerRadius(cornerRadius)
        liquidGlassView.applyLiquidGlassSpec(spec)
        liquidGlassView.setTintColorRed(1f)
        liquidGlassView.setTintColorGreen(1f)
        liquidGlassView.setTintColorBlue(1f)
        liquidGlassView.setDraggableEnabled(false)
        liquidGlassView.setElasticEnabled(elasticEnabled)
        liquidGlassView.setTouchEffectEnabled(touchEffectEnabled)
        liquidGlassView.setPixelSafePillEnabled(pixelSafePill)
        liquidGlassView.isClickable = false
        liquidGlassView.isFocusable = false
        liquidGlassView.invalidate()
    }

    fun updateBottomNavigationIndicator(
        selectedItemId: Int,
        pagePosition: Int,
        animate: Boolean,
    ) {
        if (host.layoutMode == MainBottomBarPolicy.LayoutMode.SIDEBAR ||
            host.layoutMode == MainBottomBarPolicy.LayoutMode.STANDARD
        ) {
            binding.bottomNavigationIndicatorContainer.isVisible = false
            return
        }
        if (host.isEInk) return
        val menuView = binding.bottomNavigationView.getChildAt(0) as? ViewGroup ?: return
        val itemView = findBottomNavigationItemView(menuView, selectedItemId, pagePosition)
            ?: return
        val indicator = binding.bottomNavigationIndicatorContainer
        val targetWidth = minOf(
            bottomIndicatorWidth,
            (itemView.width - 16.dpToPx()).coerceAtLeast(42.dpToPx())
        )
        val targetHeight = resources.getDimensionPixelSize(R.dimen.main_bottom_indicator_height)
        indicator.layoutParams = indicator.layoutParams.apply {
            width = targetWidth
            height = targetHeight
        }
        val baseX = binding.bottomNavigationView.x + menuView.x + itemView.x
        val targetX = baseX + (itemView.width - targetWidth) / 2f
        val targetY = (binding.bottomNavigationGlass.height - targetHeight).coerceAtLeast(0) / 2f
        indicator.y = targetY
        if (!animate || !indicator.isLaidOut) {
            indicator.x = targetX
            playBottomNavigationIndicatorAnimation(animate = false)
            return
        }
        val startX = indicator.x
        bottomIndicatorAnimator.cancel()
        bottomIndicatorAnimator.removeAllUpdateListeners()
        bottomIndicatorAnimator.setFloatValues(startX, targetX)
        bottomIndicatorAnimator.addUpdateListener { animator ->
            indicator.x = animator.animatedValue as Float
        }
        bottomIndicatorAnimator.start()
        playBottomNavigationIndicatorAnimation(animate = true)
    }

    private fun playBottomNavigationIndicatorAnimation(animate: Boolean) {
        if (host.layoutMode == MainBottomBarPolicy.LayoutMode.SIDEBAR ||
            host.layoutMode == MainBottomBarPolicy.LayoutMode.STANDARD
        ) {
            binding.bottomNavigationIndicatorContainer.isVisible = false
            return
        }
        if (host.isEInk) return
        val indicator = binding.bottomNavigationIndicatorContainer
        indicator.removeCallbacks(hideBottomIndicatorRunnable)
        indicator.animate().cancel()
        indicator.isVisible = true
        if (!animate) {
            indicator.alpha = 1f
            indicator.scaleX = 1f
            indicator.scaleY = 1f
        } else {
            indicator.alpha = 0.94f
            indicator.scaleX = 0.90f
            indicator.scaleY = 1.08f
            indicator.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(280L)
                .setInterpolator(OvershootInterpolator(0.78f))
                .start()
            binding.bottomNavigationGlass.animate()
                .scaleX(1.01f)
                .scaleY(1.02f)
                .setDuration(120L)
                .withEndAction {
                    binding.bottomNavigationGlass.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(220L)
                        .setInterpolator(bottomGlassPulseInterpolator)
                        .start()
                }
                .start()
        }
        indicator.postDelayed(hideBottomIndicatorRunnable, 780L)
    }

    fun findBottomNavigationItemView(
        menuView: ViewGroup,
        itemId: Int,
        pagePosition: Int,
    ): View? {
        for (index in 0 until menuView.childCount) {
            val child = menuView.getChildAt(index)
            if (child.id == itemId && child.visibility == View.VISIBLE) {
                return child
            }
        }
        var visibleIndex = 0
        for (index in 0 until menuView.childCount) {
            val child = menuView.getChildAt(index)
            if (child.visibility == View.VISIBLE) {
                if (visibleIndex == pagePosition) return child
                visibleIndex++
            }
        }
        return null
    }
}
