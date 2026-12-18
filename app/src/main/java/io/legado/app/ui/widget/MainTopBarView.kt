package io.legado.app.ui.widget

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.animation.LayoutTransition
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.Space
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.help.config.pkg.WallpaperTransform
import io.legado.app.lib.theme.ThemeTokenCompiler
import io.legado.app.lib.theme.TopBarChromeSpec
import io.legado.app.lib.theme.TopBarSearchStyle
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.glass.LIQUID_GLASS_MIN_SDK
import io.legado.app.ui.glass.applyLiquidGlassSpec
import io.legado.app.ui.glass.contentLiquidGlassSpec
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.ui.main.explore.ExploreGlassBackdrop
import io.legado.app.ui.main.explore.resolveExploreGlassMode
import io.legado.app.ui.widget.compose.ComposeThemeImageLayer
import io.legado.app.ui.widget.compose.ComposeThemeImageCrop
import io.legado.app.ui.widget.compose.ComposeThemeImageState
import io.legado.app.utils.ImageTypeUtils
import io.legado.app.utils.StatusBarInsetAware
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefString

/**
 * 顶栏背景毛玻璃的 API 门槛（`RuntimeShader` / `createRuntimeShaderEffect` = API 33）。
 * 与 [MainTopBarView.supportsBackdropBlur] 同一口径，抽成常量便于纯 JVM 单测锁定。
 */
internal const val TOP_BAR_BACKDROP_MIN_SDK: Int = LIQUID_GLASS_MIN_SDK

/**
 * 顶栏液态玻璃是否应当启用（纯 JVM 函数，可直接单测）。
 *
 * 三个条件缺一不可：
 * 1. [overlayContent]：宿主使用**覆盖式**布局（列表可以滚到顶栏下方）。
 *    classic 布局顶栏在列表上方，玻璃后面什么都没有，启用等于白付录制开销；
 * 2. [sdkInt] ≥ [TOP_BAR_BACKDROP_MIN_SDK]：低版本没有 `RuntimeShader`，
 *    由宿主既有的「非覆盖布局」兜底（见 `ExploreFragment.updateModernTopBarOverlay`）；
 * 3. [sourceAvailable]：确实存在一个**合法采样源**（顶栏的兄弟子树）。
 */
internal fun shouldEnableTopBarBackdrop(
    overlayContent: Boolean,
    sdkInt: Int,
    sourceAvailable: Boolean
): Boolean = overlayContent && sourceAvailable && sdkInt >= TOP_BAR_BACKDROP_MIN_SDK

/**
 * 顶栏采样源是否合法（纯 JVM 函数）：**不能是宿主自身或祖先**。
 *
 * 与 `StableLiquidGlassView.rejectIfAncestorSource` 共用同一份守卫实现
 * （[selfOrAncestorContains]）。顶栏在 `content_container → view_pager_main →
 * fragment_explore → ll_modern_discovery` 之内，所以：
 * - `content_container`、`swipe_refresh_layout`、`ll_modern_discovery` 都是**祖先** → 必须拒绝；
 * - `fl_discover_books` / `view_pager_bookshelf` 才是**兄弟子树** → 唯一合法形态。
 *
 * 为什么祖先源一定会崩：底层库每帧 `node.beginRecording()` 后 `source.draw(canvas)`，
 * 祖先会把顶栏（含玻璃层自己）再画一遍 → 玻璃层里 `drawRenderNode(node)` 在录制中重入
 * → hwui 直接 abort（native crash，Java 侧无堆栈）。这正是 1.25.8 的崩溃形态。
 */
internal fun topBarLiquidSourceAllowed(
    host: Any?,
    source: Any?,
    parentOf: (Any) -> Any?
): Boolean = source != null && !selfOrAncestorContains(host, source, parentOf)

class MainTopBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs), StatusBarInsetAware {

    enum class Mode { BOOKSHELF, DISCOVERY, RSS, READ_RECORD }

