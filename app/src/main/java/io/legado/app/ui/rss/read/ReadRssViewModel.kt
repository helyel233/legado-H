package io.legado.app.ui.rss.read

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.webkit.URLUtil
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.script.rhino.runScriptWithContext
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppConst.imagePathKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import io.legado.app.data.entities.RssStar
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.TTS
import io.legado.app.help.config.AppConfig
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.imageHttpClient as okHttpClient
import io.legado.app.help.webView.WebJsExtensions.Companion.JS_URL
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.model.rss.Rss
import io.legado.app.utils.ACache
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.writeBytes
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import splitties.init.appCtx
import java.util.Date
import io.legado.app.R

data class AdjacentArticlesState(
    val prev: RssArticle? = null,
    val next: RssArticle? = null
)

class ReadRssViewModel(application: Application) : BaseViewModel(application) {
    var rssSource: RssSource? = null
    var rssArticle: RssArticle? = null
    var progressArticle: RssArticle? = null
    var tts: TTS? = null
    val contentLiveData = MutableLiveData<String>()
    val urlLiveData = MutableLiveData<AnalyzeUrl>()
    val htmlLiveData = MutableLiveData<String>()
    var rssStar: RssStar? = null
    val upTtsMenuData = MutableLiveData<Boolean>()
    val upStarMenuData = MutableLiveData<Boolean>()
    val upTitleData = MutableLiveData<String>()
    private val _adjacentState = MutableStateFlow(AdjacentArticlesState())
    val adjacentState: StateFlow<AdjacentArticlesState> = _adjacentState.asStateFlow()
    var headerMap: Map<String, String> = emptyMap()
    var origin: String? = null
    var hasPreloadJs = false

    fun progressArticleKey(): String? = progressArticle?.let { "${it.origin}\u0000${it.link}" }

    fun canTrackProgress(): Boolean = progressArticle != null && rssSource?.singleUrl != true

    fun initData(intent: Intent, success: (() -> Unit)? = null) {
        execute {
            progressArticle = null
            _adjacentState.value = AdjacentArticlesState()
            val origin = intent.getStringExtra("origin") ?: return@execute
            this@ReadRssViewModel.origin = origin
            rssSource = appDb.rssSourceDao.getByKey(origin)?.also {
                hasPreloadJs = !it.preloadJs.isNullOrBlank()
            }
            val title = intent.getStringExtra("title") ?: rssSource?.sourceName ?: ""
            upTitleData.postValue(title)
            val link = intent.getStringExtra("link")
            headerMap = runScriptWithContext {
                rssSource?.getHeaderMap() ?: emptyMap()
            }
            if (link != null) {
                rssStar = appDb.rssStarDao.get(origin, link)
                val sort = intent.getStringExtra("sort")
                val dbArticle = if (sort == null) {
                    appDb.rssArticleDao.getByLink(origin, link)
                } else {
                    appDb.rssArticleDao.get(origin, link, sort)
                }
                rssArticle = rssStar?.toRssArticle() ?: dbArticle
                progressArticle = dbArticle ?: rssArticle
                refreshAdjacentArticles()
                rssArticle?.let { article ->
                    loadArticleOrFallback(article)
                } ?: return@execute
            } else {
                val ruleContent = rssSource?.ruleContent
                val startHtml = intent.getStringExtra("startHtml")
                val openUrl = intent.getStringExtra("openUrl")
                if (startHtml != null) {
                    loadStartHtml(startHtml)
                } else if (ruleContent.isNullOrBlank() || rssSource?.singleUrl == true) {
                    loadUrl(openUrl, origin)
                } else if (openUrl != null) {
                    val article = appDb.rssArticleDao.getByLink(origin, openUrl) ?: RssArticle(
                        origin, title, title, link = openUrl
                    )
                    progressArticle = article
                    refreshAdjacentArticles()
                    loadContent(article, ruleContent)
                }
            }
        }.onSuccess {
            success?.invoke()
        }.onFinally {
            upStarMenuData.postValue(true)
        }
    }

