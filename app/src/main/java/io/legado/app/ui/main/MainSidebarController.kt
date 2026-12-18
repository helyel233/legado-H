package io.legado.app.ui.main

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.text.TextUtils
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageButton
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookGroup
import io.legado.app.databinding.ActivityMainBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.NavigationBarIconConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.about.ReadRecordWidgetStore
import io.legado.app.ui.about.loadReadRecordAvatar
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.applyLiquidGlassSpec
import io.legado.app.ui.glass.contentLiquidGlassSpec
import io.legado.app.ui.glass.sidebarGlassFillYielded
import io.legado.app.ui.glass.sidebarGlassSourceAllowed
import io.legado.app.ui.main.explore.ExploreGlassBackdrop
import io.legado.app.ui.main.explore.resolvedExploreGlassMode
import io.legado.app.ui.widget.StableLiquidGlassView
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.ColorUtils as AppColorUtils
import io.legado.app.utils.dpToPx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal class MainSidebarController(
    private val binding: ActivityMainBinding,
    private val coroutineScope: CoroutineScope,
    private val host: Host,
) {

    interface Host {
        val isSidebarMode: Boolean
        val isHostAlive: Boolean
        val selectedNavItemId: Int
        val isDiscoveryRssMerged: Boolean
        fun onSelectBookshelfGroup(group: BookGroup)
    }

    companion object {
        /** 侧边面板外侧的压暗量：scrim 用它，玻璃之上的补偿层也用它，两处必须同源。 */
        private const val SIDEBAR_SCRIM_ALPHA = 0.42f
    }

    private val context: Context
        get() = binding.root.context

    private val resources
        get() = context.resources

    private val pulseInterpolator by lazy { AccelerateDecelerateInterpolator() }

    var isOpen = false
    var gravity = AppConfig.bottomBarSidebarGravity
    var lockedGravity: String? = null
    var bookshelfGroupsExpanded = false
    var bookGroups: List<BookGroup> = emptyList()

    private var sideNavigationBackgroundJob: Job? = null
    private var sideNavigationBackgroundLoadingKey: String? = null
    private var sideNavigationBackgroundKey: String? = null
    private var sideNavigationBackgroundBitmap: Bitmap? = null

    /** 侧边面板液态玻璃：采样源是兄弟子树 `content_container`，只在面板打开期间绑定。 */
    private var sideNavigationGlassView: StableLiquidGlassView? = null

    /** 玻璃之上的遮罩补偿层：面板外被 `sideNavigationScrim` 压暗多少，玻璃就补多少。 */
    private var sideNavigationGlassScrim: View? = null
    private var sideNavigationGlassActive = false

    /** 玻璃层是否已测量：未测量前不让出面板底色（与阅读页底部菜单同一纪律）。 */
    private val sideNavigationGlassYielded: Boolean
        get() = sidebarGlassFillYielded(
            active = sideNavigationGlassActive,
            glassWidth = sideNavigationGlassView?.width ?: 0,
            glassHeight = sideNavigationGlassView?.height ?: 0
        )

    /** 面板表面是否要让出实底：自定义侧边背景图或玻璃层接管时，面板与内容卡都改半透明。 */
    private val sideNavigationTranslucentSurface: Boolean
        get() = sideNavigationGlassYielded || binding.sideNavigationBackground.isVisible

    fun sideNavigationButtonMap(): Map<Int, AppCompatImageButton> = binding.run {
        linkedMapOf(
            R.id.menu_bookshelf to sideNavBookshelf,
            R.id.menu_discovery to sideNavDiscovery,
            R.id.menu_rss to sideNavRss,
            R.id.menu_read_record to sideNavReadRecord,
            R.id.menu_my_config to sideNavMyConfig
        )
    }

    fun sideNavigationRowMap(): Map<Int, View> = binding.run {
        linkedMapOf(
            R.id.menu_bookshelf to sideNavBookshelfRow,
            R.id.menu_discovery to sideNavDiscoveryRow,
            R.id.menu_rss to sideNavRssRow,
            R.id.menu_read_record to sideNavReadRecordRow,
            R.id.menu_my_config to sideNavMyConfigRow
        )
    }

    private fun sideNavigationTextMap(): Map<Int, TextView> = binding.run {
        linkedMapOf(
            R.id.menu_bookshelf to sideNavBookshelfText,
            R.id.menu_discovery to sideNavDiscoveryText,
            R.id.menu_rss to sideNavRssText,
            R.id.menu_read_record to sideNavReadRecordText,
            R.id.menu_my_config to sideNavMyConfigText
        )
    }

    fun updateSideNavigationItems() = binding.run {
        val selectedItemId = host.selectedNavItemId
        val mergedDiscovery = host.isDiscoveryRssMerged
        sideNavigationButtonMap().forEach { (itemId, button) ->
            val menuItem = bottomNavigationView.menu.findItem(itemId)
            val visible = menuItem?.isVisible == true && !(mergedDiscovery && itemId == R.id.menu_rss)
            sideNavigationRowMap()[itemId]?.isVisible = visible
            button.isVisible = visible
            button.isSelected = itemId == selectedItemId
            val title = sideNavigationTitle(itemId, menuItem?.title)
            button.contentDescription = title
            button.setImageDrawable(menuItem?.icon?.constantState?.newDrawable()?.mutate() ?: menuItem?.icon)
            button.imageTintList = null
            sideNavigationTextMap()[itemId]?.let {
                it.text = title
                it.applyUiTitleTypeface(context)
            }
            sideNavigationRowMap()[itemId]?.background = createSideNavigationRowDrawable(itemId == selectedItemId)
        }
        sideNavBookshelfGroups.isVisible = bookshelfGroupsExpanded &&
            bottomNavigationView.menu.findItem(R.id.menu_bookshelf)?.isVisible == true
        sideNavAiRow.isVisible = AppConfig.aiAssistantEnabled
        sideNavAi.setImageDrawable(NavigationBarIconConfig.currentDrawable(context, "ai", false))
        sideNavAi.imageTintList = bottomNavigationView.createThemeColorStateList()
        sideNavAi.contentDescription = context.getString(R.string.side_nav_assistant)
        sideNavAiText.text = context.getString(R.string.side_nav_assistant)
        sideNavAiText.applyUiTitleTypeface(context)
    }

    private fun sideNavigationTitle(itemId: Int, fallback: CharSequence?): CharSequence {
        return when (itemId) {
            R.id.menu_read_record -> context.getString(R.string.side_nav_stats)
            else -> fallback ?: ""
        }
    }

    fun renderSideBookshelfGroups() {
        binding.run {
            sideNavBookshelfGroups.removeAllViews()
            val visible = bookshelfGroupsExpanded &&
                host.isSidebarMode &&
                bottomNavigationView.menu.findItem(R.id.menu_bookshelf)?.isVisible == true &&
                bookGroups.isNotEmpty()
            sideNavBookshelfGroups.isVisible = visible
            if (!visible) return@run
            val savedIndex = AppConfig.saveTabPosition.coerceAtLeast(0)
            bookGroups.forEachIndexed { index, group ->
                sideNavBookshelfGroups.addView(createSideBookshelfGroupRow(group, index == savedIndex))
            }
        }
    }

    private fun createSideBookshelfGroupRow(group: BookGroup, selected: Boolean): View {
        return TextView(context).apply {
            text = group.groupName
            textSize = 15f
            applyUiTitleTypeface(context)
            setTextColor(
                if (selected) {
                    context.primaryTextColor
                } else {
                    context.secondaryTextColor
                }
            )
            maxLines = 1
            includeFontPadding = false
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(14.dpToPx(), 0, 14.dpToPx(), 0)
            background = createSideNavigationGroupDrawable(selected)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                44.dpToPx()
            ).apply {
                bottomMargin = 6.dpToPx()
            }
            setOnClickListener {
                host.onSelectBookshelfGroup(group)
                closeSideNavigation()
            }
        }
    }

    fun placeSideNavigation(animate: Boolean) {
        if (!host.isSidebarMode) return
        binding.run {
            sideNavigationPanel.animate().cancel()
            updateSideNavigationPanelWidth()
            if (sideNavigationPanel.width == 0) {
                sideNavigationPanel.doOnLayout { placeSideNavigation(animate) }
                return@run
            }
            applySideNavigationEdge(gravity)
            val closedOffset = sideNavigationClosedOffset()
            val target = if (isOpen) 0f else closedOffset.toFloat()
            if (animate) {
                animateSideNavigationScrim(isOpen)
                sideNavigationPanel.animate()
                    .translationX(target)
                    .setDuration(220L)
                    .setInterpolator(pulseInterpolator)
                    .withEndAction { if (!isOpen) unbindSideNavigationGlass() }
                    .start()
            } else {
                sideNavigationPanel.translationX = target
                sideNavigationScrim.alpha = if (isOpen) 1f else 0f
                sideNavigationScrim.isVisible = isOpen
                sideNavigationGlassScrim?.alpha = if (isOpen) 1f else 0f
                if (!isOpen) unbindSideNavigationGlass()
            }
        }
    }

    private fun applySideNavigationEdge(gravity: String) = binding.run {
        val fromEnd = gravity == "end"
        (sideNavigationPanel.layoutParams as? ConstraintLayout.LayoutParams)?.let {
            it.startToStart = ConstraintSet.PARENT_ID
            it.endToEnd = ConstraintSet.PARENT_ID
            it.startToEnd = ConstraintLayout.LayoutParams.UNSET
            it.endToStart = ConstraintLayout.LayoutParams.UNSET
            it.horizontalBias = if (fromEnd) 1f else 0f
            sideNavigationPanel.layoutParams = it
        }
    }

    private fun sideNavigationClosedOffset(): Int = binding.run {
        if (gravity == "end") {
            sideNavigationPanel.width + 14.dpToPx()
        } else {
            -sideNavigationPanel.width - 14.dpToPx()
        }
    }

    private fun updateSideNavigationPanelWidth() = binding.run {
        val rootWidth = root.width
        val rootHeight = root.height
        if (rootWidth <= 0 || rootHeight <= 0) return@run
        val percent = if (rootWidth > rootHeight) 0.33f else 0.66f
        (sideNavigationPanel.layoutParams as? ConstraintLayout.LayoutParams)?.let {
            if (it.matchConstraintPercentWidth != percent) {
                it.matchConstraintPercentWidth = percent
                sideNavigationPanel.layoutParams = it
            }
        }
        applySideNavigationBackground()
    }

    private fun applySideNavigationSurface() = binding.run {
        sideNavigationPanel.background = createSideNavigationPanelDrawable()
        sideNavigationHeader.background = createSideNavigationHeaderDrawable()
        sideSearchRow.background = createSideNavigationSearchDrawable()
        updateSideNavigationItems()
    }

    fun clearSideNavigationBackground(
        cancelLoading: Boolean = true,
        refreshSurface: Boolean = true,
    ) = binding.run {
        if (cancelLoading) {
            sideNavigationBackgroundJob?.cancel()
            sideNavigationBackgroundJob = null
            sideNavigationBackgroundLoadingKey = null
        }
        sideNavigationBackgroundKey = null
        sideNavigationBackground.setImageDrawable(null)
        sideNavigationBackground.isVisible = false
        sideNavigationBackgroundBitmap?.takeIf { !it.isRecycled }?.recycle()
        sideNavigationBackgroundBitmap = null
        if (refreshSurface) applySideNavigationSurface()
    }

    fun onDestroy() {
        deactivateSideNavigationGlass(refreshSurface = false)
        clearSideNavigationBackground(refreshSurface = false)
    }

    fun applySideNavigationBackground() = binding.run {
        val path = NavigationBarIconConfig.currentSidebarBackgroundPath(AppConfig.isNightTheme)
        if (path.isNullOrBlank()) {
            clearSideNavigationBackground()
            return@run
        }
        val targetWidth = sideNavigationPanel.width.takeIf { it > 0 } ?: root.width
        val targetHeight = sideNavigationPanel.height.takeIf { it > 0 } ?: root.height
        if (targetWidth <= 0 || targetHeight <= 0) {
            applySideNavigationSurface()
            return@run
        }
        val cacheKey = "$path@$targetWidth@$targetHeight"
        sideNavigationBackgroundBitmap?.takeIf {
            sideNavigationBackgroundKey == cacheKey && !it.isRecycled
        }?.let { bitmap ->
            sideNavigationBackground.setImageBitmap(bitmap)
            sideNavigationBackground.isVisible = true
            applySideNavigationSurface()
            return@run
        }
        if (sideNavigationBackgroundLoadingKey == cacheKey) {
            applySideNavigationSurface()
            return@run
        }
        sideNavigationBackgroundJob?.cancel()
        sideNavigationBackgroundLoadingKey = cacheKey
        if (sideNavigationBackgroundKey != cacheKey) {
            sideNavigationBackground.setImageDrawable(null)
            sideNavigationBackground.isVisible = false
        }
        applySideNavigationSurface()
        sideNavigationBackgroundJob = coroutineScope.launch {
            val bitmap = withContext(IO) {
                runCatching {
                    BitmapUtils.decodeBitmap(path, targetWidth.coerceAtLeast(1), targetHeight.coerceAtLeast(1))
                }.getOrNull()
            }
            if (sideNavigationBackgroundLoadingKey != cacheKey ||
                NavigationBarIconConfig.currentSidebarBackgroundPath(AppConfig.isNightTheme) != path ||
                !host.isHostAlive
            ) {
                bitmap?.takeIf { !it.isRecycled }?.recycle()
                return@launch
            }
            sideNavigationBackgroundLoadingKey = null
            sideNavigationBackgroundKey = cacheKey
            sideNavigationBackgroundBitmap?.takeIf { it !== bitmap && !it.isRecycled }?.recycle()
            sideNavigationBackgroundBitmap = bitmap
            if (bitmap == null) {
                sideNavigationBackground.setImageDrawable(null)
                sideNavigationBackground.isVisible = false
            } else {
                sideNavigationBackground.setImageBitmap(bitmap)
                sideNavigationBackground.isVisible = true
            }
            applySideNavigationSurface()
        }
    }

    fun updateSideGoalHeader() {
        coroutineScope.launch {
            val goalConfig = ReadRecordWidgetStore.loadGoalConfig()
            val todayTime = withContext(IO) {
                appDb.readRecordDailyDao.get(LocalDate.now().toString())?.readTime ?: 0L
            }
            val todayText = formatSideReadDuration(todayTime)
            binding.sideGoalAvatar.loadReadRecordAvatar(goalConfig.avatar)
            binding.sideGoalUserName.text = goalConfig.userName?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.read_record_goal_card)
            binding.sideGoalToday.text = context.getString(R.string.read_record_goal_today, todayText)
            binding.sideGoalUserName.applyUiTitleTypeface(context)
            binding.sideGoalToday.typeface = context.uiTypeface()
        }
    }

    private fun formatSideReadDuration(duration: Long): String {
        val totalMinutes = (duration / DateUtils.MINUTE_IN_MILLIS).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> {
                "${context.getString(R.string.duration_hour, hours)} ${context.getString(R.string.duration_minute, minutes)}"
            }

            hours > 0 -> context.getString(R.string.duration_hour, hours)
            else -> context.getString(R.string.duration_minute, minutes)
        }
    }

    private fun animateSideNavigationScrim(show: Boolean) = binding.run {
        sideNavigationScrim.animate().cancel()
        val compensation = sideNavigationGlassScrim
        compensation?.animate()?.cancel()
        if (show) {
            sideNavigationScrim.alpha = 0f
            sideNavigationScrim.isVisible = true
            sideNavigationScrim.animate()
                .alpha(1f)
                .setDuration(180L)
                .setInterpolator(pulseInterpolator)
                .start()
            compensation?.apply {
                alpha = 0f
                isVisible = true
                animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(pulseInterpolator)
                    .start()
            }
        } else {
            sideNavigationScrim.animate()
                .alpha(0f)
                .setDuration(160L)
                .setInterpolator(pulseInterpolator)
                .withEndAction {
                    if (!isOpen) {
                        sideNavigationScrim.isVisible = false
                    }
                }
                .start()
            compensation?.apply {
                animate()
                    .alpha(0f)
                    .setDuration(160L)
                    .setInterpolator(pulseInterpolator)
                    .withEndAction {
                        if (!isOpen) {
                            isVisible = false
                        }
                    }
                    .start()
            }
        }
    }

    fun openSideNavigation(gravity: String) {
        if (!host.isSidebarMode) return
        if (isOpen) return
        this.gravity = gravity.takeIf { it == "end" } ?: "start"
        lockedGravity = this.gravity
        binding.sideNavigationPanel.background = createSideNavigationPanelDrawable()
        binding.sideNavigationPanel.animate().cancel()
        updateSideNavigationPanelWidth()
        applySideNavigationEdge(this.gravity)
        isOpen = false
        binding.sideNavigationPanel.isVisible = true
        binding.sideNavigationPanel.doOnLayout {
            applySideNavigationEdge(this.gravity)
            binding.sideNavigationPanel.translationX = sideNavigationClosedOffset().toFloat()
            isOpen = true
            refreshSideNavigationGlass()
            placeSideNavigation(animate = true)
        }
    }

    fun closeSideNavigation() {
        if (!isOpen) return
        isOpen = false
        placeSideNavigation(animate = true)
        lockedGravity = null
    }

    /**
     * 侧边面板的玻璃层与遮罩补偿层。
     *
     * 两层都插在面板最前面：绘制顺序为「面板底色 → 玻璃 → 遮罩补偿 → 面板内容」，
     * 于是玻璃采到的是面板外侧那层真实内容，补偿层再把 `sideNavigationScrim`
     * 对面板外的压暗量补回来，面板内外亮度一致。
     */
    fun setupSideNavigationGlass() = binding.run {
        if (sideNavigationGlassView != null) return
        val glass = StableLiquidGlassView(context).apply {
            visibility = View.GONE
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val compensation = View(context).apply {
            setBackgroundColor(AppColorUtils.withAlpha(Color.BLACK, SIDEBAR_SCRIM_ALPHA))
            alpha = 0f
            visibility = View.GONE
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        sideNavigationPanel.addView(glass, 0, params)
        sideNavigationPanel.addView(compensation, 1, FrameLayout.LayoutParams(params))
        // 玻璃层首次由 GONE 转 VISIBLE 的那一帧还没测量：量到尺寸后再让出面板底色，
        // 否则会露出一帧透明空面板（与阅读页底部菜单同一个失败形态）。
        glass.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            if (view.width > 0 && view.height > 0 && sideNavigationGlassActive) {
                applySideNavigationSurface()
            }
        }
        sideNavigationGlassView = glass
        sideNavigationGlassScrim = compensation
    }

    /**
     * 按当前档位 / 设备能力决定侧边面板是否走液态玻璃，必须每次打开面板时调用。
     *
     * 返回 null（solid 档 / API<33 / 低内存 / 墨水屏 / 无采样源 / 自定义侧边背景图）
     * 时保持面板原有实底，不做任何层叠改动。
     */
    fun refreshSideNavigationGlass() {
        val glass = sideNavigationGlassView ?: return
        val customBackground = !NavigationBarIconConfig
            .currentSidebarBackgroundPath(AppConfig.isNightTheme)
            .isNullOrBlank()
        val source = binding.contentContainer.takeIf {
            it.isShown && it.width > 0 && it.height > 0
        }
        val spec = contentLiquidGlassSpec(
            params = GlassMaterialPreset.current(resolvedExploreGlassMode()),
            density = resources.displayMetrics.density,
            sdkInt = Build.VERSION.SDK_INT,
            sourceAvailable = sidebarGlassSourceAllowed(
                hasCustomBackground = customBackground,
                sourceAvailable = source != null
            ),
            isLowRam = ExploreGlassBackdrop.isLowRamDevice(context),
            isEInk = AppConfig.isEInkMode
        )
        if (spec == null || source == null) {
            deactivateSideNavigationGlass()
            return
        }
        val newlyActive = !sideNavigationGlassActive
        sideNavigationGlassActive = true
        glass.setCornerRadius(0f)
        glass.applyLiquidGlassSpec(spec)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            glass.foreground = createSideNavigationGlassEdgeDrawable()
        }
        glass.bind(source)
        glass.visibility = View.VISIBLE
        sideNavigationGlassScrim?.apply {
            isVisible = true
            // 与面板外的压暗保持同一时刻的同一量：打开过程中由 scrim 动画同步推进。
            alpha = binding.sideNavigationScrim.alpha
        }
        if (newlyActive) {
            // 面板底色 / 标题卡着色依赖激活态，首次激活时整体重算一次。
            applySideNavigationSurface()
        }
    }

    /** 回到实底面板：解绑采样源并隐藏玻璃与补偿层。 */
    fun deactivateSideNavigationGlass(refreshSurface: Boolean = true) {
        val wasActive = sideNavigationGlassActive
        sideNavigationGlassActive = false
        sideNavigationGlassView?.apply {
            bind(null)
            // View.setForeground 是 API 23+；描边只在玻璃激活（API 33+）时设置过，
            // 低版本上跳过清理即可，bind(null) 已移除玻璃层。
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                foreground = null
            }
            visibility = View.GONE
        }
        sideNavigationGlassScrim?.apply {
            animate().cancel()
            alpha = 0f
            visibility = View.GONE
        }
        if (wasActive && refreshSurface) applySideNavigationSurface()
    }

    /**
     * 面板收起后解绑：底层库每帧把采样源整树录制进 `RenderNode`，
     * 抽屉关闭时不应继续付出这份开销。
     */
    private fun unbindSideNavigationGlass() {
        if (isOpen) return
        sideNavigationGlassView?.bind(null)
    }

    fun createSideNavigationScrimDrawable(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(AppColorUtils.withAlpha(Color.BLACK, SIDEBAR_SCRIM_ALPHA))
        }
    }

    /** 玻璃面板没有面板底色可挂描边，边缘线改挂在玻璃层前景上。 */
    private fun createSideNavigationGlassEdgeDrawable(): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 0f
            setColor(Color.TRANSPARENT)
            setStroke(1.dpToPx(), UiCorner.borderLineColor(context))
        }
    }

    fun createSideNavigationHeaderDrawable(): GradientDrawable {
        val baseColor = context.bottomBackground
        val isLight = AppColorUtils.isColorLight(baseColor)
        val translucentSurface = sideNavigationTranslucentSurface
        val surface = if (translucentSurface) {
            AppColorUtils.withAlpha(
                if (AppConfig.isNightTheme) Color.BLACK else Color.WHITE,
                if (AppConfig.isNightTheme) 0.20f else 0.42f
            )
        } else {
            AppColorUtils.blendColors(
                baseColor,
                if (isLight) Color.WHITE else Color.BLACK,
                if (isLight) 0.34f else 0.16f
            )
        }
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = UiCorner.panelRadius(context)
            setColor(surface)
            setStroke(1.dpToPx(), UiCorner.borderLineColor(context))
        }
    }

    fun createSideNavigationSearchDrawable(): GradientDrawable {
        val searchSurfaceColor = if (AppConfig.isNightTheme) {
            AppColorUtils.withAlpha(Color.rgb(52, 52, 56), 0.42f)
        } else {
            AppColorUtils.withAlpha(Color.rgb(120, 120, 128), 0.22f)
        }
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = UiCorner.searchRadius(18f)
            setColor(searchSurfaceColor)
            setStroke(0, Color.TRANSPARENT)
        }
    }

    fun createSideNavigationPanelDrawable(): GradientDrawable {
        val baseColor = context.bottomBackground
        val translucentSurface = sideNavigationTranslucentSurface
        val hasCustomBackground = !NavigationBarIconConfig
            .currentSidebarBackgroundPath(AppConfig.isNightTheme)
            .isNullOrBlank()
        val clearSurface = !translucentSurface && !hasCustomBackground &&
            GlassSurface.dialogClearAllowed(context)
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 0f
            setColor(
                when {
                    translucentSurface -> Color.TRANSPARENT
                    clearSurface -> GlassMaterialPreset.clearSurfaceColor(baseColor)
                    else -> baseColor
                }
            )
            if (translucentSurface) {
                setStroke(0, Color.TRANSPARENT)
            } else {
                setStroke(1.dpToPx(), UiCorner.borderLineColor(context))
            }
        }
    }

    fun createSideNavigationRowDrawable(selected: Boolean): Drawable {
        val fill = if (selected) {
            if (sideNavigationTranslucentSurface) {
                AppColorUtils.withAlpha(
                    if (AppConfig.isNightTheme) Color.BLACK else Color.WHITE,
                    if (AppConfig.isNightTheme) 0.18f else 0.34f
                )
            } else {
                if (AppConfig.isNightTheme) {
                    AppColorUtils.withAlpha(Color.rgb(52, 52, 56), 0.46f)
                } else {
                    AppColorUtils.withAlpha(Color.rgb(120, 120, 128), 0.20f)
                }
            }
        } else {
            Color.TRANSPARENT
        }
        return InsetDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = UiCorner.actionRadius(context)
                setColor(fill)
                setStroke(0, Color.TRANSPARENT)
            },
            4.dpToPx(),
            5.dpToPx(),
            4.dpToPx(),
            5.dpToPx()
        )
    }

    private fun createSideNavigationGroupDrawable(selected: Boolean): Drawable {
        val fill = if (selected) {
            if (AppConfig.isNightTheme) {
                AppColorUtils.withAlpha(Color.rgb(52, 52, 56), 0.42f)
            } else {
                AppColorUtils.withAlpha(Color.rgb(120, 120, 128), 0.18f)
            }
        } else {
            Color.TRANSPARENT
        }
        return InsetDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = UiCorner.actionRadius(context)
                setColor(fill)
                setStroke(0, Color.TRANSPARENT)
            },
            12.dpToPx(),
            0,
            12.dpToPx(),
            0
        )
    }
}
