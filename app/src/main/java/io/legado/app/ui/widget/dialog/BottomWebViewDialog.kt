package io.legado.app.ui.widget.dialog

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatImageButton
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.BaseSource
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.widget.ReviewLoadingSkeletonView
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getCompatColor
import io.legado.app.help.book.ParagraphRuleJsExtensions
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.http.WebViewSslHelper
import io.legado.app.help.review.ReviewWindowPrefetcher
import io.legado.app.help.webView.PooledWebView
import io.legado.app.help.webView.WebJsExtensions
import io.legado.app.help.webView.WebJsExtensions.Companion.basicJs
import io.legado.app.help.webView.WebJsExtensions.Companion.nameBasic
import io.legado.app.help.webView.WebJsExtensions.Companion.nameCache
import io.legado.app.help.webView.WebJsExtensions.Companion.nameJava
import io.legado.app.help.webView.WebJsExtensions.Companion.nameSource
import io.legado.app.help.webView.WebViewPool
import io.legado.app.help.webView.WebViewRequestLifecycle
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.ui.association.OnLineImportActivity
import io.legado.app.utils.invisible
import io.legado.app.utils.keepScreenOn
import io.legado.app.utils.longSnackbar
import io.legado.app.utils.openUrl
import io.legado.app.utils.setLayout
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.visible
import kotlinx.coroutines.launch
import androidx.core.view.size
import io.legado.app.constant.AppConst.imagePathKey
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.imageHttpClient
import io.legado.app.help.http.readingHttpClient as okHttpClient
import io.legado.app.help.http.text
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.themeColorOrNull
import io.legado.app.help.webView.WebJsExtensions.Companion.JS_URL
import io.legado.app.help.webView.WebJsExtensions.Companion.nameUrl
import io.legado.app.help.webView.WebViewPool.BLANK_HTML
import io.legado.app.help.webView.WebViewPool.DATA_HTML
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.model.Download
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.utils.ACache
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.get
import io.legado.app.utils.writeBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.IOException
import java.lang.ref.WeakReference
import java.net.URLDecoder
import java.util.Date
import androidx.core.graphics.createBitmap
import io.legado.app.data.entities.Book
import io.legado.app.help.review.REVIEW_ERROR_BRIDGE_NAME
import io.legado.app.help.review.ReviewErrorKind
import io.legado.app.help.review.ReviewErrorPageContent
import io.legado.app.help.review.ReviewParaContentInjector
import io.legado.app.help.review.ReviewSnapshotManager
import io.legado.app.help.review.ReviewSnapshotRefreshPolicy
import io.legado.app.help.review.ReviewSnapshotStore
import io.legado.app.help.book.BookImgClick
import io.legado.app.help.review.SyntheticParaContent
import io.legado.app.help.review.classifyReviewError
import io.legado.app.help.review.reviewErrorPageHtml
import io.legado.app.help.webView.WebViewHtmlStore
import io.legado.app.utils.configureOfflineResourceLoading
import io.legado.app.utils.gone
import io.legado.app.utils.setDarkeningAllowed
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import splitties.init.appCtx

class BottomWebViewDialog() : BottomSheetDialogFragment(), WebJsExtensions.Callback {

    private class BottomWebViews(
        val root: FrameLayout,
        val nativeSheetSurface: LinearLayout,
        val reviewHeaderBar: LinearLayout,
        val reviewHeaderTitle: TextView,
        val reviewSourceBadge: TextView,
        val reviewHeaderClose: ImageButton,
        val reviewHeaderDivider: View,
        val reviewUpdateBanner: LinearLayout,
        val reviewUpdateBannerText: TextView,
        val reviewUpdateBannerAction: TextView,
        val reviewUpdateBannerDismiss: ImageButton,
        val webViewContainer: FrameLayout,
        val reviewLoadingSkeleton: ReviewLoadingSkeletonView,
        val customWebView: FrameLayout,
    )

    private companion object {
        const val PARAGRAPH_RULE_SOURCE_PREFIX = "paragraph_rule_"
        const val ARG_HTML_FILE = "htmlFile"
        const val ARG_FALLBACK_HTML_FILE = "fallbackHtmlFile"
        const val ARG_FALLBACK_SAVED_AT = "fallbackSavedAt"
        const val ARG_IS_SNAPSHOT_HTML = "isSnapshotHtml"
        const val ARG_OFFLINE_ONLY = "offlineOnly"
        const val ARG_REVIEW_RESOURCE_BOOK = "reviewResourceBook"
        const val ARG_SNAPSHOT_CHAPTER_URL = "snapshotChapterUrl"
        const val ARG_SNAPSHOT_BUTTON_SRC = "snapshotButtonSrc"
        const val ARG_SNAPSHOT_SAVED_AT = "snapshotSavedAt"

        /** 骨架屏进入慢加载态的时长：超过就不再只是灰条，补一行「仍在加载」提示。 */
        const val LOADING_SLOW_HINT_DELAY_MS = 4_000L

        /**
         * 加载看门狗：无快照兜底时，网络挂起会让页面永远等不到首帧，
         * 超过此时长直接渲染失败页（可重试）。这是**绝对上限**，
         * 只兜「资源都下完了却迟迟不出首帧」这类极少数情况。
         */
        const val LOAD_WATCHDOG_TIMEOUT_MS = 45_000L

        /**
         * 停滞判定：主文档进度连续这么久没有前进，就当这次加载已经挂了。
         *
         * 之前只有 45 秒的绝对上限，网络半死（连接建立了但服务端不回字节）时
         * 用户要对着骨架干等三刻钟才见到失败页。有了进度信号就能区分
         * 「慢但在动」和「完全不动」：前者继续等，后者 12 秒就给重试入口。
         */
        const val LOAD_STALL_TIMEOUT_MS = 12_000L

        /** 主文档预加载 JS 拦截的超时上限：阻塞 WebView 网络线程，不能无限等 */
        const val PRELOAD_INTERCEPT_TIMEOUT_MS = 15_000L
    }

    /**
     * “网络优先”模式的兜底快照：网络加载失败/超时时切换为本地快照。
     */
    private var fallbackHtml: String? = null
    private var htmlFileReference: String? = null
    private var fallbackHtmlFileReference: String? = null

    /**
     * 快照 HTML 内存直传（快照点击链路用）：首次渲染不走临时文件。
     * 进程重建后为 null，此时按快照身份从本地重新读取。
     */
    private var htmlDirect: String? = null

    /** 快照身份（进程重建用）：与 [reviewResourceBook] 一起定位本地快照文件 */
    private var snapshotChapterUrl: String? = null
    private var snapshotButtonSrc: String? = null

    /** 快照抓取时间（savedAt）：徽章显示「快照 · N 前」用，0 = 未知只显示「快照」 */
    private var snapshotSavedAt = 0L
    private var pausesReviewPrefetch = false

    /** 兜底快照的抓取时间：网络失败切快照时快照身份可能缺失，单独随 fallbackHtml 传入 */
    private var fallbackSnapshotSavedAt = 0L
    private var fallbackApplied = false
    private var fallbackTimeoutRunnable: Runnable? = null

    /**
     * 快照 → 在线覆盖前的阅读位置。
     *
     * 覆盖动作是整页 loadDataWithBaseURL：不还原位置的话，用户正翻到一半的评论会被
     * 瞬间弹回顶部，看起来就是「页面自己刷新了」。>=0 表示新页就绪后要回到该位置。
     */
    private var pendingRestoreScrollY = -1

    /** 兜底快照提示只弹一次：超时与 onReceivedError 可能先后触发同一件事 */
    private var fallbackNoticeShown = false

    /**
     * 当前 WebView 显示的是「首屏加载失败页」（见 [showInitialLoadError]）。
     *
     * 失败页也是 loadDataWithBaseURL 进来的普通页面，会照常走 onPageFinished →
     * [handlePageReady]。这里必须显式区分身份，否则会在失败页上注入段落回填、
     * 离线接管、快照补充 section 等一堆对失败页毫无意义甚至有害的脚本。
     */
    @Volatile
    private var displayingErrorPage = false

    /**
     * 主框架资源不可用的错误描述，等 onPageFinished 再渲染失败页。
     *
     * 为什么不在 onReceivedError 里立刻渲染：错误回调之后 WebView 还会把
     * 自己的默认错误页推进来，直接渲染会被盖掉；而且部分可恢复错误
     * （如 ERR_ABORTED）之后页面仍可能正常绘制，见 onPageCommitVisible 的清空逻辑。
     */
    private var pendingMainFrameError: String? = null

    /**
     * 当前失败页展示的技术细节（与页面里 <pre> 的内容一致）。
     * 「复制详情」按钮通过 JS 桥回到原生时从这里取文本——JS 侧不传参，
     * 避免把异常字符串再从 WebView 里绕一圈回来。
     */
    private var errorPageDetail: String? = null

    /** 骨架屏兜底：迟迟无首帧时进入慢加载态（灰条 + 「仍在加载」小字）。 */
    private val loadingSlowHintRunnable = Runnable {
        currentBinding?.reviewLoadingSkeleton?.enterSlowMode(
            getString(R.string.review_loading_slow)
        )
    }

    /** 本次首屏加载的起始时刻（uptimeMillis），绝对上限按它算 */
    private var loadStartedAt = 0L

    /** 最近一次主文档进度前进的时刻，停滞判定按它算 */
    private var lastProgressAt = 0L

    /** 主文档进度（0–100），由 WebChromeClient 回传；100 表示资源已下完 */
    private var loadProgress = 0

    /**
     * 加载看门狗：无快照兜底且首帧一直没来时，与其让用户对着空白/骨架
     * 无限等，不如给出失败页和重试入口。取消时机 = 任何一次页面就绪
     * （handlePageReady，预渲染接管路径也会走到）或内容已画出首帧。
     *
     * 每次触发先看是否「原地卡住」（进度 [LOAD_STALL_TIMEOUT_MS] 没动），
     * 卡住就直接失败；进度还在推进则续期，直到绝对上限 [LOAD_WATCHDOG_TIMEOUT_MS]。
     */
    private val loadWatchdogRunnable = object : Runnable {
        override fun run() {
            val lease = requestLifecycle ?: return
            if (displayingSnapshotHtml || displayingErrorPage) return
            if (!ownsLease(lease)) return
            val now = SystemClock.uptimeMillis()
            val elapsed = now - loadStartedAt
            // 进度到 100% 之后停住不再算「卡住」：主文档已经下完，剩下的首帧渲染
            // 与 AJAX 评论没有可靠进度信号，宁可等绝对上限也不误杀慢页面
            val stalled = loadProgress < 100 && now - lastProgressAt >= LOAD_STALL_TIMEOUT_MS
            when {
                stalled -> showInitialLoadError(
                    NoStackTraceException(
                        "review page stalled at ${loadProgress}% for ${now - lastProgressAt}ms"
                    ),
                    "about:blank",
                    lease
                )

                elapsed >= LOAD_WATCHDOG_TIMEOUT_MS -> showInitialLoadError(
                    NoStackTraceException("review page not ready in ${LOAD_WATCHDOG_TIMEOUT_MS}ms"),
                    "about:blank",
                    lease
                )

                // 还在动：按半个停滞窗口续期，兼顾判定及时性与主线程唤醒频率
                else -> mHandler.postDelayed(this, LOAD_STALL_TIMEOUT_MS / 2)
            }
        }
    }

    /**
     * 离线模式（仅使用快照/快照兜底已启用）：离线纯文降级渲染，
     * 仅允许 data: 内联内容，拦截外部 http/https 资源。
     */
    private var offlineMode = false
    private var webJsBridgeToken: String = WebJsExtensions.newBridgeToken()

    /** 评论快照所属书籍身份，用于恢复快照归属与离线降级渲染。 */
    private var reviewResourceBook: Book? = null