    private suspend fun loadArticleOrFallback(article: RssArticle) {
        if (!article.description.isNullOrBlank()) {
            if (noImageContent(article, article.description!!)) {
                rssArticle = null
                loadUrl(article.link, article.origin)
            } else {
                contentLiveData.postValue(article.description!!)
            }
        } else {
            val ruleContent = rssSource?.ruleContent
            if (!ruleContent.isNullOrBlank()) {
                loadContent(article, ruleContent)
            } else {
                loadUrl(article.link, article.origin)
            }
        }
    }

    private fun refreshAdjacentArticles() {
        val article = progressArticle
        if (article == null || rssSource?.singleUrl == true || article.order <= 0L) {
            _adjacentState.value = AdjacentArticlesState()
            return
        }
        val prev = appDb.rssArticleDao.getPrevArticle(article.origin, article.sort, article.order)
        val next = appDb.rssArticleDao.getNextArticle(article.origin, article.sort, article.order)
        _adjacentState.value = AdjacentArticlesState(prev = prev, next = next)
    }

    fun switchToArticle(article: RssArticle, onReady: (() -> Unit)? = null) {
        rssArticle = article
        progressArticle = article
        upTitleData.postValue(article.title)
        execute {
            val now = System.currentTimeMillis()
            appDb.rssReadRecordDao.markAllReadPreservingProgress(
                listOf(article.toRecord().copy(read = true, readTime = now)),
                now
            )
            rssStar = appDb.rssStarDao.get(article.origin, article.link)
            upStarMenuData.postValue(true)
            refreshAdjacentArticles()
            loadArticleOrFallback(article)
        }.onFinally {
            onReady?.invoke()
        }
    }

    fun saveReadProgress(durPos: Int) {
        val article = progressArticle ?: return
        if (rssSource?.singleUrl == true) return
        val clamped = durPos.coerceIn(0, SCROLL_PROGRESS_SCALE)
        execute {
            val updated = appDb.rssReadRecordDao.updateDurPos(article.link, article.origin, clamped)
            if (updated == 0) {
                appDb.rssReadRecordDao.insertRecord(article.toRecord().copy(durPos = clamped))
                appDb.rssReadRecordDao.updateDurPosByLink(article.link, clamped)
            }
        }
    }

    fun loadSavedDurPos(onLoaded: (Int) -> Unit) {
        val article = progressArticle ?: return
        if (rssSource?.singleUrl == true) return
        val targetKey = "${article.origin}\u0000${article.link}"
        execute {
            appDb.rssReadRecordDao.getRecordByLink(article.link)?.durPos ?: 0
        }.onSuccess { pos ->
            if (progressArticleKey() == targetKey) {
                onLoaded(pos)
            }
        }
    }

    private suspend fun loadUrl(url: String?, baseUrl: String) {
        val analyzeUrl = AnalyzeUrl(
            mUrl = url ?: baseUrl,
            baseUrl = baseUrl,
            source = rssSource,
            coroutineContext = currentCoroutineContext(),
            hasLoginHeader = false
        )
        urlLiveData.postValue(analyzeUrl)
    }

    private fun loadContent(rssArticle: RssArticle, ruleContent: String) {
        val source = rssSource ?: return
        val targetKey = "${rssArticle.origin}\u0000${rssArticle.link}"
        Rss.getContent(viewModelScope, rssArticle, ruleContent, source)
            .onSuccess(IO) { body ->
                if (progressArticleKey() != targetKey) return@onSuccess
                rssArticle.description = body
                appDb.rssArticleDao.insert(rssArticle)
                rssStar?.let {
                    it.description = body
                    appDb.rssStarDao.insert(it)
                }
                this@ReadRssViewModel.rssArticle = rssArticle
                if (noImageContent(rssArticle, body)) {
                    // 回退网页态：清除文章态，星标/收藏与普通网页态保持一致
                    this@ReadRssViewModel.rssArticle = null
                    loadUrl(rssArticle.link, rssArticle.origin)
                } else {
                    contentLiveData.postValue(body)
                }
            }.onError {
                if (progressArticleKey() != targetKey) return@onError
                // 旧写法把堆栈文本塞进 contentLiveData，被当 HTML 渲染成正文，
                // 用户看到一屏转义堆栈；改为回退网页态 + 提示，与 noImageContent 回退一致
                this@ReadRssViewModel.rssArticle = null
                loadUrl(rssArticle.link, rssArticle.origin)
                context.toastOnUi(appCtx.getString(R.string.ui_main_failed_load_content_fell_back))
            }
    }

