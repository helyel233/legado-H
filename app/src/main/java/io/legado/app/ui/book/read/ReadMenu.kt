package io.legado.app.ui.book.read

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.content.Context
import android.database.ContentObserver
import android.graphics.RectF
import android.net.Uri
import android.provider.Settings
import android.util.AttributeSet
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.BookType
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReadMenuCustomButton
import io.legado.app.help.book.BookSessionLoadCoordinator
import io.legado.app.help.book.library.LibraryCloudState
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.help.config.UiAestheticPrefs
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.source.getSourceType
import io.legado.app.lib.theme.TopBarChromeSpec
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.ReadBook
import io.legado.app.model.SourceCallBack
import io.legado.app.ui.book.read.config.rememberReaderMenuDialogStyle
import io.legado.app.ui.browser.WebViewActivity
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.glassPanelFillYielded
import io.legado.app.ui.main.explore.resolvedExploreGlassMode
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppMotionTokens
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.activity
import io.legado.app.utils.buildMainHandler
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.openUrl
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.startActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class ReadMenu @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    // region Public API
    var canShowMenu: Boolean = false

    fun reset() {
        val nextCapsule = UiAestheticPrefs.readerFloatingCapsule
        val capsuleChanged = floatingCapsuleEnabled != nextCapsule
        floatingCapsuleEnabled = nextCapsule
        updateColorConfig()
        updateButtonLayout()
        upBookView()
        upSeekBar()
        if (visibility == VISIBLE && (capsuleChanged || !glassHelper.bottomGlassActive)) {
            refreshMenuGlass()
            callBack.upSystemUiVisibility()
        }
    }

    fun refreshMenuColorFilter() {
        updateColorConfig()
    }

    fun upBrightnessState() {
        brightnessAuto = context.getPrefBoolean(PreferKey.brightnessAuto, true) || !showBrightnessView
        setScreenBrightness(AppConfig.readBrightness.toFloat())
    }

    fun setScreenBrightness(value: Float) {
        activity?.run {
            fun setBrightness(v: Float) {
                val params = window.attributes
                params.screenBrightness = v
                window.attributes = params
            }
            val autoBrightness = BRIGHTNESS_OVERRIDE_NONE
            if (brightnessAuto || value == autoBrightness) {
                setBrightness(autoBrightness)
                return
            }
            val brightness = if (value < 1f) 0.004f else value / 255f
            var isSunMax = false
            if (brightness == 1f) {
                val sysBrightness = getCurrentBrightness(context)
                if (sysBrightness == 255) {
                    isSunMax = true
                }
            }
            if (isSunMax) {
                //注册前先反注册旧 observer，避免重复调用累积多个监听
                contentObserver?.let {
                    context.contentResolver.unregisterContentObserver(it)
                }
                contentObserver = object : ContentObserver(buildMainHandler()) {
                    override fun onChange(selfChange: Boolean, uri: Uri?) {
                        super.onChange(selfChange, uri)
                        if (contentObserver == null) return
                        if (uri == Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)) {
                            val sysBrightness = getCurrentBrightness(context)
                            if (sysBrightness < 200) {
                                setBrightness(brightness)
                                contentObserver?.let {
                                    context.contentResolver.unregisterContentObserver(it)
                                }
                                contentObserver = null
                            } else if (sysBrightness < 255) {
                                setBrightness(brightness)
                            } else {
                                setBrightness(autoBrightness)
                            }
                        }
                    }
                }
                val brightnessUri = Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)
                context.contentResolver.registerContentObserver(
                    brightnessUri, false, contentObserver!!
                )
                setBrightness(autoBrightness)
            } else {
                setBrightness(brightness)
            }
        }
    }

    fun runMenuIn(anim: Boolean = !AppConfig.isEInkMode) {
        callBack.onMenuShow()
        refreshTopBarChrome()
        this.visibility = VISIBLE
        isTopBarVisible = true
        isBottomMenuVisible = true
        refreshMenuGlass()
        // 玻璃判定先于系统栏同步：玻璃激活时导航栏区域要全程让给玻璃
        callBack.upSystemUiVisibility()
        if (!LocalConfig.readMenuHelpVersionIsLast) {
            callBack.showHelp()
        }
    }

    fun runMenuOut(anim: Boolean = !AppConfig.isEInkMode, onMenuOutEnd: (() -> Unit)? = null) {
        if (isMenuOutAnimating) return
        isMenuOutAnimating = true
        callBack.onMenuHide()
        this.onMenuOutEnd = onMenuOutEnd
        isTopBarVisible = false
        isBottomMenuVisible = false
        // 延迟清理状态（等待动画结束）
        postDelayed({
            this.visibility = INVISIBLE
            hideMenuGlass()
            callBack.onMenuHidden()
            canShowMenu = false
            isMenuOutAnimating = false
            onMenuOutEnd?.invoke()
            callBack.upSystemUiVisibility()
        }, if (anim) 300L else 0L)
    }

    fun bottomMenuBoundsIn(target: android.view.View): RectF? {
        val bounds = bottomMenuBounds ?: return null
        if (bounds.width() <= 0 || bounds.height() <= 0) return null
        if (target.width <= 0 || target.height <= 0) return null
        val targetLocation = IntArray(2)
        target.getLocationInWindow(targetLocation)
        return RectF(
            bounds.left - targetLocation[0],
            bounds.top - targetLocation[1],
            bounds.right - targetLocation[0],
            bounds.bottom - targetLocation[1]
        )
    }

    fun upBookView() {
        val currentBook = ReadBook.book
        directReader = callBack.isEpubCoreBook()
        replaceRulesSupported = callBack.supportsReplaceRules()
        currentBookName = currentBook?.name
        if (callBack.isEpubCoreBook()) {
            // EPUB 直读的章标题/URL 要查库（直读不用 TextChapter，内存里没有），
            // 放到 IO 里异步填：这里是每次唤出菜单都会走的路径，主线程查库
            // 在低端机/库较大时会让人感觉到菜单弹出卡顿
            loadEpubCoreChapterAsync()
            upSeekBar()
            canGoPrev = ReadBook.durChapterIndex != 0
            canGoNext = ReadBook.durChapterIndex != ReadBook.simulatedChapterSize - 1
            return
        }
        val currentTextChapter = ReadBook.curTextChapter
        val chapter = currentTextChapter?.chapter
        if (chapter != null) {
            // 内存里已有当前章，直接填，不必查库
            applyTextChapter(chapter, currentTextChapter.title)
            upSeekBar()
            canGoPrev = ReadBook.durChapterIndex != 0
            canGoNext = ReadBook.durChapterIndex != ReadBook.simulatedChapterSize - 1
            return
        }
        val book = currentBook ?: run {
            currentChapterUrl = null
            currentChapterName = null
            return
        }
        // 兜底：内存里没有当前章（异常/恢复场景），查库也放到 IO
        viewScope()?.launch {
            val loaded = withContext(Dispatchers.IO) {
                appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
                    ?: BookSessionLoadCoordinator.default.findStagedChapter(
                        book.bookUrl,
                        ReadBook.durChapterIndex
                    )
            }
            if (loaded != null) {
                applyTextChapter(loaded, null)
                upSeekBar()
                canGoPrev = ReadBook.durChapterIndex != 0
                canGoNext = ReadBook.durChapterIndex != ReadBook.simulatedChapterSize - 1
            } else {
                currentChapterUrl = null
                currentChapterName = book.durChapterTitle?.takeIf { it.isNotBlank() }
            }
        }
    }

    /** 只做 UI 赋值，不含任何 IO */
    private fun applyTextChapter(
        chapter: io.legado.app.data.entities.BookChapter,
        fallbackTitle: String?
    ) {
        currentChapterName = fallbackTitle?.takeIf { it.isNotBlank() }
            ?: chapter.title.takeIf { it.isNotBlank() }
            ?: ReadBook.book?.durChapterTitle?.takeIf { it.isNotBlank() }
        currentChapterUrl = if (ReadBook.isLocalBook) null else resolveChapterUrl(chapter)
    }

    private fun loadEpubCoreChapterAsync() {
        viewScope()?.launch {
            val title = withContext(Dispatchers.IO) { callBack.epubCoreChapterTitle() }
            val url = withContext(Dispatchers.IO) { callBack.epubCoreChapterUrl() }
            currentChapterName = title.orEmpty()
            currentChapterUrl = url
        }
    }

    /** View 自己的协程作用域：没 attach 上就不干，避免空 activity */
    private fun viewScope(): CoroutineScope? = activity?.lifecycleScope

    fun upSeekBar() {
        when (AppConfig.progressBarBehavior) {
            "page" -> {
                val epubPageCount = callBack.epubCorePageCount()
                if (epubPageCount > 0) {
                    seekMax = epubPageCount - 1
                    seekProgress = callBack.epubCorePageIndex().coerceIn(0, seekMax)
                } else {
                    ReadBook.curTextChapter?.let {
                        seekMax = it.pageSize - 1
                        seekProgress = ReadBook.durPageIndex
                    }
                }
            }
            "chapter" -> {
                seekMax = ReadBook.simulatedChapterSize - 1
                seekProgress = ReadBook.durChapterIndex
            }
        }
    }

    fun setSeekPage(seek: Int) {
        seekProgress = seek
    }

    fun setAutoPage(autoPage: Boolean) {
        autoPageActive = autoPage
    }

    fun updateCloudLibraryState(state: LibraryCloudState) {
        cloudState = state
        showCloudIcon = callBack.isLibraryCloudEnabled()
    }
    // endregion

    // region Private state
    private val callBack: CallBack get() = activity as CallBack
    private var composeView: ComposeView? = null
    private val glassHelper = ReadMenuGlassHelper(context)
    private var liquidGlassSource: ViewGroup? = null
    private var floatingCapsuleEnabled by mutableStateOf(UiAestheticPrefs.readerFloatingCapsule)
    /** 底部菜单当前是否由液态玻璃铺底：决定阅读页导航栏区域是否让给玻璃。 */
    val isBottomGlassActive: Boolean get() = glassHelper.bottomGlassActive
    /** 顶部菜单当前是否处于悬浮圆角模式（决定状态栏图标极性是否改按正文背景）。 */
    val isTopBarFloating: Boolean
        get() = isTopBarVisible && (resolveTopBarChrome(topBarHeightPx).floating || (floatingCapsuleEnabled && !AppConfig.isEInkMode))
    /** 当前生效的玻璃着色透明度（0 = 玻璃未激活）。 */
    val glassTintAlpha: Float get() = glassHelper.glassTintAlpha
    private var topBarHeightPx by mutableFloatStateOf(0f)
    private var topBarChromeSignature by mutableStateOf(TopBarConfig.currentSignature(AppConfig.isNightTheme))
    private var cachedTopBarConfigKey: String? = null
    private var cachedTopBarConfig: TopBarConfig.Config? = null
    private var confirmSkipToChapter: Boolean = false
    private var isMenuOutAnimating = false
    private var onMenuOutEnd: (() -> Unit)? = null
    private var contentObserver: ContentObserver? = null

    private val immersiveMenu: Boolean
        get() = AppConfig.readBarStyleFollowPage && ReadBookConfig.durConfig.curBgType() == 0

    private val showBrightnessView: Boolean
        get() = context.getPrefBoolean(PreferKey.showBrightnessView, true)

    // Compose state
    private var isTopBarVisible by mutableStateOf(false)
    private var isBottomMenuVisible by mutableStateOf(false)
    private var seekProgress by mutableIntStateOf(0)
    private var seekMax by mutableIntStateOf(0)
    private var canGoPrev by mutableStateOf(false)
    private var canGoNext by mutableStateOf(false)
    private var brightnessAuto by mutableStateOf(true)
    private var currentBookName by mutableStateOf<String?>(null)
    private var currentChapterName by mutableStateOf<String?>(null)
    private var currentChapterUrl by mutableStateOf<String?>(null)
    private var cloudState by mutableStateOf(LibraryCloudState.DISABLED)
    private var showCloudIcon by mutableStateOf(false)
    private var autoPageActive by mutableStateOf(false)
    private var buttonLayout by mutableStateOf(ReadMenuButtonConfig.defaultLayout())
    private var directReader by mutableStateOf(false)
    private var replaceRulesSupported by mutableStateOf(false)
    private var customButtonMetadata by mutableStateOf(emptyMap<Long, ReadMenuCustomButton>())
    private var bottomMenuBounds by mutableStateOf<RectF?>(null)
    private var clearMenuSurface by mutableStateOf(false)
    private var colorTick by mutableIntStateOf(0)
    // endregion

    init {
        // 设置 FrameLayout 背景透明，避免退出时闪白屏
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        // 玻璃层必须在 Compose 内容之前加入：同层子 View 的绘制顺序即叠放顺序
        glassHelper.attachTo(this)
        composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { LegadoComposeTheme { ReadMenuContent() } }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        upBrightnessState()
        updateButtonLayout()
    }

    private fun resolveTopBarConfig(): TopBarConfig.Config {
        val key = TopBarConfig.currentSignature(AppConfig.isNightTheme)
        val cached = cachedTopBarConfig
        if (key == cachedTopBarConfigKey && cached != null) {
            return cached
        }
        return TopBarConfig.currentConfig(context, AppConfig.isNightTheme).also {
            cachedTopBarConfigKey = key
            cachedTopBarConfig = it
        }
    }

    private fun resolveTopBarChrome(heightPx: Float = topBarHeightPx): TopBarChromeSpec.Chrome {
        val config = resolveTopBarConfig()
        val baseRadius = resources.getDimension(R.dimen.ui_panel_radius)
        return TopBarChromeSpec.resolve(baseRadius, config, heightPx)
    }

    private fun refreshTopBarChrome() {
        val next = TopBarConfig.currentSignature(AppConfig.isNightTheme)
        if (topBarChromeSignature != next) {
            topBarChromeSignature = next
        }
    }

    /** 设置底部菜单液态玻璃的采样源（阅读页正文视图，必须是本视图的兄弟子树）。 */
    fun setLiquidGlassSource(source: ViewGroup?) {
        liquidGlassSource = source
    }

    /**
     * 按当前档位 / 设备能力决定顶部与底部菜单是否走液态玻璃。
     *
     * 每次唤出菜单时调用一次：采样源是否可见、是否 EPUB 直读（WebView 不可采样）
     * 都可能随书籍切换变化。返回 null（solid 档 / API<33 / 低内存 / 墨水屏 / 无源）
     * 时两处都保持原有实底菜单，不做任何布局改动。
     */
    private fun refreshMenuGlass() {
        clearMenuSurface = GlassSurface.dialogClearAllowed(context)
        floatingCapsuleEnabled = UiAestheticPrefs.readerFloatingCapsule
        glassHelper.refresh(
            source = liquidGlassSource,
            directReader = directReader,
            glassMode = resolvedExploreGlassMode()
        )
    }

    /** 菜单收起动画结束后解绑：不采样就没有每帧整树录制。 */
    private fun hideMenuGlass() {
        glassHelper.hide()
    }

    private fun updateBottomGlassGeometry(
        windowLeft: Float,
        windowTop: Float,
        width: Int,
        height: Int,
        floatingCapsule: Boolean,
        capsuleCornerRadiusPx: Float,
    ) {
        glassHelper.updateBottomGeometry(
            host = this,
            windowLeft = windowLeft,
            windowTop = windowTop,
            width = width,
            height = height,
            floatingCapsule = floatingCapsule,
            capsuleCornerRadiusPx = capsuleCornerRadiusPx
        )
    }

    private fun updateTopGlassGeometry(
        windowLeft: Float,
        windowTop: Float,
        width: Int,
        height: Int,
        floatingCapsule: Boolean,
        capsuleCornerRadiusPx: Float,
    ) {
        val topChrome = resolveTopBarChrome(height.toFloat())
        val topCornerRadiusPx = when {
            floatingCapsule -> capsuleCornerRadiusPx
            topChrome.floating -> topChrome.radiusPx
            else -> 0f
        }
        glassHelper.updateTopGeometry(
            host = this,
            windowLeft = windowLeft,
            windowTop = windowTop,
            width = width,
            height = height,
            topCornerRadiusPx = topCornerRadiusPx
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        glassHelper.relayoutIfNeeded()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        contentObserver?.let {
            context.contentResolver.unregisterContentObserver(it)
            contentObserver = null
        }
    }

    // region Compose content
    @Composable
    private fun ReadMenuContent() {
        colorTick
        val themeSignature = rememberThemeUiPalette().signature
        val style = rememberReadMenuStyle()
        val bodyFontFamily = remember(context, themeSignature) {
            androidx.compose.ui.text.font.FontFamily(context.uiTypeface())
        }
        val titleFontFamily = remember(context, themeSignature) {
            androidx.compose.ui.text.font.FontFamily(context.titleTypeface())
        }

        CompositionLocalProvider(
            androidx.compose.material3.LocalTextStyle provides
                androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = bodyFontFamily)
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 点击空白区域关闭菜单（只响应 tap，不干扰拖拽）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { runMenuOut() }
                    }
            )

            // 顶栏（带状态栏 padding）
            AnimatedVisibility(
                visible = isTopBarVisible,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = if (AppConfig.isEInkMode) snap() else AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs)
                ),
                exit = slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = if (AppConfig.isEInkMode) snap() else AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs)
                )
            ) {
                val statusBarHeight = WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding()
                val tokens = LocalLegadoTokens.current
                val isEInk = tokens?.env?.isEInk ?: AppConfig.isEInkMode
                val isNight = tokens?.env?.isNight ?: AppConfig.isNightTheme
                val chrome = remember(isNight, topBarChromeSignature, topBarHeightPx) {
                    resolveTopBarChrome(topBarHeightPx)
                }
                val density = LocalDensity.current
                val capsuleSpec = ReadFloatingChromePolicy.resolveCapsuleSpec(
                    floatingEnabled = floatingCapsuleEnabled,
                    isEInk = isEInk,
                    compactWidthDp = LocalConfiguration.current.screenWidthDp.toFloat(),
                    defaultPanelRadiusDp = style.panelRadius.value
                )
                val topFloating = chrome.floating || capsuleSpec.floating
                val capsuleRadiusPx = with(density) { capsuleSpec.cornerRadiusDp.dp.toPx() }
                val topGlassYielded = glassPanelFillYielded(glassHelper.topGlassActive, glassHelper.topGlassGeometried)
                val topStyle = if (topGlassYielded) style.copy(surface = Color.Transparent) else if (clearMenuSurface) style.copy(surface = style.clearSurface) else style
                val barStyle = if (topFloating && !topGlassYielded) {
                    topStyle.copy(surface = Color.Transparent)
                } else {
                    topStyle
                }
                val topBarsContent: @Composable () -> Unit = {
                    // Toolbar（书名 + 换源/刷新/缓存 + 三点菜单）
                    ReadMenuTitleBar(
                        state = ReadMenuTitleBarState(
                            bookName = currentBookName,
                            isLocalBook = ReadBook.isLocalBook,
                            isEpub = directReader,
                            supportsReplaceRules = replaceRulesSupported
                        ),
                        actions = ReadMenuTitleBarActions(
                            onBackClick = { callBack.returnToBookshelf() },
                            onBookClick = { callBack.openBookInfoActivity() },
                            onChangeSourceClick = { callBack.changeSource() },
                            onChangeSourceLongClick = { callBack.changeSourceSingle() },
                            onRefreshClick = { callBack.refreshContent() },
                            onRefreshLongClick = { callBack.showRefreshOptions() },
                            onCacheClick = { callBack.showCacheDialog() },
                            onAddBookmarkClick = { callBack.addBookmark() },
                            onEditContentClick = { callBack.editContent() },
                            onPageAnimClick = { callBack.showPageAnim() },
                            onMenuEditClick = { callBack.editMenu() },
                            onGetProgressClick = { callBack.showGetProgress() },
                            onCoverProgressClick = { callBack.showCoverProgress() },
                            onReverseContentClick = { callBack.reverseContent() },
                            onSimulatedReadingClick = { (activity as? BaseReadBookActivity)?.showSimulatedReading() },
                            onChangeReplaceRuleClick = { callBack.changeReplaceRuleState() },
                            onSameTitleRemovedClick = { callBack.showSameTitleRemoved() },
                            onReSegmentClick = { callBack.showReSegment() },
                            onImageStyleClick = { callBack.showImageStyle() },
                            onUpdateTocClick = { callBack.updateToc() },
                            onParagraphRuleClick = { callBack.showParagraphRuleManage() },
                            onHighlightRuleClick = { callBack.showHighlightRuleManage() },
                            onEffectiveReplacesClick = { callBack.showEffectiveReplaces() },
                            onLogClick = { callBack.showLog() },
                            onHelpClick = { callBack.showHelp() },
                            onToggleCacheReviewClick = {
                                callBack.toggleCacheReview()
                            }
                        ),
                        style = barStyle,
                        showBorder = !topFloating,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (AppConfig.showReadTitleBarAddition) {
                        if (topFloating) {
                            HorizontalDivider(thickness = 1.dp, color = style.stroke)
                        }
                        // 操作栏（章节信息 + 操作按钮）
                        ReadMenuActionBar(
                            state = ReadMenuActionBarState(
                                chapterName = currentChapterName,
                                isLocalBook = ReadBook.isLocalBook,
                                sourceName = ReadBook.bookSource?.bookSourceName,
                                showCustomButton = ReadBook.bookSource?.customButton == true,
                                showCloudIcon = showCloudIcon,
                                cloudState = cloudState,
                                hasLogin = !ReadBook.bookSource?.loginUrl.isNullOrEmpty(),
                                hasVipChapter = !ReadBook.bookSource?.loginUrl.isNullOrEmpty()
                                        && ReadBook.curTextChapter?.isVip == true
                                        && ReadBook.curTextChapter?.isPay != true,
                                canRevertSource = callBack.canRevertSourceChange()
                            ),
                            actions = ReadMenuActionBarActions(
                                onChapterClick = { handleChapterClick() },
                                onChapterLongClick = { handleChapterLongClick() },
                                onLoginClick = { callBack.showLogin() },
                                onPayClick = { callBack.payAction() },
                                onEditSourceClick = { callBack.openSourceEditActivity() },
                                onDisableSourceClick = { callBack.disableSource() },
                                onRevertSourceClick = { callBack.revertLastSourceChange() },
                                onCustomButtonClick = { handleCustomButtonClick() },
                                onCustomButtonLongClick = { handleCustomButtonLongClick() },
                                onCloudClick = { callBack.showLibraryCloudChapters(refresh = false) },
                                onCloudLongClick = {
                                    if (io.legado.app.BuildConfig.DEBUG) {
                                        callBack.showLibraryCloudDebug()
                                    } else {
                                        callBack.showLibraryCloudChapters(refresh = true)
                                    }
                                    true
                                }
                            ),
                            style = barStyle,
                            showBorder = !topFloating,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (topFloating) {
                    val radiusDp = if (capsuleSpec.floating) capsuleSpec.cornerRadiusDp.dp else with(density) { chrome.radiusPx.toDp() }
                    val hInsetDp = if (capsuleSpec.floating) capsuleSpec.horizontalInsetDp.dp else with(density) { chrome.hInsetPx.toDp() }
                    val topInsetDp = if (capsuleSpec.floating) capsuleSpec.verticalLiftDp.dp else with(density) { chrome.topInsetPx.toDp() }
                    val bottomInsetDp = if (capsuleSpec.floating) 0.dp else with(density) { chrome.bottomInsetPx.toDp() }
                    val chromeShape = RoundedCornerShape(radiusDp)
                    val containerModifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = hInsetDp,
                            end = hInsetDp,
                            top = statusBarHeight + topInsetDp,
                            bottom = bottomInsetDp
                        )
                        .onGloballyPositioned { coordinates ->
                            val pos = coordinates.localToWindow(androidx.compose.ui.geometry.Offset.Zero)
                            val size = coordinates.size
                            topBarHeightPx = size.height.toFloat()
                            updateTopGlassGeometry(pos.x, pos.y, size.width, size.height, capsuleSpec.floating, capsuleRadiusPx)
                        }
                    ReadMenuFloatingCapsuleContainer(
                        spec = if (capsuleSpec.floating) capsuleSpec else capsuleSpec.copy(floating = true, cornerRadiusDp = radiusDp.value),
                        glassYielded = topGlassYielded,
                        isEInk = isEInk,
                        isDark = isNight,
                        surfaceColor = topStyle.surface,
                        contentColor = style.primaryText,
                        strokeColor = style.stroke,
                        fallbackShape = chromeShape,
                        modifier = containerModifier
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(chromeShape)
                        ) {
                            topBarsContent()
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coordinates ->
                                val pos = coordinates.localToWindow(androidx.compose.ui.geometry.Offset.Zero)
                                val size = coordinates.size
                                topBarHeightPx = size.height.toFloat()
                                updateTopGlassGeometry(pos.x, pos.y, size.width, size.height, false, 0f)
                            }
                    ) {
                        // 状态栏占位（带背景色，衔接顶栏）
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(statusBarHeight)
                                .background(topStyle.surface)
                        )
                        topBarsContent()
                    }
                }
            }

            // 底部菜单
            AnimatedVisibility(
                visible = isBottomMenuVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = if (AppConfig.isEInkMode) snap() else AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs)
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = if (AppConfig.isEInkMode) snap() else AppMotionTokens.tweenSpec(AppMotionTokens.NormalMs)
                )
            ) {
                ReadMenuBottomPanel(style = style)
            }
        }
        } // CompositionLocalProvider
    }

    @Composable
    private fun ReadMenuBottomPanel(style: AppDialogStyle) {
        val layout = if (directReader) {
            ReadMenuButtonConfig.forDirectReader(
                buttonLayout,
                allowReplaceRules = replaceRulesSupported,
                templateOnly = ReadBook.usesPageTemplate()
            )
        } else {
            buttonLayout
        }
        val hasButtons = layout.firstRow.isNotEmpty() || layout.secondRow.isNotEmpty()
        val showBrightness = showBrightnessView && hasButtons
        val tokens = LocalLegadoTokens.current
        val isEInk = tokens?.env?.isEInk ?: AppConfig.isEInkMode
        val isNight = tokens?.env?.isNight ?: AppConfig.isNightTheme
        val density = LocalDensity.current
        val navigationBarBottom = WindowInsets.navigationBars
            .asPaddingValues()
            .calculateBottomPadding()
        val capsuleSpec = ReadFloatingChromePolicy.resolveCapsuleSpec(
            floatingEnabled = floatingCapsuleEnabled,
            isEInk = isEInk,
            compactWidthDp = LocalConfiguration.current.screenWidthDp.toFloat(),
            defaultPanelRadiusDp = style.panelRadius.value
        )
        val capsuleRadiusPx = with(density) { capsuleSpec.cornerRadiusDp.dp.toPx() }
        val bottomGlassYielded = glassPanelFillYielded(glassHelper.bottomGlassActive, glassHelper.bottomGlassGeometried)
        val outerModifier = Modifier
            .fillMaxWidth()
            .then(
                if (capsuleSpec.floating) {
                    Modifier.padding(
                        start = capsuleSpec.horizontalInsetDp.dp,
                        end = capsuleSpec.horizontalInsetDp.dp,
                        bottom = navigationBarBottom + capsuleSpec.verticalLiftDp.dp
                    )
                } else {
                    Modifier
                }
            )
            .onGloballyPositioned { coordinates ->
                val pos = coordinates.localToWindow(androidx.compose.ui.geometry.Offset.Zero)
                val size = coordinates.size
                bottomMenuBounds = RectF(
                    pos.x, pos.y,
                    pos.x + size.width, pos.y + size.height
                )
                updateBottomGlassGeometry(pos.x, pos.y, size.width, size.height, capsuleSpec.floating, capsuleRadiusPx)
            }

        ReadMenuFloatingCapsuleContainer(
            spec = capsuleSpec,
            glassYielded = bottomGlassYielded,
            isEInk = isEInk,
            isDark = isNight,
            surfaceColor = if (bottomGlassYielded) Color.Transparent else if (clearMenuSurface) style.clearSurface else style.surface,
            contentColor = style.primaryText,
            strokeColor = style.stroke,
            fallbackShape = RoundedCornerShape(topStart = style.panelRadius, topEnd = style.panelRadius),
            modifier = outerModifier
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 14.dp,
                        top = 10.dp,
                        end = 14.dp,
                        bottom = if (capsuleSpec.floating) 10.dp else 10.dp + navigationBarBottom
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // SeekBar 区域
                ReadMenuSeekBarRow(
                    seekProgress = seekProgress,
                    seekMax = seekMax,
                    canGoPrev = canGoPrev,
                    canGoNext = canGoNext,
                    style = style,
                    onPrevClick = {
                        if (callBack.isEpubCoreBook()) {
                            callBack.openPreviousEpubCoreChapter()
                        } else {
                            ReadBook.moveToPrevChapter(upContent = true, toLast = false)
                        }
                    },
                    onNextClick = {
                        if (callBack.isEpubCoreBook()) {
                            callBack.openNextEpubCoreChapter()
                        } else {
                            ReadBook.moveToNextChapter(true)
                        }
                    },
                    onSeekStart = {
                        // 拖拽开始时禁用遮罩点击
                    },
                    onSeekStop = { progress ->
                        when (AppConfig.progressBarBehavior) {
                            "page" -> {
                                if (!callBack.skipToEpubCorePage(progress)) {
                                    ReadBook.skipToPage(progress)
                                }
                            }
                            "chapter" -> {
                                if (confirmSkipToChapter) {
                                    callBack.skipToChapter(progress)
                                } else {
                                    context.showComposeConfirmDialog(
                                        title = appCtx.getString(R.string.ui_book_confirm_chapter_jump),
                                        message = appCtx.getString(R.string.ui_book_jump_this_chapter),
                                        positiveText = appCtx.getString(R.string.yes),
                                        negativeText = appCtx.getString(R.string.no),
                                        onPositive = {
                                            confirmSkipToChapter = true
                                            callBack.skipToChapter(progress)
                                        },
                                        onNegative = { upSeekBar() },
                                        onDismissAction = { upSeekBar() }
                                    )
                                }
                            }
                        }
                    }
                )

                // 亮度区
                if (showBrightness) {
                    ReadMenuBrightnessRow(
                        brightness = AppConfig.readBrightness,
                        isAuto = brightnessAuto,
                        showBrightnessView = true,
                        style = style,
                        onAutoClick = {
                            context.putPrefBoolean(PreferKey.brightnessAuto, !brightnessAuto)
                            upBrightnessState()
                        },
                        onBrightnessChange = { setScreenBrightness(it.toFloat()) },
                        onBrightnessStop = { AppConfig.readBrightness = it }
                    )
                }

                // 按钮区
                if (hasButtons) {
                    ReadMenuButtonGrid(
                        firstRow = layout.firstRow,
                        secondRow = layout.secondRow,
                        customButtonMetadata = customButtonMetadata,
                        autoPageActive = autoPageActive,
                        isNightTheme = AppConfig.isNightTheme,
                        style = style,
                        onClick = { ref -> handleMenuButtonClick(ref) },
                        onLongClick = { ref -> handleMenuButtonLongClick(ref) }
                    )
                }
            }
        }
    }

    @Composable
    private fun rememberReadMenuStyle(): AppDialogStyle {
        val bgColor = if (immersiveMenu && !ReadBook.usesPageTemplate()) {
            runCatching {
                ReadBookConfig.durConfig.curBgStr().toColorInt()
            }.getOrDefault(context.bottomBackground)
        } else {
            context.bottomBackground
        }
        return rememberReaderMenuDialogStyle(bgColor)
    }
    // endregion

    private var buttonLayoutGeneration = 0L

    // region Button handling
    private fun updateButtonLayout() {
        val layout = ReadMenuButtonConfig.load(context)
        buttonLayout = layout
        val generation = ++buttonLayoutGeneration
        val hasCustom = (layout.firstRow + layout.secondRow).any { it.type == ReadMenuButtonConfig.TYPE_CUSTOM }
        if (!hasCustom) {
            customButtonMetadata = emptyMap()
            return
        }
        viewScope()?.launch {
            val loaded = withContext(Dispatchers.IO) {
                appDb.readMenuCustomButtonDao.all().associateBy { it.id }
            }
            if (buttonLayoutGeneration == generation) {
                customButtonMetadata = loaded
            }
        }
    }

    private fun handleMenuButtonClick(ref: ReadMenuButtonConfig.ButtonRef) {
        if (callBack.isEpubCoreBook() &&
            !ReadMenuButtonConfig.supportsDirectReader(
                ref,
                allowReplaceRules = callBack.supportsReplaceRules(),
                templateOnly = ReadBook.usesPageTemplate()
            )
        ) return
        when (ref.type) {
            ReadMenuButtonConfig.TYPE_BUILTIN -> handleBuiltinButtonClick(ref.id)
            ReadMenuButtonConfig.TYPE_CUSTOM -> ref.id.toLongOrNull()?.let {
                callBack.runCustomReadMenuButton(it)
            }
        }
    }

    private fun handleBuiltinButtonClick(id: String) {
        when (id) {
            ReadMenuButtonConfig.Builtin.SEARCH -> runMenuOut {
                callBack.openSearchActivity(null)
            }
            ReadMenuButtonConfig.Builtin.AUTO_PAGE -> runMenuOut {
                callBack.autoPage()
            }
            ReadMenuButtonConfig.Builtin.REPLACE_RULE -> callBack.openReplaceRule()
            ReadMenuButtonConfig.Builtin.NIGHT_THEME -> {
                AppConfig.isNightTheme = !AppConfig.isNightTheme
                ThemeConfig.applyDayNight(context)
                callBack.onNightThemeChanged()
            }
            ReadMenuButtonConfig.Builtin.CATALOG -> runMenuOut {
                callBack.openChapterList()
            }
            ReadMenuButtonConfig.Builtin.READ_ALOUD -> runMenuOut {
                callBack.showReadAloudDialog()
            }
            ReadMenuButtonConfig.Builtin.READ_STYLE -> runMenuOut {
                callBack.showReadStyle()
            }
            ReadMenuButtonConfig.Builtin.SETTING -> runMenuOut {
                callBack.showMoreSetting()
            }
            ReadMenuButtonConfig.Builtin.READ_ASSISTANT -> runMenuOut {
                callBack.openReadAssistant()
            }
            ReadMenuButtonConfig.Builtin.AI_SUMMARY -> runMenuOut {
                callBack.openReadAiSummary()
            }
            ReadMenuButtonConfig.Builtin.PARAGRAPH_RULES -> runMenuOut {
                callBack.showParagraphRuleQuickDialog()
            }
            ReadMenuButtonConfig.Builtin.BUBBLE -> runMenuOut {
                callBack.showBubbleQuickSwitch()
            }
            ReadMenuButtonConfig.Builtin.CHARACTERS -> runMenuOut {
                callBack.openBookCharacters()
            }
        }
    }

    private fun handleMenuButtonLongClick(ref: ReadMenuButtonConfig.ButtonRef): Boolean {
        return when {
            ref.type == ReadMenuButtonConfig.TYPE_BUILTIN &&
                    ref.id == ReadMenuButtonConfig.Builtin.READ_ALOUD -> {
                runMenuOut { callBack.showReadAloudDialog() }
                true
            }
            ref.type == ReadMenuButtonConfig.TYPE_CUSTOM -> {
                ref.id.toLongOrNull()?.let { id ->
                    runMenuOut { callBack.loginCustomReadMenuButton(id) }
                }
                true
            }
            else -> false
        }
    }
    // endregion

    // region Source popup (handled by ReadMenuTopBar DropdownMenu)
    // endregion

    // region Chapter click
    private fun handleChapterClick() {
        if (ReadBook.isLocalBook) return
        val url = currentChapterUrl?.trim().orEmpty().takeIf { it.isNotBlank() } ?: return
        Coroutine.async(Coroutine.defaultScope) {
            context.startActivity<WebViewActivity> {
                val bookSource = ReadBook.bookSource
                putExtra("title", currentChapterName)
                putExtra("url", url)
                putExtra("sourceOrigin", bookSource?.bookSourceUrl)
                putExtra("sourceName", bookSource?.bookSourceName)
                putExtra("sourceType", bookSource?.getSourceType())
            }
        }
    }

    private fun handleChapterLongClick() {
        if (ReadBook.isLocalBook) return
        val url = currentChapterUrl?.trim().orEmpty().takeIf { it.isNotBlank() } ?: return
        context.showComposeConfirmDialog(
            title = appCtx.getString(R.string.open_fun),
            message = appCtx.getString(R.string.use_browser_open),
            negativeText = appCtx.getString(R.string.no),
            onPositive = { context.openUrl(url) }
        )
    }
    // endregion

    // region Custom button
    private fun dispatchCustomButton(event: String) {
        val book = ReadBook.book ?: return
        val act = activity ?: return
        val durIndex = ReadBook.durChapterIndex
        val memChapter = ReadBook.curTextChapter?.chapter?.takeIf { it.index == durIndex }
        if (memChapter != null) {
            SourceCallBack.callBackBtn(act, event, ReadBook.bookSource, book, memChapter, BookType.text)
            return
        }
        viewScope()?.launch {
            val chapter = withContext(Dispatchers.IO) {
                appDb.bookChapterDao.getChapter(book.bookUrl, durIndex)
            }
            val currentAct = activity ?: return@launch
            SourceCallBack.callBackBtn(currentAct, event, ReadBook.bookSource, book, chapter, BookType.text)
        }
    }

    private fun handleCustomButtonClick() {
        dispatchCustomButton(SourceCallBack.CLICK_CUSTOM_BUTTON)
    }

    private fun handleCustomButtonLongClick() {
        dispatchCustomButton(SourceCallBack.LONG_CLICK_CUSTOM_BUTTON)
    }
    // endregion

    // region Utility
    private fun updateColorConfig() {
        refreshTopBarChrome()
        colorTick++
    }

    private fun getCurrentBrightness(ctx: Context): Int {
        return try {
            Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Settings.SettingNotFoundException) {
            -1
        }
    }

    private fun resolveChapterUrl(chapter: io.legado.app.data.entities.BookChapter): String? {
        val candidates = listOf(
            chapter.url,
            runCatching { chapter.getAbsoluteURL() }.getOrNull(),
            chapter.baseUrl,
            ReadBook.book?.bookUrl
        )
        return candidates.asSequence()
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotBlank() }
    }
    // endregion

    interface CallBack {
        fun autoPage()
        fun openReplaceRule()
        fun openChapterList()
        fun openSearchActivity(searchWord: String?)
        fun openSourceEditActivity()
        fun openBookInfoActivity()
        fun returnToBookshelf()
        fun showReadStyle()
        fun showMoreSetting()
        fun openReadAiSummary()
        fun showReadAloudDialog()
        fun upSystemUiVisibility()
        fun onClickReadAloud()
        fun showHelp()
        fun showLogin()
        fun payAction()
        fun disableSource()
        fun skipToChapter(index: Int)
        fun onMenuShow()
        fun onMenuHide()
        /** Called after the menu exit animation has made the host view invisible. */
        fun onMenuHidden() = Unit
        fun epubCorePageCount(): Int = 0
        fun epubCorePageIndex(): Int = 0
        fun skipToEpubCorePage(index: Int): Boolean = false
        fun isEpubCoreBook(): Boolean = false
        fun supportsReplaceRules(): Boolean = !isEpubCoreBook()
        fun epubCoreChapterTitle(): String? = null
        fun epubCoreChapterUrl(): String? = null
        fun openPreviousEpubCoreChapter() = Unit
        fun openNextEpubCoreChapter() = Unit
        fun onNightThemeChanged() = Unit
        fun isLibraryCloudEnabled(): Boolean = false
        fun libraryCloudState(): LibraryCloudState = LibraryCloudState.DISABLED
        fun showLibraryCloudChapters(refresh: Boolean) = Unit
        fun showLibraryCloudDebug() = Unit
        fun openReadAssistant() = Unit
        fun showParagraphRuleQuickDialog() = Unit
        fun showBubbleQuickSwitch() = Unit
        fun openBookCharacters() = Unit
        fun runCustomReadMenuButton(id: Long) = Unit
        fun editCustomReadMenuButton(id: Long) = Unit
        fun loginCustomReadMenuButton(id: Long) = Unit
        fun refreshContent()
        fun changeSource()
        fun changeSourceSingle()
        fun canRevertSourceChange(): Boolean = false
        fun revertLastSourceChange() = Unit
        fun showRefreshOptions()
        fun showCacheDialog()
        fun addBookmark()
        fun editContent()
        fun showPageAnim()
        fun editMenu()
        fun updateToc()
        fun reverseContent()
        fun changeReplaceRuleState()
        fun showReSegment()
        fun showSameTitleRemoved()
        fun showImageStyle()
        fun showHighlightRuleManage()
        fun showParagraphRuleManage()
        fun showEffectiveReplaces()
        fun showLog()
        fun showGetProgress()
        fun showCoverProgress()

        /** 评论/段评设置（阅读页三点菜单真实入口） */
        fun toggleCacheReview() = Unit
    }
}