    /**
     * 当前 WebView 显示的是否为评论快照内容。
     *
     * 身份定义（越权禁令）：
     * - 快照内容 = 唯一来源 [io.legado.app.help.review.ReviewSnapshotStore]，
     *   抓取端已剥离 script、冻结 DOM，离线纯文降级渲染（仅允许 data: 内联内容，拦截外部 http/https 资源），身份为离线；
     *   仅它允许离线接管（资源拦截、章评/书评补充注入、楼中楼收展）。
     * - 在线内容 = showBrowser/网络带回的活页 HTML（脚本存活、评论靠 AJAX），
     *   身份为在线；禁止一切离线接管。
     * 该标记只能由构造时的内容来源决定（[isSnapshotHtml]），以及快照兜底/
     * 在线覆盖两处明确的状态切换修改；禁止再用“html 是否非空”推断身份。
     */
    @Volatile
    private var displayingSnapshotHtml = false

    /** 合成段评入口（无泡段落）的目标段落：页面加载完成后注入段落原文回填脚本 */
    private var syntheticParaContent: SyntheticParaContent? = null

    /** 当前正在 WebView 中展示的 HTML 原文，供 SNAPSHOT_FIRST 内容指纹对比使用 */
    @Volatile
    private var displayedDocumentHtml: String? = null

    /** 检测到有新评论待用户/平滑应用的新版 (url, html) */
    private var pendingNetworkRefresh: Pair<String, String>? = null

    private val mHandler = android.os.Handler(android.os.Looper.getMainLooper())

    constructor(
        sourceKey: String,
        bookType: Int,
        url: String,
        html: String? = null,
        preloadJs: String? = null,
        config: String? = null,
        webViewSession: CommentWebViewSession? = null,
        onDismiss: (() -> Unit)? = null,
        fallbackHtml: String? = null,
        fallbackSavedAt: Long = 0L,
        offlineOnly: Boolean = false,
        reviewResourceBook: Book? = null,
        syntheticParaContent: SyntheticParaContent? = null,
        isSnapshotHtml: Boolean = false,
        htmlFileReference: String? = null,
        htmlDirect: String? = null,
        snapshotChapterUrl: String? = null,
        snapshotButtonSrc: String? = null,
        snapshotSavedAt: Long = 0L,
    ) : this() {
        this.webViewSession = webViewSession
        this.onDismissAction = onDismiss
        this.fallbackHtml = fallbackHtml
        this.fallbackSnapshotSavedAt = fallbackSavedAt
        // 调用方（快照点击链路，已在 IO 协程）可预先写盘传入引用，
        // 避免主线程构造对话框时同步写大 HTML；未传则按原逻辑在此写盘。
        this.htmlFileReference = htmlFileReference ?: html?.let(WebViewHtmlStore::write)
        fallbackHtmlFileReference = fallbackHtml?.let(WebViewHtmlStore::write)
        // 快照 HTML 内存直传：不过 Bundle、不写临时文件，主线程构造即可渲染。
        // 进程重建时 htmlDirect 丢失，靠 snapshotChapterUrl/snapshotButtonSrc
        // + reviewResourceBook 从 arguments 恢复身份后重新读本地快照。
        this.htmlDirect = htmlDirect
        this.snapshotChapterUrl = snapshotChapterUrl
        this.snapshotButtonSrc = snapshotButtonSrc
        this.snapshotSavedAt = snapshotSavedAt
        offlineMode = offlineOnly
        this.reviewResourceBook = reviewResourceBook
        this.syntheticParaContent = syntheticParaContent
        arguments = Bundle().apply {
            putString("sourceKey", sourceKey)
            putInt("bookType", bookType)
            putString("url", url)
            // Large HTML (especially snapshots with inline images) must not enter
            // Fragment arguments: Android serializes arguments into the state Bundle.
            putString(ARG_HTML_FILE, htmlFileReference)
            putString(ARG_FALLBACK_HTML_FILE, fallbackHtmlFileReference)
            putLong(ARG_FALLBACK_SAVED_AT, fallbackSnapshotSavedAt)
            putString("preloadJs", preloadJs)
            putString("config", config)
            putBoolean("useCommentWebViewSession", webViewSession != null)
            putBoolean(ARG_IS_SNAPSHOT_HTML, isSnapshotHtml)
            putBoolean(ARG_OFFLINE_ONLY, offlineOnly)
            putParcelable(ARG_REVIEW_RESOURCE_BOOK, reviewResourceBook)
            // 快照身份：进程重建时按主键重读本地快照（替代把大 HTML 塞进 Bundle）
            putString(ARG_SNAPSHOT_CHAPTER_URL, snapshotChapterUrl)
            putString(ARG_SNAPSHOT_BUTTON_SRC, snapshotButtonSrc)
            putLong(ARG_SNAPSHOT_SAVED_AT, snapshotSavedAt)
            syntheticParaContent?.putTo(this)
        }
    }