    /**
     * 正文提取不到图片时直接加载原网页,由站点自身JS渲染图片
     * 仅对图片样式订阅源(双列/三列)生效,可在阅读菜单中开关
     */
    private fun noImageContent(rssArticle: RssArticle, body: String): Boolean {
        if (!AppConfig.rssNoImgIframe) return false
        val style = rssSource?.articleStyle ?: return false
        if (style < 2) return false
        if (body.contains("<img", true) || body.contains("<iframe", true)) return false
        val link = rssArticle.link
        return !link.isNullOrBlank() && link.startsWith("http", true)
    }

    fun refresh(finish: () -> Unit) {
        val rssArticle = rssArticle ?: return finish.invoke()
        if (!rssArticle.description.isNullOrBlank()) {
            return finish.invoke()
        }
        val rssSource = rssSource ?: let {
            appCtx.toastOnUi(appCtx.getString(R.string.ui_main_subscription_source_not_found))
            return finish.invoke()
        }
        val ruleContent = rssSource.ruleContent
        if (!ruleContent.isNullOrBlank()) {
            loadContent(rssArticle, ruleContent)
        } else {
            finish.invoke()
        }
    }

    fun favorite() {
        execute {
            rssStar?.let {
                appDb.rssStarDao.delete(it.origin, it.link)
                rssStar = null
            } ?: rssArticle?.toStar()?.let {
                appDb.rssStarDao.insert(it)
                rssStar = it
            }
        }.onSuccess {
            upStarMenuData.postValue(true)
        }
    }

    fun addFavorite() {
        execute {
            rssStar ?: rssArticle?.toStar()?.let {
                appDb.rssStarDao.insert(it)
                rssStar = it
            }
        }.onSuccess {
            upStarMenuData.postValue(true)
        }
    }

    fun updateFavorite() {
        execute {
            rssArticle?.toStar()?.let {
                appDb.rssStarDao.update(it)
                rssStar = it
            }
        }.onSuccess {
            upStarMenuData.postValue(true)
        }
    }

    fun delFavorite() {
        execute {
            rssStar?.let {
                appDb.rssStarDao.delete(it.origin, it.link)
                rssStar = null
            }
        }.onSuccess {
            upStarMenuData.postValue(true)
        }
    }

    /**
     * 网页态（未解析出文章）时切换收藏当前浏览的网页
     * @param onResult 主线程回调，true=已收藏，false=已取消收藏
     */
    fun toggleWebFavorite(currentUrl: String?, title: String?, onResult: (Boolean) -> Unit) {
        val origin = origin ?: return
        val link = currentUrl ?: return
        execute {
            val existing = appDb.rssStarDao.get(origin, link)
            if (existing != null) {
                appDb.rssStarDao.delete(origin, link)
                false
            } else {
                val star = RssStar(
                    origin = origin,
                    sort = "",
                    title = title?.takeIf { it.isNotBlank() } ?: rssSource?.sourceName ?: "",
                    starTime = System.currentTimeMillis(),
                    link = link,
                    type = 0
                )
                appDb.rssStarDao.insert(star)
                true
            }
        }.onSuccess { added ->
            upStarMenuData.postValue(true)
            onResult(added)
        }
    }

    fun saveImage(webPic: String?, uri: Uri) {
        webPic ?: return
        execute {
            val fileName = "${AppConst.fileNameFormat.format(Date(System.currentTimeMillis()))}.jpg"
            val byteArray = webData2bitmap(webPic) ?: throw NoStackTraceException("NULL")
            uri.writeBytes(context, fileName, byteArray)
        }.onError {
            ACache.get().remove(imagePathKey)
            context.toastOnUi(appCtx.getString(R.string.ui_main_failed_save_image, it.localizedMessage))
        }.onSuccess {
            context.toastOnUi(appCtx.getString(R.string.ra_cfg_saved))
        }
    }

    private suspend fun webData2bitmap(data: String): ByteArray? {
        return if (URLUtil.isValidUrl(data)) {
            okHttpClient.newCallResponseBody {
                url(data)
            }.bytes()
        } else {
            // data URI 形如 "data:image/jpeg;base64,xxxx"，无逗号时旧写法 [1] 越界
            val base64 = data.substringAfter(",", "")
            if (base64.isBlank()) {
                throw NoStackTraceException("图片数据格式错误")
            }
            Base64.decode(base64, Base64.DEFAULT)
        }
    }

