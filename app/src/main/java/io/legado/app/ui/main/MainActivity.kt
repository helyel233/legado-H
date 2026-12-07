@file:Suppress("DEPRECATION")

package io.legado.app.ui.main

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.addCallback
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.appcompat.widget.AppCompatImageButton
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.get
import androidx.core.view.isVisible
import androidx.core.view.doOnLayout
import androidx.core.view.postDelayed
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import io.legado.app.BuildConfig
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppConst.appInfo
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookGroup
import io.legado.app.databinding.ActivityMainBinding
import io.legado.app.help.AppCloudStorage
import io.legado.app.help.LocalNetworkAccess
import io.legado.app.help.DiagnosticExporter
import io.legado.app.help.UiPerfMetrics
import io.legado.app.help.book.BookHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.MainBottomNavConfig
import io.legado.app.help.config.NavigationBarIconConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.pkg.WallpaperTransform
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.lib.theme.ResolvedScopeTokens
import io.legado.app.lib.theme.ThemeTokenCompiler
import io.legado.app.lib.theme.WindowSnapshotTransitionController
import io.legado.app.help.storage.Backup
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.ui.widget.compose.ComposeTextInputDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.about.CrashLogsDialog
import io.legado.app.ui.about.ReadRecordWidgetStore
import io.legado.app.ui.about.loadReadRecordAvatar
import io.legado.app.ui.about.loadReadRecordCover
import io.legado.app.ui.association.ImportBookSourceDialog
import io.legado.app.ui.association.ImportDictRuleDialog
import io.legado.app.ui.association.ImportHttpTtsDialog
import io.legado.app.ui.association.ImportReplaceRuleDialog
import io.legado.app.ui.association.ImportRssSourceDialog
import io.legado.app.ui.association.ImportTxtTocRuleDialog
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.ui.glass.applyLiquidGlassSpec
import io.legado.app.ui.glass.contentLiquidGlassSpec
import io.legado.app.ui.glass.sidebarGlassFillYielded
import io.legado.app.ui.glass.sidebarGlassSourceAllowed
import io.legado.app.ui.main.bookshelf.style1.BookshelfFragment1
import io.legado.app.ui.main.bookshelf.style2.BookshelfFragment2
import io.legado.app.ui.main.ai.AiChatActivity
import io.legado.app.ui.main.explore.ExploreFragment
import io.legado.app.ui.main.explore.ExploreGlassBackdrop
import io.legado.app.ui.main.explore.migrateLegacyExploreGlassFollow
import io.legado.app.ui.main.explore.resolvedExploreGlassMode
import io.legado.app.ui.main.explore.resolveGlassStrokeColor
import io.legado.app.ui.main.homepage.HomepageFragment
import io.legado.app.ui.main.my.MyFragment
import io.legado.app.ui.main.readrecord.ReadRecordFragment
import io.legado.app.ui.main.rss.RssFragment
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.ui.widget.StableLiquidGlassView
import io.legado.app.ui.widget.compose.ComposeThemeImageLayer
import io.legado.app.ui.widget.compose.ComposeThemeImageState
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.ui.widget.text.BadgeView
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.ShibbolethCodec
import io.legado.app.utils.clearClip
import io.legado.app.utils.getClipText
import io.legado.app.utils.navigationBarHeight
import io.legado.app.utils.observeEvent
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.setHuaweiDisplayCutoutShortEdgesCompat
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.windowSize
import io.legado.app.utils.ColorUtils as AppColorUtils
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import splitties.views.bottomPadding
import java.io.File
import kotlin.coroutines.resume
import io.legado.app.help.update.AppUpdate
import io.legado.app.ui.about.UpdateDialog
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.utils.dpToPx
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.time.Duration.Companion.hours
import splitties.init.appCtx

/**
 * 主界面
 */