    private var currentBinding: BottomWebViews? = null
    private val binding: BottomWebViews
        get() = checkNotNull(currentBinding) { "Comment dialog view is not available" }
    private var cachedBottomSheet: View? = null
    private var cachedBehavior: BottomSheetBehavior<View>? = null
    private val bottomSheet: View?
        get() = cachedBottomSheet ?: dialog
            ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.also { cachedBottomSheet = it }
    private val behavior: BottomSheetBehavior<View>?
        get() = cachedBehavior ?: bottomSheet
            ?.let { sheet -> BottomSheetBehavior.from(sheet) }
            ?.also { cachedBehavior = it }
    private val displayMetrics by lazy { resources.displayMetrics }
    private var pendingImageSave: Pair<WebViewRequestLifecycle, WebViewRequestLifecycle.Page>? = null
    private val selectImageDir = registerForActivityResult(HandleFileContract()) {
        val pending = pendingImageSave ?: return@registerForActivityResult
        pendingImageSave = null
        if (!ownsPage(pending.first, pending.second)) return@registerForActivityResult
        it.uri?.let { uri ->
            ACache.get().put(imagePathKey, uri.toString())
            saveImage(it.value, uri)
        }
    }
    private lateinit var pooledWebView: PooledWebView
    private lateinit var currentWebView: WebView
    @Volatile
    private var requestLifecycle: WebViewRequestLifecycle? = null
    private var ownsPooledWebView = false
    private var webViewSession: CommentWebViewSession? = null
    private var onDismissAction: (() -> Unit)? = null
    private var dismissActionNotified = false
    private var source: BaseSource? = null
    private var preloadJs: String? = null
    private var isFullScreen = false
    private var customWebViewCallback: WebChromeClient.CustomViewCallback? = null
    private var originOrientation: Int? = null
    private var needClearHistory = true
    private var pendingConfig: Config? = null
    private var pendingConfigFirst = false

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (webViewSession == null && arguments?.getBoolean("useCommentWebViewSession") == true) {
            webViewSession = CommentWebViewSession.shared
        }
    }

    private fun ownsLease(lease: WebViewRequestLifecycle): Boolean =
        requestLifecycle === lease && lease.isActive && ownsPooledWebView &&
            pooledWebView.isInUse && !pooledWebView.isDestroyed

    private fun ownsPage(lease: WebViewRequestLifecycle, page: WebViewRequestLifecycle.Page): Boolean =
        ownsLease(lease) && page.isCurrent

    private fun closeViewRequests() {
        requestLifecycle?.close()
        requestLifecycle = null
    }

    @Suppress("DEPRECATION")
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.window?.let { window ->
            window.decorView.systemUiVisibility = activity?.window?.decorView?.systemUiVisibility ?: 0
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        }
        return dialog
    }

    override fun onStart() {
        super.onStart()
        if (!pausesReviewPrefetch) {
            pausesReviewPrefetch = true
            ReviewWindowPrefetcher.setWindowPrefetchPaused(true)
        }
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (arguments?.getString("config").isNullOrBlank() && isSnapshotLaunch(arguments)) {
            expandSnapshotSheet(force = true)
        }
        val lease = requestLifecycle ?: return
        // Dispatch like View.post, but cancel the work with this view's lease.
        lease.scope.launch(Dispatchers.Main) {
            if (ownsLease(lease)) applyPendingConfig()
        }
    }

    override fun onStop() {
        releaseReviewPrefetchPause()
        super.onStop()
    }

    override fun show(manager: FragmentManager, tag: String?) {
        kotlin.runCatching {
            manager.beginTransaction().remove(this).commit()
            super.show(manager, tag)
        }.onFailure {
            AppLog.put("显示对话框失败 tag:$tag", it)
            notifyDismissAction()
        }
    }

    private fun submitConfig(config: Config, first: Boolean = false) {
        pendingConfig = config
        pendingConfigFirst = pendingConfigFirst || first
        applyPendingConfig()
    }

    private fun applyPendingConfig() {
        val config = pendingConfig ?: return
        if (bottomSheet == null) return
        setConfig(config, pendingConfigFirst)
        pendingConfigFirst = false
    }

    private fun setConfig(config: Config, first: Boolean = false) {
        val lease = requestLifecycle?.takeIf(::ownsLease) ?: return
        if (!isAdded || context == null) {
            return
        }
        behavior?.let { behavior ->
            config.state?.let { behavior.state = it }
            config.peekHeight?.let { behavior.peekHeight = it }
            config.isHideable?.let { behavior.isHideable = it }
            config.skipCollapsed?.let { behavior.skipCollapsed = it }
            config.setHalfExpandedRatio?.let { behavior.setHalfExpandedRatio(it) }
            config.setExpandedOffset?.let { behavior.setExpandedOffset(it) }
            config.setFitToContents?.let { behavior.setFitToContents(it) }
            config.isDraggable?.let { behavior.isDraggable = it }
            config.isDraggableOnNestedScroll?.let { behavior.isDraggableOnNestedScroll = it }
            config.significantVelocityThreshold?.let { behavior.significantVelocityThreshold = it }
            config.hideFriction?.let { behavior.hideFriction = it }
            config.maxWidth?.let { behavior.maxWidth = it }
            config.maxHeight?.let { behavior.maxHeight = it }
            config.isGestureInsetBottomIgnored?.let { behavior.isGestureInsetBottomIgnored = it }
            config.setUpdateImportantForAccessibilityOnSiblings?.let {
                behavior.setUpdateImportantForAccessibilityOnSiblings(it)
            }
        }

        config.expandedCornersRadius?.let {
            val radius = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, it, displayMetrics
            )
            applySheetCorners(radius)
        }

        dialog?.let { dialog ->
            config.backgroundDimAmount?.let { amount ->
                dialog.window?.setDimAmount(amount)
            }
            config.shouldDimBackground?.let { shouldDim ->
                if (!shouldDim) {
                    dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                }
            }
            config.dismissOnTouchOutside?.let { touchOutside ->
                isCancelable = touchOutside
            }
            config.hardwareAccelerated?.let { hwAccel ->
                if (hwAccel) {
                    dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
                }
            }
        }

        currentWebView.let { webView ->
            config.webViewInitialScale?.let { scale ->
                webView.settings.apply {
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    textZoom = scale
                }
            }
            config.webViewCacheMode?.let { cacheMode ->
                webView.settings.cacheMode = cacheMode
            }
            config.isNestedScrollingEnabled?.let { enabled ->
                webView.isNestedScrollingEnabled = enabled
            }
        }

        bottomSheet?.let { sheet ->
            val params = sheet.layoutParams
            var hasChanged = false
            config.widthPercentage?.let { percentage ->
                if (percentage in 0.0..1.0) {
                    val width = (displayMetrics.widthPixels * percentage).toInt()
                    params.width = width
                    hasChanged = true
                }
            }

            val dialogHeight = config.dialogHeight ?: if (first) -1 else null
            dialogHeight?.let { height ->
                params.height = height
                hasChanged = true
            }
            config.heightPercentage?.let { percentage ->
                if (percentage in 0.0..1.0) {
                    val height = (displayMetrics.heightPixels * percentage).toInt()
                    params.height = height
                    // 同时更新peekHeight和最大高度
                    if (config.peekHeight == null) {
                        behavior?.peekHeight = height
                    }
                    if (config.maxHeight == null) {
                        behavior?.maxHeight = height
                    }
                    hasChanged = true
                }
            }
            if (hasChanged) {
                sheet.layoutParams = params
            }
        }

        config.responsiveBreakpoint?.let { breakpoint ->
            val screenWidth = displayMetrics.widthPixels
            if (screenWidth < breakpoint) {
                // 移动端布局（小屏幕）设置
                behavior?.peekHeight = config.peekHeight ?: 300
                config.widthPercentage?.let { percentage ->
                    if (percentage > 0.8f) {
                        // 小屏幕上最大宽度限制
                        val maxWidth = (screenWidth * 0.9).toInt()
                        behavior?.maxWidth = maxWidth
                    }
                }
            } else {
                // 平板/大屏幕布局设置
                behavior?.peekHeight = config.peekHeight ?: 400
                config.widthPercentage?.let { percentage ->
                    if (percentage < 0.6f) {
                        // 大屏幕上居中显示
                        bottomSheet?.layoutParams?.width =
                            (screenWidth * percentage).toInt()
                        (bottomSheet?.layoutParams as? FrameLayout.LayoutParams)?.gravity =
                            Gravity.CENTER_HORIZONTAL
                    }
                }
            }
        }

        val scrollNoDraggable = config.scrollNoDraggable ?: if (first) true else null
        scrollNoDraggable?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (it) {
                    currentWebView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
                        if (ownsLease(lease)) behavior?.isDraggable = scrollY == 0
                    }
                } else {
                    currentWebView.setOnScrollChangeListener(null)
                }
            }
        }

        val longClickSaveImg = config.longClickSaveImg ?: if (first) true else null
        longClickSaveImg?.let {
            if (it) {
                setLongClickSaveImg()
            } else {
                currentWebView.setOnLongClickListener(null)
            }
        }
    }

    private fun applySheetCorners(radius: Float) {
        val hasRadius = radius > 0f
        val surfaceColor = requireContext().themeColorOrNull(PreferKey.themeCardColor)
            ?: ContextCompat.getColor(requireContext(), R.color.dialog_surface)
        bottomSheet?.let { sheet ->
            sheet.backgroundTintList = null
            sheet.background = if (hasRadius) topRoundDrawable(Color.TRANSPARENT, radius) else null
            sheet.clipToOutline = hasRadius
            setTopRoundOutline(sheet, radius)
        }
        binding.nativeSheetSurface.background = if (hasRadius) {
            topRoundDrawable(surfaceColor, radius)
        } else {
            topRoundDrawable(surfaceColor, 0f)
        }
        val headerVisible = binding.reviewHeaderBar.visibility == View.VISIBLE
        listOf(binding.nativeSheetSurface, binding.customWebView).forEach { view ->
            view.clipToPadding = false
            view.clipToOutline = hasRadius
            setTopRoundOutline(view, radius)
        }
        binding.webViewContainer.run {
            clipToPadding = false
            val clipWebContainer = hasRadius && !headerVisible
            clipToOutline = clipWebContainer
            setTopRoundOutline(this, if (clipWebContainer) radius else 0f)
        }
        currentWebView.setBackgroundColor(Color.TRANSPARENT)
        currentWebView.clipToOutline = false
        currentWebView.outlineProvider = null
        currentWebView.setLayerType(View.LAYER_TYPE_NONE, null)
        logConfigApply(radius)
    }

    private fun resetWebViewPresentationState() {
        currentWebView.run {
            setLayerType(View.LAYER_TYPE_NONE, null)
            outlineProvider = null
            clipToOutline = false
            setBackgroundColor(Color.TRANSPARENT)
        }
    }

    private fun topRoundDrawable(color: Int, radius: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadii = floatArrayOf(
                radius, radius,
                radius, radius,
                0f, 0f,
                0f, 0f
            )
        }
    }

    private fun setTopRoundOutline(view: View, radius: Float) {
        if (radius <= 0f) {
            view.outlineProvider = null
            return
        }
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height + radius.toInt(), radius)
            }
        }
    }

    private fun logConfigApply(radius: Float) {
        AppLog.putDebug(
            "BottomWebViewDialog configApply " +
                "radius=$radius " +
                "sdk=${Build.VERSION.SDK_INT} " +
                "manufacturer=${Build.MANUFACTURER} " +
                "brand=${Build.BRAND} " +
                "sheetAttached=${bottomSheet != null} " +
                "webAttached=${currentWebView.parent != null} " +
                "webLayer=${currentWebView.layerType}"
        )
    }

    private fun setLongClickSaveImg() {
        val lease = requestLifecycle?.takeIf(::ownsLease) ?: return
        currentWebView.setOnLongClickListener {
            val page = lease.currentPage() ?: return@setOnLongClickListener false
            if (!ownsPage(lease, page)) return@setOnLongClickListener false
            val hitTestResult = currentWebView.hitTestResult
            if (hitTestResult.type == WebView.HitTestResult.IMAGE_TYPE ||
                hitTestResult.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                hitTestResult.extra?.let { webPic ->
                    val items = listOf(
                        SelectItem(getString(R.string.action_save), "save"),
                        SelectItem(getString(R.string.select_folder), "selectFolder")
                    )
                    showComposeChoiceListDialog(
                        title = getString(R.string.save_image),
                        labels = items.map { it.toString() }
                    ) { index ->
                        if (ownsPage(lease, page)) {
                            when (items[index].value) {
                                "save" -> saveImage(webPic)
                                "selectFolder" -> selectSaveFolder(null)
                            }
                        }
                    }
                    return@setOnLongClickListener true
                }
            }
            return@setOnLongClickListener false
        }
        currentWebView.setDownloadListener { url, _, contentDisposition, _, _ ->
            val page = lease.currentPage() ?: return@setDownloadListener
            if (!ownsPage(lease, page)) return@setDownloadListener
            var fileName = URLUtil.guessFileName(url, contentDisposition, null)
            fileName = URLDecoder.decode(fileName, "UTF-8")
            currentWebView.longSnackbar(fileName, getString(R.string.action_download)) {
                if (ownsPage(lease, page)) Download.start(requireContext(), url, fileName)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val selectableBorderless = TypedValue().let { tv ->
            if (ctx.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)) tv.resourceId else 0
        }
        val selectableBg = TypedValue().let { tv ->
            if (ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) tv.resourceId else 0
        }
        val reviewHeaderTitle = TextView(ctx).apply {
            ellipsize = TextUtils.TruncateAt.END
            isSingleLine = true
            setText(R.string.review)
            setTextColor(ctx.primaryTextColor)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        }
        val reviewSourceBadge = TextView(ctx).apply {
            setBackgroundResource(R.drawable.shape_review_snapshot_badge)
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = 180.dpToPx()
            setPaddingRelative(10.dpToPx(), 3.dpToPx(), 10.dpToPx(), 3.dpToPx())
            isSingleLine = true
            setTextColor(ctx.accentColor)
            textSize = 11f
            visibility = View.GONE
        }
        val reviewHeaderClose = AppCompatImageButton(ctx).apply {
            if (selectableBorderless != 0) setBackgroundResource(selectableBorderless) else background = null
            contentDescription = ctx.getString(R.string.close)
            val pad = 6.dpToPx()
            setPadding(pad, pad, pad, pad)
            setImageResource(R.drawable.ic_baseline_close)
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ctx.primaryTextColor))
        }
        val reviewHeaderBar = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = 44.dpToPx()
            orientation = LinearLayout.HORIZONTAL
            setPaddingRelative(14.dpToPx(), 6.dpToPx(), 8.dpToPx(), 6.dpToPx())
            visibility = View.GONE
            addView(reviewHeaderTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                reviewSourceBadge,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = 8.dpToPx()
                    marginEnd = 4.dpToPx()
                }
            )
            addView(reviewHeaderClose, LinearLayout.LayoutParams(34.dpToPx(), 34.dpToPx()))
        }
        val reviewHeaderDivider = View(ctx).apply {
            setBackgroundColor(ctx.getCompatColor(R.color.bg_divider_line))
            visibility = View.GONE
        }
        val reviewUpdateBannerText = TextView(ctx).apply {
            ellipsize = TextUtils.TruncateAt.END
            isSingleLine = true
            setText(R.string.review_update_banner_text)
            setTextColor(ctx.primaryTextColor)
            textSize = 12f
        }
        val reviewUpdateBannerAction = TextView(ctx).apply {
            setBackgroundResource(R.drawable.shape_review_snapshot_badge)
            setPaddingRelative(10.dpToPx(), 3.dpToPx(), 10.dpToPx(), 3.dpToPx())
            setText(R.string.review_update_banner_action)
            setTextColor(ctx.accentColor)
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
        }
        val reviewUpdateBannerDismiss = AppCompatImageButton(ctx).apply {
            if (selectableBorderless != 0) setBackgroundResource(selectableBorderless) else background = null
            contentDescription = ctx.getString(R.string.close)
            val pad = 6.dpToPx()
            setPadding(pad, pad, pad, pad)
            setImageResource(R.drawable.ic_baseline_close)
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ctx.secondaryTextColor))
        }
        val reviewUpdateBanner = LinearLayout(ctx).apply {
            setBackgroundColor(Color.parseColor("#1A0A84FF"))
            isClickable = true
            isFocusable = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && selectableBg != 0) {
                foreground = ContextCompat.getDrawable(ctx, selectableBg)
            }
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPaddingRelative(14.dpToPx(), 7.dpToPx(), 8.dpToPx(), 7.dpToPx())
            visibility = View.GONE
            addView(reviewUpdateBannerText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                reviewUpdateBannerAction,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = 8.dpToPx()
                }
            )
            addView(
                reviewUpdateBannerDismiss,
                LinearLayout.LayoutParams(28.dpToPx(), 28.dpToPx()).apply {
                    marginStart = 4.dpToPx()
                }
            )
        }
        val webViewContainer = FrameLayout(ctx)
        val reviewLoadingSkeleton = ReviewLoadingSkeletonView(ctx).apply {
            visibility = View.GONE
        }
        val contentHost = FrameLayout(ctx).apply {
            addView(
                webViewContainer,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            addView(
                reviewLoadingSkeleton,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        val nativeSheetSurface = LinearLayout(ctx).apply {
            setBackgroundColor(ctx.getCompatColor(R.color.dialog_surface))
            isClickable = true
            isFocusable = true
            orientation = LinearLayout.VERTICAL
            addView(
                reviewHeaderBar,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                reviewHeaderDivider,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (0.5f * ctx.resources.displayMetrics.density).toInt().coerceAtLeast(1)
                )
            )
            addView(
                reviewUpdateBanner,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(contentHost, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        val customWebView = FrameLayout(ctx)
        val root = FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(
                nativeSheetSurface,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.BOTTOM
                )
            )
            addView(
                customWebView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        currentBinding = BottomWebViews(
            root = root,
            nativeSheetSurface = nativeSheetSurface,
            reviewHeaderBar = reviewHeaderBar,
            reviewHeaderTitle = reviewHeaderTitle,
            reviewSourceBadge = reviewSourceBadge,
            reviewHeaderClose = reviewHeaderClose,
            reviewHeaderDivider = reviewHeaderDivider,
            reviewUpdateBanner = reviewUpdateBanner,
            reviewUpdateBannerText = reviewUpdateBannerText,
            reviewUpdateBannerAction = reviewUpdateBannerAction,
            reviewUpdateBannerDismiss = reviewUpdateBannerDismiss,
            webViewContainer = webViewContainer,
            reviewLoadingSkeleton = reviewLoadingSkeleton,
            customWebView = customWebView,
        )
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // A Fragment can recreate its view without another onAttach. Each view
        // must acquire its own lease, and invalidate it before returning to a pool.
        pooledWebView = webViewSession?.acquire(requireContext()) ?: WebViewPool.acquire(requireContext())
        currentWebView = pooledWebView.realWebView
        ownsPooledWebView = true
        val lease = WebViewRequestLifecycle(viewLifecycleOwner.lifecycleScope)
        requestLifecycle = lease
        source = null
        preloadJs = null
        needClearHistory = true
        view.setBackgroundColor(0)
        binding.webViewContainer.addView(currentWebView)
        binding.reviewHeaderClose.setOnClickListener { dismissAllowingStateLoss() }
        binding.reviewUpdateBanner.setOnClickListener { applyPendingNetworkRefresh() }
        binding.reviewUpdateBannerAction.setOnClickListener { applyPendingNetworkRefresh() }
        binding.reviewUpdateBannerDismiss.setOnClickListener { hideUpdateBanner() }
        val args = arguments?.let(::Bundle)
        updateReviewHeader(args)
        // 首帧出来之前的这段窗口里 WebView 是透明的，用户看到的是空壳。
        // 先铺骨架给出「正在加载」的反馈，内容可见后由 onPageCommitVisible 收起。
        showLoadingSkeleton()
        val initialPage = lease.currentPage() ?: return
        launchInitialLoad(lease, args, initialPage)
        dialog?.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                return@setOnKeyListener handleBackPressed()
            }
            false
        }
        registerBackPressedCallbacks()
    }

    /**
     * 首屏加载（含失败重试，见 [ReviewErrorBridge.retry]）。
     *
     * 抽成独立函数是为了让失败页的「重试」能原样再跑一遍同一条链路，
     * 而不是复制一份加载逻辑——两份代码一旦漂移，重试就会走到不同行为。
     */
    private fun launchInitialLoad(
        lease: WebViewRequestLifecycle,
        args: Bundle?,
        page: WebViewRequestLifecycle.Page
    ) {
        displayingErrorPage = false
        // 重试前摘掉上一次失败页的桥：同一实例上不应残留只服务旧失败页的接口
        currentWebView.removeJavascriptInterface(REVIEW_ERROR_BRIDGE_NAME)
        errorPageDetail = null
        page.scope.launch(Dispatchers.Main) {
            if (args == null) {
                dismiss()
                return@launch
            }
            val sourceKey = args.getString("sourceKey") ?: return@launch
            val url = args.getString("url") ?: return@launch
            // 评论快照/离线评论上下文：配置变更重建时构造函数不会重新执行，
            // 必须从 arguments 恢复，不能依赖构造时赋值的字段。
            offlineMode = args.getBoolean(ARG_OFFLINE_ONLY, offlineMode)
            @Suppress("DEPRECATION")
            reviewResourceBook = args.getParcelable(ARG_REVIEW_RESOURCE_BOOK)
            syntheticParaContent = SyntheticParaContent.fromBundle(args)
            // 快照身份从 arguments 恢复：进程重建后 htmlDirect 丢失，靠它重新读本地快照
            snapshotChapterUrl = args.getString(ARG_SNAPSHOT_CHAPTER_URL) ?: snapshotChapterUrl
            snapshotButtonSrc = args.getString(ARG_SNAPSHOT_BUTTON_SRC) ?: snapshotButtonSrc
            snapshotSavedAt = args.getLong(ARG_SNAPSHOT_SAVED_AT, snapshotSavedAt)
            updateReviewHeader(args)
            try {
                args.getString("config")?.let { json ->
                    try {
                        GSON.fromJsonObject<Config>(json).getOrThrow().let { config ->
                            submitConfig(config, true)
                        }
                        true
                    } catch (e: Exception) {
                        AppLog.put("config err", e)
                        null
                    }
                } ?: run {
                    bottomSheet?.let { sheet ->
                        val layoutParams = sheet.layoutParams
                        layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
                        sheet.layoutParams = layoutParams
                    }
                    if (isSnapshotLaunch(args)) {
                        expandSnapshotSheet(force = true)
                    }
                    setLongClickSaveImg()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        currentWebView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
                            if (ownsLease(lease)) behavior?.isDraggable = scrollY == 0
                        }
                    }
                }
                // HTML 三源优先级：内存直传 > 临时文件引用 > 快照身份重读（进程重建）。
                // 文件读取一律下沉 IO：主线程读百 KB~MB 级快照会卡弹窗出现动画。
                val htmlArgument = htmlDirect ?: args.getString(ARG_HTML_FILE)?.let { reference ->
                    htmlFileReference = reference
                    withContext(IO) {
                        WebViewHtmlStore.read(reference)
                            ?: throw NoStackTraceException("WebView HTML file is missing: $reference")
                    }
                } ?: run {
                    val identityBook = reviewResourceBook
                    val identityChapterUrl = snapshotChapterUrl
                    val identityButtonSrc = snapshotButtonSrc
                    if (identityBook != null && !identityChapterUrl.isNullOrBlank() &&
                        !identityButtonSrc.isNullOrBlank()
                    ) {
                        // 进程重建：按身份重读本地快照（内存缓存优先，文件兜底）
                        withContext(IO) {
                            ReviewSnapshotStore.getByKey(
                                identityBook, identityChapterUrl, identityButtonSrc
                            )
                        }?.also {
                            // 重建后以快照自身为准登记 savedAt（Bundle 里的可能是 0）
                            markDisplayingSnapshot(it.savedAt)
                        }
                            ?.html?.takeIf { it.isNotBlank() }
                            ?: throw NoStackTraceException("review snapshot is missing after recreate")
                    } else {
                        null
                    }
                }
                if (htmlArgument != null) {
                    // 身份只认构造时传入的来源标记，不再用 html 是否非空推断：
                    // showBrowser 活页 html 同样非空，但身份是在线，禁止离线接管。
                    // 走统一入口登记：主快照路径同样触发离线评论模式的一次性引导
                    if (args.getBoolean(ARG_IS_SNAPSHOT_HTML, false)) {
                        markDisplayingSnapshot(snapshotSavedAt)
                    }
                }
                val fallbackReference = args.getString(ARG_FALLBACK_HTML_FILE)
                if (fallbackReference != null) {
                    fallbackHtmlFileReference = fallbackReference
                    fallbackHtml = withContext(IO) {
                        WebViewHtmlStore.read(fallbackReference)
                            ?: throw NoStackTraceException("WebView fallback HTML file is missing: $fallbackReference")
                    }
                }
                fallbackSnapshotSavedAt = args.getLong(ARG_FALLBACK_SAVED_AT, fallbackSnapshotSavedAt)
                val loadedSource = withContext(IO) {
                    if (sourceKey.startsWith(PARAGRAPH_RULE_SOURCE_PREFIX)) {
                        val ruleId = sourceKey.removePrefix(PARAGRAPH_RULE_SOURCE_PREFIX).toLongOrNull()
                        ruleId?.let { appDb.paragraphRuleDao.get(it) }?.let(::ParagraphRuleJsExtensions)
                    } else {
                        appDb.bookSourceDao.getBookSource(sourceKey)
                    }
                }
                if (!ownsPage(lease, page)) return@launch
                if (loadedSource == null && htmlArgument == null) {
                    // 评论快照等本地 HTML 可在无书源时离线渲染，不再强制要求书源存在
                    activity?.toastOnUi(getString(R.string.review_error_missing_args))
                    dismiss()
                    return@launch
                }
                source = loadedSource
                val requestedPreloadJs = args.getString("preloadJs")
                preloadJs = requestedPreloadJs
                val argHtml = htmlArgument
                val bookType = args.getInt("bookType", 0)
                val document = withContext(IO) {
                    val analyzeUrl = AnalyzeUrl(url, source = loadedSource, coroutineContext = coroutineContext)
                    val loadDirectly = shouldLoadUrlDirectly(url, argHtml, requestedPreloadJs)
                    // 网络优先兜底：WebView 启动前的网络获取若直接失败/超时，
                    // 也必须切换到快照显示，而不是显示异常文本
                    val fetchedHtml = if (loadDirectly) {
                        null
                    } else if (argHtml != null) {
                        argHtml
                    } else {
                        try {
                            if (fallbackHtml.isNullOrBlank()) {
                                analyzeUrl.getStrResponseAwait().body
                            } else {
                                withTimeout(ReviewSnapshotManager.NETWORK_FALLBACK_LOAD_TIMEOUT_MS) {
                                    analyzeUrl.getStrResponseAwait().body
                                }
                            }
                        } catch (error: Throwable) {
                            // 内层 withTimeout 的超时（TCE 是 CancellationException 子类）同样是
                            // 「网络获取失败」，应走快照兜底；只有真正的取消（离开页面）才向上抛。
                            if (error is CancellationException &&
                                error !is kotlinx.coroutines.TimeoutCancellationException
                            ) {
                                throw error
                            }
                            fallbackHtml?.takeIf { it.isNotBlank() }?.also {
                                // 已用快照兜底：进入离线模式，不再允许任何网络请求；
                                // 内容即快照，身份同步置为快照（同一权责的另一面）。
                                offlineMode = true
                                markDisplayingSnapshot(fallbackSnapshotSavedAt)
                                // 内容来源已从在线变为缓存，告知用户（只提示一次）
                                notifyFallbackShown()
                            } ?: throw error
                        }
                    }
                    val spliceHtml = if (loadDirectly) {
                        null
                    } else {
                        val html = fetchedHtml
                        if (html.isNullOrEmpty()) throw NoStackTraceException("html is NullOrEmpty")
                        val spliced = if (requestedPreloadJs.isNullOrEmpty()) {
                            html
                        } else {
                            val headIndex = html.indexOf("<head", ignoreCase = true)
                            val headEnd = if (headIndex >= 0) html.indexOf('>', headIndex) else -1
                            if (headEnd >= 0) StringBuilder(html).insert(headEnd + 1, JS_URL).toString()
                            else JS_URL + html
                        }
                        if (displayingSnapshotHtml) {
                            reviewResourceBook?.let { ReviewSnapshotStore.injectStyle(it, spliced) } ?: spliced
                        } else spliced
                    }
                    Triple(analyzeUrl.url, analyzeUrl.headerMap, spliceHtml)
                }
                if (!ownsPage(lease, page)) return@launch
                val html = document.third
                if (html == null) {
                    displayedDocumentHtml = null
                    initWebViewForUrl(document.first, document.second, bookType, lease)
                } else {
                    displayedDocumentHtml = html
                    val session = webViewSession
                    // 预热阶段可能已经把这一页渲染好了：内容指纹一致就直接接管，
                    // 省掉 loadDataWithBaseURL 的整段「跨进程传 HTML + 解析 + 布局 + 首帧」
                    val prerenderIdentity = if (displayingSnapshotHtml && session != null) {
                        reviewPageIdentity(html, AppConfig.isNightTheme, currentWebView.settings.textZoom)
                    } else {
                        null
                    }
                    if (prerenderIdentity != null && session != null &&
                        session.isPagePrerendered(pooledWebView, prerenderIdentity)
                    ) {
                        adoptPrerenderedPage(document.first, document.second, bookType, lease)
                    } else {
                        initWebView(document.first, html, document.second, bookType, lease)
                    }
                }
                currentWebView.clearHistory()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                if (!ownsPage(lease, page)) return@launch
                showInitialLoadError(error, url, lease)
            }
        }
    }

    /**
     * 首屏加载失败的兜底页。
     *
     * 旧实现把 `error.stackTraceToString()` 整个丢进 WebView：用户看到一屏异常堆栈，
     * 既读不懂发生了什么，也没有任何自救入口——唯一出路是关掉弹窗重新点一次图标。
     * 这里换成「一句人话 + 重试/关闭（+ 可折叠的技术细节）」，并把重试接回同一条
     * 加载链路（见 [launchInitialLoad]）。
     *
     * 重试有没有意义由 [classifyReviewError] 决定：快照缺失是本地没有数据，
     * 重试必然再失败，所以失败页只留「关闭」（见 [ReviewErrorPageContent.retryLabel]）。
     */
    private fun showInitialLoadError(
        error: Throwable,
        baseUrl: String,
        lease: WebViewRequestLifecycle
    ) {
        // 失败页一出现就不能再让骨架屏盖着，也不能留兜底超时/看门狗在后台偷偷换页
        cancelFallbackTimeout()
        cancelLoadingTimers()
        hideLoadingSkeleton()
        displayingErrorPage = true
        currentWebView.webViewClient = CustomWebViewClient(lease)
        // 失败页的按钮通过 JS 桥回到原生：重试 / 关闭 / 复制详情
        currentWebView.addJavascriptInterface(
            ReviewErrorBridge(this, lease),
            REVIEW_ERROR_BRIDGE_NAME
        )
        val content = reviewErrorPageContent(error)
        errorPageDetail = content.detail
        currentWebView.loadDataWithBaseURL(
            baseUrl,
            reviewErrorPageHtml(content),
            "text/html",
            "utf-8",
            baseUrl
        )
        currentWebView.clearHistory()
        // 失败页不是快照内容：此刻显示的既不是实时页面也不是快照，
        // 快照徽章必须收起，否则会盖在全屏错误页上误导用户
        updateSourceBadge()
        AppLog.put("段评首屏加载失败：${content.title} / ${error.javaClass.simpleName}")
    }

    /** 把异常分类翻译成失败页文案；细节保留一句 message，够定位又不糊一屏堆栈。 */
    private fun reviewErrorPageContent(error: Throwable): ReviewErrorPageContent {
        val kind = classifyReviewError(error)
        val titleRes: Int
        val messageRes: Int
        when (kind) {
            ReviewErrorKind.NETWORK -> {
                titleRes = R.string.review_error_title_network
                messageRes = R.string.review_error_message_network
            }

            ReviewErrorKind.TIMEOUT -> {
                titleRes = R.string.review_error_title_timeout
                messageRes = R.string.review_error_message_timeout
            }

            ReviewErrorKind.RULE -> {
                titleRes = R.string.review_error_title_rule
                messageRes = R.string.review_error_message_rule
            }

            ReviewErrorKind.EMPTY_CONTENT -> {
                titleRes = R.string.review_error_title_empty
                messageRes = R.string.review_error_message_empty
            }

            ReviewErrorKind.SNAPSHOT_MISSING -> {
                titleRes = R.string.review_error_title_snapshot
                messageRes = R.string.review_error_message_snapshot
            }

            ReviewErrorKind.UNKNOWN -> {
                titleRes = R.string.review_error_title_unknown
                messageRes = R.string.review_error_message_unknown
            }
        }
        return ReviewErrorPageContent(
            title = getString(titleRes),
            message = getString(messageRes),
            retryLabel = if (kind == ReviewErrorKind.SNAPSHOT_MISSING) null else getString(R.string.retry),
            closeLabel = getString(R.string.close),
            detailLabel = getString(R.string.review_error_detail),
            detail = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName,
            copyLabel = getString(R.string.review_error_copy_detail),
            copiedLabel = getString(R.string.review_error_copied),
            night = AppConfig.isNightTheme
        )
    }

    /** 重试：把首屏加载原样再跑一遍（失败页由 [launchInitialLoad] 自己撤掉）。 */
    private fun retryInitialLoad() {
        // 只在失败页显示中受理：快速连点第二次时首屏加载已经启动
        // （displayingErrorPage 已被 launchInitialLoad 复位），直接忽略防并发双载
        if (!displayingErrorPage) return
        val lease = requestLifecycle ?: return
        // 失败页本身也是一次页面加载，lease 的 currentPage 已经换代，
        // 不能用首屏那个 page 续用（它已被判定过期）。
        val page = lease.currentPage() ?: return
        if (!ownsPage(lease, page)) return
        val args = arguments?.let(::Bundle) ?: return
        showLoadingSkeleton()
        launchInitialLoad(lease, args, page)
    }

    private fun registerBackPressedCallbacks() {
        (dialog as? ComponentDialog)?.onBackPressedDispatcher?.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBackPressed()
                }
            }
        )
        activity?.onBackPressedDispatcher?.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBackPressed()
                }
            }
        )
    }

    private fun handleBackPressed(): Boolean {
        if (requestLifecycle?.let(::ownsLease) != true) return true
        if (binding.customWebView.size > 0) { //网页全屏
            customWebViewCallback?.onCustomViewHidden()
            return true
        }
        if (currentWebView.canGoBack()) {
            val list = currentWebView.copyBackForwardList()
            val size = list.size
            if (size == 1) {
                dismiss()
                return true
            }
            val currentIndex = list.currentIndex
            val currentItem = list.currentItem
            val currentUrl = currentItem?.originalUrl ?: BLANK_HTML
            val currentTitle = currentItem?.title
            var steps = 1
            for (i in currentIndex - 1 downTo 0) {
                val item = list.getItemAtIndex(i)
                val itemUrl = item.originalUrl
                if (itemUrl == BLANK_HTML) {
                    dismiss()
                    return true
                }
                if (itemUrl != currentUrl || currentTitle != item.title) {
                    break
                }
                if (currentUrl == DATA_HTML) {
                    break
                }
                steps++
            }
            if (steps == size) {
                dismiss()
                return true
            }
            currentWebView.goBackOrForward(-steps)
            return true
        }
        dismiss()
        return true
    }

    private fun shouldLoadUrlDirectly(rawUrl: String, html: String?, preloadJs: String?): Boolean {
        if (webViewSession == null || html != null || !preloadJs.isNullOrEmpty()) return false
        val url = rawUrl.trim()
        return URLUtil.isNetworkUrl(url) &&
            !url.contains(",{", ignoreCase = false) &&
            !url.contains("{{", ignoreCase = false) &&
            !url.contains("}}", ignoreCase = false) &&
            !url.contains("@js", ignoreCase = true) &&
            !url.contains("<js", ignoreCase = true)
    }

    private fun initWebViewForUrl(
        url: String,
        headerMap: HashMap<String, String>,
        bookType: Int,
        lease: WebViewRequestLifecycle
    ) {
        // 真实内容开始加载：看门狗此前若已弹出失败页，现在必须撤销其身份，
        // 否则内容回来后 handlePageReady 会把这次加载当失败页、跳过全部注入
        displayingErrorPage = false
        prepareWebView(headerMap, bookType, lease)
        currentWebView.loadUrl(url, webViewExtraHeaders(headerMap))
    }

    private fun initWebView(
        url: String,
        html: String,
        headerMap: HashMap<String, String>,
        bookType: Int,
        lease: WebViewRequestLifecycle
    ) {
        // 同上：真实内容覆盖失败页时要复位身份，恢复段落回填/离线接管/补充 section
        displayingErrorPage = false
        prepareWebView(headerMap, bookType, lease)
        currentWebView.loadDataWithBaseURL(url, html, "text/html", "utf-8", url)
    }

    /**
     * 接管预热阶段已经渲染完成的快照页。
     *
     * 这里只做「换 client / 挂 JS 桥」，不重新加载内容：页面 DOM 与首帧绘制都是现成的，
     * 用户点开弹窗看到的就是成品，省掉 loadDataWithBaseURL 的整段链路。
     *
     * 注意：换 client 之后，那一次加载的 onPageFinished 不会再派发给新 client，
     * 因此必须手动补跑 [handlePageReady]，否则补充 section 与离线接管脚本会缺失。
     */
    private fun adoptPrerenderedPage(
        url: String,
        headerMap: HashMap<String, String>,
        bookType: Int,
        lease: WebViewRequestLifecycle
    ) {
        prepareWebView(headerMap, bookType, lease)
        currentWebView.resumeTimers()
        currentWebView.onResume()
        hideLoadingSkeleton()
        handlePageReady(currentWebView, url, lease)
    }

    /**
     * 页面加载结束后的全部后置动作。
     *
     * 抽成独立函数的原因：正常路径由 [CustomWebViewClient.onPageFinished] 触发，
     * 而「接管预渲染页」路径不会再触发一次 onPageFinished（页面早就加载完了，
     * 只是换了 client），必须手动补跑同一份逻辑——两条路径共用本函数才不会漂移。
     */
    private fun handlePageReady(
        view: WebView,
        url: String?,
        lease: WebViewRequestLifecycle
    ) {
        // 页面加载成功：取消超时定时任务与看门狗（预渲染接管路径没有
        // onPageCommitVisible，必须在这里兜底取消）
        cancelFallbackTimeout()
        cancelLoadingTimers()
        if (displayingErrorPage) {
            // 失败页不需要任何注入：段落回填/离线接管/快照补充 section 全都没有意义，
            // 注入反而可能往失败页里塞脚本、抢渲染线程。收起骨架即收工。
            hideLoadingSkeleton()
            return
        }
        val mainFrameError = pendingMainFrameError
        if (mainFrameError != null) {
            // 主框架资源压根没拿到：此时 WebView 里是系统默认错误页（英文错误码），
            // 换成带「重试/关闭」的失败页，用户至少有一条自救路径。
            pendingMainFrameError = null
            showInitialLoadError(IOException(mainFrameError), "about:blank", lease)
            return
        }
        // 合成段评入口（无泡段落）：注入段落原文回填脚本，评论弹窗经
        // ?api=1 拉取到空原文时回填目标段落真实文本，保证发评引用正确；
        // 注入幂等，发生在用户打开弹窗之前，时序安全
        syntheticParaContent?.let { entry ->
            view.evaluateJavascript(ReviewParaContentInjector.buildJs(entry), null)
        }
        // 快照显示中：立即同步主题
        if (displayingSnapshotHtml) {
            val themeAttr = if (AppConfig.isNightTheme) "dark" else "light"
            view.evaluateJavascript(
                "document.documentElement.setAttribute('data-theme', '$themeAttr');",
                null
            )
        }
        // 骨架收起的兜底：主流机型在 onPageCommitVisible 就已收起，API 21/22
        // 没有该回调，靠这里在加载结束时收起，避免占位条一直盖着内容。
        hideLoadingSkeleton()
        // 页面就绪后同步 Header 状态与快照胶囊（收纳于 Header 内，不遮挡网页顶部）
        updateReviewHeader()
        updateSourceBadge()
        // 快照 → 在线覆盖：回到覆盖前的阅读位置
        restorePendingScroll(view)
    }

    /**
     * 把「在线覆盖」前记住的滚动位置还原到新页。
     *
     * 为什么要还原两次：新页刚 onPageFinished 时评论区可能还没撑满（图片、异步楼中楼
     * 仍在长高），此时 scrollTo 会被浏览器夹到当前内容高度，等布局长完再校正一次才准确。
     * 位置按绝对像素还原而不是百分比：同一条评论在页里的位置基本固定，用户要的是
     * 「刚才读到的那几条还在眼前」，不是「整页高度的同一比例」。
     */
    private fun restorePendingScroll(view: WebView) {
        val savedY = pendingRestoreScrollY
        if (savedY <= 0) {
            pendingRestoreScrollY = -1
            return
        }
        pendingRestoreScrollY = -1
        val js = "window.scrollTo(0, $savedY);"
        view.evaluateJavascript(js, null)
        view.postDelayed({
            if (view === currentWebView) view.evaluateJavascript(js, null)
        }, 320L)
    }

    private fun isSnapshotLaunch(args: Bundle?): Boolean {
        return displayingSnapshotHtml ||
            args?.getBoolean(ARG_IS_SNAPSHOT_HTML, false) == true ||
            fallbackHtml != null
    }

    private fun isReviewSheetContext(args: Bundle? = arguments): Boolean {
        return displayingSnapshotHtml ||
            fallbackHtml != null ||
            reviewResourceBook != null ||
            syntheticParaContent != null ||
            args?.getBoolean(ARG_IS_SNAPSHOT_HTML, false) == true ||
            !args?.getString(ARG_SNAPSHOT_CHAPTER_URL).isNullOrBlank()
    }

    private fun updateReviewHeader(args: Bundle? = arguments) {
        val binding = currentBinding ?: return
        if (isReviewSheetContext(args)) {
            binding.reviewHeaderTitle.text = getString(R.string.review)
            binding.reviewHeaderBar.visible()
            binding.reviewHeaderDivider.visible()
        } else {
            binding.reviewHeaderBar.gone()
            binding.reviewHeaderDivider.gone()
            binding.reviewUpdateBanner.gone()
        }
    }

    private fun showUpdateBanner() {
        val binding = currentBinding ?: return
        updateReviewHeader()
        val banner = binding.reviewUpdateBanner
        if (banner.visibility == View.VISIBLE) return
        banner.alpha = 0f
        banner.visible()
        banner.animate().alpha(1f).setDuration(180L).start()
    }

    private fun hideUpdateBanner() {
        pendingNetworkRefresh = null
        currentBinding?.reviewUpdateBanner?.let { banner ->
            banner.animate().cancel()
            banner.gone()
        }
    }

    private fun applyPendingNetworkRefresh() {
        val refresh = pendingNetworkRefresh ?: return
        val lease = requestLifecycle?.takeIf(::ownsLease) ?: return
        val (reloadUrl, newHtml) = refresh
        val existingHtml = displayedDocumentHtml.orEmpty()
        lease.scope.launch(IO) {
            val (cardCount, replyCount) = withContext(Dispatchers.Default) {
                ReviewSnapshotRefreshPolicy.countCardsAndReplies(newHtml)
            }
            val passesVisibleGate = withContext(Dispatchers.Default) {
                ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                    existingHtml,
                    cardCount,
                    replyCount,
                    AppConfig.cacheReviewReplies,
                )
            }
            if (!passesVisibleGate) {
                AppLog.putDebug("评论后台续载内容未通过卡数门，取消切换：$reloadUrl")
                withContext(Dispatchers.Main) { hideUpdateBanner() }
                return@launch
            }
            val book = reviewResourceBook
            val chapterUrl = snapshotChapterUrl
            val buttonSrc = snapshotButtonSrc
            if (book != null && !chapterUrl.isNullOrBlank() && !buttonSrc.isNullOrBlank()) {
                runCatching {
                    val existing = ReviewSnapshotStore.getByKey(book, chapterUrl, buttonSrc)
                    if (existing != null && ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                            existing.html,
                            cardCount,
                            replyCount,
                            AppConfig.cacheReviewReplies,
                        )
                    ) {
                        val styleHash = Regex(
                            """<!--\s*legado-review-style:([a-fA-F0-9]{12})\s*-->"""
                        ).find(existing.html)?.groupValues?.getOrNull(1)
                        val sanitized = withContext(Dispatchers.Default) {
                            ReviewSnapshotRefreshPolicy.sanitizeForSnapshot(
                                newHtml,
                                reloadUrl,
                                AppConfig.cacheReviewReplies,
                                styleHash?.let { "legado-review-style:$it" },
                            )
                        }
                        ReviewSnapshotStore.put(
                            book,
                            existing.copy(
                                url = reloadUrl,
                                html = sanitized,
                                savedAt = System.currentTimeMillis(),
                                downloadEngine = ReviewSnapshotStore.ENGINE_WEB_V3,
                            ),
                        )
                    }
                }.onFailure { error ->
                    AppLog.put("评论后台续载回写快照失败：${error.localizedMessage}", error)
                }
            }
            withContext(Dispatchers.Main) {
                if (!ownsLease(lease) || !isAdded || isHidden) return@withContext
                hideUpdateBanner()
                val wasSnapshot = displayingSnapshotHtml
                offlineMode = false
                displayingSnapshotHtml = false
                currentWebView.settings.configureOfflineResourceLoading(false)
                attachOnlineJsBridges(arguments?.getInt("bookType", 0) ?: 0, lease)
                updateSourceBadge()
                if (wasSnapshot && !displayingErrorPage) {
                    activity?.toastOnUi(getString(R.string.review_snapshot_updated_toast))
                }
                displayedDocumentHtml = newHtml
                currentWebView.evaluateJavascript("window.scrollY") { value ->
                    if (!ownsLease(lease)) return@evaluateJavascript
                    pendingRestoreScrollY = value?.trim()?.toFloatOrNull()?.toInt() ?: -1
                    needClearHistory = true
                    currentWebView.loadDataWithBaseURL(
                        reloadUrl,
                        newHtml,
                        "text/html",
                        "utf-8",
                        reloadUrl,
                    )
                }
            }
        }
    }

    /**
     * 离线评论快照弹窗直接展开：折叠态 sheet 底部必然溢出屏幕，
     * fixed 在布局底的发送栏会被裁掉一半；展开后底回到屏内，栏自然完整。
     */
    private fun expandSnapshotSheet(force: Boolean = false) {
        if (!force && !displayingSnapshotHtml) return
        bottomSheet?.let { sheet ->
            val lp = sheet.layoutParams
            if (lp != null && lp.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT
                sheet.layoutParams = lp
            }
        }
        behavior?.let {
            it.skipCollapsed = true
            it.state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    /** 内容已可见：收起加载骨架。重复调用无副作用。 */
    private fun hideLoadingSkeleton() {
        // 兜底任务（超时/失败页）可能在视图销毁后仍被投递到主线程，
        // 这里用可空 binding 而不是 checkNotNull 的 binding，避免收尾阶段抛 ISE。
        currentBinding?.reviewLoadingSkeleton?.hide()
    }

    /** 重新铺骨架（首屏加载与失败重试共用），并重置慢加载提示与看门狗计时。 */
    private fun showLoadingSkeleton() {
        val binding = currentBinding ?: return
        binding.reviewLoadingSkeleton.show()
        armLoadingTimers()
    }

    private fun armLoadingTimers() {
        mHandler.removeCallbacks(loadingSlowHintRunnable)
        mHandler.removeCallbacks(loadWatchdogRunnable)
        loadStartedAt = SystemClock.uptimeMillis()
        lastProgressAt = loadStartedAt
        loadProgress = 0
        mHandler.postDelayed(loadingSlowHintRunnable, LOADING_SLOW_HINT_DELAY_MS)
        mHandler.postDelayed(loadWatchdogRunnable, LOAD_STALL_TIMEOUT_MS)
    }

    /**
     * 主文档进度前进：刷新停滞计时，看门狗据此区分「慢但在动」与「挂住不动」。
     * 进度回调可能在页面就绪之后才补发，这里不参与骨架显隐，只做计时。
     */
    private fun onLoadProgress(progress: Int) {
        if (progress <= loadProgress) return
        loadProgress = progress
        lastProgressAt = SystemClock.uptimeMillis()
    }

    private fun cancelLoadingTimers() {
        mHandler.removeCallbacks(loadingSlowHintRunnable)
        mHandler.removeCallbacks(loadWatchdogRunnable)
    }

    private fun prepareWebView(
        headerMap: HashMap<String, String>,
        bookType: Int,
        lease: WebViewRequestLifecycle
    ) {
        currentWebView.webChromeClient = CustomWebChromeClient(lease)
        currentWebView.addJavascriptInterface(JSInterface(this, lease), nameBasic)
        currentWebView.webViewClient = CustomWebViewClient(lease)
        currentWebView.settings.userAgentString = headerMap.get(AppConst.UA_NAME, true)
        currentWebView.settings.setDarkeningAllowed(AppConfig.isNightTheme)
        // 离线纯文降级渲染：仅允许 data: 内联内容，拦截外部 http/https 资源。
        currentWebView.settings.configureOfflineResourceLoading(offlineMode)
        if (offlineMode) {
            currentWebView.removeJavascriptInterface(nameJava)
            currentWebView.removeJavascriptInterface(nameSource)
            currentWebView.removeJavascriptInterface(nameCache)
        } else {
            attachOnlineJsBridges(bookType, lease)
        }
    }

    private fun attachOnlineJsBridges(bookType: Int, lease: WebViewRequestLifecycle) {
        source?.let { source ->
            val token = WebJsExtensions.newBridgeToken()
            webJsBridgeToken = token
            (activity as? AppCompatActivity)?.let { currentActivity ->
                val webJsExtensions =
                    WebJsExtensions(
                        source, currentActivity, currentWebView, bookType,
                        callback = this, requestLifecycle = lease, bridgeToken = token
                    )
                currentWebView.addJavascriptInterface(webJsExtensions, nameJava)
            }
            currentWebView.addJavascriptInterface(WebJsExtensions.SourceBridge(source, token), nameSource)
            currentWebView.addJavascriptInterface(WebJsExtensions.CacheBridge(token), nameCache)
        }
    }

    private fun webViewExtraHeaders(headerMap: HashMap<String, String>): Map<String, String> {
        return HashMap(headerMap).apply {
            remove(AppConst.UA_NAME)
            remove("User-Agent")
            remove("user-agent")
        }
    }

    /** 网络优先兑底：主框架开始加载时启动真正的超时定时任务 */
    private fun scheduleFallbackTimeout() {
        if (fallbackHtml == null) return
        // 失败页也是一次页面加载；此时再用快照覆盖会把刚给用户看的
        // 「重试/关闭」入口顶掉，且兜底快照在前面的加载链路里已被尝试过了
        if (displayingErrorPage) return
        cancelLoadingTimers()
        fallbackTimeoutRunnable?.let { mHandler.removeCallbacks(it) }
        fallbackTimeoutRunnable = Runnable { applyFallbackSnapshot() }
        mHandler.postDelayed(
            fallbackTimeoutRunnable!!,
            ReviewSnapshotManager.NETWORK_FALLBACK_LOAD_TIMEOUT_MS
        )
    }

    /** 快照内容上屏的统一入口：登记显示状态与抓取时间（徽章「N 前/已过期」的数据源） */
    private fun markDisplayingSnapshot(savedAt: Long) {
        displayingSnapshotHtml = true
        if (savedAt > 0L) snapshotSavedAt = savedAt
    }

    private fun cancelFallbackTimeout() {
        fallbackTimeoutRunnable?.let { mHandler.removeCallbacks(it) }
        fallbackTimeoutRunnable = null
    }

    /** 网络优先兑底：网络加载失败/真正超时后切换为本地评论快照 */
    private fun applyFallbackSnapshot() {
        val rawHtml = fallbackHtml ?: return
        if (fallbackApplied) return
        fallbackApplied = true
        cancelFallbackTimeout()
        val html = reviewResourceBook?.let { ReviewSnapshotStore.injectStyle(it, rawHtml) } ?: rawHtml
        // 兑底快照属于离线内容：切换后禁止一切网络请求
        offlineMode = true
        markDisplayingSnapshot(fallbackSnapshotSavedAt)
        displayedDocumentHtml = html
        hideUpdateBanner()
        updateReviewHeader()
        expandSnapshotSheet(force = true)
        // 内容来源从在线换成了缓存：得让用户知道「现在看到的是旧内容」，
        // 否则会把过期评论当成最新状态去点赞/回复
        notifyFallbackShown()
        currentWebView.settings.configureOfflineResourceLoading(true)
        currentWebView.removeJavascriptInterface(nameJava)
        currentWebView.removeJavascriptInterface(nameSource)
        currentWebView.removeJavascriptInterface(nameCache)
        currentWebView.loadDataWithBaseURL(
            currentWebView.url ?: "https://localhost/",
            html,
            "text/html",
            "utf-8",
            null
        )
        launchBackgroundRefreshAfterFallback(rawHtml)
    }

    private fun launchBackgroundRefreshAfterFallback(existingHtml: String) {
        val book = reviewResourceBook ?: return
        val chapterUrl = snapshotChapterUrl?.takeIf { it.isNotBlank() } ?: return
        val buttonSrc = snapshotButtonSrc?.takeIf { it.isNotBlank() } ?: return
        val bookSource = source as? io.legado.app.data.entities.BookSource ?: return
        val lease = requestLifecycle?.takeIf(::ownsLease) ?: return
        val refreshUrl = currentWebView.url
            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: arguments?.getString("url").orEmpty()
        lease.scope.launch(IO) {
            val refreshed = try {
                BookImgClick.fetchOnlineHtml(refreshUrl, bookSource)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                AppLog.put("评论后台续载失败：$refreshUrl", error)
                null
            } ?: run {
                AppLog.putDebug("评论后台续载没有获取到 HTML：$refreshUrl")
                return@launch
            }
            val (cardCount, replyCount) = withContext(Dispatchers.Default) {
                ReviewSnapshotRefreshPolicy.countCardsAndReplies(refreshed.second)
            }
            val canOfferUpdate = withContext(Dispatchers.Default) {
                ReviewSnapshotRefreshPolicy.shouldOverwriteSnapshot(
                    existingHtml,
                    cardCount,
                    replyCount,
                    AppConfig.cacheReviewReplies,
                )
            }
            if (!canOfferUpdate) {
                AppLog.putDebug("评论后台续载内容未通过卡数门，不展示更新提示：$refreshUrl")
                return@launch
            }
            withContext(Dispatchers.Main) {
                if (!ownsLease(lease) || !isAdded || isHidden || displayingErrorPage) return@withContext
                pendingNetworkRefresh = refreshed
                showUpdateBanner()
            }
        }
    }

    /**
     * 提示「现在显示的是本地缓存快照」。
     *
     * 只在第一次切换时提示：网络优先模式下超时与 onReceivedError 可能先后触发，
     * 重复弹 toast 会更像故障而不是说明。
     */
    /**
     * 快照来源标识：显示的是缓存快照时浮出「快照」徽章，
     * 让用户知道当前看到的不是实时内容（尤其 SNAPSHOT_FIRST 缓存秒开或网络失败兜底的场景）。
     * 在线覆盖后收起。
     */
    private fun updateSourceBadge() {
        val badge = currentBinding?.reviewSourceBadge ?: return
        if (displayingSnapshotHtml && !displayingErrorPage) {
            val base = if (snapshotSavedAt > 0L) {
                val relative = DateUtils.getRelativeTimeSpanString(
                    snapshotSavedAt,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS,
                )
                getString(R.string.review_snapshot_badge_with_age, relative)
            } else {
                getString(R.string.review_snapshot_badge)
            }
            // 超过保鲜期（TTL>0 且 savedAt 有效）才标「已过期」；
            // savedAt=0 说明抓取时间未知，不武断标记
            val stale = snapshotSavedAt > 0L && ReviewWindowPrefetcher.isStale(
                snapshotSavedAt, System.currentTimeMillis(), AppConfig.reviewSnapshotTtlDays
            )
            badge.text = if (stale) {
                base + getString(R.string.review_snapshot_badge_stale_suffix)
            } else {
                base
            }
            badge.visible()
        } else {
            badge.gone()
        }
    }

    private fun notifyFallbackShown() {
        if (fallbackNoticeShown) return
        fallbackNoticeShown = true
        activity?.toastOnUi(getString(R.string.review_fallback_snapshot_toast))
    }

    private fun saveImage(webPic: String) {
        val path = ACache.get().getAsString(imagePathKey)
        if (path.isNullOrEmpty()) {
            selectSaveFolder(webPic)
        } else {
            saveImage(webPic, path.toUri())
        }
    }

    private fun selectSaveFolder(webPic: String?) {
        val lease = requestLifecycle ?: return
        val page = lease.currentPage() ?: return
        if (!ownsPage(lease, page)) return
        val default = arrayListOf<SelectItem<Int>>()
        val path = ACache.get().getAsString(imagePathKey)
        if (!path.isNullOrEmpty()) {
            default.add(SelectItem(path, -1))
        }
        pendingImageSave = lease to page
        selectImageDir.launch {
            otherActions = default
            value = webPic
        }
    }

    private fun saveImage(webPic: String?, uri: Uri) {
        webPic ?: return
        val lease = requestLifecycle ?: return
        val page = lease.currentPage() ?: return
        if (!ownsPage(lease, page)) return
        val context = requireContext()
        Coroutine.async(page.scope) {
            val fileName = "${AppConst.fileNameFormat.format(Date(System.currentTimeMillis()))}.jpg"
            val byteArray = webData2bitmap(webPic) ?: throw NoStackTraceException("NULL")
            uri.writeBytes(context, fileName, byteArray)
        }.onError {
            if (!ownsPage(lease, page)) return@onError
            ACache.get().remove(imagePathKey)
            context.toastOnUi(appCtx.getString(R.string.ui_main_failed_save_image, it.localizedMessage))
        }.onSuccess {
            if (ownsPage(lease, page)) context.toastOnUi(appCtx.getString(R.string.ra_cfg_saved))
        }
    }

    private suspend fun webData2bitmap(data: String): ByteArray? {
        return if (URLUtil.isValidUrl(data)) {
            imageHttpClient.newCallResponseBody {
                url(data)
            }.bytes()
        } else {
            Base64.decode(data.split(",").toTypedArray()[1], Base64.DEFAULT)
        }
    }

    private fun notifyDismissAction() {
        if (dismissActionNotified) return
        dismissActionNotified = true
        onDismissAction?.invoke()
        onDismissAction = null
    }

    private fun releaseReviewPrefetchPause() {
        if (!pausesReviewPrefetch) return
        pausesReviewPrefetch = false
        ReviewWindowPrefetcher.setWindowPrefetchPaused(false)
    }

    override fun onDestroyView() {
        releaseReviewPrefetchPause()
        pendingNetworkRefresh = null
        displayedDocumentHtml = null
        closeViewRequests()
        cancelFallbackTimeout()
        cancelLoadingTimers()
        customWebViewCallback?.onCustomViewHidden()
        customWebViewCallback = null
        isFullScreen = false
        binding.customWebView.removeAllViews()
        dialog?.keepScreenOn(false)
        if (ownsPooledWebView) {
            resetWebViewPresentationState()
            ownsPooledWebView = false
            webViewSession?.detachForReuse(pooledWebView) ?: WebViewPool.release(pooledWebView)
        }
        notifyDismissAction()
        originOrientation?.let {
            activity?.requestedOrientation = it
        }
        originOrientation = null
        cachedBottomSheet = null
        cachedBehavior = null
        pendingConfig = null
        pendingConfigFirst = false
        pendingImageSave = null
        source = null
        preloadJs = null
        currentBinding = null
        super.onDestroyView()
    }

    override fun onDismiss(dialog: DialogInterface) {
        releaseReviewPrefetchPause()
        if (dialog === this.dialog) {
            closeViewRequests()
            notifyDismissAction()
        }
        super.onDismiss(dialog)
    }

    override fun onDestroy() {
        // Configuration changes recreate the Fragment from its arguments. Keep
        // the files in that case so the restored dialog can read them again.
        if (activity?.isChangingConfigurations != true) {
            WebViewHtmlStore.delete(htmlFileReference)
            WebViewHtmlStore.delete(fallbackHtmlFileReference)
        }
        super.onDestroy()
    }

    override fun upConfig(config: String) {
        val lease = requestLifecycle ?: return
        val page = lease.currentPage() ?: return
        page.scope.launch(Dispatchers.Main) {
            if (!ownsPage(lease, page)) return@launch
            try {
                GSON.fromJsonObject<Config>(config).getOrThrow().let { config ->
                    submitConfig(config)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppLog.put("config err", error)
            }
        }
    }

    /**
     * 失败页的三个按钮：重试 / 关闭 / 复制详情。
     *
     * 与 [JSInterface] 同一套约定：持有 WebView 回调线程 → 切主线程 → 校验 lease，
     * 只保留弱引用，避免失败页把对话框钉在 WebView 的 JS 桥里。
     */
    @Suppress("unused")
    private class ReviewErrorBridge(
        dialog: BottomWebViewDialog,
        lease: WebViewRequestLifecycle
    ) {
        private val dialogRef: WeakReference<BottomWebViewDialog> = WeakReference(dialog)

        // lease 也只持弱引用：桥对象会随 WebView 池化复用长期存活，
        // 强引用会把已销毁 Fragment 的 lifecycleScope 钉在池里。
        private val leaseRef: WeakReference<WebViewRequestLifecycle> = WeakReference(lease)

        @JavascriptInterface
        fun retry() {
            val fra = dialogRef.get() ?: return
            val lease = leaseRef.get() ?: return
            val page = lease.currentPage() ?: return
            page.scope.launch(Dispatchers.Main) {
                if (!fra.ownsPage(lease, page)) return@launch
                fra.retryInitialLoad()
            }
        }

        @JavascriptInterface
        fun close() {
            val fra = dialogRef.get() ?: return
            fra.mHandler.post {
                if (fra.isAdded) fra.dismissAllowingStateLoss()
            }
        }

        /**
         * 复制失败页的技术细节。
         *
         * 在 JS 桥线程被调用，真正的剪贴板写入切到主线程；返回值只代表「已经受理」，
         * 让按钮文案当场变成「已复制」——为了一次成功的写入把 JS 线程阻塞住换来的
         * 精确性并不值得（剪贴板写入不会失败，除非系统剪贴板服务不可用）。
         */
        @JavascriptInterface
        fun copy(): Boolean {
            val fra = dialogRef.get() ?: return false
            val detail = fra.errorPageDetail ?: return false
            if (fra.activity == null || !fra.isAdded) return false
            fra.mHandler.post {
                val ctx = fra.activity ?: return@post
                val manager = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    ?: return@post
                manager.setPrimaryClip(
                    ClipData.newPlainText(ctx.getString(R.string.review_error_detail), detail)
                )
                // Android 13+ 系统自带剪贴板浮层，再弹一个 toast 就是两条提示
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    ctx.toastOnUi(R.string.review_error_copied)
                }
            }
            return true
        }
    }

    @Suppress("unused")
    private class JSInterface(
        dialog: BottomWebViewDialog,
        private val lease: WebViewRequestLifecycle
    ) {
        private val dialogRef: WeakReference<BottomWebViewDialog> = WeakReference(dialog)

        @JavascriptInterface
        fun lockOrientation(orientation: String) {
            val fra = dialogRef.get() ?: return
            val page = lease.currentPage() ?: return
            page.scope.launch(Dispatchers.Main) {
                if (!fra.ownsPage(lease, page)) return@launch
                val ctx = fra.activity ?: return@launch
                if (fra.isFullScreen && fra.dialog?.isShowing == true) {
                    ctx.requestedOrientation = when (orientation) {
                        "portrait", "portrait-primary" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        "portrait-secondary" -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
                        "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE //横屏且受重力控制正反
                        "landscape-primary" -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE //正向横屏
                        "landscape-secondary" -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE //反向横屏
                        "any", "unspecified" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }
            }
        }

        @JavascriptInterface
        fun onCloseRequested() {
            val fra = dialogRef.get() ?: return
            val page = lease.currentPage() ?: return
            page.scope.launch(Dispatchers.Main) {
                if (fra.ownsPage(lease, page) && fra.dialog?.isShowing == true) {
                    fra.dismiss()
                }
            }
        }
    }

    @Keep
    data class Config(
        // 底部弹窗状态相关配置
        var state: Int? = null, // 设置弹窗的初始状态： 3 STATE_EXPANDED(展开) 、 4 STATE_COLLAPSED(折叠) 、 5 STATE_HIDDEN(隐藏) 、 6 STATE_HALF_EXPANDED(半展开)
        var peekHeight: Int? = null, // 设置折叠状态下的高度（像素）
        var isHideable: Boolean? = null, // 设置弹窗是否可以通过向下拖拽隐藏
        var skipCollapsed: Boolean? = null, // 设置是否跳过折叠状态，下滑对话框时直接关闭
        var setHalfExpandedRatio: Float? = null, // 设置半展开状态的比例（0.0-1.0），相对于父容器的高度
        var setExpandedOffset: Int? = null, // 设置完全展开状态时顶部距离父容器顶部的偏移量（像素）
        var setFitToContents: Boolean? = null, // 设置展开时的高度计算方式true（默认值）自适应内容、false 固定比例

        // 交互行为相关配置
        var isDraggable: Boolean? = null, // 设置弹窗是否可以通过拖拽交互
        var isDraggableOnNestedScroll: Boolean? = null, //是否允许webview滚动控制折叠展开  默认值为true允许
        var significantVelocityThreshold: Int? = null, // 设置判定为快速滑动的速度阈值（像素/秒）
        var hideFriction: Float? = null, // 设置隐藏时的摩擦系数，影响拖拽回弹效果（0.0-1.0）

        // 视觉和布局相关配置
        var maxWidth: Int? = null, // 设置弹窗的最大宽度（像素）
        var maxHeight: Int? = null, // 设置弹窗的最大高度（像素）
        var isGestureInsetBottomIgnored: Boolean? = null, // 是否忽略系统手势区域（如下方的导航条）
        var expandedCornersRadius: Float? = null, // 展开状态的圆角半径

        // 无障碍功能相关配置
        var setUpdateImportantForAccessibilityOnSiblings: Boolean? = null, // 设置是否在弹窗展开时更新兄弟视图的无障碍重要性

        // 背景相关配置
        var backgroundDimAmount: Float? = null, // 背景遮罩透明度（0.0-1.0）
        var shouldDimBackground: Boolean? = null, // 是否显示背景遮罩

        // WebView特定配置
        var webViewInitialScale: Int? = null, // WebView初始缩放比例 默认100
        var webViewCacheMode: Int? = null, // WebView缓存模式： -1 LOAD_DEFAULT 、 1 LOAD_NO_CACHE 、 2 LOAD_CACHE_ONLY 、 3 LOAD_CACHE_ELSE_NETWORK

        // 生命周期配置
        var dismissOnTouchOutside: Boolean? = null, // 点击外部是否关闭弹窗

        // 性能优化配置
        var hardwareAccelerated: Boolean? = null, // 是否启用硬件加速
        var isNestedScrollingEnabled: Boolean? = null, // 是否启用嵌套滚动

        // 响应式设计相关配置
        var widthPercentage: Float? = null, // 弹窗宽度占屏幕宽度的百分比（0.0-1.0）
        var heightPercentage: Float? = null, // 弹窗高度占屏幕高度的百分比（0.0-1.0）
        var responsiveBreakpoint: Int? = null, // 响应式断点（像素），小于此宽度时使用移动端布局
        var dialogHeight: Int? = null, //弹窗高度（像素），默认为-1（父容器最大高度）、-2（最大内容高度）

        //阅读功能自定义配置
        var longClickSaveImg : Boolean? = null, //是否启用长按图片保存功能，默认启用
        var scrollNoDraggable : Boolean? = null, //网页有滚动时禁止对话框拖拽，默认启用
    )

    private inner class CustomWebChromeClient(
        private val lease: WebViewRequestLifecycle
    ) : WebChromeClient() {
        override fun getDefaultVideoPoster(): Bitmap {
            return super.getDefaultVideoPoster() ?: createBitmap(100, 100)
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (!ownsLease(lease)) {
                callback?.onCustomViewHidden()
                return
            }
            originOrientation = activity?.requestedOrientation //先记录原始方向，避免被js控制的影响
            isFullScreen = true
            binding.webViewContainer.invisible()
            binding.customWebView.addView(view)
            customWebViewCallback = callback
            dialog?.keepScreenOn(true)
            behavior?.state = BottomSheetBehavior.STATE_EXPANDED
        }

        override fun onHideCustomView() {
            if (!ownsLease(lease)) return
            originOrientation?.let {
                activity?.requestedOrientation = it
                originOrientation = null
            }
            isFullScreen = false
            binding.webViewContainer.visible()
            binding.customWebView.removeAllViews()
            customWebViewCallback = null
            dialog?.keepScreenOn(false)
        }

        /* 覆盖window.close() */
        override fun onCloseWindow(window: WebView?) {
            if (ownsLease(lease)) dismiss()
        }

        /**
         * 主文档进度：只用来喂看门狗的停滞判定（见 [loadWatchdogRunnable]）。
         * 骨架显隐仍由首帧可见/页面就绪决定，进度 100% 不等于内容已经画出来。
         */
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            if (!ownsLease(lease)) return
            onLoadProgress(newProgress)
        }

        /* 监听网页日志 */
        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            if (!ownsLease(lease)) return false
            if (!AppConfig.recordLog) return false
            val source = source ?: return false
            val messageLevel = consoleMessage.messageLevel().name
            val message = consoleMessage.message()
            AppLog.put(
                "${source.getTag()}${messageLevel}: $message",
                NoStackTraceException("\n${message}\n- Line ${consoleMessage.lineNumber()} of ${consoleMessage.sourceId()}")
            )
            return true
        }
    }

    private inner class CustomWebViewClient(
        private val lease: WebViewRequestLifecycle
    ) : WebViewClient() {
        private val documentPreloadJs = preloadJs
        private var firstDocumentStarted = false

        override fun shouldOverrideUrlLoading(
            view: WebView?, request: WebResourceRequest?
        ): Boolean {
            if (!ownsLease(lease) || view !== currentWebView) return true
            request?.let {
                return shouldOverrideUrlLoading(it.url)
            }
            return true
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION", "KotlinRedundantDiagnosticSuppress")
        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            if (!ownsLease(lease) || view !== currentWebView) return true
            url?.let {
                return shouldOverrideUrlLoading(it.toUri())
            }
            return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (!ownsLease(lease) || view !== currentWebView) return
            // The initial load already owns the lease's first page. Only a later
            // navigation invalidates that document's outstanding bridge requests.
            if (firstDocumentStarted) lease.startPage() else firstDocumentStarted = true
            if (needClearHistory) {
                needClearHistory = false
                currentWebView.clearHistory() //清除历史
            }
            super.onPageStarted(view, url, favicon)
            pendingMainFrameError = null
            currentWebView.evaluateJavascript(basicJs, null)
            // 网络优先：主框架开始加载时启动真正的超时定时任务
            scheduleFallbackTimeout()
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (view == null || !ownsLease(lease) || view !== currentWebView) return
            handlePageReady(view, url, lease)
        }

        /**
         * 首帧已经绘制出来：这是隐藏骨架屏最准确的时机（内容真的可见了），
         * 比 onPageFinished 更早，用户不会看到「骨架闪一下再变内容」。
         */
        override fun onPageCommitVisible(view: WebView?, url: String?) {
            super.onPageCommitVisible(view, url)
            if (!ownsLease(lease) || view !== currentWebView) return
            // 只要有内容画出第一帧，就说明主框架其实是可用的
            // （曾收到过 ERR_ABORTED 之类可恢复错误的页面会走到这里），
            // 此时不该再拿失败页去覆盖它，看门狗与慢加载提示也一并收掉。
            pendingMainFrameError = null
            cancelLoadingTimers()
            hideLoadingSkeleton()
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onReceivedError(
            view: WebView?,
            errorCode: Int,
            description: String?,
            failingUrl: String?
        ) {
            super.onReceivedError(view, errorCode, description, failingUrl)
            if (!ownsLease(lease)) return
            if (fallbackHtml != null && !fallbackApplied) {
                applyFallbackSnapshot()
                return
            }
            // 老回调在部分 ROM 上连子资源失败也会报上来（API 23 以下没有
            // isForMainFrame 可用）。只认「失败的正是当前主文档」这一种，
            // 否则图片挂了也会被换成一整页错误提示。
            if (failingUrl == null || failingUrl != view?.url) return
            rememberMainFrameError(description)
        }

        @RequiresApi(Build.VERSION_CODES.M)
        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: android.webkit.WebResourceError?
        ) {
            super.onReceivedError(view, request, error)
            if (!ownsLease(lease) || request?.isForMainFrame != true) return
            if (fallbackHtml != null && !fallbackApplied) {
                applyFallbackSnapshot()
                return
            }
            rememberMainFrameError(error?.description?.toString())
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?
        ) {
            super.onReceivedHttpError(view, request, errorResponse)
            if (!ownsLease(lease) || request?.isForMainFrame != true) return
            val code = errorResponse?.statusCode ?: return
            if (fallbackHtml != null && !fallbackApplied) {
                applyFallbackSnapshot()
                return
            }
            // 4xx/5xx：站点活着但评论页拿不到，与网络层错误一样交给
            // onPageFinished 统一渲染失败页（detail 里能看到状态码）
            rememberMainFrameError("HTTP $code")
        }

        /**
         * 记下主框架错误，交给 onPageFinished 统一决定是否渲染失败页。
         *
         * 有缓存快照时前面已经切快照了；已经在显示快照（离线内容）或失败页时
         * 更不能覆盖——那会把「已经能看的内容」换成错误提示。
         */
        private fun rememberMainFrameError(description: String?) {
            if (displayingSnapshotHtml || displayingErrorPage) return
            pendingMainFrameError = description ?: "net::ERR_UNKNOWN"
        }

        private fun shouldOverrideUrlLoading(url: Uri): Boolean {
            val page = lease.currentPage() ?: return true
            if (!ownsPage(lease, page)) return true
            return when (BottomWebViewPolicy.decideUrlLoad(url.scheme)) {
                BottomWebViewPolicy.UrlLoadAction.OPEN_IN_APP -> false
                BottomWebViewPolicy.UrlLoadAction.IMPORT_LEGADO_URI -> {
                    startActivity<OnLineImportActivity> {
                        data = url
                    }
                    true
                }

                BottomWebViewPolicy.UrlLoadAction.ASK_EXTERNAL -> {
                    binding.root.longSnackbar(R.string.jump_to_another_app, R.string.confirm) {
                        if (ownsPage(lease, page)) activity?.openUrl(url)
                    }
                    true
                }
            }
        }

        override fun onReceivedSslError(
            view: WebView?, handler: SslErrorHandler?, error: SslError?
        ) {
            if (ownsLease(lease) && view === currentWebView) {
                WebViewSslHelper.handleForegroundSslError(activity as? AppCompatActivity, handler, error)
            } else {
                handler?.cancel()
            }
        }

        @Volatile
        private var jsInjected = false
        override fun shouldInterceptRequest(
            view: WebView, request: WebResourceRequest
        ): WebResourceResponse? {
            if (!ownsLease(lease) || view !== currentWebView) return cancelledResponse()
            val url = request.url.toString()
            // 离线纯文降级渲染（仅使用快照/快照兜底）：仅允许 data: 内联内容，拦截外部 http/https 资源
            if (BottomWebViewPolicy.shouldBlockOfflineRequest(request.url.scheme, offlineMode)) {
                return cancelledResponse()
            }
            if (request.isForMainFrame) {
                if (!documentPreloadJs.isNullOrEmpty()) {
                    jsInjected = false
                    if (url.startsWith("data:text/html;") || request.method == "POST") {
                        return super.shouldInterceptRequest(view, request)
                    }
                    return try {
                        runBlocking(lease.scope.coroutineContext + IO) {
                            withTimeoutOrNull(PRELOAD_INTERCEPT_TIMEOUT_MS) {
                                getModifiedContentWithJs(url, request)
                            } ?: super.shouldInterceptRequest(view, request)
                        }
                    } catch (_: CancellationException) {
                        // WebView's synchronous interception API has no cancellation
                        // channel. Do not restart a cancelled request via the network.
                        cancelledResponse()
                    }
                }
            } else if (!jsInjected && url == nameUrl) {
                jsInjected = true
                if (offlineMode) {
                    return WebResourceResponse(
                        "text/javascript",
                        "utf-8",
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                val preloadJs = documentPreloadJs ?: ""
                val injection = WebJsExtensions.buildInjectionScript(webJsBridgeToken)
                return WebResourceResponse(
                    "text/javascript",
                    "utf-8",
                    ByteArrayInputStream("(() => {$injection\n$preloadJs\n})();".toByteArray())
                )
            }
            return super.shouldInterceptRequest(view, request)
        }

        private fun cancelledResponse() = WebResourceResponse(
            "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
        )

        private fun emptyResponse() = cancelledResponse()
        private val webCookieManager by lazy { android.webkit.CookieManager.getInstance() }
        private suspend fun getModifiedContentWithJs(url: String, request: WebResourceRequest): WebResourceResponse? {
            try {
                val cookie = webCookieManager.getCookie(url)
                val res = okHttpClient.newCallResponse {
                    url(url)
                    method(request.method, null)
                    if (!cookie.isNullOrEmpty()) {
                        addHeader("Cookie", cookie)
                    }
                    request.requestHeaders?.forEach { (key, value) ->
                        addHeader(key, value)
                    }
                }
                res.use {
                    kotlin.coroutines.coroutineContext.ensureActive()
                    if (!ownsLease(lease)) {
                        return cancelledResponse()
                    }
                    res.headers("Set-Cookie").forEach { setCookie ->
                        webCookieManager.setCookie(url, setCookie)
                    }
                    val body = res.body
                    val contentType = body.contentType()
                    val mimeType = contentType?.toString()?.substringBefore(";") ?: "text/html"
                    val charset = contentType?.charset() ?: Charsets.UTF_8
                    val charsetSre = charset.name()
                    val bodyText = body.text().let { originalText ->
                        val headIndex = originalText.indexOf("<head", ignoreCase = true)
                        if (headIndex >= 0) {
                            val closingHeadIndex = originalText.indexOf('>', startIndex = headIndex)
                            if (closingHeadIndex >= 0) {
                                val insertPos = closingHeadIndex + 1
                                StringBuilder(originalText).insert(insertPos, JS_URL).toString()
                            } else {
                                originalText
                            }
                        } else {
                            originalText
                        }
                    }
                    return WebResourceResponse(
                        mimeType,
                        charsetSre,
                        ByteArrayInputStream(bodyText.toByteArray(charset))
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return null
            }
        }
    }

}