    fun clHtml(content: String, style: String?): String {
        val htmlBuilder = StringBuilder(content.length + JS_URL.length + 200)
        if (hasPreloadJs) {
            val headIndex = content.indexOf("<head>")
            if (headIndex >= 0) {
                htmlBuilder.append(content, 0, headIndex + 6)
                htmlBuilder.append(JS_URL)
                htmlBuilder.append(content, headIndex + 6, content.length)
            } else {
                htmlBuilder.append("<head>").append(JS_URL).append("</head>")
                htmlBuilder.append(content)
            }
        } else {
            htmlBuilder.append(content)
        }
        val styleEndIndex = htmlBuilder.indexOf("</style>")
        return if (styleEndIndex >= 0) {
            if (!style.isNullOrBlank()) {
                htmlBuilder.insert(styleEndIndex + 8, "<style>$style</style>").toString()
            } else {
                htmlBuilder.toString()
            }
        } else {
            val finalStyle = style.takeIf { !it.isNullOrBlank() } ?:
            "img{max-width:100% !important; width:auto; height:auto;}video{object-fit:fill; max-width:100% !important; width:auto; height:auto;}body{word-wrap:break-word; height:auto;max-width: 100%; width:auto;}"
            val headEndIndex = htmlBuilder.indexOf("</head>")
            if (headEndIndex >= 0) {
                htmlBuilder.insert(headEndIndex, "<style>$finalStyle</style>").toString()
            } else {
                htmlBuilder.insert(0, "<style>$finalStyle</style>").toString()
            }
        }
    }

    private fun loadStartHtml(startHtml: String) {
        val source = rssSource ?: return
        execute {
            val javascript = rssSource?.startJs
            var processedHtml = if (!javascript.isNullOrBlank()) {
                val bodyEndIndex = startHtml.indexOf("</body>")
                if (bodyEndIndex >= 0) {
                    StringBuilder(startHtml.length + javascript.length + 20)
                        .append(startHtml, 0, bodyEndIndex)
                        .append("<script>$javascript</script>")
                        .append(startHtml, bodyEndIndex, startHtml.length)
                        .toString()
                } else {
                    StringBuilder(startHtml.length + javascript.length + 25)
                        .append("<body>")
                        .append(startHtml)
                        .append("<script>$javascript</script>")
                        .append("</body>")
                        .toString()
                }
            } else {
                startHtml
            }
            processedHtml = clHtml(processedHtml, source.startStyle ?: source.style)
            htmlLiveData.postValue(processedHtml)
        }
    }

    @Synchronized
    fun readAloud(text: String) {
        if (tts == null) {
            tts = TTS().apply {
                setSpeakStateListener(object : TTS.SpeakStateListener {
                    override fun onStart() {
                        upTtsMenuData.postValue(true)
                    }

                    override fun onDone() {
                        upTtsMenuData.postValue(false)
                    }
                })
            }
        }
        tts?.speak(text)
    }

    override fun onCleared() {
        super.onCleared()
        tts?.clearTts()
    }

    companion object {
        const val SCROLL_PROGRESS_SCALE = 10_000

        fun toPermyriad(scrollY: Int, contentHeightPx: Int, viewportHeightPx: Int): Int {
            val maxScroll = contentHeightPx - viewportHeightPx
            if (maxScroll <= 0 || scrollY <= 0) return 0
            return ((scrollY.toLong() * SCROLL_PROGRESS_SCALE) / maxScroll)
                .toInt()
                .coerceIn(0, SCROLL_PROGRESS_SCALE)
        }

        fun toScrollY(durPos: Int, contentHeightPx: Int, viewportHeightPx: Int): Int {
            val maxScroll = contentHeightPx - viewportHeightPx
            if (maxScroll <= 0 || durPos <= 0) return 0
            val clamped = durPos.coerceIn(0, SCROLL_PROGRESS_SCALE)
            return ((clamped.toLong() * maxScroll) / SCROLL_PROGRESS_SCALE)
                .toInt()
                .coerceIn(0, maxScroll)
        }
    }

}