@file:Suppress("DEPRECATION")

package io.legado.app.ui.main

import io.legado.app.ui.widget.compose.LegadoComposeTheme
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.addCallback
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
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
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.lib.theme.ResolvedScopeTokens
import io.legado.app.lib.theme.ThemeTokenCompiler
import io.legado.app.lib.theme.WindowSnapshotTransitionController
import io.legado.app.help.storage.Backup
import io.legado.app.help.storage.mainBackupSyncGate
import io.legado.app.ui.widget.compose.ComposeTextInputDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.about.CrashLogsDialog
import io.legado.app.ui.association.ImportBookSourceDialog
import io.legado.app.ui.association.ImportDictRuleDialog
import io.legado.app.ui.association.ImportHttpTtsDialog
import io.legado.app.ui.association.ImportReplaceRuleDialog
import io.legado.app.ui.association.ImportRssSourceDialog
import io.legado.app.ui.association.ImportTxtTocRuleDialog
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.ui.main.bookshelf.style1.BookshelfFragment1
import io.legado.app.ui.main.bookshelf.style2.BookshelfFragment2
import io.legado.app.ui.main.ai.AiChatActivity
import io.legado.app.ui.main.explore.ExploreFragment
import io.legado.app.ui.main.explore.migrateLegacyExploreGlassFollow
import io.legado.app.ui.main.explore.resolvedExploreGlassMode
import io.legado.app.ui.main.homepage.HomepageFragment
import io.legado.app.ui.main.my.MyFragment
import io.legado.app.ui.main.readrecord.ReadRecordFragment
import io.legado.app.ui.main.rss.RssFragment
import io.legado.app.ui.widget.MainTopBarView
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.ui.widget.text.BadgeView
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
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import splitties.views.bottomPadding
import kotlin.coroutines.resume
import io.legado.app.help.update.AppUpdate
import io.legado.app.ui.about.UpdateDialog
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.utils.dpToPx
import kotlin.math.abs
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
    private val idBookshelf = MainBottomBarPolicy.ID_BOOKSHELF
    private val idBookshelf1 = 11
    private val idBookshelf2 = 12
    private val idExplore = MainBottomBarPolicy.ID_EXPLORE
    private val idRss = MainBottomBarPolicy.ID_RSS
    private val idReadRecord = MainBottomBarPolicy.ID_READ_RECORD
    private val idMy = MainBottomBarPolicy.ID_MY
    private val idHomepage = MainBottomBarPolicy.ID_HOMEPAGE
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
    private var lowMemoryTabRetention = false
    private var tabPagerReady = false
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

    private val bottomBarController: MainBottomBarController by lazy {
        MainBottomBarController(
            binding = binding,
            host = object : MainBottomBarController.Host {
                override val layoutMode: MainBottomBarPolicy.LayoutMode
                    get() = currentBottomLayoutMode()
                override val isEInk: Boolean
                    get() = AppConfig.isEInkMode
                override val exploreGlassMode: String
                    get() = resolvedExploreGlassMode()
                override val cornerRadiusPx: Float
                    get() = bottomBarCornerRadius
                override val indicatorCornerRadiusPx: Float
                    get() = bottomIndicatorCornerRadius

                override fun scheduleLiquidGlassSetup(delayMillis: Long) {
                    this@MainActivity.scheduleLiquidGlassSetup(delayMillis)
                }

                override fun onIconsSynced(includeSidebar: Boolean) {
                    if (includeSidebar) sidebarController.updateSideNavigationItems()
                    aiFloatingBall?.let { bottomBarController.syncAiFloatingBallIcon(it) }
                }
            }
        )
    }

    private val sidebarController: MainSidebarController by lazy {
        MainSidebarController(
            binding = binding,
            coroutineScope = lifecycleScope,
            host = object : MainSidebarController.Host {
                override val isSidebarMode: Boolean
                    get() = this@MainActivity.isSidebarMode()
                override val isHostAlive: Boolean
                    get() = !isFinishing && !isDestroyed
                override val selectedNavItemId: Int
                    get() = getBottomNavigationItemId(pagePosition)
                override val isDiscoveryRssMerged: Boolean
                    get() = this@MainActivity.isDiscoveryRssMerged()

                override fun onSelectBookshelfGroup(group: BookGroup) {
                    switchToBookshelfGroup(group)
                }
            }
        )
    }

    private var liquidGlassSampleDirty = true
    private var lastLiquidGlassSampleSignature: String? = null
    private var pageScrollDragged = false
    private val liquidGlassSetupRunnable = Runnable {
        if (!isFinishing && !isDestroyed && !isSidebarMode()) {
            bottomBarController.setupLiquidGlass(
                selectedItemId = getBottomNavigationItemId(pagePosition),
                pagePosition = pagePosition
            )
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
            if (isSidebarMode() && sidebarController.isOpen) {
                sidebarController.closeSideNavigation()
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
        if (lowMemoryTabRetention) {
            lowMemoryTabRetention = false
            if (tabPagerReady && binding.viewPagerMain.adapter != null) applyTabOffscreenPageLimit(false)
        }
        if (pendingLocalNetworkRequest) {
            pendingLocalNetworkRequest = false
            // 这里本身就是前台，直接申请：此时 lifecycle 未必已派发 ON_RESUME
            LocalNetworkAccess.request(this, onGranted = { })
        }
        if (clipboardImportEnabled) scheduleShibbolethImport(500L)
        val themeChanged = refreshMainThemeBackground()
        val navChanged = refreshBottomNavigationConfig()
        if (!bottomBarController.liquidGlassReady) {
            scheduleLiquidGlassSetup()
        } else if (isLiquidOrFrostedGlassActive() &&
            (themeChanged || navChanged || liquidGlassSampleDirty ||
                currentLiquidGlassSampleSignature() != lastLiquidGlassSampleSignature)
        ) {
            scheduleLiquidGlassSampleRefresh()
        }
        if (isSidebarMode()) {
            sidebarController.updateSideGoalHeader()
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
            sidebarController.closeSideNavigation()
        }
        return false
    }

    private fun selectFragmentId(fragmentId: Int, smoothScroll: Boolean) {
        realPositions.take(bottomMenuCount).indexOf(fragmentId)
            .takeIf { it >= 0 }
            ?.let { binding.viewPagerMain.setCurrentItem(it, smoothScroll) }
    }

    private fun bookshelfPosition(): Int =
        MainTabRetentionPolicy.resolveBookshelfPosition(realPositions, bottomMenuCount, idBookshelf)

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
        applyTabOffscreenPageLimit(lowMemoryTabRetention)
        viewPagerMain.adapter = adapter
        tabPagerReady = true
        viewPagerMain.setCurrentItem(initialPage, false)
        viewPagerMain.registerOnPageChangeCallback(pageChangeCallback)
        bottomNavigationView.setOnNavigationItemSelectedListener(this@MainActivity)
        bottomNavigationView.setOnNavigationItemReselectedListener(this@MainActivity)
        bindSideNavigationButtons()
        sidebarController.setupSideNavigationGlass()
        bottomNavigationView.menu.findItem(getBottomNavigationItemId(initialPage))?.isChecked = true
        bottomBarController.applyBottomNavigationIcons()
        searchButton.setOnClickListener {
            startActivity(Intent(this@MainActivity, SearchActivity::class.java))
        }
        sideSearchButton.setOnClickListener {
            sidebarController.closeSideNavigation()
            startActivity(Intent(this@MainActivity, SearchActivity::class.java))
        }
        sideSearchButton.setOnLongClickListener {
            sidebarController.closeSideNavigation()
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
            bottomBarController.liquidGlassReady = true
            scheduleLiquidGlassSetup()
        }
        bottomNavigationView.doOnLayout {
            bottomBarController.updateBottomNavigationIndicator(
                selectedItemId = getBottomNavigationItemId(pagePosition),
                pagePosition = pagePosition,
                animate = false
            )
        }
        sideNavigationPanel.doOnLayout {
            sidebarController.placeSideNavigation(animate = false)
        }
        appDb.bookGroupDao.show.observe(this@MainActivity) {
            sidebarController.bookGroups = it
            sidebarController.renderSideBookshelfGroups()
        }
        bottomControls.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            val height = windowInsets.navigationBarHeight
            bottomNavigationInset = height
            view.bottomPadding = if (isStandardBottomMode()) 0 else floatingBottomControlsBottomPadding()
            bottomBarController.applyBottomNavigationShape(
                standardMode = isStandardBottomMode(),
                searchHidden = isFloatingSearchHidden(),
                bottomNavigationInset = bottomNavigationInset
            )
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
        sidebarController.updateSideNavigationItems()
        if (isSidebarMode() && sidebarController.isOpen) {
            sidebarController.closeSideNavigation()
        }
    }

    private fun openPageAt(fragmentId: Int) = binding.run {
        val position = MainBottomBarPolicy.positionForFragmentId(fragmentId, realPositions, bottomMenuCount)
        // 目标 Tab 被底部导航隐藏时不强行跳转
        if (position < 0) return@run
        pagePosition = position
        viewPagerMain.setCurrentItem(position, false)
        bottomNavigationView.menu.findItem(getBottomNavigationItemId(position))?.isChecked = true
        sidebarController.updateSideNavigationItems()
        if (isSidebarMode() && sidebarController.isOpen) {
            sidebarController.closeSideNavigation()
        }
    }

    private fun resolvedBottomBarEffectMode(): String {
        val bottomScope = currentBottomScopeTokens()
        return MainBottomBarPolicy.resolveEffectMode(
            isCustomOverride = bottomScope.isCustomOverride,
            materialMode = bottomScope.materialMode,
            exploreGlassMode = resolvedExploreGlassMode()
        )
    }

    private fun isLiquidOrFrostedGlassActive(): Boolean {
        return MainBottomBarPolicy.isLiquidOrFrostedGlassActive(
            isEInkMode = AppConfig.isEInkMode,
            layoutMode = currentBottomLayoutMode(),
            effectMode = resolvedBottomBarEffectMode()
        )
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
        bottomBarController.resetLiquidGlassReady()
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

    private fun refreshMainThemeBackground(force: Boolean = false, scheduleWarmup: Boolean = true): Boolean {
        val signature = MainThemeBackgroundState.signature(this)
        if (!force && signature == mainBackgroundSignature) {
            scheduleMainThemeBackgroundFileCheck(lifecycleScope, signature) {
                refreshMainThemeBackground(force = true, scheduleWarmup = scheduleWarmup)
            }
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
            bottomBarController.applyBottomNavigationIcons()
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
                    bottomBarController.updateBottomNavigationIndicator(
                        selectedItemId = getBottomNavigationItemId(pagePosition),
                        pagePosition = pagePosition,
                        animate = false
                    )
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
                    MainBottomBarPolicy.resolveEffectMode(
                        isCustomOverride = bottomScope.isCustomOverride,
                        materialMode = bottomScope.materialMode,
                        exploreGlassMode = resolvedExploreGlassMode()
                    )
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

    private fun currentBottomLayoutMode(): MainBottomBarPolicy.LayoutMode {
        return MainBottomBarPolicy.fromConfigValue(AppConfig.bottomBarLayoutMode)
    }

    private fun isSidebarMode(): Boolean {
        return currentBottomLayoutMode() == MainBottomBarPolicy.LayoutMode.SIDEBAR
    }

    private fun isStandardBottomMode(): Boolean {
        return currentBottomLayoutMode() == MainBottomBarPolicy.LayoutMode.STANDARD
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
                val handled = if (sidebarController.isOpen) {
                    if (isSidebarCloseGesture(dx)) {
                        sidebarController.closeSideNavigation()
                        true
                    } else {
                        false
                    }
                } else if (dx != 0f) {
                    sidebarController.openSideNavigation(if (dx < 0f) "end" else "start")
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
        val gravity = sidebarController.lockedGravity ?: sidebarController.gravity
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
        bottomBarController.applyBottomNavigationShape(
            standardMode = standardMode,
            searchHidden = isFloatingSearchHidden(),
            bottomNavigationInset = bottomNavigationInset
        )
        updateAiFloatingBall()
        if (sidebarMode) {
            if (!sidebarController.isOpen) {
                sidebarController.gravity = AppConfig.bottomBarSidebarGravity
                sidebarController.lockedGravity = null
            }
            bottomBarController.cancelIndicatorAnimation()
            bottomNavigationIndicatorContainer.isVisible = false
            sideNavigationScrim.background = sidebarController.createSideNavigationScrimDrawable()
            sideNavigationPanel.background = sidebarController.createSideNavigationPanelDrawable()
            sideNavigationHeader.background = sidebarController.createSideNavigationHeaderDrawable()
            sideSearchRow.background = sidebarController.createSideNavigationSearchDrawable()
            sideNavAiRow.background = sidebarController.createSideNavigationRowDrawable(false)
            sidebarController.applySideNavigationBackground()
            sidebarController.updateSideGoalHeader()
            sidebarController.updateSideNavigationItems()
            if (sidebarController.isOpen) {
                sidebarController.refreshSideNavigationGlass()
            } else {
                sidebarController.deactivateSideNavigationGlass()
            }
            sidebarController.placeSideNavigation(animate = false)
        } else {
            sidebarController.isOpen = false
            sidebarController.lockedGravity = null
            sideNavigationPanel.animate().cancel()
            sideNavigationScrim.animate().cancel()
            sideNavigationScrim.visibility = View.GONE
            sideNavigationPanel.visibility = View.GONE
            sidebarController.deactivateSideNavigationGlass()
            bottomNavigationView.menu.findItem(getBottomNavigationItemId(pagePosition))?.isChecked = true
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
        bottomBarController.syncAiFloatingBallIcon(ball)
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
            background = bottomBarController.createSolidBottomShellDrawable(bottomBarCornerRadius, oval = true)
            layoutParams = ConstraintLayout.LayoutParams(size, size)
            addView(ImageView(this@MainActivity).apply {
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            })
            bottomBarController.syncAiFloatingBallIcon(this)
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
                .setInterpolator(bottomBarController.bottomGlassPulseInterpolator)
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
            sidebarController.closeSideNavigation()
        }
        sideSearchRow.setOnClickListener {
            sidebarController.closeSideNavigation()
            startActivity(Intent(this@MainActivity, SearchActivity::class.java))
        }
        sideNavAiRow.setOnClickListener {
            sidebarController.closeSideNavigation()
            startActivity(Intent(this@MainActivity, AiChatActivity::class.java))
        }
        sideNavAi.setOnClickListener {
            sideNavAiRow.performClick()
        }
        sidebarController.sideNavigationRowMap().forEach { (itemId, row) ->
            row.setOnClickListener {
                if (itemId == R.id.menu_bookshelf) {
                    sidebarController.bookshelfGroupsExpanded = !sidebarController.bookshelfGroupsExpanded
                    sidebarController.renderSideBookshelfGroups()
                    return@setOnClickListener
                }
                val menuItem = bottomNavigationView.menu.findItem(itemId) ?: return@setOnClickListener
                if (menuItem.itemId == getBottomNavigationItemId(pagePosition)) {
                    onNavigationItemReselected(menuItem)
                    sidebarController.closeSideNavigation()
                } else {
                    handleNavigationItemSelected(menuItem, closeSidebar = true)
                }
            }
        }
        sidebarController.sideNavigationButtonMap().forEach { (itemId, button) ->
            button.setOnClickListener {
                sidebarController.sideNavigationRowMap()[itemId]?.performClick()
            }
        }
    }

    private fun switchToBookshelfGroup(group: BookGroup) {
        val index = sidebarController.bookGroups.indexOfFirst { it.groupId == group.groupId }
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

    private fun refreshAppearanceKit() = binding.root.run {
        removeCallbacks(appearanceRefreshRunnable)
        post(appearanceRefreshRunnable)
    }

    private fun refreshAppearanceKitNow() = binding.run {
        bottomNavigationConfigSignature = ""
        NavigationBarIconConfig.applyCurrentBottomConfig(AppConfig.isNightTheme)
        bottomNavigationView.menu.clear()
        bottomNavigationView.inflateMenu(R.menu.main_bnv)
        bottomBarController.applyBottomNavigationIcons()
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
            bottomBarController.updateBottomNavigationIndicator(
                selectedItemId = getBottomNavigationItemId(pagePosition),
                pagePosition = pagePosition,
                animate = false
            )
        }
    }

    private fun getBottomNavigationItemId(position: Int): Int {
        return MainBottomBarPolicy.menuIdForPosition(
            position = position,
            realPositions = realPositions,
            rssMerged = isDiscoveryRssMerged()
        )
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
        val itemView = bottomBarController.findBottomNavigationItemView(menuView, R.id.menu_discovery, pagePosition)
            ?: return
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
        if (!AppConfig.autoCheckNewBackup || !mainBackupSyncGate.tryAcquire()) return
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
        bottomBarController.cancelIndicatorAnimation()
        sidebarController.onDestroy()
        super.onDestroy()
        if (isFinishing) {
            Coroutine.async(Coroutine.defaultScope) { BookHelp.clearInvalidCache() }
            Backup.autoBack(this)
        }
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
            applyTabOffscreenPageLimit(lowMemoryTabRetention)
            if (binding.viewPagerMain.currentItem != pagePosition) {
                binding.viewPagerMain.setCurrentItem(pagePosition, false)
            }
            binding.bottomNavigationView.menu.findItem(getBottomNavigationItemId(pagePosition))?.isChecked = true
        }
        bottomBarController.applyBottomNavigationIcons()
        applyMergedDiscoveryIcon()
        binding.bottomNavigationView.post {
            bindMergedDiscoveryLongClick()
            sidebarController.updateSideNavigationItems()
            bottomBarController.updateBottomNavigationIndicator(
                selectedItemId = getBottomNavigationItemId(pagePosition),
                pagePosition = pagePosition,
                animate = false
            )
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

    private fun applyTabOffscreenPageLimit(lowMemory: Boolean) {
        val target = MainTabRetentionPolicy.resolveOffscreenLimit(bottomMenuCount, lowMemory)
        if (binding.viewPagerMain.offscreenPageLimit != target) binding.viewPagerMain.offscreenPageLimit = target
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!isDestroyed && MainTabRetentionPolicy.isLowMemoryTrimLevel(level)) {
            lowMemoryTabRetention = true
            if (tabPagerReady && binding.viewPagerMain.adapter != null) applyTabOffscreenPageLimit(true)
        }
    }

    private fun resolveHomePagePosition(): Int = MainTabRetentionPolicy.resolveHomePagePosition(
        AppConfig.defaultHomePage, realPositions.take(bottomMenuCount), bookshelfPosition(),
        resolveDiscoveryNavTarget(), idHomepage, idExplore, idRss, idMy
    )

    private fun getFragmentId(position: Int): Int = MainTabRetentionPolicy.resolveTabFragmentId(
        realPositions[position], AppConfig.bookGroupStyle, idBookshelf, idBookshelf1, idBookshelf2
    )

    private inner class PageChangeCallback : ViewPager2.OnPageChangeCallback() {

        override fun onPageSelected(position: Int) {
            val markKey = "tab_switch_$position"
            UiPerfMetrics.markStart(markKey)
            pagePosition = position
            binding.bottomNavigationView.menu.findItem(getBottomNavigationItemId(position))?.isChecked = true
            sidebarController.updateSideNavigationItems()
            bottomBarController.updateBottomNavigationIndicator(
                selectedItemId = getBottomNavigationItemId(position),
                pagePosition = position,
                animate = true
            )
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
