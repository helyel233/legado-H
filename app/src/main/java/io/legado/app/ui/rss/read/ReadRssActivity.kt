package io.legado.app.ui.rss.read

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.content.res.Configuration
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.SystemClock
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.size
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import com.script.rhino.runScriptWithContext
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppConst.imagePathKey
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.ui.browser.WebViewShellBinding
import io.legado.app.help.webView.WebJsExtensions
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.http.CookieManager
import io.legado.app.help.http.WebViewSslHelper
import io.legado.app.help.http.readingHttpClient as okHttpClient
import io.legado.app.help.http.text
import io.legado.app.data.entities.RssSource
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.ui.association.OnLineImportActivity
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.rss.favorites.RssFavoritesDialog
import io.legado.app.utils.ACache
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.gone
import io.legado.app.utils.invisible
import io.legado.app.utils.isTrue
import io.legado.app.utils.keepScreenOn
import io.legado.app.utils.longSnackbar
import io.legado.app.utils.openUrl
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.setTintMutate
import io.legado.app.utils.share
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.startActivity
import io.legado.app.utils.textArray
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.toggleSystemBar
import io.legado.app.utils.visible
import org.apache.commons.text.StringEscapeUtils
import org.jsoup.Jsoup
import splitties.views.bottomPadding
import java.io.ByteArrayInputStream
import java.util.regex.PatternSyntaxException
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.rss.article.ReadRecordDialog
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.widget.TitleBar
import io.legado.app.utils.StartActivityContract
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import androidx.core.net.toUri
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.webView.WebJsExtensions.Companion.basicJs
import io.legado.app.help.webView.WebJsExtensions.Companion.nameBasic
import io.legado.app.help.webView.WebJsExtensions.Companion.nameCache
import io.legado.app.help.webView.WebJsExtensions.Companion.nameJava
import io.legado.app.help.webView.WebJsExtensions.Companion.nameSource
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.webView.PooledWebView
import io.legado.app.help.webView.WebJsExtensions.Companion.JS_URL
import io.legado.app.help.webView.WebJsExtensions.Companion.nameUrl
import io.legado.app.help.webView.WebViewPool
import io.legado.app.help.webView.WebViewPool.BLANK_HTML
import io.legado.app.help.webView.WebViewPool.DATA_HTML
import io.legado.app.model.Download
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import java.lang.ref.WeakReference
import splitties.systemservices.powerManager
import java.net.URLDecoder
import androidx.core.graphics.createBitmap

/**
 * rss阅读界面
 */