    val titleSelect = LinearLayout(context)
    val titleText = TextView(context)
    val titleArrow = AppCompatImageView(context)
    val searchEntry = LinearLayout(context)
    private val searchEntryText = TextView(context)
    private val searchEntryIcon = AppCompatImageView(context)
    val moreButton = actionButton(R.drawable.ic_more_vert, R.string.menu)
    val searchButton = actionButton(R.drawable.ic_search, R.string.search)
    val filterButton = actionButton(R.drawable.ic_sort, R.string.sort)
    val starButton = actionButton(R.drawable.ic_star, R.string.favorite)
    val shareButton = actionButton(R.drawable.ic_share, R.string.share)
    val refreshButton = actionButton(R.drawable.ic_refresh_black_24dp, R.string.refresh)
    val loginButton = actionButton(R.drawable.ic_bottom_person, R.string.login)
    val primaryBar = RoundedTagBarView(context)
    val selectsBar = RoundedTagBarView(context)
    val tagsBar = RoundedTagBarView(context)
    private val primaryFilterRow = LinearLayout(context)
    private val filterToggleButton = actionButton(R.drawable.ic_expand_more, R.string.screen)
    private val titleSpacer = Space(context)
    private val titleRow = buildTitleRow()
    private val surfaceLayout = ContentMeasuredFrameLayout(context)
    private val contentLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = true
        clipToPadding = false
    }
    private val backgroundLayer = ComposeView(context).apply {
        // 唯一 id：compose retained store 以 (ViewModelStoreOwner, viewId) 为作用域，避免与其它无 id ComposeView 共享
        id = View.generateViewId()
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }
    /** 覆盖式宿主在 API>=33 时用于背景毛玻璃的采样层,默认隐藏。 */
    private val backdropGlass = StableLiquidGlassView(context).apply {
        visibility = View.GONE
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var backdropGlassActive = false
    private var mode = Mode.BOOKSHELF
    private var styleSignature: String? = null
    private var primaryBarRequested = false
    private var selectsBarRequested = false
    private var tagsBarRequested = false
    private var filtersExpanded = false
    private var searchEntryRequested = true
    private var onHeightChanged: (() -> Unit)? = null
    private var onFilterExpandedChanged: ((Boolean) -> Unit)? = null
    private var statusBarInsetTop: Int = 0
    private val topBarEaseOut = PathInterpolator(0.22f, 0.61f, 0.36f, 1.00f)
    private val topBarEaseInOut = PathInterpolator(0.45f, 0.00f, 0.20f, 1.00f)
    /** 覆盖式宿主(顶栏浮在列表之上，如发现页)置 true，使默认样式顶栏不透明，避免列表透出。 */
    var overlayOpaqueBackground = false
        set(value) {
            if (field == value) return
            field = value
            applyTopBarStyle(force = true, resetFilters = false)
        }

    init {
        orientation = VERTICAL
        clipChildren = true
        clipToPadding = false
        val horizontal = resources.getDimensionPixelSize(R.dimen.main_top_bar_tag_margin_horizontal)
        contentLayout.setPadding(horizontal, paddingTop, horizontal, 0)
        addView(surfaceLayout, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        surfaceLayout.addView(
            backgroundLayer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        surfaceLayout.addView(
            contentLayout,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        // 玻璃层放在背景层之上、内容层之下:激活时作为半透明顶栏的实底,内容仍清晰。
        surfaceLayout.addView(
            backdropGlass,
            1,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        contentLayout.addView(titleRow)
        searchEntryText.typeface = context.uiTypeface()
        contentLayout.addView(primaryFilterRow.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(primaryBar, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
            addView(filterToggleButton)
        }, tagLayoutParams().apply {
            topMargin = resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_margin_top)
        })
        contentLayout.addView(selectsBar, tagLayoutParams().apply {
            topMargin = resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_margin_top)
        })
        contentLayout.addView(tagsBar, tagLayoutParams().apply {
            topMargin = resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_margin_top)
        })
        primaryBar.isVisible = false
        primaryFilterRow.isVisible = false
        filterToggleButton.isVisible = false
        selectsBar.isVisible = false
        tagsBar.isVisible = false
        filterToggleButton.setOnClickListener {
            filtersExpanded = !filtersExpanded
            updateFilterBarsVisibility()
            onFilterExpandedChanged?.invoke(filtersExpanded)
        }
        setMode(Mode.BOOKSHELF)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyTopBarStyle(force = true)
    }

    fun setMode(mode: Mode) {
        this.mode = mode
        moreButton.isVisible = mode == Mode.BOOKSHELF || mode == Mode.READ_RECORD ||
            mode == Mode.DISCOVERY || mode == Mode.RSS
        searchButton.isVisible = mode == Mode.DISCOVERY || mode == Mode.RSS
        filterButton.isVisible = mode == Mode.DISCOVERY
        starButton.isVisible = mode == Mode.RSS
        shareButton.isVisible = mode == Mode.RSS
        refreshButton.isVisible = mode == Mode.RSS
        loginButton.isVisible = mode == Mode.DISCOVERY || mode == Mode.RSS
        titleText.textSize = if (mode == Mode.BOOKSHELF) 24f else 20f
        titleText.applyUiTitleTypeface(context)
        applyTopBarStyle(force = true)
    }

    fun setTitle(text: CharSequence) {
        titleText.text = text
    }

    fun setSearchHint(text: CharSequence) {
        searchEntryText.text = text
    }

    fun setSearchEntryVisible(visible: Boolean) {
        if (searchEntryRequested == visible) return
        searchEntryRequested = visible
        applyTopBarStyle(force = true)
    }

    fun setPrimaryItems(items: List<RoundedTagBarView.Item>, selectedIndex: Int) {
        primaryBarRequested = items.isNotEmpty()
        primaryBar.submitItems(items, selectedIndex)
        updatePrimaryBarVisibility()
    }

    fun isRegularStyle(): Boolean {
        return TopBarConfig.currentConfig(context, AppConfig.isNightTheme).style == TopBarConfig.STYLE_REGULAR
    }

    private fun isFloatingSearchHidden(): Boolean {
        return AppConfig.bottomBarLayoutMode == "floating" && AppConfig.floatingBottomBarHideSearch
    }

    fun isOverlayMode(): Boolean {
        return isRegularStyle()
    }

    /** 设备是否支持背景毛玻璃(液态玻璃着色器需 API 33+ 且排除墨水屏与低内存);宿主据此决定覆盖式 or 非覆盖兜底。 */
    fun supportsBackdropBlur(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AppConfig.isEInkMode &&
            !ExploreGlassBackdrop.isLowRamDevice(context)
    }

    /**
     * 覆盖式宿主(列表滚到顶栏下方)在 API>=33 时,用背景毛玻璃做实底,避免透明顶栏透出滚动的列表。
     * 材质档与参数取自「全局毛玻璃效果」设置（与底栏、发现页共用 [GlassMaterialPreset]）：
     * solid 档不激活玻璃层,由 applyDefaultStyle/applyRegularStyle 的实底分支兜住；
     * glass/frosted 档按预设参数注入（圆角仍取 TopBarConfig,与材质无关）。
     *
     * **采样源约束（1.25.10 新增守卫）**：必须是与本视图**平级的背景子树**。
     * 传本视图的自身或祖先会被 [topBarLiquidSourceAllowed] 拒掉并按 `null` 处理——
     * 底层库每帧按采样源整树录制 `RenderNode`，祖先源会把顶栏（含玻璃层自己）再画一遍，
     * 形成 RenderNode 重入录制，hwui 直接 abort（1.25.8 的同类 native 崩溃）。
     * 合法调用点见 `ExploreFragment`（`fl_discover_books`）与
     * `BookshelfFragment1`（`view_pager_bookshelf`）。
     *
     * @param source 列表容器(玻璃采样源，必须是宿主的兄弟子树);
     *   传 null 或低版本时关闭玻璃,改由宿主使用非覆盖布局兜底。
     */
    fun setBackdropBlur(source: ViewGroup?) {
        // 守卫放在这一处：无论调用方传什么，非法采样源都不会被喂给底层库。
        val safeSource = source?.takeIf {
            topBarLiquidSourceAllowed(this, it) { node -> (node as? View)?.parent }
        }
        val spec = contentLiquidGlassSpec(
            params = GlassMaterialPreset.current(resolvedTopBarGlassMode()),
            density = resources.displayMetrics.density,
            sdkInt = Build.VERSION.SDK_INT,
            sourceAvailable = safeSource != null && supportsBackdropBlur(),
            isLowRam = ExploreGlassBackdrop.isLowRamDevice(context),
            isEInk = AppConfig.isEInkMode
        )
        if (spec != null && safeSource != null) {
            backdropGlassActive = true
            val config = TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
            val chrome = floatingChrome(config)
            val radius = when {
                chrome.floating -> chrome.radiusPx
                isRegularStyle() -> TopBarConfig.cornerRadius(context, config)
                else -> 0f
            }
            backdropGlass.visibility = View.VISIBLE
            backdropGlass.setCornerRadius(radius)
            backdropGlass.applyLiquidGlassSpec(spec)
            backdropGlass.bind(safeSource)
        } else {
            // solid / clear / API<33 / 低内存 / 墨水屏 / 无合法源：不激活玻璃层，
            // 顶栏实底由既有 overlayOpaqueBackground 分支兜住。
            backdropGlassActive = false
            backdropGlass.visibility = View.GONE
            backdropGlass.bind(null)
        }
        applyTopBarStyle(force = true, resetFilters = false)
    }

    fun refreshStyle() {
        styleSignature = null
        listOf(primaryBar, selectsBar, tagsBar).forEach { it.applyTopBarStyle(force = true) }
        applyTopBarStyle(force = true)
        requestLayout()
        invalidate()
    }

    fun setOnHeightChangedListener(listener: (() -> Unit)?) {
        onHeightChanged = listener
        notifyHeightChangedAfterLayout()
    }

    fun setOnFilterExpandedChangedListener(listener: ((Boolean) -> Unit)?) {
        onFilterExpandedChanged = listener
    }

    fun setFiltersExpanded(expanded: Boolean) {
        if (filtersExpanded == expanded) {
            updateFilterBarsVisibility()
            return
        }
        filtersExpanded = expanded
        updateFilterBarsVisibility()
    }

    fun showSelects(show: Boolean) {
        selectsBarRequested = show
        if (!show) {
            filtersExpanded = tagsBarRequested && filtersExpanded
        }
        updateFilterBarsVisibility()
    }

    fun showTags(show: Boolean) {
        tagsBarRequested = show
        if (!show) {
            filtersExpanded = selectsBarRequested && filtersExpanded
        }
        updateFilterBarsVisibility()
    }

    fun setActionsVisible(
        search: Boolean? = null,
        filter: Boolean? = null,
        star: Boolean? = null,
        share: Boolean? = null,
        refresh: Boolean? = null,
        login: Boolean? = null
    ) {
        search?.let { searchButton.isVisible = it }
        filter?.let { filterButton.isVisible = it }
        star?.let { starButton.isVisible = it }
        share?.let { shareButton.isVisible = it }
        refresh?.let { refreshButton.isVisible = it }
        login?.let { loginButton.isVisible = it }
    }

    /**
     * 悬浮卡片几何：半径与悬浮态均取自顶栏包 config（纯函数层 [TopBarChromeSpec]），
     * 非悬浮态三个 inset 全为 0，保证存量用户 padding 逐字节不变（dormant by default）。
     */
    private fun floatingChrome(config: TopBarConfig.Config): TopBarChromeSpec.Chrome {
        val topScope = ThemeTokenCompiler.compileFromContext(context).topBar
        val base = if (topScope.isCustomOverride) {
            topScope.panelRadiusPx
        } else {
            resources.getDimension(R.dimen.ui_panel_radius)
        }
        val height = measuredHeight.takeIf { it > 0 }?.toFloat() ?: 0f
        return TopBarChromeSpec.resolve(base, config, height)
    }

    /**
     * 把悬浮卡片的内缩施加到**卡片表面**（[surfaceLayout]，背景层/玻璃层的共同宿主），
     * 内容 padding 只承担基础节奏。此前 inset 只喂给内容 padding，卡片表面始终全宽，
     * 「悬浮」只剩圆角没有留白——观感是全宽圆角条而非悬浮卡片。
     * 传 null 时归零（非悬浮回滚安全底线：几何与历史版本逐字节一致）。
     */
    private fun applySurfaceChromeInsets(chrome: TopBarChromeSpec.Chrome?) {
        val lp = surfaceLayout.layoutParams as? LinearLayout.LayoutParams ?: return
        val left = chrome?.hInsetPx ?: 0
        val right = chrome?.hInsetPx ?: 0
        val top = chrome?.let { statusBarInsetTop + it.topInsetPx } ?: 0
        val bottom = chrome?.bottomInsetPx ?: 0
        if (lp.leftMargin == left && lp.topMargin == top &&
            lp.rightMargin == right && lp.bottomMargin == bottom
        ) return
        lp.leftMargin = left
        lp.topMargin = top
        lp.rightMargin = right
        lp.bottomMargin = bottom
        surfaceLayout.layoutParams = lp
    }

    private fun applyTopBarStyle(force: Boolean = false, resetFilters: Boolean = force) {
        val config = TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
        val signature =
            "${TopBarConfig.currentSignature(AppConfig.isNightTheme)}|$mode|${topBarGlassSignature()}|${config.floatingChrome}"
        if (!force && styleSignature == signature) return
        val signatureChanged = styleSignature != signature
        styleSignature = signature
        if (resetFilters && (force || signatureChanged)) {
            filtersExpanded = config.style == TopBarConfig.STYLE_REGULAR && config.expandFiltersByDefault
        }
        if (config.style == TopBarConfig.STYLE_REGULAR) {
            applyRegularStyle(config)
        } else {
            applyDefaultStyle()
        }
        updatePrimaryBarVisibility()
        updateFilterBarsVisibility()
        updateIconColors()
    }

    override fun onStatusBarInsetChanged(insetTop: Int, initialPaddingTop: Int) {
        if (statusBarInsetTop == insetTop) return
        statusBarInsetTop = insetTop
        applyTopBarStyle(force = true, resetFilters = false)
        notifyHeightChangedAfterLayout()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h != oldh) {
            notifyHeightChangedAfterLayout()
        }
    }

    private fun notifyHeightChangedAfterLayout() {
        post { onHeightChanged?.invoke() }
    }
    private fun updateTitleRowControlHeight(height: Int) {
        searchEntry.layoutParams = (searchEntry.layoutParams as? LayoutParams ?: LayoutParams(0, height, 1f)).apply {
            this.height = height
        }
        titleSelect.layoutParams = (titleSelect.layoutParams as? LayoutParams ?: LayoutParams(LayoutParams.WRAP_CONTENT, height)).apply {
            this.height = height
        }
    }

    /**
     * 顶栏毛玻璃生效档位（与发现页/设置页同一解析函数）：显式档位优先，
     * 旧总开关 false → solid，未设置回落默认 frosted。「跟随底栏」已废弃，
     * 升级用户由启动一次性迁移固化为显式档位。
     */
    private fun resolvedTopBarGlassMode(): String {
        val topScope = ThemeTokenCompiler.compileFromContext(context).topBar
        if (topScope.isCustomOverride || AppConfig.isEInkMode) {
            return topScope.materialMode
        }
        return resolveExploreGlassMode(
            context.getPrefString(PreferKey.exploreGlassEffectMode),
            context.getPrefBoolean(PreferKey.exploreGlassEnabled, true)
        )
    }

    /**
     * 顶栏毛玻璃参数签名：与底栏 / 发现页行共用 [GlassMaterialPreset.signature]，
     * 档位、两个强度与四个倍率任一变化都会使样式缓存失效，
     * 保证「全局改档/改强度/调倍率 → 返回主界面 → 顶栏即时生效」；未变化则跳过重绑。
     */
    private fun topBarGlassSignature(): String {
        val topScope = ThemeTokenCompiler.compileFromContext(context).topBar
        return listOf(
            GlassMaterialPreset.signature(
                GlassMaterialPreset.current(resolvedTopBarGlassMode())
            ),
            AppConfig.isNightTheme,
            topScope.materialMode,
            topScope.alphaPercent,
            topScope.panelRadiusDp
        ).joinToString("|")
    }

    private fun applyDefaultStyle() {
        contentLayout.layoutTransition = null
        val config = TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
        val horizontal = resources.getDimensionPixelSize(R.dimen.main_top_bar_tag_margin_horizontal)
        val titleExtraHorizontal = (resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_margin_horizontal) - horizontal).coerceAtLeast(0)
        val chrome = floatingChrome(config)
        if (chrome.floating) {
            // 悬浮卡片：实底交给圆角背景层，宿主自身保持透明；卡片内缩由
            // applySurfaceChromeInsets 施加到表面，内容 padding 只保留基础节奏。
            background = null
            renderBackgroundLayer(config, chrome.radiusPx)
            applySurfaceChromeInsets(chrome)
            contentLayout.setPadding(horizontal, 0, horizontal, 0)
        } else {
            applySurfaceChromeInsets(null)
            contentLayout.setPadding(horizontal, statusBarInsetTop, horizontal, 0)
            // 覆盖式场景(如发现页顶栏浮在列表之上)需要不透明底，否则滚动的书籍会从透明顶栏后透出。
            background = if (overlayOpaqueBackground && !backdropGlassActive) {
                ColorDrawable(context.backgroundColor)
            } else {
                null
            }
            renderBackgroundLayer(null, 0f)
        }
        titleRow.background = null
        titleRow.setPadding(titleExtraHorizontal, resources.getDimensionPixelSize(R.dimen.bookshelf_title_row_margin_top), titleExtraHorizontal, 0)
        updateTitleRowControlHeight(resources.getDimensionPixelSize(R.dimen.bookshelf_title_select_height))
        // 顶栏搜索按钮：包自身开启，或悬浮底栏隐藏了搜索时自动顶上来，保证搜索始终可达。
        val showSearch = config.showSearchInDefaultStyle || isFloatingSearchHidden()
        searchEntry.isVisible = false
        titleSelect.isVisible = true
        titleSpacer.isVisible = true
        if (mode == Mode.BOOKSHELF) {
            searchButton.isVisible = showSearch
        }
        titleSelect.background = ContextCompat.getDrawable(context, R.drawable.bg_discover_embedded_action)
        listOf(moreButton, searchButton, filterButton, starButton, shareButton, refreshButton, loginButton, filterToggleButton).forEach {
            it.background = ContextCompat.getDrawable(context, R.drawable.bg_discover_embedded_action)
            it.layoutParams = (it.layoutParams as LayoutParams).apply {
                width = resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_size)
                height = resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_size)
                marginStart = 8.dp
                marginEnd = if (it === filterToggleButton) titleExtraHorizontal else 0
            }
            val padding = resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_padding)
            it.setPadding(padding, padding, padding, padding)
        }
        titleText.gravity = Gravity.CENTER_VERTICAL
        titleText.setTextColor(context.titleTextColor)
        searchEntryText.setTextColor(context.primaryTextColor)
        primaryBar.setDisplayMode(RoundedTagBarView.DisplayMode.CHIP)
        selectsBar.setDisplayMode(RoundedTagBarView.DisplayMode.CHIP)
        tagsBar.setDisplayMode(RoundedTagBarView.DisplayMode.CHIP)
        primaryBar.setBackgroundOverrideColor(null)
        selectsBar.setBackgroundOverrideColor(null)
        tagsBar.setBackgroundOverrideColor(null)
        primaryBar.setSelectedBackgroundVisible(true)
        selectsBar.setSelectedBackgroundVisible(true)
        tagsBar.setSelectedBackgroundVisible(true)
    }

    private fun applyRegularStyle(config: TopBarConfig.Config) {
        if (contentLayout.layoutTransition == null) {
            contentLayout.layoutTransition = createTopBarLayoutTransition()
        }
        val horizontal = resources.getDimensionPixelSize(R.dimen.main_top_bar_tag_margin_horizontal)
        val titleExtraHorizontal = (resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_margin_horizontal) - horizontal).coerceAtLeast(0)
        val vertical = 5.dp
        val chrome = floatingChrome(config)
        if (chrome.floating) {
            background = null
            renderBackgroundLayer(config, chrome.radiusPx)
            applySurfaceChromeInsets(chrome)
            contentLayout.setPadding(horizontal, vertical, horizontal, vertical)
        } else {
            applySurfaceChromeInsets(null)
            background = if (overlayOpaqueBackground && !backdropGlassActive) {
                ColorDrawable(context.backgroundColor)
            } else {
                null
            }
            val hideConfigBg = overlayOpaqueBackground || backdropGlassActive
            renderBackgroundLayer(
                config.takeUnless { hideConfigBg },
                if (hideConfigBg) 0f else TopBarConfig.cornerRadius(context, config)
            )
            contentLayout.setPadding(horizontal, statusBarInsetTop + vertical, horizontal, vertical)
        }
        titleRow.background = null
        titleRow.setPadding(titleExtraHorizontal, 0, titleExtraHorizontal, 0)
        updateTitleRowControlHeight(resources.getDimensionPixelSize(R.dimen.top_bar_regular_action_size))
        titleSelect.isVisible = !searchEntryRequested
        searchEntry.isVisible = searchEntryRequested
        titleSpacer.isVisible = !searchEntryRequested
        titleSelect.background = null
        searchEntry.background = TopBarSearchStyle.actionBackground(context)
        searchEntry.setPadding(14.dp, 0, 14.dp, 0)
        titleSelect.setPadding(12.dp, 0, 8.dp, 0)
        listOf(moreButton, searchButton, filterButton, starButton, shareButton, refreshButton, loginButton, filterToggleButton).forEach {
            it.background = null
            it.layoutParams = (it.layoutParams as LayoutParams).apply {
                width = resources.getDimensionPixelSize(R.dimen.top_bar_regular_action_size)
                height = resources.getDimensionPixelSize(R.dimen.top_bar_regular_action_size)
                marginStart = 6.dp
                marginEnd = if (it === filterToggleButton) titleExtraHorizontal else 0
            }
            val padding = 8.dp
            it.setPadding(padding, padding, padding, padding)
        }
        titleText.gravity = Gravity.CENTER_VERTICAL
        titleText.setTextColor(context.titleTextColor)
        searchEntryText.setTextColor(context.primaryTextColor)
        primaryBar.setDisplayMode(RoundedTagBarView.DisplayMode.CHIP)
        selectsBar.setDisplayMode(RoundedTagBarView.DisplayMode.CHIP)
        tagsBar.setDisplayMode(RoundedTagBarView.DisplayMode.CHIP)
        primaryBar.setBackgroundOverrideColor(null)
        selectsBar.setBackgroundOverrideColor(null)
        tagsBar.setBackgroundOverrideColor(null)
        primaryBar.setSelectedBackgroundVisible(true)
        selectsBar.setSelectedBackgroundVisible(true)
        tagsBar.setSelectedBackgroundVisible(mode == Mode.DISCOVERY)
    }

    private fun buildTitleRow(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, resources.getDimensionPixelSize(R.dimen.bookshelf_title_row_margin_top), 0, 0)
            addView(searchEntry.apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                visibility = View.GONE
                val height = resources.getDimensionPixelSize(R.dimen.bookshelf_title_select_height)
                layoutParams = LayoutParams(0, height, 1f)
                setPadding(14.dp, 0, 14.dp, 0)
                addView(searchEntryIcon.apply {
                    setImageResource(R.drawable.ic_search)
                    layoutParams = LayoutParams(17.dp, 17.dp)
                })
                addView(searchEntryText.apply {
                    includeFontPadding = false
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    textSize = 14f
                    alpha = 0.78f
                    applyUiTitleTypeface(context)
                    layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = 8.dp
                    }
                })
            })
            addView(titleSelect.apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                background = ContextCompat.getDrawable(context, R.drawable.bg_discover_embedded_action)
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, resources.getDimensionPixelSize(R.dimen.bookshelf_title_select_height))
                addView(titleText.apply {
                    includeFontPadding = false
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(context.titleTextColor)
                    applyUiTitleTypeface(context)
                })
                addView(titleArrow.apply {
                    setImageResource(R.drawable.ic_arrow_drop_down)
                    layoutParams = LayoutParams(
                        resources.getDimensionPixelSize(R.dimen.bookshelf_title_arrow_size),
                        resources.getDimensionPixelSize(R.dimen.bookshelf_title_arrow_size)
                    )
                })
            })
            addView(titleSpacer, LayoutParams(0, 1, 1f))
            addAction(searchButton)
            addAction(filterButton)
            addAction(starButton)
            addAction(shareButton)
            addAction(refreshButton)
            addAction(loginButton)
            addAction(moreButton)
        }
    }

    private fun LinearLayout.addAction(view: View) {
        addView(view.apply {
            layoutParams = (layoutParams as? LayoutParams ?: LayoutParams(
                resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_size),
                resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_size)
            )).apply {
                marginStart = 8.dp
            }
        })
    }

    private fun actionButton(drawableRes: Int, contentDescRes: Int): AppCompatImageButton {
        return AppCompatImageButton(context).apply {
            setImageResource(drawableRes)
            contentDescription = context.getString(contentDescRes)
            background = ContextCompat.getDrawable(context, R.drawable.bg_discover_embedded_action)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val padding = resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_padding)
            setPadding(padding, padding, padding, padding)
            layoutParams = LayoutParams(
                resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_size),
                resources.getDimensionPixelSize(R.dimen.bookshelf_action_button_size)
            )
        }
    }

    private fun tagLayoutParams(): LayoutParams {
        return LayoutParams(
            LayoutParams.MATCH_PARENT,
            resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_height)
        )
    }

    private fun updateIconColors() {
        val color = context.primaryTextColor
        titleArrow.setColorFilter(color)
        searchEntryIcon.setColorFilter(color)
        listOf(moreButton, searchButton, filterButton, starButton, shareButton, refreshButton, loginButton, filterToggleButton).forEach {
            it.setColorFilter(color)
        }
    }

    private fun renderBackgroundLayer(config: TopBarConfig.Config?, radius: Float) {
        val state = if (config == null) {
            ComposeThemeImageState(
                file = null,
                fallbackColor = Color.TRANSPARENT
            )
        } else {
            val isNight = AppConfig.isNightTheme
            val file = TopBarConfig.currentWallpaperFile(context, isNight)
            val alpha = config.wallpaperAlpha.coerceIn(0, 100) / 100f
            val transform = WallpaperTransform.decode(
                context.getPrefString(if (isNight) PreferKey.topBarBgTransformN else PreferKey.topBarBgTransform)
            )
            ComposeThemeImageState(
                file = file,
                animated = ImageTypeUtils.isAnimatedImage(file),
                alpha = alpha,
                crop = topBarWallpaperCrop(config),
                transform = transform,
                fallbackColor = TopBarConfig.withOpacity(
                    TopBarConfig.resolveBackgroundColor(config),
                    config.wallpaperAlpha
                )
            )
        }
        backgroundLayer.setContent {
            LegadoComposeTheme {
            ComposeThemeImageLayer(
                state = state,
                cornerRadius = (radius / resources.displayMetrics.density).dp,
                stableWidthScale = true
            )
                    }
        }
    }

    private fun topBarWallpaperCrop(config: TopBarConfig.Config): ComposeThemeImageCrop? {
        val left = config.wallpaperCropLeft ?: return null
        val top = config.wallpaperCropTop ?: return null
        val right = config.wallpaperCropRight ?: return null
        val bottom = config.wallpaperCropBottom ?: return null
        if (right <= left || bottom <= top) return null
        return ComposeThemeImageCrop(left, top, right, bottom)
    }

    private fun updatePrimaryBarVisibility() {
        primaryBar.isVisible = isRegularStyle() && primaryBarRequested
        primaryFilterRow.isVisible = primaryBar.isVisible || filterToggleButton.isVisible
    }

    private fun updateFilterBarsVisibility() {
        val hasFilters = selectsBarRequested || tagsBarRequested
        val oldRowVisible = primaryFilterRow.isVisible
        val oldToggleVisible = filterToggleButton.isVisible
        val oldSelectsVisible = selectsBar.isVisible
        val oldTagsVisible = tagsBar.isVisible
        if (isRegularStyle()) {
            val config = TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
            filterToggleButton.isVisible = hasFilters &&
                !(filtersExpanded && config.hideFilterToggleWhenExpanded)
            animateFilterToggle(filtersExpanded)
            setFilterBarVisible(selectsBar, filtersExpanded && selectsBarRequested, oldSelectsVisible)
            setFilterBarVisible(tagsBar, filtersExpanded && tagsBarRequested, oldTagsVisible)
        } else {
            filterToggleButton.isVisible = false
            selectsBar.isVisible = selectsBarRequested
            tagsBar.isVisible = tagsBarRequested
        }
        primaryFilterRow.isVisible = (isRegularStyle() && primaryBarRequested) || filterToggleButton.isVisible
        if (
            oldRowVisible != primaryFilterRow.isVisible ||
            oldToggleVisible != filterToggleButton.isVisible ||
            oldSelectsVisible != selectsBar.isVisible ||
            oldTagsVisible != tagsBar.isVisible
        ) {
            requestLayout()
            invalidate()
            notifyHeightChangedAfterLayout()
        }
    }

    private fun animateFilterToggle(expanded: Boolean) {
        filterToggleButton.setImageResource(R.drawable.ic_expand_more)
        val targetRotation = if (expanded) 180f else 0f
        filterToggleButton.animate().cancel()
        if (!isAttachedToWindow) {
            filterToggleButton.rotation = targetRotation
            return
        }
        filterToggleButton.animate()
            .rotation(targetRotation)
            .setDuration(260L)
            .setInterpolator(topBarEaseOut)
            .start()
    }

    private fun setFilterBarVisible(
        view: View,
        visible: Boolean,
        wasVisible: Boolean
    ) {
        view.animate().cancel()
        if (!isAttachedToWindow) {
            view.isVisible = visible
            view.alpha = 1f
            view.translationY = 0f
            view.scaleY = 1f
            return
        }
        if (visible) {
            if (!wasVisible) {
                view.alpha = 0f
                view.translationY = (-4).dp.toFloat()
                view.isVisible = true
            } else {
                view.isVisible = true
            }
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260L)
                .setInterpolator(topBarEaseOut)
                .start()
        } else if (wasVisible) {
            view.animate()
                .alpha(0f)
                .translationY((-2).dp.toFloat())
                .setDuration(150L)
                .setInterpolator(topBarEaseInOut)
                .withEndAction {
                    if (!shouldFilterBarBeVisible(view)) {
                        view.isVisible = false
                        view.alpha = 1f
                        view.translationY = 0f
                        requestLayout()
                        invalidate()
                        notifyHeightChangedAfterLayout()
                    }
                }
                .start()
        } else {
            view.isVisible = false
            view.alpha = 1f
            view.translationY = 0f
        }
    }

    private fun shouldFilterBarBeVisible(view: View): Boolean {
        return if (isRegularStyle()) {
            filtersExpanded && when (view) {
                selectsBar -> selectsBarRequested
                tagsBar -> tagsBarRequested
                else -> false
            }
        } else {
            when (view) {
                selectsBar -> selectsBarRequested
                tagsBar -> tagsBarRequested
                else -> false
            }
        }
    }

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    private fun createTopBarLayoutTransition(): LayoutTransition {
        return LayoutTransition().apply {
            setAnimateParentHierarchy(false)
            enableTransitionType(LayoutTransition.CHANGING)
            setDuration(LayoutTransition.APPEARING, 220L)
            setDuration(LayoutTransition.DISAPPEARING, 160L)
            setDuration(LayoutTransition.CHANGE_APPEARING, 300L)
            setDuration(LayoutTransition.CHANGE_DISAPPEARING, 240L)
            setDuration(LayoutTransition.CHANGING, 300L)
            setStartDelay(LayoutTransition.APPEARING, 0L)
            setStartDelay(LayoutTransition.DISAPPEARING, 0L)
            setStartDelay(LayoutTransition.CHANGE_APPEARING, 0L)
            setStartDelay(LayoutTransition.CHANGE_DISAPPEARING, 0L)
            setStartDelay(LayoutTransition.CHANGING, 0L)
            setInterpolator(LayoutTransition.APPEARING, topBarEaseOut)
            setInterpolator(LayoutTransition.DISAPPEARING, topBarEaseInOut)
            setInterpolator(LayoutTransition.CHANGE_APPEARING, topBarEaseOut)
            setInterpolator(LayoutTransition.CHANGE_DISAPPEARING, topBarEaseInOut)
            setInterpolator(LayoutTransition.CHANGING, topBarEaseOut)
        }
    }

    private class ContentMeasuredFrameLayout(context: Context) : FrameLayout(context) {

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            // 最后一个子 view 为内容层(决定高度),其余(背景层/毛玻璃层)按内容测得尺寸铺满。
            val content = getChildAt(childCount - 1)
            if (content == null) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
                return
            }
            measureChildWithMargins(content, widthMeasureSpec, 0, heightMeasureSpec, 0)
            val contentLp = content.layoutParams as MarginLayoutParams
            val measuredWidth = resolveSize(
                paddingLeft + paddingRight + content.measuredWidth +
                    contentLp.leftMargin + contentLp.rightMargin,
                widthMeasureSpec
            )
            val contentHeight = paddingTop + paddingBottom + content.measuredHeight +
                contentLp.topMargin + contentLp.bottomMargin
            val measuredHeight = resolveSize(contentHeight, heightMeasureSpec)
            setMeasuredDimension(measuredWidth, measuredHeight)
            for (i in 0 until childCount - 1) {
                getChildAt(i).measure(
                    View.MeasureSpec.makeMeasureSpec(measuredWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(measuredHeight, View.MeasureSpec.EXACTLY)
                )
            }
        }
    }
}