@Suppress("PrivatePropertyName")
class MainActivity : VMBaseActivity<ActivityMainBinding, MainViewModel>(),
    BottomNavigationView.OnNavigationItemSelectedListener,
    BottomNavigationView.OnNavigationItemReselectedListener,
    MainViewModel.CallBack {

    override val binding by viewBinding(ActivityMainBinding::inflate)
    override val viewModel by viewModels<MainViewModel>()
    private val idBookshelf = 0
    private val idBookshelf1 = 11
    private val idBookshelf2 = 12
    private val idExplore = 1
    private val idRss = 2
    private val idReadRecord = 3
    private val idMy = 4
    private val idHomepage = 5
    private var exitTime: Long = 0
    private var clipboardImportEnabled = false
    private var rejectedShibbolethHash: Int? = null
    private val shibbolethImportRunnable = Runnable { readShibbolethFromClipboard() }
    private var bookshelfReselected: Long = 0
    private var exploreReselected: Long = 0
    private var pagePosition = 0
    private var sidebarDownX = 0f
    private var sidebarDownY = 0f
    private var sidebarGestureHandled = false
    private var sidebarGestureAllowed = false
    private var sideNavigationGravity = AppConfig.bottomBarSidebarGravity
    private var sideNavigationLockedGravity: String? = null
    private var sideBookshelfGroupsExpanded = false
    private var sideBookGroups: List<BookGroup> = emptyList()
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
    private var aiFloatingBall: FrameLayout? = null
    private var aiFloatingBallDragged = false
    private val aiFloatingBallAttachRunnable = Runnable {
        aiFloatingBall?.let { placeAiFloatingBall(it, animate = true, attached = true) }
    }
    private var bottomNavigationConfigSignature: String? = null
    private var bottomNavigationGlassSignature: String? = null
    private var bottomNavigationInset = 0
    private val sidebarTouchSlop by lazy {
        ViewConfiguration.get(this).scaledTouchSlop
    }
    private val fragmentMap = hashMapOf<Int, Fragment>()
    private var bottomMenuCount = MainBottomNavConfig.visibleItems().size
    private val EXIT_INTERVAL = 2000L
    private val realPositions = arrayOf(idHomepage, idBookshelf, idExplore, idRss, idReadRecord, idMy)
    private val adapter by lazy {
        TabFragmentPageAdapter(this)
    }
    private val pageChangeCallback = PageChangeCallback()
    private val tabFragmentLifecycleCallbacks =
        object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentCreated(
                fm: FragmentManager,
                f: Fragment,
                savedInstanceState: Bundle?
            ) {
                val id = tabFragmentIdFromTag(f.tag) ?: return
                fragmentMap[id] = f
            }

            override fun onFragmentDestroyed(fm: FragmentManager, f: Fragment) {
                val id = tabFragmentIdFromTag(f.tag) ?: return
                if (fragmentMap[id] === f) {
                    fragmentMap.remove(id)
                }
            }
        }

    private fun tabFragmentIdFromTag(tag: String?): Int? {
        if (tag == null || !tag.startsWith("f")) return null
        return tag.substring(1).toIntOrNull()
    }

    private fun findTabFragment(fragmentId: Int): Fragment? {
        val cached = fragmentMap[fragmentId]
        if (cached != null && cached.isAdded) {
            return cached
        }
        val fromManager = supportFragmentManager.findFragmentByTag("f$fragmentId")
        if (fromManager != null) {
            fragmentMap[fragmentId] = fromManager
            return fromManager
        }
        return cached
    }

    companion object {
        private const val EXTRA_TARGET_PAGE = "targetPage"
        private const val TARGET_BOOKSHELF = "bookshelf"
        private const val TARGET_HOMEPAGE = "homepage"
        private const val TARGET_EXPLORE = "explore"
        private const val TARGET_RSS = "rss"

        /** 侧边面板外侧的压暗量：scrim 用它，玻璃之上的补偿层也用它，两处必须同源。 */
        private const val SIDEBAR_SCRIM_ALPHA = 0.42f

        fun openBookshelf(context: Context) = openMainPage(context, TARGET_BOOKSHELF)

        /** 「页面布局」设置页的三个互链入口：跳到对应 Tab，用户仍可在该页菜单切换同一项。 */
        fun openHomepage(context: Context) = openMainPage(context, TARGET_HOMEPAGE)
        fun openExplore(context: Context) = openMainPage(context, TARGET_EXPLORE)
        fun openRss(context: Context) = openMainPage(context, TARGET_RSS)

        private fun openMainPage(context: Context, target: String) {
            context.startActivity(Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_TARGET_PAGE, target)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }
    private var onUpBooksBadgeView: BadgeView? = null

    /** 外观套件变更事件后紧跟 RECREATE：置位后跳过本帧的全量外观刷新，避免同帧双倍重建 */
    private var recreatePending = false

    /**
     * 已经请求过一次重建、本实例还没被替换掉。
     *
     * 短时间连投两次 RECREATE（切主题 + 改外观套件）会排两个 post，第二个往往正好落在
     * 「Fragment 已 onDestroyView、Activity 还没 onDestroy」的窗口里，此时再走 recreate()
     * 会在重建路径上碰到已销毁的 Fragment。同一个实例只允许请求一次，漏掉的由 1.5s 安全网补发。
     */
    private var recreateRequested = false

    /** 安全网：recreate() 万一未真正重建本实例（如 Activity 正在结束），1.5s 后必须解除抑制 */
    private val resetRecreatePendingRunnable = Runnable {
        if (recreatePending) {
            //事件后 1.5s 本实例仍存活，说明上一次 recreate() 未真正执行（如系统配置
            //分发同帧被框架合并/丢弃），补发一次并解除抑制，避免外观刷新被长期跳过。
            //仍是先解除抑制：即使这里不补发，也不能让外观刷新一直被跳过
            recreatePending = false
            // 安全网意味着「上一次 recreate() 没把本实例换掉」，所以允许再请求一次
            recreateRequested = false
            // 与上面 post 里的守卫保持一致：本实例可能已在 finishing（用户刚退出），
            // 对这样的 Activity 调 recreate() 会重新拉起一次，遮挡退出流程
            if (!isFinishing && !isDestroyed) {
                recreateRequested = true
                recreate()
            }
        }
    }
    private val appearanceRefreshRunnable = Runnable {
        if (recreatePending) return@Runnable
        refreshAppearanceKitNow()
    }
    private var mainBackgroundVersion by mutableIntStateOf(0)
    private var mainBackgroundSignature: MainThemeBackgroundSignature? = null
    private fun currentBottomScopeTokens(): ResolvedScopeTokens =
        ThemeTokenCompiler.compileFromContext(this).bottomBar

    private val bottomBarCornerRadius: Float
        get() {
            val scope = currentBottomScopeTokens()
            val dimenDefault = resources.getDimension(R.dimen.main_bottom_bar_corner_radius)
            return if (scope.isCustomOverride) scope.panelRadiusPx else dimenDefault
        }

    private val standardBottomBarTopRadius: Float
        get() {
            val scope = currentBottomScopeTokens()
            return if (scope.isCustomOverride) scope.panelRadiusPx.coerceAtLeast(0f) else 0f
        }

    private val searchButtonCornerRadius: Float
        get() {
            val scope = currentBottomScopeTokens()
            val dimenDefault = resources.getDimension(R.dimen.main_bottom_bar_corner_radius)
            return if (scope.isCustomOverride) scope.panelRadiusPx else dimenDefault
        }

    private val bottomIndicatorCornerRadius: Float
        get() {
            val scope = currentBottomScopeTokens()
            val dimenDefault = resources.getDimension(R.dimen.main_bottom_indicator_corner_radius)
            return if (scope.isCustomOverride) {
                scope.actionRadiusDp * resources.displayMetrics.density
            } else {
                dimenDefault
            }
        }
    private val bottomIndicatorWidth by lazy {
        resources.getDimensionPixelSize(R.dimen.main_bottom_indicator_width)
    }
    private val bottomIndicatorAnimator by lazy {
        ValueAnimator().apply {
            duration = 320L
            interpolator = OvershootInterpolator(0.55f)
        }
    }
    private val bottomGlassPulseInterpolator by lazy { AccelerateDecelerateInterpolator() }
    private var liquidGlassReady = false
    private var liquidGlassSampleDirty = true
    private var lastLiquidGlassSampleSignature: String? = null
    private var pageScrollDragged = false
    private val liquidGlassSetupRunnable = Runnable {
        if (!isFinishing && !isDestroyed && !isSidebarMode()) {
            setupLiquidGlass()
        }
    }
    private val liquidGlassSampleRefreshRunnable = Runnable {
        if (!isFinishing && !isDestroyed && isLiquidOrFrostedGlassActive()) {
            liquidGlassSampleDirty = false
            lastLiquidGlassSampleSignature = currentLiquidGlassSampleSignature()
            invalidateLiquidGlassSampleTarget()
        }
    }
    private var mergedDiscoveryLongClickView: View? = null
    private var sideNavigationOpen = false
    private val hideBottomIndicatorRunnable = Runnable {
        binding.bottomNavigationIndicatorContainer.animate()
            .alpha(0f)
            .scaleX(0.88f)
            .scaleY(0.88f)
            .setDuration(220L)
            .setInterpolator(bottomGlassPulseInterpolator)
            .start()
    }

    override fun setupSystemBar() {
        super.setupSystemBar()
        if (AppConfig.isMainTransparentStatusBar) {
            hideMainStatusBar()
        } else {
            showMainStatusBar()
        }
    }

    private fun hideMainStatusBar() {
        setHuaweiDisplayCutoutShortEdgesCompat(true)
        // 隐藏状态栏：仅隐藏系统条本身，窗口的 e2e/decorFit 与状态栏底色统一由
        // BaseActivity.setupSystemBar() 按全局「覆盖状态栏」开关设定，这里不再单独改窗口。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.hide(WindowInsets.Type.statusBars())
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    private fun showMainStatusBar() {
        setHuaweiDisplayCutoutShortEdgesCompat(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.show(WindowInsets.Type.statusBars())
        } else {
            @Suppress("DEPRECATION")
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        // 内容是否避开状态栏（decorFit）、状态栏是否透明，已由 BaseActivity.setupSystemBar()
        // 按全局「覆盖状态栏」开关统一设定。此处只负责显示系统条，不再重复改窗口标志、
        // 不再加实底遮罩 —— 那条包住状态栏的描边是 e2e + 半透明状态栏色导致的，
        // 已在全局单点修正，遮罩只是徒劳的补丁。
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        // 1.25.x「跟随底栏材质」旧键的一次性迁移（幂等）：必须早于任何 UI/渲染读取，
        // 保证首帧即用固化后的档位与强度（onActivityCreated 是本 Activity onCreate 链路的应用入口）。
        migrateLegacyExploreGlassFollow(this)
        supportFragmentManager.registerFragmentLifecycleCallbacks(tabFragmentLifecycleCallbacks, false)
        setupMainBackgroundLayer()
        upBottomMenu()
        initView()
        handleTargetIntent(intent)
        binding.root.doOnPreDraw {
            UiPerfMetrics.markMainFirstFrameIfNeeded()
            UiPerfMetrics.markRecreateFirstFrameIfPending("main")
        }
        onBackPressedDispatcher.addCallback(this) {
            if (isSidebarMode() && sideNavigationOpen) {
                closeSideNavigation()
                return@addCallback
            }
            if (pagePosition != bookshelfPosition()) {
                binding.viewPagerMain.currentItem = bookshelfPosition()
                return@addCallback
            }
            (findTabFragment(getFragmentId(bookshelfPosition())) as? BookshelfFragment2)?.let {
                if (it.back()) {
                    return@addCallback
                }
            }
            if (System.currentTimeMillis() - exitTime > EXIT_INTERVAL) {
                toastOnUi(R.string.double_click_exit)
                exitTime = System.currentTimeMillis()
            } else {
                if (BaseReadAloudService.pause) {
                    finish()
                } else {
                    moveTaskToBack(true)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTargetIntent(intent)
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        lifecycleScope.launch {
            //隐私协议
            if (!privacyPolicy()) return@launch
            clipboardImportEnabled = true
            scheduleShibbolethImport(500L)
            //版本更新
            upVersion()
            //设置本地密码
            setLocalPassword()
            notifyAppCrash()
            //备份同步
            backupSync()
            //设置回调
            viewModel.setActivityCallback(this@MainActivity)
            //自动更新书源
            binding.viewPagerMain.postDelayed(1000) {
                viewModel.ruleSubsUp()
            }
            //自动更新书籍
            val isAutoRefreshedBook = savedInstanceState?.getBoolean("isAutoRefreshedBook") ?: false
            if (AppConfig.autoRefreshBook && !isAutoRefreshedBook) {
                binding.viewPagerMain.postDelayed(2000) {
                    viewModel.upAllBookToc()
                }
            }
            binding.viewPagerMain.postDelayed(3000) {
                viewModel.postLoad()
            }
        }
    }

    private var pendingLocalNetworkRequest = false

    private fun requestLocalNetworkPermission() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            LocalNetworkAccess.request(this, onGranted = { })
        } else {
            // 后台启动权限申请界面会被系统拦下，记下来等回到前台再补
            pendingLocalNetworkRequest = true
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingLocalNetworkRequest) {
            pendingLocalNetworkRequest = false
            // 这里本身就是前台，直接申请：此时 lifecycle 未必已派发 ON_RESUME
            LocalNetworkAccess.request(this, onGranted = { })
        }
        if (clipboardImportEnabled) {
            scheduleShibbolethImport(500L)
        }
        val themeChanged = refreshMainThemeBackground()
        val navChanged = refreshBottomNavigationConfig()
        if (!liquidGlassReady) {
            scheduleLiquidGlassSetup()
        } else if (isLiquidOrFrostedGlassActive() &&
            (themeChanged || navChanged || liquidGlassSampleDirty ||
                currentLiquidGlassSampleSignature() != lastLiquidGlassSampleSignature)
        ) {
            scheduleLiquidGlassSampleRefresh()
        }
        if (isSidebarMode()) {
            updateSideGoalHeader()
        }
    }

    override fun onPause() {
        binding.root.removeCallbacks(shibbolethImportRunnable)
        super.onPause()
    }

    private fun scheduleShibbolethImport(delayMillis: Long) {
        binding.root.removeCallbacks(shibbolethImportRunnable)
        binding.root.postDelayed(shibbolethImportRunnable, delayMillis)
    }

    private fun readShibbolethFromClipboard() {
        if (!clipboardImportEnabled ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            supportFragmentManager.isStateSaved
        ) {
            return
        }
        val text = getClipText()
        if (!ShibbolethCodec.looksLikeCode(text)) {
            rejectedShibbolethHash = null
            return
        }
        val codeText = requireNotNull(text)
        val payload = ShibbolethCodec.decode(codeText).getOrElse {
            notifyRejectedShibboleth(codeText)
            return
        }
        if (payload.isExpired()) {
            rejectedShibbolethHash = null
            clearClip()
            toastOnUi(R.string.shibboleth_expired)
            return
        }
        val dialog = when (payload.type) {
            ShibbolethCodec.BOOK_SOURCE -> ImportBookSourceDialog(payload.url)
            ShibbolethCodec.RSS_SOURCE -> ImportRssSourceDialog(payload.url)
            ShibbolethCodec.DICT_RULE -> ImportDictRuleDialog(payload.url)
            ShibbolethCodec.REPLACE_RULE -> ImportReplaceRuleDialog(payload.url)
            ShibbolethCodec.TOC_RULE -> ImportTxtTocRuleDialog(payload.url)
            ShibbolethCodec.TTS_RULE -> ImportHttpTtsDialog(payload.url)
            else -> {
                notifyRejectedShibboleth(codeText)
                return
            }
        }
        rejectedShibbolethHash = null
        clearClip()
        showComposeConfirmDialog(
            title = getString(R.string.shibboleth),
            message = getString(R.string.shibboleth_import_confirm),
            positiveText = getString(R.string.sure),
            onPositive = {
                showDialogFragment(dialog)
            }
        )
    }

    private fun notifyRejectedShibboleth(text: String) {
        val hash = text.hashCode()
        if (rejectedShibbolethHash == hash) return
        rejectedShibbolethHash = hash
        toastOnUi(R.string.shibboleth_invalid)
    }

    override fun upBackgroundImage() {
        refreshMainThemeBackground(force = true)
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        return handleNavigationItemSelected(item, closeSidebar = true)
    }

    private fun handleNavigationItemSelected(item: MenuItem, closeSidebar: Boolean): Boolean = binding.run {
        when (item.itemId) {
            R.id.menu_bookshelf ->
                selectFragmentId(idBookshelf, false)

            R.id.menu_homepage ->
                selectFragmentId(idHomepage, false)

            R.id.menu_discovery ->
                selectFragmentId(resolveDiscoveryNavTarget(), true)

            R.id.menu_rss ->
                selectFragmentId(idRss, false)

            R.id.menu_read_record ->
                selectFragmentId(idReadRecord, false)

            R.id.menu_my_config ->
                selectFragmentId(idMy, false)
        }
        if (closeSidebar && isSidebarMode()) {
            closeSideNavigation()
        }
        return false
    }

    private fun selectFragmentId(fragmentId: Int, smoothScroll: Boolean) {
        realPositions.take(bottomMenuCount).indexOf(fragmentId)
            .takeIf { it >= 0 }
            ?.let { binding.viewPagerMain.setCurrentItem(it, smoothScroll) }
    }

    private fun bookshelfPosition(): Int {
        return realPositions.take(bottomMenuCount).indexOf(idBookshelf)
            .takeIf { it >= 0 }
            ?: 0
    }

    override fun onNavigationItemReselected(item: MenuItem) {
        when (item.itemId) {
            R.id.menu_bookshelf -> {
                if (System.currentTimeMillis() - bookshelfReselected > 300) {
                    bookshelfReselected = System.currentTimeMillis()
                } else {
                    (findTabFragment(getFragmentId(bookshelfPosition())) as? BaseBookshelfFragment)?.gotoTop()
                }
            }

            R.id.menu_discovery -> {
                if (System.currentTimeMillis() - exploreReselected > 300) {
                    exploreReselected = System.currentTimeMillis()
                } else {
                    when (resolveDiscoveryNavTarget()) {
                        idExplore -> (findTabFragment(idExplore) as? ExploreFragment)?.compressExplore()
                        idRss -> (findTabFragment(idRss) as? RssFragment)?.gotoTop()
                    }
                }
            }
        }
    }

    private fun initView() = binding.run {
        val initialPage = resolveHomePagePosition()
        pagePosition = initialPage
        (viewPagerMain.getChildAt(0) as? RecyclerView)?.setEdgeEffectColor(primaryColor)
        // 只保留相邻页常驻：启动不再一次性实例化全部 Tab 的 Fragment（降内存与首帧耗时）。
        // 非相邻 Tab 切换时按需重建，各 Fragment 的数据重载路径均已带脏检查。
        viewPagerMain.offscreenPageLimit = 1
        viewPagerMain.adapter = adapter
        viewPagerMain.setCurrentItem(initialPage, false)
        viewPagerMain.registerOnPageChangeCallback(pageChangeCallback)
        bottomNavigationView.setOnNavigationItemSelectedListener(this@MainActivity)
        bottomNavigationView.setOnNavigationItemReselectedListener(this@MainActivity)
        bindSideNavigationButtons()
        setupSideNavigationGlass()
        bottomNavigationView.menu.findItem(getBottomNavigationItemId(initialPage))?.isChecked = true
        applyBottomNavigationIcons()
        searchButton.setOnClickListener {
            startActivity(Intent(this@MainActivity, SearchActivity::class.java))
        }
        sideSearchButton.setOnClickListener {
            closeSideNavigation()
            startActivity(Intent(this@MainActivity, SearchActivity::class.java))
        }
        sideSearchButton.setOnLongClickListener {
            closeSideNavigation()
            if (AppConfig.aiAssistantEnabled) {
                startActivity(Intent(this@MainActivity, AiChatActivity::class.java))
            } else {
                toastOnUi(R.string.ai_enable_summary)
            }
            true
        }
        searchButton.setOnLongClickListener {
            if (AppConfig.aiAssistantEnabled) {
                startActivity(Intent(this@MainActivity, AiChatActivity::class.java))
            } else {
                toastOnUi(R.string.ai_enable_summary)
            }
            true
        }
        syncLiquidGlassSampleBackground()
        contentContainer.doOnPreDraw {
            liquidGlassReady = true
            scheduleLiquidGlassSetup()
        }
        bottomNavigationView.doOnLayout {
            updateBottomNavigationIndicator(animate = false)
        }
        sideNavigationPanel.doOnLayout {
            placeSideNavigation(animate = false)
        }
        appDb.bookGroupDao.show.observe(this@MainActivity) {
            sideBookGroups = it
            renderSideBookshelfGroups()
        }
        bottomControls.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            val height = windowInsets.navigationBarHeight
            bottomNavigationInset = height
            view.bottomPadding = if (isStandardBottomMode()) 0 else floatingBottomControlsBottomPadding()
            applyBottomNavigationShape(standardMode = isStandardBottomMode())
            windowInsets.inset(0, 0, 0, height)
        }
        sideNavigationPanel.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            view.bottomPadding = 0
            val statusTop = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navigationBottom = windowInsets.navigationBarHeight
            sideNavigationContent.setPadding(
                resources.getDimensionPixelSize(R.dimen.main_sidebar_panel_padding_horizontal),
                resources.getDimensionPixelSize(R.dimen.main_sidebar_header_padding_top) +
                        statusTop + 8.dpToPx(),
                resources.getDimensionPixelSize(R.dimen.main_sidebar_panel_padding_horizontal),
                resources.getDimensionPixelSize(R.dimen.main_sidebar_panel_padding_vertical) +
                        navigationBottom + 8.dpToPx()
            )
            windowInsets
        }
        bindMergedDiscoveryLongClick()
        applyBottomLayoutMode()
    }

    private fun handleTargetIntent(intent: Intent?) {
        val safeIntent = intent ?: return
        val target = safeIntent.getStringExtra(EXTRA_TARGET_PAGE) ?: return
        safeIntent.removeExtra(EXTRA_TARGET_PAGE)
        // 书架跳转保留原有专用路径；其余三个 Tab 走按 fragmentId 定位的通用路径
        if (target == TARGET_BOOKSHELF) {
            binding.viewPagerMain.post { openBookshelfPage() }
            return
        }
        val fragmentId = when (target) {
            TARGET_HOMEPAGE -> idHomepage
            TARGET_EXPLORE -> idExplore
            TARGET_RSS -> idRss
            else -> return
        }
        binding.viewPagerMain.post { openPageAt(fragmentId) }
    }

    private fun openBookshelfPage() = binding.run {
        val position = bookshelfPosition()
        pagePosition = position
        viewPagerMain.setCurrentItem(position, false)
        bottomNavigationView.menu.findItem(R.id.menu_bookshelf)?.isChecked = true
        updateSideNavigationItems()
        if (isSidebarMode() && sideNavigationOpen) {
            closeSideNavigation()
        }
    }

    private fun openPageAt(fragmentId: Int) = binding.run {
        val position = realPositions.take(bottomMenuCount).indexOf(fragmentId)
        // 目标 Tab 被底部导航隐藏时不强行跳转
        if (position < 0) return@run
        pagePosition = position
        viewPagerMain.setCurrentItem(position, false)
        bottomNavigationView.menu.findItem(getBottomNavigationItemId(position))?.isChecked = true
        updateSideNavigationItems()
        if (isSidebarMode() && sideNavigationOpen) {
            closeSideNavigation()
        }
    }

    private fun resolvedBottomBarEffectMode(): String {
        val bottomScope = currentBottomScopeTokens()
        return if (bottomScope.isCustomOverride) {
            bottomScope.materialMode
        } else {
            resolvedExploreGlassMode()
        }
    }

    private fun isLiquidOrFrostedGlassActive(): Boolean {
        if (AppConfig.isEInkMode || isSidebarMode()) return false
        val mode = resolvedBottomBarEffectMode()
        return mode == GlassMaterialPreset.GLASS || mode == GlassMaterialPreset.FROSTED
    }

    private fun currentLiquidGlassSampleSignature(): String {
        return "$mainBackgroundVersion|$bottomNavigationConfigSignature|$bottomNavigationGlassSignature|$pagePosition"
    }

    private fun scheduleLiquidGlassSetup(delayMillis: Long = 0L) {
        if (isFinishing || isDestroyed || isSidebarMode()) return
        liquidGlassSampleDirty = true
        binding.bottomControls.removeCallbacks(liquidGlassSetupRunnable)
        if (delayMillis > 0L) {
            binding.bottomControls.postDelayed(liquidGlassSetupRunnable, delayMillis)
        } else {
            binding.bottomControls.post(liquidGlassSetupRunnable)
        }
    }

    private fun scheduleLiquidGlassSampleRefresh() {
        if (isFinishing || isDestroyed || !isLiquidOrFrostedGlassActive()) return
        binding.bottomControls.removeCallbacks(liquidGlassSampleRefreshRunnable)
        binding.bottomControls.post(liquidGlassSampleRefreshRunnable)
    }

    private fun clearLiquidGlassCallbacks() = binding.run {
        bottomControls.removeCallbacks(liquidGlassSetupRunnable)
        bottomControls.removeCallbacks(liquidGlassSampleRefreshRunnable)
    }

    private fun resetLiquidGlassBindingState() {
        liquidGlassReady = false
        liquidGlassSampleDirty = true
    }

    private fun setupMainBackgroundLayer() {
        binding.contentContainer.setBackgroundColor(MainThemeBackgroundState.signature(this).fallbackColor)
        binding.liquidGlassSampleBackground.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.liquidGlassSampleBackground.setContent {
            LegadoComposeTheme {
            MainThemeBackgroundLayer(version = mainBackgroundVersion)
                    }
        }
        binding.bottomNavigationWallpaper.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
    }

    private fun invalidateLiquidGlassSampleTarget() = binding.run {
        liquidGlassSampleBackground.invalidate()
        viewPagerMain.invalidate()
        contentContainer.invalidate()
        bottomNavigationGlassView.invalidate()
        bottomNavigationIndicatorGlassView.invalidate()
        searchButtonGlassView.invalidate()
    }

    private fun syncLiquidGlassSampleBackground() = binding.run {
        mainBackgroundVersion += 1
        liquidGlassSampleDirty = true
        invalidateLiquidGlassSampleTarget()
    }

    private fun refreshMainThemeBackground(
        force: Boolean = false,
        scheduleWarmup: Boolean = true
    ): Boolean {
        val signature = MainThemeBackgroundState.signature(this)
        if (!force && signature == mainBackgroundSignature) {
            return false
        }
        mainBackgroundSignature = signature
        binding.contentContainer.setBackgroundColor(signature.fallbackColor)
        super.upBackgroundImage()
        syncLiquidGlassSampleBackground()
        if (scheduleWarmup) {
            scheduleLiquidGlassSetup()
        }
        return true
    }

    private fun refreshBottomNavigationConfig(): Boolean {
        val signature = NavigationBarIconConfig.currentSignature(AppConfig.isNightTheme)
        val packageChanged = bottomNavigationConfigSignature != signature
        if (packageChanged) {
            bottomNavigationConfigSignature = signature
            NavigationBarIconConfig.applyCurrentBottomConfig(AppConfig.isNightTheme)
            applyBottomNavigationIcons()
            applyBottomLayoutMode()
        }
        // 全局毛玻璃签名（档位 + 两个液态强度键 + 描边色）：任一变化都重跑
        // setupLiquidGlass()，保证「全局页改材质/强度/描边 → 返回主界面即生效」。
        // 注意放在 applyCurrentBottomConfig 之后计算，签名与实际生效的键值一致。
        val glassSignature = bottomBarGlassSignature()
        val glassChanged = bottomNavigationGlassSignature != glassSignature
        if (glassChanged) {
            bottomNavigationGlassSignature = glassSignature
        }
        if (packageChanged || glassChanged) {
            liquidGlassSampleDirty = true
            scheduleLiquidGlassSetup()
            if (packageChanged) {
                binding.bottomNavigationView.doOnLayout {
                    updateBottomNavigationIndicator(animate = false)
                }
            }
            return true
        }
        return false
    }

    /**
     * 影响底栏玻璃观感的全局键签名：材质（档位 + 强度 + 四个倍率）与描边色。
     * 材质签名取自 [GlassMaterialPreset.signature]，与顶栏 / 发现页同一口径，
     * 新增可调维度时三处会一起感知，不会漏键。
     */
    private fun bottomBarGlassSignature(): String {
        val bottomScope = currentBottomScopeTokens()
        return listOf(
            GlassMaterialPreset.signature(
                GlassMaterialPreset.current(
                    if (bottomScope.isCustomOverride) bottomScope.materialMode else resolvedExploreGlassMode()
                )
            ),
            appCtx.getPrefString(PreferKey.glassStrokeColor).orEmpty(),
            bottomScope.materialMode,
            bottomScope.alphaPercent,
            bottomScope.panelRadiusDp,
            bottomScope.borderAlphaPercent
        ).joinToString("|")
    }

    private fun refreshMainTopBars(view: View) {
        if (view is MainTopBarView) {
            view.refreshStyle()
            view.titleText.applyUiTitleTypeface(view.context)
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                refreshMainTopBars(view.getChildAt(index))
            }
        }
    }

    private fun isSidebarMode(): Boolean {
        return AppConfig.bottomBarLayoutMode == "sidebar"
    }

    private fun isStandardBottomMode(): Boolean {
        return AppConfig.bottomBarLayoutMode == "standard"
    }

    private fun isFloatingSearchHidden(): Boolean {
        return AppConfig.bottomBarLayoutMode == "floating" && AppConfig.floatingBottomBarHideSearch
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (handleSidebarSwipe(ev)) {
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun handleSidebarSwipe(ev: MotionEvent): Boolean {
        if (!isSidebarMode()) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                sidebarDownX = ev.rawX
                sidebarDownY = ev.rawY
                sidebarGestureHandled = false
                val edgeGuard = 28.dpToPx()
                sidebarGestureAllowed = ev.rawX > edgeGuard && ev.rawX < binding.root.width - edgeGuard
            }

            MotionEvent.ACTION_MOVE -> {
                if (!sidebarGestureAllowed) return false
                if (sidebarGestureHandled) return true
                val dx = ev.rawX - sidebarDownX
                val dy = ev.rawY - sidebarDownY
                val absDx = abs(dx)
                val absDy = abs(dy)
                if (absDx < sidebarTouchSlop * 3 || absDx < absDy * 1.35f) return false
                val handled = if (sideNavigationOpen) {
                    if (isSidebarCloseGesture(dx)) {
                        closeSideNavigation()
                        true
                    } else {
                        false
                    }
                } else if (dx != 0f) {
                    openSideNavigation(if (dx < 0f) "end" else "start")
                    true
                } else {
                    false
                }
                if (handled) {
                    cancelChildTouch(ev)
                    sidebarGestureHandled = true
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                sidebarGestureAllowed = false
                if (sidebarGestureHandled) {
                    sidebarGestureHandled = false
                    return true
                }
            }
        }
        return false
    }

    private fun isSidebarCloseGesture(dx: Float): Boolean {
        val gravity = sideNavigationLockedGravity ?: sideNavigationGravity
        return if (gravity == "end") {
            dx > 0f
        } else {
            dx < 0f
        }
    }

    private fun cancelChildTouch(ev: MotionEvent) {
        val cancelEvent = MotionEvent.obtain(ev).apply {
            action = MotionEvent.ACTION_CANCEL
        }
        runCatching {
            binding.contentContainer.dispatchTouchEvent(cancelEvent)
        }
        cancelEvent.recycle()
    }

    private fun applyBottomLayoutMode() = binding.run {
        val sidebarMode = isSidebarMode()
        val standardMode = isStandardBottomMode()
        viewPagerMain.isUserInputEnabled = !sidebarMode
        bottomControls.isVisible = !sidebarMode
        sideNavigationPanel.isVisible = sidebarMode
        applyBottomNavigationShape(standardMode)
        updateAiFloatingBall()
        if (sidebarMode) {
            if (!sideNavigationOpen) {
                sideNavigationGravity = AppConfig.bottomBarSidebarGravity
                sideNavigationLockedGravity = null
            }
            bottomIndicatorAnimator.cancel()
            bottomNavigationIndicatorContainer.isVisible = false
            sideNavigationScrim.background = createSideNavigationScrimDrawable()
            sideNavigationPanel.background = createSideNavigationPanelDrawable()
            sideNavigationHeader.background = createSideNavigationHeaderDrawable()
            sideSearchRow.background = createSideNavigationSearchDrawable()
            sideNavAiRow.background = createSideNavigationRowDrawable(false)
            applySideNavigationBackground()
            updateSideGoalHeader()
            updateSideNavigationItems()
            if (sideNavigationOpen) refreshSideNavigationGlass() else deactivateSideNavigationGlass()
            placeSideNavigation(animate = false)
        } else {
            sideNavigationOpen = false
            sideNavigationLockedGravity = null
            sideNavigationPanel.animate().cancel()
            sideNavigationScrim.animate().cancel()
            sideNavigationScrim.visibility = View.GONE
            sideNavigationPanel.visibility = View.GONE
            deactivateSideNavigationGlass()
            bottomNavigationView.menu.findItem(getBottomNavigationItemId(pagePosition))?.isChecked = true
        }
    }

    private fun applyBottomNavigationShape(standardMode: Boolean) = binding.run {
        val searchHidden = isFloatingSearchHidden()
        searchButtonContainer.isVisible = !standardMode && !searchHidden
        val horizontalPadding = resources.getDimensionPixelSize(R.dimen.main_bottom_nav_horizontal_padding)
        val standardContentHeight = resources.getDimensionPixelSize(R.dimen.main_bottom_standard_height)
        val floatingContentHeight = resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height)
        bottomControls.setPadding(
            if (standardMode) 0 else resources.getDimensionPixelSize(R.dimen.main_bottom_controls_horizontal_padding),
            bottomControls.paddingTop,
            if (standardMode) 0 else resources.getDimensionPixelSize(R.dimen.main_bottom_controls_horizontal_padding),
            if (standardMode) 0 else floatingBottomControlsBottomPadding()
        )
        bottomControls.requestLayout()
        bottomNavigationView.labelVisibilityMode = if (standardMode) {
            NavigationBarView.LABEL_VISIBILITY_LABELED
        } else {
            NavigationBarView.LABEL_VISIBILITY_UNLABELED
        }
        if (standardMode) {
            bottomIndicatorAnimator.cancel()
            bottomNavigationIndicatorContainer.removeCallbacks(hideBottomIndicatorRunnable)
            bottomNavigationIndicatorContainer.animate().cancel()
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
            topRadius = if (AppConfig.isEInkMode) 0f else standardBottomBarTopRadius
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

    private fun updateAiFloatingBall(): Unit = binding.run {
        if (!shouldShowAiFloatingBall()) {
            aiFloatingBall?.removeCallbacks(aiFloatingBallAttachRunnable)
            aiFloatingBall?.isVisible = false
            return
        }
        val ball = aiFloatingBall ?: createAiFloatingBall().also {
            aiFloatingBall = it
            it.visibility = View.INVISIBLE
            root.addView(it)
        }
        syncAiFloatingBallIcon(ball)
        showAiFloatingBallWhenReady(ball)
    }

    private fun shouldShowAiFloatingBall(): Boolean {
        return (isStandardBottomMode() || isFloatingSearchHidden()) &&
                AppConfig.aiAssistantEnabled &&
                !isSidebarMode()
    }

    private fun createAiFloatingBall(): FrameLayout {
        val size = resources.getDimensionPixelSize(R.dimen.main_ai_floating_ball_size)
        val iconPadding = resources.getDimensionPixelSize(R.dimen.main_ai_floating_ball_icon_padding)
        return FrameLayout(this).apply {
            elevation = resources.getDimension(R.dimen.main_search_button_elevation)
            background = createSolidBottomShellDrawable(bottomBarCornerRadius, oval = true)
            layoutParams = ConstraintLayout.LayoutParams(size, size)
            addView(ImageView(this@MainActivity).apply {
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            })
            syncAiFloatingBallIcon(this)
            setOnClickListener {
                if (!aiFloatingBallDragged) {
                    startActivity(Intent(this@MainActivity, AiChatActivity::class.java))
                }
            }
            setOnTouchListener(AiFloatingBallTouchListener(this))
        }
    }

    private fun scheduleAiFloatingBallAttach() {
        aiFloatingBall?.removeCallbacks(aiFloatingBallAttachRunnable)
        aiFloatingBall?.postDelayed(aiFloatingBallAttachRunnable, 3000L)
    }

    private fun showAiFloatingBallWhenReady(ball: View) {
        ball.bringToFront()
        if (placeAiFloatingBall(ball, animate = false, attached = true)) {
            ball.isVisible = true
            scheduleAiFloatingBallAttach()
            return
        }
        ball.visibility = View.INVISIBLE
        binding.root.doOnLayout {
            ball.doOnLayout {
                if (aiFloatingBall === ball && shouldShowAiFloatingBall()) {
                    showAiFloatingBallWhenReady(ball)
                }
            }
        }
    }

    private fun floatingBottomControlsBottomPadding(): Int {
        return bottomNavigationInset +
                resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding)
    }

    private fun placeAiFloatingBall(ball: View, animate: Boolean, attached: Boolean): Boolean = binding.run {
        val parentWidth = root.width
        val parentHeight = root.height
        if (parentWidth <= 0 || parentHeight <= 0 || ball.width <= 0 || ball.height <= 0) return@run false
        val side = getPrefInt(PreferKey.aiFloatingBallSide, 1).coerceIn(0, 1)
        val yPercent = getPrefInt(PreferKey.aiFloatingBallYPercent, 50).coerceIn(8, 92)
        val hiddenOffset = 0f
        val targetX = if (side == 0) -hiddenOffset else parentWidth - ball.width + hiddenOffset
        val safeMargin = resources.getDimensionPixelSize(R.dimen.main_ai_floating_ball_safe_margin)
        val availableHeight = (parentHeight - bottomNavigationInset - ball.height).coerceAtLeast(1)
        val maxY = (parentHeight - bottomNavigationInset - ball.height - safeMargin)
            .coerceAtLeast(safeMargin)
        val targetY = (availableHeight * yPercent / 100f)
            .coerceIn(safeMargin.toFloat(), maxY.toFloat())
        if (animate) {
            ball.animate()
                .x(targetX)
                .y(targetY)
                .setDuration(180L)
                .setInterpolator(bottomGlassPulseInterpolator)
                .start()
        } else {
            ball.x = targetX
            ball.y = targetY
        }
        true
    }

    private inner class AiFloatingBallTouchListener(private val target: View) : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var downX = 0f
        private var downY = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    target.removeCallbacks(aiFloatingBallAttachRunnable)
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downX = target.x
                    downY = target.y
                    aiFloatingBallDragged = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!aiFloatingBallDragged && (abs(dx) > sidebarTouchSlop || abs(dy) > sidebarTouchSlop)) {
                        aiFloatingBallDragged = true
                    }
                    if (aiFloatingBallDragged) {
                        val parent = binding.root
                        target.x = (downX + dx).coerceIn(0f, (parent.width - target.width).toFloat())
                        val topLimit = 12.dpToPx().toFloat()
                        val bottomLimit = (parent.height - bottomNavigationInset - target.height - 12.dpToPx())
                            .coerceAtLeast(12.dpToPx())
                            .toFloat()
                        target.y = (downY + dy).coerceIn(topLimit, bottomLimit)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (aiFloatingBallDragged) {
                        val side = if (target.x + target.width / 2f < binding.root.width / 2f) 0 else 1
                        val availableHeight = (binding.root.height - bottomNavigationInset - target.height).coerceAtLeast(1)
                        val yPercent = ((target.y / availableHeight) * 100).toInt()
                            .coerceIn(8, 92)
                        putPrefInt(PreferKey.aiFloatingBallSide, side)
                        putPrefInt(PreferKey.aiFloatingBallYPercent, yPercent)
                        placeAiFloatingBall(target, animate = true, attached = false)
                        scheduleAiFloatingBallAttach()
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        target.performClick()
                    }
                    return true
                }
            }
            return false
        }
    }

    private fun bindSideNavigationButtons() = binding.run {
        sideNavigationScrim.setOnClickListener {
            closeSideNavigation()
        }
        sideSearchRow.setOnClickListener {
            closeSideNavigation()
            startActivity(Intent(this@MainActivity, SearchActivity::class.java))
        }
        sideNavAiRow.setOnClickListener {
            closeSideNavigation()
            startActivity(Intent(this@MainActivity, AiChatActivity::class.java))
        }
        sideNavAi.setOnClickListener {
            sideNavAiRow.performClick()
        }
        sideNavigationRowMap().forEach { (itemId, row) ->
            row.setOnClickListener {
                if (itemId == R.id.menu_bookshelf) {
                    sideBookshelfGroupsExpanded = !sideBookshelfGroupsExpanded
                    renderSideBookshelfGroups()
                    return@setOnClickListener
                }
                val menuItem = bottomNavigationView.menu.findItem(itemId) ?: return@setOnClickListener
                if (menuItem.itemId == getBottomNavigationItemId(pagePosition)) {
                    onNavigationItemReselected(menuItem)
                    closeSideNavigation()
                } else {
                    handleNavigationItemSelected(menuItem, closeSidebar = true)
                }
            }
        }
        sideNavigationButtonMap().forEach { (itemId, button) ->
            button.setOnClickListener {
                sideNavigationRowMap()[itemId]?.performClick()
            }
        }
    }

    private fun sideNavigationButtonMap(): Map<Int, AppCompatImageButton> = binding.run {
        linkedMapOf(
            R.id.menu_bookshelf to sideNavBookshelf,
            R.id.menu_discovery to sideNavDiscovery,
            R.id.menu_rss to sideNavRss,
            R.id.menu_read_record to sideNavReadRecord,
            R.id.menu_my_config to sideNavMyConfig
        )
    }

    private fun sideNavigationRowMap(): Map<Int, View> = binding.run {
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

    private fun updateSideNavigationItems() = binding.run {
        val selectedItemId = getBottomNavigationItemId(pagePosition)
        val mergedDiscovery = isDiscoveryRssMerged()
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
                it.applyUiTitleTypeface(this@MainActivity)
            }
            sideNavigationRowMap()[itemId]?.background = createSideNavigationRowDrawable(itemId == selectedItemId)
        }
        sideNavBookshelfGroups.isVisible = sideBookshelfGroupsExpanded &&
                bottomNavigationView.menu.findItem(R.id.menu_bookshelf)?.isVisible == true
        sideNavAiRow.isVisible = AppConfig.aiAssistantEnabled
        sideNavAi.setImageDrawable(NavigationBarIconConfig.currentDrawable(this@MainActivity, "ai", false))
        sideNavAi.imageTintList = bottomNavigationView.createThemeColorStateList()
        sideNavAi.contentDescription = getString(R.string.side_nav_assistant)
        sideNavAiText.text = getString(R.string.side_nav_assistant)
        sideNavAiText.applyUiTitleTypeface(this@MainActivity)
    }

    private fun sideNavigationTitle(itemId: Int, fallback: CharSequence?): CharSequence {
        return when (itemId) {
            R.id.menu_read_record -> getString(R.string.side_nav_stats)
            else -> fallback ?: ""
        }
    }

    private fun renderSideBookshelfGroups() {
        binding.run {
        sideNavBookshelfGroups.removeAllViews()
        val visible = sideBookshelfGroupsExpanded &&
                isSidebarMode() &&
                bottomNavigationView.menu.findItem(R.id.menu_bookshelf)?.isVisible == true &&
                sideBookGroups.isNotEmpty()
        sideNavBookshelfGroups.isVisible = visible
        if (!visible) return@run
        val savedIndex = AppConfig.saveTabPosition.coerceAtLeast(0)
        sideBookGroups.forEachIndexed { index, group ->
            sideNavBookshelfGroups.addView(createSideBookshelfGroupRow(group, index == savedIndex))
        }
        }
    }

    private fun createSideBookshelfGroupRow(group: BookGroup, selected: Boolean): View {
        return TextView(this).apply {
            text = group.groupName
            textSize = 15f
            applyUiTitleTypeface(this@MainActivity)
            setTextColor(
                if (selected) {
                    this@MainActivity.primaryTextColor
                } else {
                    this@MainActivity.secondaryTextColor
                }
            )
            maxLines = 1
            includeFontPadding = false
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = android.view.Gravity.CENTER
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
                switchToBookshelfGroup(group)
                closeSideNavigation()
            }
        }
    }

    private fun switchToBookshelfGroup(group: BookGroup) {
        val index = sideBookGroups.indexOfFirst { it.groupId == group.groupId }
        if (index >= 0) {
            AppConfig.saveTabPosition = index
        }
        val position = bookshelfPosition()
        binding.viewPagerMain.setCurrentItem(position, false)
        binding.root.post {
            when (val fragment = findTabFragment(getFragmentId(position))) {
                is BookshelfFragment1 -> fragment.switchToGroupId(group.groupId)
                is BookshelfFragment2 -> fragment.switchToGroupId(group.groupId)
            }
        }
    }

    private fun placeSideNavigation(animate: Boolean) {
        if (!isSidebarMode()) return
        binding.run {
            sideNavigationPanel.animate().cancel()
            updateSideNavigationPanelWidth()
            if (sideNavigationPanel.width == 0) {
                sideNavigationPanel.doOnLayout { placeSideNavigation(animate) }
                return@run
            }
            applySideNavigationEdge(sideNavigationGravity)
            val closedOffset = sideNavigationClosedOffset()
            val target = if (sideNavigationOpen) 0f else closedOffset.toFloat()
            if (animate) {
                animateSideNavigationScrim(sideNavigationOpen)
                sideNavigationPanel.animate()
                    .translationX(target)
                    .setDuration(220L)
                    .setInterpolator(bottomGlassPulseInterpolator)
                    .withEndAction { if (!sideNavigationOpen) unbindSideNavigationGlass() }
                    .start()
            } else {
                sideNavigationPanel.translationX = target
                sideNavigationScrim.alpha = if (sideNavigationOpen) 1f else 0f
                sideNavigationScrim.isVisible = sideNavigationOpen
                sideNavigationGlassScrim?.alpha = if (sideNavigationOpen) 1f else 0f
                if (!sideNavigationOpen) unbindSideNavigationGlass()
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
        if (sideNavigationGravity == "end") {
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

    private fun clearSideNavigationBackground(cancelLoading: Boolean = true) = binding.run {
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
        applySideNavigationSurface()
    }

    private fun applySideNavigationBackground() = binding.run {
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
        sideNavigationBackgroundJob = lifecycleScope.launch {
            val bitmap = withContext(IO) {
                kotlin.runCatching {
                    BitmapUtils.decodeBitmap(path, targetWidth.coerceAtLeast(1), targetHeight.coerceAtLeast(1))
                }.getOrNull()
            }
            if (sideNavigationBackgroundLoadingKey != cacheKey ||
                NavigationBarIconConfig.currentSidebarBackgroundPath(AppConfig.isNightTheme) != path ||
                isFinishing ||
                isDestroyed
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

    private fun updateSideGoalHeader() {
        lifecycleScope.launch {
            val goalConfig = ReadRecordWidgetStore.loadGoalConfig()
            val todayTime = withContext(IO) {
                appDb.readRecordDailyDao.get(java.time.LocalDate.now().toString())?.readTime ?: 0L
            }
            val todayText = formatSideReadDuration(todayTime)
            binding.sideGoalAvatar.loadReadRecordAvatar(goalConfig.avatar)
            binding.sideGoalUserName.text = goalConfig.userName?.takeIf { it.isNotBlank() }
                ?: getString(R.string.read_record_goal_card)
            binding.sideGoalToday.text = getString(R.string.read_record_goal_today, todayText)
            binding.sideGoalUserName.applyUiTitleTypeface(this@MainActivity)
            binding.sideGoalToday.typeface = this@MainActivity.uiTypeface()
        }
    }

    private fun formatSideReadDuration(duration: Long): String {
        val totalMinutes = (duration / DateUtils.MINUTE_IN_MILLIS).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> {
                "${getString(R.string.duration_hour, hours)} ${getString(R.string.duration_minute, minutes)}"
            }

            hours > 0 -> getString(R.string.duration_hour, hours)
            else -> getString(R.string.duration_minute, minutes)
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
                .setInterpolator(bottomGlassPulseInterpolator)
                .start()
            compensation?.apply {
                alpha = 0f
                isVisible = true
                animate()
                    .alpha(1f)
                    .setDuration(180L)
                    .setInterpolator(bottomGlassPulseInterpolator)
                    .start()
            }
        } else {
            sideNavigationScrim.animate()
                .alpha(0f)
                .setDuration(160L)
                .setInterpolator(bottomGlassPulseInterpolator)
                .withEndAction {
                    if (!sideNavigationOpen) {
                        sideNavigationScrim.isVisible = false
                    }
                }
                .start()
            compensation?.apply {
                animate()
                    .alpha(0f)
                    .setDuration(160L)
                    .setInterpolator(bottomGlassPulseInterpolator)
                    .withEndAction {
                        if (!sideNavigationOpen) {
                            isVisible = false
                        }
                    }
                    .start()
            }
        }
    }

    private fun openSideNavigation(gravity: String) {
        if (!isSidebarMode()) return
        if (sideNavigationOpen) return
        sideNavigationGravity = gravity.takeIf { it == "end" } ?: "start"
        sideNavigationLockedGravity = sideNavigationGravity
        binding.sideNavigationPanel.background = createSideNavigationPanelDrawable()
        binding.sideNavigationPanel.animate().cancel()
        updateSideNavigationPanelWidth()
        applySideNavigationEdge(sideNavigationGravity)
        sideNavigationOpen = false
        binding.sideNavigationPanel.isVisible = true
        binding.sideNavigationPanel.doOnLayout {
            applySideNavigationEdge(sideNavigationGravity)
            binding.sideNavigationPanel.translationX = sideNavigationClosedOffset().toFloat()
            sideNavigationOpen = true
            refreshSideNavigationGlass()
            placeSideNavigation(animate = true)
        }
    }

    private fun closeSideNavigation() {
        if (!sideNavigationOpen) return
        sideNavigationOpen = false
        placeSideNavigation(animate = true)
        sideNavigationLockedGravity = null
    }

    /**
     * 侧边面板的玻璃层与遮罩补偿层。
     *
     * 两层都插在面板最前面：绘制顺序为「面板底色 → 玻璃 → 遮罩补偿 → 面板内容」，
     * 于是玻璃采到的是面板外侧那层真实内容，补偿层再把 `sideNavigationScrim`
     * 对面板外的压暗量补回来，面板内外亮度一致。
     */
    private fun setupSideNavigationGlass() = binding.run {
        if (sideNavigationGlassView != null) return
        val glass = StableLiquidGlassView(this@MainActivity).apply {
            visibility = View.GONE
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val compensation = View(this@MainActivity).apply {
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
    private fun refreshSideNavigationGlass() {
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
            isLowRam = ExploreGlassBackdrop.isLowRamDevice(this),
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
    private fun deactivateSideNavigationGlass() {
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
        if (wasActive) applySideNavigationSurface()
    }

    /**
     * 面板收起后解绑：底层库每帧把采样源整树录制进 `RenderNode`，
     * 抽屉关闭时不应继续付出这份开销。
     */
    private fun unbindSideNavigationGlass() {
        if (sideNavigationOpen) return
        sideNavigationGlassView?.bind(null)
    }

    private fun setupLiquidGlass() {
        UiPerfMetrics.trace(UiPerfMetrics.METRIC_LIQUID_GLASS_SETUP) {
            setupLiquidGlassInternal()
        }
    }

    private fun setupLiquidGlassInternal() {
        binding.run {
            val standardMode = isStandardBottomMode()
            val bottomPillRadius = measuredPillRadius(bottomNavigationGlass, bottomBarCornerRadius)
            val searchPillRadius = measuredPillRadius(searchButtonContainer, searchButtonCornerRadius)
            val indicatorPillRadius = measuredPillRadius(
                bottomNavigationIndicatorContainer,
                bottomIndicatorCornerRadius
            )
            if (AppConfig.isEInkMode) {
                applyStandardBottomContainerOutline(standardMode = standardMode, topRadius = 0f)
                bottomNavigationGlassView.bind(null)
                bottomNavigationGlassView.visibility = android.view.View.GONE
                bottomNavigationIndicatorContainer.visibility = android.view.View.GONE
                bottomNavigationIndicatorGlassView.visibility = android.view.View.GONE
                searchButtonGlassView.visibility = android.view.View.GONE
                bottomNavigationWallpaper.isVisible = false
                bottomNavigationShellOverlay.visibility = android.view.View.VISIBLE
                searchButtonShellOverlay.visibility = if (standardMode) android.view.View.GONE else android.view.View.VISIBLE
                if (standardMode) {
                    bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                        fillColor = GlassMaterialPreset.solidSurfaceFillColor(bottomBackground),
                        topRadius = 0f
                    )
                    applyStandardBottomTopDivider(
                        visible = true,
                        color = UiCorner.borderLineColor(this@MainActivity)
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
            val effectMode = resolvedBottomBarEffectMode()
            if (standardMode) {
                val topRadius = standardBottomBarTopRadius
                val wallpaper = resolveStandardBottomWallpaperFile(AppConfig.isNightTheme)
                applyStandardBottomContainerOutline(standardMode = true, topRadius = topRadius)
                bottomNavigationIndicatorGlassView.bind(null)
                bottomNavigationIndicatorGlassView.visibility = android.view.View.GONE
                searchButtonGlassView.bind(null)
                searchButtonGlassView.visibility = android.view.View.GONE
                searchButtonShellOverlay.visibility = android.view.View.GONE
                bottomNavigationShellOverlay.isVisible = true
                bottomIndicatorAnimator.cancel()
                bottomNavigationIndicatorContainer.removeCallbacks(hideBottomIndicatorRunnable)
                bottomNavigationIndicatorContainer.animate().cancel()
                bottomNavigationIndicatorContainer.isVisible = false
                renderStandardBottomWallpaper(wallpaper, bottomScope)
                bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
                syncSearchButtonTint()
                when (effectMode) {
                    GlassMaterialPreset.CLEAR -> {
                        bottomNavigationGlassView.bind(null)
                        bottomNavigationGlassView.visibility = android.view.View.GONE
                        bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                            fillColor = GlassMaterialPreset.clearSurfaceColor(bottomBackground),
                            topRadius = topRadius
                        )
                        applyStandardBottomTopDivider(visible = true, color = bottomBarBorderColor())
                    }
                    GlassMaterialPreset.GLASS, GlassMaterialPreset.FROSTED -> {
                        if (wallpaper != null) {
                            bottomNavigationGlassView.bind(null)
                            bottomNavigationGlassView.visibility = android.view.View.GONE
                            val fillColor = if (bottomScope.isCustomOverride) {
                                AppColorUtils.withAlpha(bottomBackground, bottomScope.alphaFraction)
                            } else {
                                GlassMaterialPreset.solidSurfaceFillColor(bottomBackground)
                            }
                            bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                                fillColor = fillColor,
                                topRadius = topRadius
                            )
                            applyStandardBottomTopDivider(
                                visible = true,
                                color = bottomBarBorderColor() ?: GlassMaterialPreset.solidShellStroke(
                                    lightBase = AppColorUtils.isColorLight(bottomBackground)
                                )
                            )
                        } else {
                            val material = GlassMaterialPreset.current(effectMode)
                            val surfaceColor = if (AppColorUtils.isColorLight(bottomBackground)) {
                                Color.WHITE
                            } else {
                                Color.rgb(22, 24, 28)
                            }
                            bottomNavigationGlassView.visibility = android.view.View.VISIBLE
                            bottomNavigationShellOverlay.background = createStandardLiquidGlassShellDrawable(
                                material = material,
                                topRadius = topRadius
                            )
                            applyStandardBottomTopDivider(
                                visible = true,
                                color = bottomBarBorderColor() ?: AppColorUtils.withAlpha(
                                    surfaceColor,
                                    material.shell.stroke.coerceAtMost(GlassMaterialPreset.MAX_STROKE_ALPHA)
                                )
                            )
                            if (!liquidGlassReady || !contentContainer.isLaidOut || !bottomControls.isLaidOut) {
                                contentContainer.doOnPreDraw {
                                    liquidGlassReady = true
                                    scheduleLiquidGlassSetup(delayMillis = 32L)
                                }
                                return
                            }
                            setupLiquidGlassView(
                                liquidGlassView = bottomNavigationGlassView,
                                cornerRadius = topRadius,
                                refractionHeight = material.refractionHeightDp.dpToPx(),
                                refractionOffset = material.refractionOffsetDp.dpToPx(),
                                blurRadius = material.blurDp.dpToPx(),
                                dispersion = material.dispersion,
                                tintAlpha = material.tintAlpha,
                                elasticEnabled = false,
                                touchEffectEnabled = false,
                                pixelSafePill = false,
                                topCornersOnly = true
                            )
                        }
                    }
                    else -> {
                        bottomNavigationGlassView.bind(null)
                        bottomNavigationGlassView.visibility = android.view.View.GONE
                        val fillColor = if (bottomScope.isCustomOverride) {
                            AppColorUtils.withAlpha(bottomBackground, bottomScope.alphaFraction)
                        } else {
                            GlassMaterialPreset.solidSurfaceFillColor(bottomBackground)
                        }
                        bottomNavigationShellOverlay.background = createStandardFlatBottomShellDrawable(
                            fillColor = fillColor,
                            topRadius = topRadius
                        )
                        applyStandardBottomTopDivider(
                            visible = true,
                            color = bottomBarBorderColor() ?: GlassMaterialPreset.solidShellStroke(
                                lightBase = AppColorUtils.isColorLight(bottomBackground)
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
            if (effectMode == "solid" || clearMode) {
                // 两者都不绑定 LiquidGlass：CLEAR 若继续走玻璃分支，StableLiquidGlassView
                // 会把 0 折射/0 模糊钳回非零下限，且壳层 alpha=0 →「纯透明 + 折射、无主题色」。
                bottomNavigationGlassView.bind(null)
                bottomNavigationGlassView.visibility = android.view.View.GONE
                bottomNavigationIndicatorGlassView.visibility = android.view.View.GONE
                searchButtonGlassView.visibility = android.view.View.GONE
                bottomNavigationShellOverlay.isVisible = true
                searchButtonShellOverlay.isVisible = !standardMode
                bottomNavigationIndicatorContainer.isVisible = true
                bottomNavigationIndicatorContainer.alpha = 1f
                bottomNavigationIndicatorContainer.scaleX = 1f
                bottomNavigationIndicatorContainer.scaleY = 1f
                bottomNavigationShellOverlay.background = if (clearMode) {
                    createClearBottomShellDrawable(cornerRadius = bottomPillRadius, oval = false)
                } else {
                    createSolidBottomShellDrawable(
                        cornerRadius = bottomPillRadius,
                        oval = false,
                        forceOpaque = true
                    )
                }
                searchButtonShellOverlay.background = if (clearMode) {
                    createClearBottomShellDrawable(cornerRadius = searchPillRadius, oval = true)
                } else {
                    createSolidBottomShellDrawable(
                        cornerRadius = searchPillRadius,
                        oval = true,
                        forceOpaque = true
                    )
                }
                bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
                if (!standardMode) searchButton.setBackgroundColor(Color.TRANSPARENT)
                syncSearchButtonTint()
                bottomNavigationIndicatorOverlay.background = if (clearMode) {
                    createClearBottomIndicatorDrawable(indicatorPillRadius)
                } else {
                    createSolidBottomIndicatorDrawable(indicatorPillRadius)
                }
                updateBottomNavigationIndicator(animate = false)
                return
            }
            bottomNavigationIndicatorContainer.isVisible = true
            bottomNavigationIndicatorContainer.alpha = 0f
            bottomNavigationIndicatorContainer.scaleX = 0.82f
            bottomNavigationIndicatorContainer.scaleY = 0.82f
            bottomNavigationShellOverlay.isVisible = true
            searchButtonShellOverlay.isVisible = !standardMode
            bottomNavigationView.setBackgroundColor(Color.TRANSPARENT)
            if (!standardMode) searchButton.setBackgroundResource(R.drawable.bg_main_search_button)
            syncSearchButtonTint()
            bottomNavigationGlassView.visibility = android.view.View.VISIBLE
            bottomNavigationIndicatorGlassView.visibility = android.view.View.VISIBLE
            searchButtonGlassView.visibility = if (standardMode) android.view.View.GONE else android.view.View.VISIBLE
            // 三档材质的唯一参数来源；发现页「跟随底栏材质」复用同一份预设。
            val material = GlassMaterialPreset.current(effectMode)
            val blurRadius = material.blurDp.dpToPx()
            val tintAlpha = material.tintAlpha
            val dispersion = material.dispersion
            val refractionHeight = material.refractionHeightDp.dpToPx()
            val refractionOffset = material.refractionOffsetDp.dpToPx()
            bottomNavigationShellOverlay.background = createLiquidGlassShellDrawable(
                material = material,
                cornerRadius = bottomPillRadius,
                oval = false,
                selected = false
            )
            searchButtonShellOverlay.background = createLiquidGlassShellDrawable(
                material = material,
                cornerRadius = searchPillRadius,
                oval = true,
                selected = false
            )
            bottomNavigationIndicatorOverlay.background = createLiquidGlassShellDrawable(
                material = material,
                cornerRadius = indicatorPillRadius,
                oval = false,
                selected = true
            )
            if (!liquidGlassReady || !contentContainer.isLaidOut || !bottomControls.isLaidOut) {
                contentContainer.doOnPreDraw {
                    liquidGlassReady = true
                    scheduleLiquidGlassSetup(delayMillis = 32L)
                }
                return
            }
            setupLiquidGlassView(
                liquidGlassView = bottomNavigationGlassView,
                cornerRadius = bottomPillRadius,
                refractionHeight = refractionHeight,
                refractionOffset = refractionOffset,
                blurRadius = blurRadius,
                dispersion = dispersion,
                tintAlpha = tintAlpha,
                elasticEnabled = true,
                touchEffectEnabled = true,
                pixelSafePill = true
            )
            if (!standardMode) {
                setupLiquidGlassView(
                    liquidGlassView = searchButtonGlassView,
                    cornerRadius = searchPillRadius,
                    refractionHeight = refractionHeight,
                    refractionOffset = refractionOffset,
                    blurRadius = blurRadius,
                    dispersion = (dispersion + 0.04f).coerceAtMost(1f),
                    tintAlpha = tintAlpha,
                    elasticEnabled = true,
                    touchEffectEnabled = true,
                    pixelSafePill = false
                )
            }
            setupLiquidGlassView(
                liquidGlassView = bottomNavigationIndicatorGlassView,
                cornerRadius = indicatorPillRadius,
                refractionHeight = (refractionHeight * 0.9f).coerceAtLeast(16f.dpToPx()),
                refractionOffset = (refractionOffset * 0.72f).coerceAtLeast(46f.dpToPx()),
                blurRadius = (blurRadius * 0.78f).coerceAtLeast(5f.dpToPx()),
                dispersion = (dispersion + 0.08f).coerceAtMost(1f),
                tintAlpha = (tintAlpha + 0.05f).coerceAtMost(0.28f),
                elasticEnabled = true,
                touchEffectEnabled = true,
                pixelSafePill = false
            )
        }
    }

    private fun refreshAppearanceKit() = binding.root.run {
        removeCallbacks(appearanceRefreshRunnable)
        post(appearanceRefreshRunnable)
    }

    private fun refreshAppearanceKitNow() = binding.run {
        bottomNavigationConfigSignature = ""
        NavigationBarIconConfig.applyCurrentBottomConfig(AppConfig.isNightTheme)
        bottomNavigationView.menu.clear()
        bottomNavigationView.inflateMenu(R.menu.main_bnv)
        applyBottomNavigationIcons()
        onUpBooksBadgeView = null
        upBottomMenu()
        refreshMainThemeBackground(force = true, scheduleWarmup = false)
        applyBottomLayoutMode()
        refreshMainTopBars(root)
        root.applyUiBodyTypefaceDeep(uiTypeface())
        WindowSnapshotTransitionController.invalidateOutlinesRecursively(bottomControls)
        updateAiFloatingBall()
        scheduleLiquidGlassSetup()
        bottomNavigationView.doOnLayout {
            updateBottomNavigationIndicator(animate = false)
        }
    }

    private fun syncAiFloatingBallIcon(ball: View) {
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

    private fun applyBottomNavigationIcons() = binding.run {
        val hasCustom = NavigationBarIconConfig.applyTo(
            bottomNavigationView.menu,
            this@MainActivity,
            AppConfig.isNightTheme
        )
        if (hasCustom) {
            bottomNavigationView.itemIconTintList = null
            bottomNavigationView.itemTextColor = bottomNavigationView.createThemeColorStateList()
        } else {
            bottomNavigationView.restoreThemeIconTint()
        }
        updateSideNavigationItems()
        syncSearchButtonTint()
    }

    private fun syncSearchButtonTint() = binding.run {
        val hasCustomSearchIcon = NavigationBarIconConfig.hasCurrentSingleIcon(NavigationBarIconConfig.EXTRA_SEARCH)
        val drawable = searchSingleDrawable()
        searchButtonIcon.setImageDrawable(drawable.copyForImageView())
        sideSearchButton.setImageDrawable(drawable.copyForImageView())
        val tint = if (hasCustomSearchIcon) null else bottomNavigationView.createThemeColorStateList()
        searchButtonIcon.imageTintList = tint
        sideSearchButton.imageTintList = tint
        aiFloatingBall?.let(::syncAiFloatingBallIcon)
    }

    private fun searchSingleDrawable(): Drawable? {
        return NavigationBarIconConfig.currentSingleDrawable(this, NavigationBarIconConfig.EXTRA_SEARCH)
            ?: ContextCompat.getDrawable(this, R.drawable.ic_search)
    }

    private fun Drawable?.copyForImageView(): Drawable? {
        return this?.constantState?.newDrawable()?.mutate() ?: this?.mutate()
    }

    /**
     * 实底壳层。[forceOpaque] = true 时填充色钉成 alpha=255 的主题包底栏色（无玻璃档）；
     * false 保留图标包 opacity 的旧半透明口径（AI 悬浮球等非档位表面）。
     */
    private fun createSolidBottomShellDrawable(
        cornerRadius: Float,
        oval: Boolean,
        forceOpaque: Boolean = false
    ): GradientDrawable {
        val config = NavigationBarIconConfig.currentEntry(AppConfig.isNightTheme).config
        // 实底档没有着色器/模糊，底色又与发现页行背景逐值相同；未设置全局描边时必须
        // 补一条对比色兜边，否则底栏浮在同色行上会完全失去轮廓（真机反馈）。
        val borderColor = bottomBarBorderColor() ?: GlassMaterialPreset.solidShellStroke(
            lightBase = AppColorUtils.isColorLight(bottomBackground)
        )
        return GlassMaterialPreset.createSolidShellDrawable(
            fillColor = if (forceOpaque) {
                // 无玻璃档 = 完全不透明：底色就是主题包预设的「底栏色」。
                // 图标包 opacity（默认 0.72~0.76）是旧半透明底栏口径，沿用会让壁纸透出。
                GlassMaterialPreset.solidSurfaceFillColor(bottomBackground)
            } else {
                GlassMaterialPreset.solidColor(bottomBackground, config.opacity)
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
        oval: Boolean
    ): GradientDrawable = GlassMaterialPreset.createSolidShellDrawable(
        fillColor = GlassMaterialPreset.clearSurfaceColor(bottomBackground),
        borderColor = bottomBarBorderColor(),
        cornerRadiusPx = cornerRadius,
        oval = oval,
        strokeWidthPx = 1.dpToPx()
    )

    private fun createClearBottomIndicatorDrawable(cornerRadius: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(GlassMaterialPreset.clearSurfaceColor(primaryColor))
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
        topRadius: Float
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
        topRadius: Float
    ): GradientDrawable {
        val isLight = AppColorUtils.isColorLight(bottomBackground)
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
        val artPath = getPrefString(
            if (isNight) PreferKey.bottomBarBgImageN else PreferKey.bottomBarBgImage
        )?.takeIf { it.isNotBlank() }
        return artPath?.let(::File)?.takeIf { it.isFile && it.canRead() }
            ?: NavigationBarIconConfig.currentBottomWallpaperPath(isNight)
                ?.let(::File)
                ?.takeIf { it.isFile && it.canRead() }
    }

    private fun renderStandardBottomWallpaper(
        wallpaper: File?,
        bottomScope: io.legado.app.lib.theme.ResolvedScopeTokens
    ) = binding.run {
        val isNight = AppConfig.isNightTheme
        val config = NavigationBarIconConfig.currentEntry(isNight).config
        val alpha = if (bottomScope.isCustomOverride) {
            bottomScope.alphaFraction
        } else {
            standardBottomBarOpacityLevel(config.opacity)
        }
        val transform = WallpaperTransform.decode(
            getPrefString(if (isNight) PreferKey.bottomBarBgTransformN else PreferKey.bottomBarBgTransform)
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
        val baseColor = bottomBackground
        return GradientDrawable().apply {
            shape = if (oval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!oval) {
                this.cornerRadius = cornerRadius
            }
            setColor(baseColor)
            setStroke(1.dpToPx(), UiCorner.borderLineColor(this@MainActivity))
        }
    }

    private fun createSolidBottomIndicatorDrawable(cornerRadius: Float = bottomIndicatorCornerRadius): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(primaryColor)
        }
    }

    private fun createSideNavigationScrimDrawable(): GradientDrawable {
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
            setStroke(1.dpToPx(), UiCorner.borderLineColor(this@MainActivity))
        }
    }

    private fun createSideNavigationHeaderDrawable(): GradientDrawable {
        val baseColor = bottomBackground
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
            cornerRadius = UiCorner.panelRadius(this@MainActivity)
            setColor(surface)
            setStroke(1.dpToPx(), UiCorner.borderLineColor(this@MainActivity))
        }
    }

    private fun createSideNavigationSearchDrawable(): GradientDrawable {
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

    private fun createSideNavigationPanelDrawable(): GradientDrawable {
        val baseColor = bottomBackground
        val translucentSurface = sideNavigationTranslucentSurface
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 0f
            setColor(if (translucentSurface) Color.TRANSPARENT else baseColor)
            if (translucentSurface) {
                setStroke(0, Color.TRANSPARENT)
            } else {
                setStroke(1.dpToPx(), UiCorner.borderLineColor(this@MainActivity))
            }
        }
    }

    private fun createSideNavigationRowDrawable(selected: Boolean): Drawable {
        val baseColor = bottomBackground
        val isLight = AppColorUtils.isColorLight(baseColor)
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
                cornerRadius = UiCorner.actionRadius(this@MainActivity)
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
                cornerRadius = UiCorner.actionRadius(this@MainActivity)
                setColor(fill)
                setStroke(0, Color.TRANSPARENT)
            },
            12.dpToPx(),
            0,
            12.dpToPx(),
            0
        )
    }

    private fun createLiquidGlassShellDrawable(
        material: GlassMaterialPreset.Params,
        cornerRadius: Float,
        oval: Boolean,
        selected: Boolean
    ): GradientDrawable {
        val baseColor = bottomBackground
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
                bottomBarBorderColor() ?: AppColorUtils.withAlpha(
                    surfaceColor, withBoost(shell.stroke, GlassMaterialPreset.MAX_STROKE_ALPHA)
                )
            )
        }
    }

    /**
     * 描边统一色：取主题包「边框线色」（[UiCorner.borderLineColor]，跟随强调色或选色），
     * 与卡片 / 弹窗 / 栏位 / 按钮共用同一份口径，不再单独读底栏包或全局描边键。
     */
    private fun bottomBarBorderColor(): Int? {
        val raw = UiCorner.borderLineColor(appCtx) ?: return null
        val scope = currentBottomScopeTokens()
        return if (!AppConfig.isEInkMode && scope.isCustomOverride) {
            AppColorUtils.withAlpha(raw, scope.borderAlphaFraction)
        } else {
            raw
        }
    }

    private fun setupLiquidGlassView(
        liquidGlassView: StableLiquidGlassView,
        cornerRadius: Float,
        refractionHeight: Float,
        refractionOffset: Float,
        blurRadius: Float,
        dispersion: Float,
        tintAlpha: Float,
        elasticEnabled: Boolean,
        touchEffectEnabled: Boolean,
        pixelSafePill: Boolean = false,
        topCornersOnly: Boolean = false,
    ) {
        liquidGlassView.bind(binding.contentContainer)
        liquidGlassView.setTopCornersOnly(topCornersOnly)
        liquidGlassView.setCornerRadius(cornerRadius)
        liquidGlassView.setRefractionHeight(refractionHeight)
        liquidGlassView.setRefractionOffset(refractionOffset)
        liquidGlassView.setDispersion(dispersion)
        liquidGlassView.setBlurRadius(blurRadius)
        liquidGlassView.setTintAlpha(tintAlpha)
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

    private fun updateBottomNavigationIndicator(animate: Boolean) {
        if (isSidebarMode() || isStandardBottomMode()) {
            binding.bottomNavigationIndicatorContainer.isVisible = false
            return
        }
        if (AppConfig.isEInkMode) return
        val menuView = binding.bottomNavigationView.getChildAt(0) as? ViewGroup ?: return
        val itemView = findBottomNavigationItemView(menuView, getBottomNavigationItemId(pagePosition))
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
        if (isSidebarMode() || isStandardBottomMode()) {
            binding.bottomNavigationIndicatorContainer.isVisible = false
            return
        }
        if (AppConfig.isEInkMode) return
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

    private fun findBottomNavigationItemView(menuView: ViewGroup, itemId: Int): View? {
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

    private fun getBottomNavigationItemId(position: Int): Int {
        return when (realPositions[position]) {
            idBookshelf -> R.id.menu_bookshelf
            idHomepage -> R.id.menu_homepage
            idExplore -> R.id.menu_discovery
            idRss -> if (isDiscoveryRssMerged()) {
                R.id.menu_discovery
            } else {
                R.id.menu_rss
            }
            idReadRecord -> R.id.menu_read_record
            else -> R.id.menu_my_config
        }
    }

    private fun resolveDiscoveryNavTarget(): Int {
        val showDiscovery = MainBottomNavConfig.isVisible(MainBottomNavConfig.KEY_DISCOVERY)
        val showRss = MainBottomNavConfig.isVisible(MainBottomNavConfig.KEY_RSS)
        if (!isDiscoveryRssMerged()) {
            return when {
                showDiscovery -> idExplore
                showRss -> idRss
                else -> idExplore
            }
        }
        return if (AppConfig.mergedDiscoveryRssTarget == "rss") idRss else idExplore
    }

    private fun toggleMergedDiscoveryNavTarget() {
        if (!isDiscoveryRssMerged()) return
        AppConfig.mergedDiscoveryRssTarget =
            if (resolveDiscoveryNavTarget() == idRss) "explore" else "rss"
        upBottomMenu()
        val targetPosition = realPositions.take(bottomMenuCount).indexOf(resolveDiscoveryNavTarget())
        if (targetPosition >= 0) {
            binding.viewPagerMain.setCurrentItem(targetPosition, true)
        }
    }

    private fun bindMergedDiscoveryLongClick() {
        val menuView = binding.bottomNavigationView.getChildAt(0) as? ViewGroup ?: return
        val itemView = findBottomNavigationItemView(menuView, R.id.menu_discovery) ?: return
        if (mergedDiscoveryLongClickView === itemView) return
        mergedDiscoveryLongClickView?.setOnLongClickListener(null)
        itemView.setOnLongClickListener {
            if (isDiscoveryRssMerged()) {
                toggleMergedDiscoveryNavTarget()
                true
            } else {
                false
            }
        }
        mergedDiscoveryLongClickView = itemView
    }

    private fun isDiscoveryRssMerged(): Boolean {
        return false
    }

    /**
     * 用户隐私与协议
     */
    private suspend fun privacyPolicy(): Boolean = suspendCancellableCoroutine sc@{ block ->
        if (LocalConfig.privacyPolicyOk) {
            block.resume(true)
            return@sc
        }
        val privacyPolicy = String(assets.open("privacyPolicy.md").readBytes())
        showComposeConfirmDialog(
            title = getString(R.string.privacy_policy),
            message = privacyPolicy,
            positiveText = getString(R.string.agree),
            negativeText = getString(R.string.refuse),
            messageInContent = true,
            onPositive = {
                LocalConfig.privacyPolicyOk = true
                if (block.isActive) block.resume(true)
            },
            onNegative = {
                finish()
                if (block.isActive) block.resume(false)
            },
            onDismissAction = {
                if (block.isActive) {
                    finish()
                    block.resume(false)
                }
            }
        )
    }

    /**
     * 版本更新日志
     */
    private suspend fun upVersion() = suspendCancellableCoroutine sc@{ block ->
        if (LocalConfig.versionCode == appInfo.versionCode) {
            if (AppConfig.autoUpdateVariant) {
                if (LocalConfig.lastCheckUpdate + 24.hours.inWholeMilliseconds < System.currentTimeMillis()) {
                    AppUpdate.preferredUpdate.check(lifecycleScope)
                        .onSuccess {
                            showDialogFragment(
                                UpdateDialog(it)
                            )
                        }.onError {
                            if (!AppUpdate.isLatestVersionError(it)) {
                                showDialogFragment(
                                    TextDialog(
                                        getString(R.string.check_update),
                                        it.localizedMessage ?: getString(R.string.check_update),
                                        TextDialog.Mode.TEXT
                                    )
                                )
                            }
                        }
                    LocalConfig.lastCheckUpdate = System.currentTimeMillis()
                }
            }
            block.resume(null)
            return@sc
        }
        LocalConfig.versionCode = appInfo.versionCode
        if (LocalConfig.isFirstOpenApp) {
            val help = String(assets.open("web/help/md/appHelp.md").readBytes())
            val dialog = TextDialog(getString(R.string.help), help, TextDialog.Mode.MD)
            dialog.setOnDismissListener {
                block.resume(null)
            }
            showDialogFragment(dialog)
        } else if (!BuildConfig.DEBUG) {
            val log = String(assets.open("updateLog.md").readBytes())
            val dialog = TextDialog(getString(R.string.update_log), log, TextDialog.Mode.MD)
            dialog.setOnDismissListener {
                block.resume(null)
            }
            showDialogFragment(dialog)
        } else {
            block.resume(null)
        }
    }

    /**
     * 设置本地密码
     */
    private suspend fun setLocalPassword() = suspendCancellableCoroutine sc@{ block ->
        if (LocalConfig.password != null) {
            block.resume(null)
            return@sc
        }
        var confirmed = false
        val dialog = ComposeTextInputDialog.create(
            title = getString(R.string.set_local_password),
            hint = "password",
            message = getString(R.string.set_local_password_summary),
            positiveText = getString(android.R.string.ok),
            negativeText = getString(R.string.cancel),
            onPositive = { text ->
                confirmed = true
                LocalConfig.password = text
            }
        )
        dialog.setOnDismissListener {
            if (!confirmed) {
                LocalConfig.password = ""
            }
            if (block.isActive) {
                block.resume(null)
            }
        }
        showDialogFragment(dialog)
    }

    private fun notifyAppCrash() {
        // 正式分发包打的是 appDebug（BuildConfig.DEBUG 恒为 true），
        // 旧写法在这里直接 return，等于正式包从不提示崩溃，崩溃证据链在最后一步断掉。
        // 现改为两种包都提示：这是用户唯一能发现"上次崩过"的入口。
        if (!LocalConfig.appCrash) {
            return
        }
        LocalConfig.appCrash = false
        val summary = LocalConfig.crashSummary
        val message = buildString {
            if (summary.isNotBlank()) {
                append(summary)
                append("\n\n")
            }
            append(appCtx.getString(R.string.ui_main_copy_diagnostic_info_report_issue))
        }
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = message,
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            neutralText = appCtx.getString(R.string.ui_main_copy_diagnostic_info),
            messageInContent = true,
            onPositive = {
                showDialogFragment<CrashLogsDialog>()
            },
            onNeutral = { copyDiagnosticReport() }
        )
    }

    private fun copyDiagnosticReport() {
        lifecycleScope.launch {
            val report = withContext(IO) { DiagnosticExporter.diagnosticReport() }
            sendToClip(report)
        }
    }

    /**
     * 备份同步
     */
    private fun backupSync() {
        if (!AppConfig.autoCheckNewBackup) {
            return
        }
        lifecycleScope.launch {
            val lastBackupFile =
                withContext(IO) { AppCloudStorage.lastBackup().getOrNull() } ?: return@launch
            if (lastBackupFile.lastModify - LocalConfig.lastBackup > DateUtils.MINUTE_IN_MILLIS) {
                LocalConfig.lastBackup = lastBackupFile.lastModify
                showComposeConfirmDialog(
                    title = getString(R.string.restore),
                    message = getString(R.string.webdav_after_local_restore_confirm),
                    onPositive = {
                        lifecycleScope.launch {
                            val assetsNames = withContext(IO) {
                                runCatching {
                                    AppCloudStorage.filterMatchingAssets(
                                        AppCloudStorage.listAssetsBackupNames(),
                                        lastBackupFile.displayName
                                    )
                                }.getOrDefault(emptyList())
                            }
                            if (assetsNames.isEmpty()) {
                                viewModel.restoreWebDav(lastBackupFile.displayName)
                                return@launch
                            }
                            showComposeConfirmDialog(
                                title = getString(R.string.restore),
                                message = appCtx.getString(R.string.ui_main_resource_package_was_detected_restore),
                                positiveText = appCtx.getString(R.string.ui_main_restore_all),
                                negativeText = appCtx.getString(R.string.ui_main_main_package_only),
                                onPositive = {
                                    viewModel.restoreWebDav(lastBackupFile.displayName, assetsNames)
                                },
                                onNegative = {
                                    viewModel.restoreWebDav(lastBackupFile.displayName, emptyList())
                                }
                            )
                        }
                    }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (AppConfig.autoRefreshBook) {
            outState.putBoolean("isAutoRefreshedBook", true)
        }
    }

    override fun onDestroy() {
        supportFragmentManager.unregisterFragmentLifecycleCallbacks(tabFragmentLifecycleCallbacks)
        binding.viewPagerMain.unregisterOnPageChangeCallback(pageChangeCallback)
        aiFloatingBall?.removeCallbacks(aiFloatingBallAttachRunnable)
        binding.root.removeCallbacks(appearanceRefreshRunnable)
        binding.root.removeCallbacks(resetRecreatePendingRunnable)
        clearLiquidGlassCallbacks()
        resetLiquidGlassBindingState()
        clearSideNavigationBackground()
        super.onDestroy()
        Coroutine.async(Coroutine.defaultScope) {
            BookHelp.clearInvalidCache()
        }
        Backup.autoBack(this)
    }

    /**
     * 如果重启太快fragment不会重建,这里更新一下书架的排序
     *
     * 注意不能无条件调用：主题/外观变更可能发生在任意 Tab，书架在离屏页时 ViewPager2
     * 已经销毁了它的 View，而 [fragmentMap] 仍持有旧实例；此时 upSort() 会走到
     * initBooksData() 里的 binding / viewLifecycleOwner，直接抛
     * "Can't access the Fragment View's LifecycleOwner ... when getView() is null"。
     * 重建期间 Fragment 先于 Activity 销毁 View 的那个窗口同样会命中，所以这里必须问一句。
     */
    override fun recreate() {
        UiPerfMetrics.markRecreateRequested("main")
        (findTabFragment(getFragmentId(bookshelfPosition())) as? BaseBookshelfFragment)
            ?.takeIf { it.isViewReady() }
            ?.upSort()
        super.recreate()
    }

    override fun observeLiveBus() {
        viewModel.onUpBooksLiveData.observe(this) {
            if (onUpBooksBadgeView == null) {
                onUpBooksBadgeView = binding.bottomNavigationView.addBadgeView(bookshelfPosition())
            }
            onUpBooksBadgeView!!.setBadgeCount(it)
        }
        observeEvent<String>(EventBus.RECREATE) {
            recreatePending = true
            binding.root.removeCallbacks(resetRecreatePendingRunnable)
            binding.root.postDelayed(resetRecreatePendingRunnable, 1500L)
            refreshMainThemeBackground(force = true, scheduleWarmup = false)
            // 硬件离屏快照包裹 recreate()：PixelCopy 捕获 + 首帧绘制完成门控（墨水屏强制 0ms 直切），
            // 掩盖 128 个 XML layout 静态 @color 重建瞬间并脱离同帧丢弃窗口。
            binding.root.post {
                if (!isFinishing && !isDestroyed && !recreateRequested) {
                    recreateRequested = true
                    WindowSnapshotTransitionController.captureAndRun(this) {
                        if (!isFinishing && !isDestroyed) {
                            recreate()
                        }
                    }
                }
            }
        }
        observeEvent<Boolean>(EventBus.NAVIGATION_BAR_CHANGED) {
            if (it == AppConfig.isNightTheme) {
                refreshAppearanceKit()
            }
        }
        observeEvent<Boolean>(EventBus.TOP_BAR_CHANGED) {
            if (it == AppConfig.isNightTheme) {
                refreshAppearanceKit()
            }
        }
        observeEvent<Boolean>(EventBus.MAIN_APPEARANCE_KIT_CHANGED) {
            refreshAppearanceKit()
        }
        observeEvent<Boolean>(EventBus.NOTIFY_MAIN) {
            refreshAppearanceKit()
            if (it) {
                binding.root.post {
                    pagePosition = resolveHomePagePosition().coerceIn(0, bottomMenuCount - 1)
                    binding.viewPagerMain.setCurrentItem(pagePosition, false)
                }
            }
        }
        observeEvent<String>(PreferKey.threadCount) {
            viewModel.upPool()
        }
        observeEvent<Boolean>(EventBus.LOCAL_NETWORK_PERMISSION_REQUIRED) {
            // 网络层发现局域网请求被系统拦截（Android 17 本地网络保护），补申请权限
            if (it) requestLocalNetworkPermission()
        }
    }

    private fun upBottomMenu() {
        val visibleItems = MainBottomNavConfig.visibleItems()
        val mergedDiscovery = isDiscoveryRssMerged()
        rebuildBottomNavigationMenu(binding.bottomNavigationView.menu, visibleItems, mergedDiscovery)
        visibleItems.forEachIndexed { index, item ->
            MainBottomNavConfig.spec(item.key)?.let { spec ->
                realPositions[index] = spec.fragmentId
            }
        }
        val previousFragmentId = adapter.currentFragmentIdAt(pagePosition)
        bottomMenuCount = visibleItems.size
        val newIds = (0 until bottomMenuCount).map { getFragmentId(it) }
        adapter.updateFragmentIds(newIds)
        val preservedPos = previousFragmentId?.let { newIds.indexOf(it) }?.takeIf { it >= 0 }
        pagePosition = (preservedPos ?: pagePosition).coerceIn(0, (bottomMenuCount - 1).coerceAtLeast(0))
        if (binding.viewPagerMain.adapter != null) {
            if (binding.viewPagerMain.currentItem != pagePosition) {
                binding.viewPagerMain.setCurrentItem(pagePosition, false)
            }
            binding.bottomNavigationView.menu.findItem(getBottomNavigationItemId(pagePosition))?.isChecked = true
        }
        applyBottomNavigationIcons()
        applyMergedDiscoveryIcon()
        binding.bottomNavigationView.post {
            bindMergedDiscoveryLongClick()
            updateSideNavigationItems()
            updateBottomNavigationIndicator(animate = false)
        }
    }

    private fun rebuildBottomNavigationMenu(
        menu: Menu,
        visibleItems: List<MainBottomNavConfig.ItemState>,
        mergedDiscovery: Boolean
    ) {
        menu.clear()
        val addedKeys = hashSetOf<String>()
        visibleItems.forEachIndexed { index, item ->
            val itemKey = if (mergedDiscovery &&
                (item.key == MainBottomNavConfig.KEY_DISCOVERY || item.key == MainBottomNavConfig.KEY_RSS)
            ) {
                MainBottomNavConfig.KEY_DISCOVERY
            } else {
                item.key
            }
            if (!addedKeys.add(itemKey)) return@forEachIndexed
            val spec = MainBottomNavConfig.spec(itemKey) ?: return@forEachIndexed
            menu.add(0, spec.menuId, index, spec.titleRes).setIcon(spec.iconRes)
        }
        if (mergedDiscovery) {
            val item = menu.findItem(R.id.menu_discovery) ?: return
            if (resolveDiscoveryNavTarget() == idRss) {
                item.setIcon(R.drawable.ic_bottom_rss_feed)
                item.setTitle(R.string.rss)
            } else {
                item.setIcon(R.drawable.ic_bottom_explore)
                item.setTitle(R.string.discovery)
            }
        }
    }

    private fun applyMergedDiscoveryIcon() {
        binding.run {
        if (!isDiscoveryRssMerged()) return@run
        val key = if (resolveDiscoveryNavTarget() == idRss) "rss" else "discovery"
        NavigationBarIconConfig.currentMenuDrawable(this@MainActivity, key)?.let { icon ->
            bottomNavigationView.menu.findItem(R.id.menu_discovery)?.icon = icon
        }
        }
    }

    fun selectAdjacentMainPage(direction: Int): Boolean {
        val target = (binding.viewPagerMain.currentItem + direction)
            .coerceIn(0, bottomMenuCount - 1)
        if (target == binding.viewPagerMain.currentItem) return false
        binding.viewPagerMain.setCurrentItem(target, true)
        return true
    }

    private fun resolveHomePagePosition(): Int {
        val visiblePositions = realPositions.take(bottomMenuCount)
        val fallback = bookshelfPosition()
        val target = when (AppConfig.defaultHomePage) {
            "homepage" -> visiblePositions.indexOf(idHomepage).takeIf { it >= 0 }
            "explore" -> visiblePositions.indexOf(idExplore).takeIf { it >= 0 }
                ?: visiblePositions.indexOf(resolveDiscoveryNavTarget()).takeIf { it >= 0 }
            "rss" -> visiblePositions.indexOf(idRss).takeIf { it >= 0 }
                ?: visiblePositions.indexOf(resolveDiscoveryNavTarget()).takeIf { it >= 0 }
            "my" -> visiblePositions.indexOf(idMy).takeIf { it >= 0 }
            else -> fallback
        }
        return target ?: fallback
    }

    private fun getFragmentId(position: Int): Int {
        val id = realPositions[position]
        if (id == idBookshelf) {
            return if (AppConfig.bookGroupStyle == 1) idBookshelf2 else idBookshelf1
        }
        return id
    }

    private inner class PageChangeCallback : ViewPager2.OnPageChangeCallback() {

        override fun onPageSelected(position: Int) {
            val markKey = "tab_switch_$position"
            UiPerfMetrics.markStart(markKey)
            pagePosition = position
            binding.bottomNavigationView.menu.findItem(getBottomNavigationItemId(position))?.isChecked = true
            updateSideNavigationItems()
            updateBottomNavigationIndicator(animate = true)
            binding.viewPagerMain.doOnPreDraw {
                UiPerfMetrics.markEnd(markKey, UiPerfMetrics.METRIC_MAIN_TAB_SWITCH, "pos=$position")
            }
            liquidGlassSampleDirty = true
            scheduleLiquidGlassSampleRefresh()
        }

        override fun onPageScrollStateChanged(state: Int) {
            if (state != ViewPager2.SCROLL_STATE_IDLE) {
                pageScrollDragged = true
                liquidGlassSampleDirty = true
            } else if (pageScrollDragged || liquidGlassSampleDirty) {
                pageScrollDragged = false
                scheduleLiquidGlassSampleRefresh()
            }
        }

    }

    private inner class TabFragmentPageAdapter(activity: FragmentActivity) :
        FragmentStateAdapter(activity) {

        private var visibleFragmentIds: List<Int> = emptyList()

        fun currentFragmentIdAt(position: Int): Int? = visibleFragmentIds.getOrNull(position)

        fun updateFragmentIds(newIds: List<Int>) {
            val oldIds = visibleFragmentIds
            if (oldIds == newIds) return
            val diffResult = MainTabDiff.calculateDiff(oldIds, newIds)
            visibleFragmentIds = newIds
            diffResult.dispatchUpdatesTo(this)
        }

        override fun getItemCount(): Int = visibleFragmentIds.size

        override fun getItemId(position: Int): Long = visibleFragmentIds[position].toLong()

        override fun containsItem(itemId: Long): Boolean =
            visibleFragmentIds.any { it.toLong() == itemId }

        override fun createFragment(position: Int): Fragment {
            val fragmentId = visibleFragmentIds[position]
            val fragment = when (fragmentId) {
                idBookshelf1 -> BookshelfFragment1()
                idBookshelf2 -> BookshelfFragment2()
                idHomepage -> HomepageFragment()
                idExplore -> ExploreFragment()
                idRss -> RssFragment()
                idReadRecord -> ReadRecordFragment()
                else -> MyFragment()
            }
            fragmentMap[fragmentId] = fragment
            return fragment
        }

    }

    override fun openImportUi(type:Int, source: String) {
        when (type) {
            0 -> showDialogFragment(
                ImportBookSourceDialog(source)
            )
            1 -> showDialogFragment(
                ImportRssSourceDialog(source)
            )
            2 -> showDialogFragment(
                ImportReplaceRuleDialog(source)
            )
        }
    }

}