class ReadRssActivity : VMBaseActivity<WebViewShellBinding, ReadRssViewModel>(),
    RssFavoritesDialog.Callback,
    RssTypographyDialog.Callback {

    override val binding by lazy { WebViewShellBinding.create(this) }
    override val viewModel by viewModels<ReadRssViewModel>()

    private lateinit var pooledWebView: PooledWebView
    private lateinit var currentWebView: WebView

    private var starMenuItem: MenuItem? = null
    private var ttsMenuItem: MenuItem? = null
    private var isFullscreen = false
    private var wasScreenOff = false
    private var customWebViewCallback: WebChromeClient.CustomViewCallback? = null
    private var interfaceInjected: String? = null
    private var webJsBridgeToken: String = WebJsExtensions.newBridgeToken()
    private var needClearHistory = true
    private var restoredArticleKey: String? = null
    private var pendingScrollRetry: Runnable? = null
    private var switchingArticle by mutableStateOf(false)
    private lateinit var adjacentNavView: ComposeView
    private val selectImageDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            ACache.get().put(imagePathKey, uri.toString())
            viewModel.saveImage(it.value, uri)
        }
    }
    private val rssJsExtensions by lazy { RssJsExtensions(this, viewModel.rssSource) }

    private val refreshNameList: MutableList<String> by lazy { mutableListOf() }
    private fun refresh() {
        if (viewModel.rssSource?.singleUrl == true) {
            currentWebView.reload()
            return
        }
        currentWebView.title?.let {
            refreshNameList.add(it)
        }
        viewModel.rssArticle?.let {
            start(this@ReadRssActivity,true, it.origin, it.title, it.link)
        } ?: run {
            viewModel.initData(intent)
        }
    }
    private val editSourceResult = registerForActivityResult(
        StartActivityContract(RssSourceEditActivity::class.java)
    ) {
        if (it.resultCode == RESULT_OK) {
            refresh()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        // acquire 失败（WebView 创建异常）时不能留半初始化状态，直接结束本页
        val acquired = runCatching { WebViewPool.acquire(this) }.getOrNull()
        if (acquired == null) {
            toastOnUi(R.string.error)
            finish()
            return
        }
        pooledWebView = acquired
        currentWebView = pooledWebView.realWebView
        binding.webViewContainer.addView(currentWebView)
        viewModel.upStarMenuData.observe(this) { upStarMenu() }
        viewModel.upTtsMenuData.observe(this) { upTtsMenu(it) }
        viewModel.upTitleData.observe(this) { binding.titleBar.title = it }
        initView()
        applyTitleBarGlass()
        initWebView()
        initLiveData()
        viewModel.initData(intent)
        currentWebView.clearHistory()
        onBackPressedDispatcher.addCallback(this) {
            if (binding.customWebView.size > 0) { //关闭全屏
                customWebViewCallback?.onCustomViewHidden()
                return@addCallback
            }
            if (currentWebView.canGoBack()) {
                val list = currentWebView.copyBackForwardList() //获取历史列表
                val size = list.size
                if (size == 1) {
                    finish()
                    return@addCallback
                }
                val currentIndex = list.currentIndex
                val currentItem = list.currentItem
                val currentUrl = currentItem?.originalUrl ?: BLANK_HTML
                val currentTitle = currentItem?.title
                //从后往前找，找到第一个不同链接的页面，计算需要回退多少步 避免刷新后导致返回不灵
                var steps = 1
                for (i in currentIndex - 1 downTo 0) {
                    val item = list.getItemAtIndex(i)
                    val itemTitle = item.title
                    val index = refreshNameList.indexOf(itemTitle)
                    if (index != -1) {
                        refreshNameList.removeAt(index)
                        steps++
                        continue
                    }
                    val itemUrl = item.originalUrl
                    if (itemUrl == BLANK_HTML) {
                        finish()
                        return@addCallback
                    }
                    if (itemUrl != currentUrl || itemTitle != currentTitle) {
                        break
                    }
                    if (currentUrl == DATA_HTML) {
                        break
                    }
                    steps++
                }
                if (steps == size) {
                    finish()
                    return@addCallback
                }
                currentWebView.goBackOrForward(-steps)
                return@addCallback
            }
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        saveCurrentReadProgress()
        cancelPendingScrollRetry()
        restoredArticleKey = null
        binding.progressBar.visible()
        binding.progressBar.setDurProgress(30)
        setIntent(intent)
        viewModel.initData(intent)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("SwitchIntDef")
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        when (newConfig.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }

            Configuration.ORIENTATION_PORTRAIT -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                window.addFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
            }
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.rss_read, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        starMenuItem = menu.findItem(R.id.menu_rss_star)
        ttsMenuItem = menu.findItem(R.id.menu_aloud)
        menu.findItem(R.id.menu_rss_no_img_iframe)?.isChecked = AppConfig.rssNoImgIframe
        upStarMenu()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        menu.findItem(R.id.menu_login)?.isVisible = !viewModel.rssSource?.loginUrl.isNullOrBlank()
        return super.onMenuOpened(featureId, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_rss_refresh -> refresh()

            R.id.menu_rss_typography -> {
                val isCustomStyle = (viewModel.rssSource?.articleStyle ?: 0) >= 2
                showDialogFragment(RssTypographyDialog(isCustomStyle))
            }

            R.id.menu_rss_no_img_iframe -> {
                AppConfig.rssNoImgIframe = !AppConfig.rssNoImgIframe
                item.isChecked = AppConfig.rssNoImgIframe
                toastOnUi(
                    if (AppConfig.rssNoImgIframe) R.string.rss_no_img_iframe_on
                    else R.string.rss_no_img_iframe_off
                )
            }

            R.id.menu_rss_star -> {
                if (viewModel.rssArticle != null) {
                    viewModel.addFavorite()
                    viewModel.rssArticle?.let {
                        showDialogFragment(RssFavoritesDialog(it))
                    }
                } else {
                    // 网页态（无文章对象）：切换收藏当前网页，已收藏则取消
                    // （仅支持 http/https，过滤 data:/about: 等内部地址）
                    val url = currentWebView.url?.takeIf { it.startsWith("http", true) }
                    if (url == null) {
                        toastOnUi(R.string.null_url)
                    } else {
                        viewModel.toggleWebFavorite(url, currentWebView.title) { added ->
                            toastOnUi(if (added) R.string.in_favorites else R.string.out_favorites)
                        }
                    }
                }
            }

            R.id.menu_share_it -> {
                currentWebView.url?.let {
                    share(it)
                } ?: viewModel.rssArticle?.let {
                    share(it.link)
                } ?: toastOnUi(R.string.null_url)
            }

            R.id.menu_aloud -> readAloud()
            R.id.menu_login -> startActivity<SourceLoginActivity> {
                putExtra("type", "rssSource")
                putExtra("key", viewModel.rssSource?.sourceUrl)
            }

            R.id.menu_browser_open -> currentWebView.url?.let {
                openUrl(it)
            } ?: toastOnUi("url null")
            R.id.menu_edit_source -> viewModel.rssSource?.sourceUrl?.let {
                editSourceResult.launch {
                    putExtra("sourceUrl", it)
                }
            }
            R.id.menu_log -> showDialogFragment<AppLogDialog>()
            R.id.menu_read_record -> showDialogFragment(ReadRecordDialog(viewModel.rssSource?.sourceUrl))
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun updateFavorite(title: String?, group: String?) {
        viewModel.rssArticle?.let {
            if (title != null) {
                it.title = title
            }
            if (group != null) {
                it.group = group
            }
        }
        viewModel.updateFavorite()
    }

    override fun deleteFavorite() {
        viewModel.delFavorite()
    }

    override fun onRssTypographyChanged(config: RssTypographyConfig) {
        if (supportsReaderTypography()) {
            currentWebView.evaluateJavascript(
                RssReaderTypography.buildLiveUpdateJs(config),
                null
            )
        }
    }

    private fun supportsReaderTypography(): Boolean {
        val source = viewModel.rssSource
        return (source?.articleStyle ?: 0) < 2 && source?.singleUrl != true
    }

    private fun cancelPendingScrollRetry() {
        pendingScrollRetry?.let { currentWebView.removeCallbacks(it) }
        pendingScrollRetry = null
    }

    @Suppress("DEPRECATION")
    private fun webViewContentHeightPx(view: WebView): Int {
        val scale = view.scale.takeIf { it > 0f } ?: resources.displayMetrics.density
        return (view.contentHeight * scale).toInt()
    }

    private fun currentScrollPermyriad(): Int {
        return ReadRssViewModel.toPermyriad(
            scrollY = currentWebView.scrollY,
            contentHeightPx = webViewContentHeightPx(currentWebView),
            viewportHeightPx = currentWebView.height
        )
    }

    private fun saveCurrentReadProgress() {
        if (!::currentWebView.isInitialized || !viewModel.canTrackProgress()) return
        viewModel.saveReadProgress(currentScrollPermyriad())
    }

    private fun restoreReadProgressIfNeeded(view: WebView) {
        if (!viewModel.canTrackProgress()) return
        val articleKey = viewModel.progressArticleKey() ?: return
        if (restoredArticleKey == articleKey) return
        viewModel.loadSavedDurPos { savedPos ->
            if (isFinishing || isDestroyed || restoredArticleKey == articleKey) return@loadSavedDurPos
            restoredArticleKey = articleKey
            if (savedPos <= 0) return@loadSavedDurPos
            cancelPendingScrollRetry()
            val applyScroll = {
                val targetY = ReadRssViewModel.toScrollY(
                    savedPos,
                    webViewContentHeightPx(view),
                    view.height
                )
                if (targetY > 0) view.scrollTo(0, targetY)
            }
            view.post {
                if (isFinishing || isDestroyed || viewModel.progressArticleKey() != articleKey) return@post
                if (view.contentHeight <= 0) {
                    val retry = Runnable {
                        pendingScrollRetry = null
                        if (!isFinishing && !isDestroyed && viewModel.progressArticleKey() == articleKey) {
                            applyScroll()
                        }
                    }
                    pendingScrollRetry = retry
                    view.postDelayed(retry, 200L)
                } else {
                    applyScroll()
                }
            }
        }
    }

    private fun initView() {
        adjacentNavView = ComposeView(this).apply {
            id = View.generateViewId()
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val adjacent by viewModel.adjacentState.collectAsState()
                    if ((adjacent.prev != null || adjacent.next != null) && viewModel.rssSource?.singleUrl != true) {
                        RssAdjacentNavBar(
                            prev = adjacent.prev,
                            next = adjacent.next,
                            switching = switchingArticle,
                            onPrevClick = ::switchArticleFromNav,
                            onNextClick = ::switchArticleFromNav
                        )
                    }
                }
            }
        }
        binding.llView.addView(
            adjacentNavView,
            ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            }
        )
        (binding.webViewContainer.layoutParams as? ConstraintLayout.LayoutParams)?.let { lp ->
            lp.bottomToBottom = ConstraintLayout.LayoutParams.UNSET
            lp.bottomToTop = adjacentNavView.id
            binding.webViewContainer.layoutParams = lp
        }
        binding.root.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            val typeMask = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            val insets = windowInsets.getInsets(typeMask)
            view.bottomPadding = insets.bottom
            windowInsets
        }
    }

    private fun switchArticleFromNav(article: io.legado.app.data.entities.RssArticle) {
        if (switchingArticle) return
        switchingArticle = true
        saveCurrentReadProgress()
        cancelPendingScrollRetry()
        restoredArticleKey = null
        binding.progressBar.visible()
        binding.progressBar.setDurProgress(30)
        viewModel.switchToArticle(article) {
            switchingArticle = false
        }
    }

    /**
     * 标题栏接入壁纸域玻璃。
     *
     * 本页根窗口背景就是主题壁纸（`BaseActivity` 的 `imageBg` 默认开启，`decorView`
     * 背景直接换成壁纸），标题栏这一条区域背后正是壁纸；正文 WebView 不进父容器
     * RenderNode，但这里根本不需要采样正文，与主底栏走同一条壁纸采样管线即可。
     * 圆角取 0：标题栏是贴边全宽的矩形，加圆角会在屏幕顶部两角留下缺口。
     *
     * 本页顶栏是 `opaque = true`（正文需要不透明外壳），自动 opt-in 会否掉它，所以由本页
     * 显式驱动 [TitleBar.applyControlledWallpaperGlass]；代价是**回退也归本页**：
     * 它在内部保存首次铺玻璃前的 `background` / `elevation`，solid 档 / 墨水屏 / 低内存 /
     * 无背景图时恢复原背景（含墨水屏描边）并解绑旧的位置跟踪。所以在
     * `onActivityCreated` 与每次 [onResume] 都要重判一次——上一版在这里
     * `if (SOLID) return`，于是「开玻璃 → 切 solid → 返回」会一直停在旧玻璃上。
     */
    private fun applyTitleBarGlass() {
        binding.titleBar.applyControlledWallpaperGlass(
            enabled = GlassSurface.wallpaperGlassEnabled(this) &&
                ThemeConfig.hasUsableBgImage(this),
            cornerRadiusPx = 0f
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun initWebView() {
        binding.progressBar.fontColor = accentColor
        currentWebView.webChromeClient = CustomWebChromeClient()
        //添加屏幕方向控制，网页关闭，openUI
        currentWebView.addJavascriptInterface(JSInterface(this), nameBasic)
        currentWebView.webViewClient = CustomWebViewClient()
        currentWebView.setOnLongClickListener {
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
                        when (items[index].value) {
                            "save" -> saveImage(webPic)
                            "selectFolder" -> selectSaveFolder(null)
                        }
                    }
                    return@setOnLongClickListener true
                }
            }
            return@setOnLongClickListener false
        }
        currentWebView.setDownloadListener { url, _, contentDisposition, _, _ ->
            var fileName = URLUtil.guessFileName(url, contentDisposition, null)
            fileName = URLDecoder.decode(fileName, "UTF-8")
            currentWebView.longSnackbar(fileName, getString(R.string.action_download)) {
                Download.start(this, url, fileName)
            }
        }
    }

    private fun saveImage(webPic: String) {
        val path = ACache.get().getAsString(imagePathKey)
        if (path.isNullOrEmpty()) {
            selectSaveFolder(webPic)
        } else {
            viewModel.saveImage(webPic, path.toUri())
        }
    }

    private fun selectSaveFolder(webPic: String?) {
        val default = arrayListOf<SelectItem<Int>>()
        val path = ACache.get().getAsString(imagePathKey)
        if (!path.isNullOrEmpty()) {
            default.add(SelectItem(path, -1))
        }
        selectImageDir.launch {
            otherActions = default
            value = webPic
        }
    }

    /**
     * 纯文章源(articleStyle<2)的文章态强制套一层主题纯色底：
     * 源内容自带复杂背景图时正文难以辨认，这里用 !important 盖掉
     * html/body 的背景并配套主题文字色，保证日夜主题下都有对比度。
     * 图片样式源(articleStyle>=2)保持源样式不动。
     */
    private fun buildArticleHtmlStyle(rssSource: RssSource?): String? {
        val sourceStyle = rssSource?.style
        if ((rssSource?.articleStyle ?: 0) >= 2) {
            return sourceStyle
        }
        fun Int.toCssColor(): String = String.format("#%06X", 0xFFFFFF and this)
        val bg = ThemeStore.backgroundColor(this).toCssColor()
        val fg = primaryTextColor.toCssColor()
        val link = accentColor.toCssColor()
        val solidStyle = "html,body{background-color:$bg !important;background-image:none !important;}" +
            "body{color:$fg !important;}" +
            "a{color:$link !important;}"
        return if (sourceStyle.isNullOrBlank()) {
            //传了非空 style 会跳过 clHtml 里的 img/video 默认兜底，这里一并带上
            "img{max-width:100% !important; width:auto; height:auto;}" +
                "video{object-fit:fill; max-width:100% !important; width:auto; height:auto;}" +
                solidStyle
        } else {
            sourceStyle + solidStyle
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun initLiveData() {
        viewModel.contentLiveData.observe(this) { content ->
            viewModel.rssArticle?.let {
                upWebviewSettings()
                initJavascriptInterface()
                val rssSource = viewModel.rssSource
                val baseHtml = viewModel.clHtml(content, buildArticleHtmlStyle(rssSource))
                val html = if (supportsReaderTypography()) {
                    val tag = RssReaderTypography.buildStyleTag(RssReaderTypography.currentConfig())
                    val headClose = baseHtml.indexOf("</head>", ignoreCase = true)
                    if (headClose >= 0) {
                        StringBuilder(baseHtml).insert(headClose, tag).toString()
                    } else {
                        tag + baseHtml
                    }
                } else {
                    baseHtml
                }
                val url = NetworkUtils.getAbsoluteURL(it.origin, it.link).substringBefore("@js")
                val baseUrl = if (rssSource?.loadWithBaseUrl == false) null else url
                currentWebView.loadDataWithBaseURL(
                    baseUrl, html, "text/html", "utf-8", url
                )
            }
        }
        viewModel.urlLiveData.observe(this) { urlState ->
            upWebviewSettings(urlState.getUserAgent())
            initJavascriptInterface()
            CookieManager.applyToWebView(urlState.url)
            currentWebView.loadUrl(urlState.url, urlState.headerMap)
        }
        viewModel.htmlLiveData.observe(this) { html ->
            viewModel.rssSource?.let {
                upWebviewSettings()
                initJavascriptInterface()
                val baseUrl = if (it.loadWithBaseUrl) it.sourceUrl else null
                currentWebView.loadDataWithBaseURL(
                    baseUrl, html, "text/html", "utf-8", it.sourceUrl
                )
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun upWebviewSettings(userAgent: String? = null) {
        viewModel.rssSource?.let { s ->
            currentWebView.settings.run {
                userAgentString = userAgent ?: viewModel.headerMap[AppConst.UA_NAME] ?: AppConfig.userAgent
                javaScriptEnabled = s.enableJs
                cacheMode = if (s.cacheFirst) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
            }
        }
    }

    private fun initJavascriptInterface() {
        viewModel.rssSource?.let {
            if (interfaceInjected != it.sourceUrl) {
                interfaceInjected = it.sourceUrl
                if (!viewModel.hasPreloadJs) return
                val token = WebJsExtensions.newBridgeToken()
                webJsBridgeToken = token
                val webJsExtensions = WebJsExtensions(it, this, currentWebView, bridgeToken = token)
                currentWebView.addJavascriptInterface(webJsExtensions, nameJava)
                currentWebView.addJavascriptInterface(webJsExtensions.sourceBridge, nameSource)
                currentWebView.addJavascriptInterface(webJsExtensions.cacheBridge, nameCache)
            }
        }
    }

    private fun upStarMenu() {
        starMenuItem?.isVisible = true
        if (viewModel.rssArticle == null) {
            // 网页态：rssStar 只代表当前文章的收藏，网页态一律按当前地址回查，
            // 避免残留状态导致跳转新页面后星标显示陈旧
            starMenuItem?.setIcon(R.drawable.ic_star_border)
            starMenuItem?.setTitle(R.string.out_favorites)
            upWebStarMenu()
        } else if (viewModel.rssStar != null) {
            starMenuItem?.setIcon(R.drawable.ic_star)
            starMenuItem?.setTitle(R.string.in_favorites)
        } else {
            starMenuItem?.setIcon(R.drawable.ic_star_border)
            starMenuItem?.setTitle(R.string.out_favorites)
        }
        starMenuItem?.icon?.setTintMutate(primaryTextColor)
    }

    /**
     * 网页态（无文章对象）下按当前网页地址回查收藏状态，避免星标显示与收藏库不一致
     */
    private fun upWebStarMenu() {
        if (viewModel.rssArticle != null) return
        val origin = viewModel.origin ?: return
        val url = currentWebView.url?.takeIf { it.startsWith("http", true) } ?: return
        lifecycleScope.launch(IO) {
            val starred = appDb.rssStarDao.get(origin, url) != null
            launch(Main) {
                if (viewModel.rssArticle == null &&
                    currentWebView.url == url && !isFinishing && !isDestroyed
                ) {
                    starMenuItem?.setIcon(if (starred) R.drawable.ic_star else R.drawable.ic_star_border)
                    starMenuItem?.setTitle(if (starred) R.string.in_favorites else R.string.out_favorites)
                    starMenuItem?.icon?.setTintMutate(primaryTextColor)
                }
            }
        }
    }

    private fun upTtsMenu(isPlaying: Boolean) {
        lifecycleScope.launch {
            if (isPlaying) {
                ttsMenuItem?.setIcon(R.drawable.ic_stop_black_24dp)
                ttsMenuItem?.setTitle(R.string.aloud_stop)
            } else {
                ttsMenuItem?.setIcon(R.drawable.ic_volume_up)
                ttsMenuItem?.setTitle(R.string.read_aloud)
            }
            ttsMenuItem?.icon?.setTintMutate(primaryTextColor)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun readAloud() {
        if (viewModel.tts?.isSpeaking == true) {
            viewModel.tts?.stop()
            upTtsMenu(false)
        } else {
            currentWebView.settings.javaScriptEnabled = true
            currentWebView.evaluateJavascript("document.documentElement.outerHTML") { result ->
                // 平台类型 String!，个别 ROM/无返回值场景会回传 null
                val html = StringEscapeUtils.unescapeJson(result.orEmpty())
                    .replace("^\"|\"$".toRegex(), "")
                if (html.isNotBlank()) {
                    viewModel.readAloud(
                        Jsoup.parse(html).textArray().joinToString("\n")
                    )
                }
            }
        }
    }

    override fun onPause() {
        saveCurrentReadProgress()
        super.onPause()
        if (powerManager.isInteractive) {
            wasScreenOff = false
            currentWebView.onPause()
        } else {
            wasScreenOff = true
        }
    }

    override fun onResume() {
        super.onResume()
        // 本页顶栏由 applyTitleBarGlass 受控接管，自动 opt-in 已让位：
        // 玻璃档位 / 背景图在设置页改过后，必须由这里重判才会换材质或回退。
        // 签名未变时零开销（只比一次签名）。
        applyTitleBarGlass()
        if (!wasScreenOff) {
            currentWebView.onResume()
        }
    }

    override fun onDestroy() {
        if (::currentWebView.isInitialized) {
            cancelPendingScrollRetry()
        }
        if (::pooledWebView.isInitialized) {
            WebViewPool.release(pooledWebView)
        }
        super.onDestroy()
    }


    @Suppress("unused")
    private class JSInterface(activity: ReadRssActivity) {
        private val activityRef: WeakReference<ReadRssActivity> = WeakReference(activity)
        @JavascriptInterface
        fun lockOrientation(orientation: String) {
            val ctx = activityRef.get()
            if (ctx != null && ctx.isFullscreen && !ctx.isFinishing && !ctx.isDestroyed) {
                ctx.runOnUiThread {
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
            val ctx = activityRef.get()
            if (ctx != null && !ctx.isFinishing && !ctx.isDestroyed) {
                ctx.runOnUiThread {
                    ctx.finish()
                }
            }
        }
    }

    inner class CustomWebChromeClient : WebChromeClient() {
        override fun getDefaultVideoPoster(): Bitmap {
            // 复用同一张占位图，避免每次全屏视频都新建 Bitmap
            return super.getDefaultVideoPoster() ?: defaultVideoPosterBitmap
        }

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            binding.progressBar.setDurProgress(newProgress)
            binding.progressBar.gone(newProgress == 100)
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            isFullscreen = true
            binding.llView.invisible()
            binding.customWebView.addView(view)
            customWebViewCallback = callback
            keepScreenOn(true)
            toggleSystemBar(false)
            if (viewModel.rssSource?.enableJs == false) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
            }
        }

        override fun onHideCustomView() {
            isFullscreen = false
            binding.customWebView.removeAllViews()
            binding.llView.visible()
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            keepScreenOn(false)
            toggleSystemBar(true)
        }

        /* 覆盖window.close() */
        override fun onCloseWindow(window: WebView?) {
            finish()
        }

        /* 监听网页日志 */
        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            viewModel.rssSource?.let { source ->
                if (source.showWebLog) {
                    val messageLevel = consoleMessage.messageLevel().name
                    val message = consoleMessage.message()
                    AppLog.put("${source.getTag()}${messageLevel}: $message",
                        NoStackTraceException("\n${message}\n- Line ${consoleMessage.lineNumber()} of ${consoleMessage.sourceId()}"))
                    return true
                }
            }
            return false
        }
    }

    inner class CustomWebViewClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(
            view: WebView, request: WebResourceRequest
        ): Boolean {
            return shouldOverrideUrlLoading(request.url)
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION", "KotlinRedundantDiagnosticSuppress")
        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            return shouldOverrideUrlLoading(url.toUri())
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (needClearHistory) {
                needClearHistory = false
                currentWebView.clearHistory() //清除历史
            }
            super.onPageStarted(view, url, favicon)
            currentWebView.evaluateJavascript(basicJs, null)
        }

        @Volatile
        private var jsInjected = false
        /**
         * 如果有黑名单,黑名单匹配返回空白,
         * 没有黑名单再判断白名单,在白名单中的才通过,
         * 都没有不做处理
         */
        override fun shouldInterceptRequest(
            view: WebView, request: WebResourceRequest
        ): WebResourceResponse? {
            val url = request.url.toString()
            val source = viewModel.rssSource ?: return super.shouldInterceptRequest(view, request)
            if (request.isForMainFrame) {
                if (viewModel.hasPreloadJs) {
                    jsInjected = false
                    if (url.startsWith("data:text/html;") || request.method == "POST") {
                        return super.shouldInterceptRequest(view, request)
                    }
                    // 阻塞 WebView 网络线程改写主文档，加超时上限防止慢网络/JS 卡死拖 ANR
                    return runBlocking(IO) {
                        withTimeoutOrNull(PRELOAD_INTERCEPT_TIMEOUT_MS) {
                            getModifiedContentWithJs(url, request)
                        } ?: super.shouldInterceptRequest(view, request)
                    }
                }
            } else if (!jsInjected && url == nameUrl) {
                jsInjected = true
                val preloadJs = source.preloadJs ?: ""
                val injection = WebJsExtensions.buildInjectionScript(webJsBridgeToken)
                return WebResourceResponse(
                    "text/javascript",
                    "utf-8",
                    ByteArrayInputStream("(() => {$injection\n$preloadJs\n})();".toByteArray())
                )
            }
            val blacklist = source.contentBlacklist?.splitNotBlank(",")
            if (!blacklist.isNullOrEmpty()) {
                blacklist.forEach {
                    try {
                        if (url.startsWith(it) || url.matches(it.toRegex())) {
                            return createEmptyResource()
                        }
                    } catch (e: PatternSyntaxException) {
                        AppLog.put("黑名单规则正则语法错误 源名称:${source.sourceName} 正则:$it", e)
                    }
                }
            } else {
                val whitelist = source.contentWhitelist?.splitNotBlank(",")
                if (!whitelist.isNullOrEmpty()) {
                    whitelist.forEach {
                        try {
                            if (url.startsWith(it) || url.matches(it.toRegex())) {
                                return super.shouldInterceptRequest(view, request)
                            }
                        } catch (e: PatternSyntaxException) {
                            val msg = "白名单规则正则语法错误 源名称:${source.sourceName} 正则:$it"
                            AppLog.put(msg, e)
                        }
                    }
                    return createEmptyResource()
                }
            }
            return super.shouldInterceptRequest(view, request)
        }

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
            } catch (_: Exception) {
                return null
            }
        }

        override fun onPageFinished(view: WebView, url: String) {
            super.onPageFinished(view, url)
            // 网页内跳转后按当前地址刷新星标，避免沿用上一页的收藏状态
            upStarMenu()
            view.title?.let { title ->
                if (title != url
                    && title != view.url
                    && title.isNotBlank()
                    && url != BLANK_HTML
                    && !url.contains(title)) {
                    binding.titleBar.title = title
                } else {
                    binding.titleBar.title = viewModel.upTitleData.value
                }
            }
            viewModel.rssSource?.injectJs?.let {
                if (it.isNotBlank()) {
                    view.evaluateJavascript(it, null)
                }
            }
            if (url != BLANK_HTML && url != "about:blank") {
                if (supportsReaderTypography()) {
                    view.evaluateJavascript(
                        RssReaderTypography.buildLiveUpdateJs(RssReaderTypography.currentConfig()),
                        null
                    )
                }
                restoreReadProgressIfNeeded(view)
            }
        }

        private fun createEmptyResource(): WebResourceResponse {
            return WebResourceResponse(
                "text/plain", "utf-8", ByteArrayInputStream("".toByteArray())
            )
        }

        private fun shouldOverrideUrlLoading(url: Uri): Boolean {
            viewModel.rssSource?.let { source ->
                source.shouldOverrideUrlLoading?.takeUnless(String::isNullOrBlank)?.let { js ->
                    val startTime = SystemClock.uptimeMillis()
                    val result = runCatching {
                        runScriptWithContext(lifecycleScope.coroutineContext) {
                            source.evalJS(js) {
                                put("java", rssJsExtensions)
                                put("url", url.toString())
                            }.toString()
                        }
                    }.onFailure {
                        AppLog.put("${source.getTag()}: url跳转拦截js出错", it)
                    }.getOrNull()
                    if (SystemClock.uptimeMillis() - startTime > 99) {
                        AppLog.put("${source.getTag()}: url跳转拦截js执行耗时过长")
                    }
                    if (result.isTrue()) return true
                }
            }
            return handleCommonSchemes(url)
        }

        private fun handleCommonSchemes(url: Uri): Boolean {
            return when (url.scheme) {
                "http", "https" -> false
                "legado", "yuedu" -> {
                    startActivity<OnLineImportActivity> { data = url }
                    true
                }

                else -> {
                    binding.root.longSnackbar(R.string.jump_to_another_app, R.string.confirm) {
                        openUrl(url)
                    }
                    true
                }
            }
        }

        override fun onReceivedSslError(
            view: WebView?, handler: SslErrorHandler?, error: SslError?
        ) {
            WebViewSslHelper.handleForegroundSslError(this@ReadRssActivity, handler, error)
        }

    }

    companion object {
        fun start(context: Context, singleTop: Boolean, origin: String, title: String? = null, url: String? = null, startHtml: String? = null) {
            context.startActivity<ReadRssActivity> {
                putExtra("origin", origin)
                putExtra("title", title)
                putExtra("openUrl", url)
                putExtra("startHtml", startHtml)
                if (singleTop) {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            }
        }

        /**
         * 知晓rssArticle的打开
         */
        fun start(context: Context, origin: String, title: String?, link: String, sort: String) {
            context.startActivity<ReadRssActivity> {
                putExtra("origin", origin)
                putExtra("title", title)
                putExtra("link", link)
                putExtra("sort", sort)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP) //栈顶复用
            }
        }

        private val webCookieManager by lazy { android.webkit.CookieManager.getInstance() }

        /** 主文档预加载 JS 拦截的超时上限：阻塞 WebView 网络线程，不能无限等 */
        private const val PRELOAD_INTERCEPT_TIMEOUT_MS = 15_000L

        private val defaultVideoPosterBitmap: Bitmap by lazy { createBitmap(100, 100) }
    }

}
