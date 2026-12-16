package io.legado.app.model.analyzeRule

import androidx.annotation.Keep
import androidx.collection.LruCache
import com.google.gson.internal.LinkedTreeMap
import com.script.CompiledScript
import com.script.buildScriptBindings
import com.script.rhino.RhinoScriptEngine
import io.legado.app.constant.AppPattern.JS_PATTERN
import io.legado.app.constant.AppPattern.WebJS_PATTERN
import io.legado.app.data.entities.BaseBook
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.RssArticle
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.CacheManager
import io.legado.app.help.JsExtensions
import io.legado.app.help.http.BackstageWebView
import io.legado.app.help.http.CookieStore
import io.legado.app.help.source.getShareScope
import io.legado.app.help.http.dns.DnsScope
import io.legado.app.help.http.StrResponse
import com.script.rhino.rhinoContext
import io.legado.app.model.Debug
import io.legado.app.model.webBook.WebBook
import io.legado.app.utils.GSON
import io.legado.app.utils.GSONStrict
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.isDataUrl
import io.legado.app.utils.isJson
import io.legado.app.utils.isMainThread
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.stackTraceStr
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.apache.commons.text.StringEscapeUtils
import org.htmlunit.corejs.javascript.NativeObject
import org.htmlunit.corejs.javascript.Scriptable
import org.htmlunit.corejs.javascript.TopLevel
import org.jsoup.nodes.Node
import java.lang.ref.WeakReference
import java.net.URL
import java.util.Collections
import java.util.Locale
import java.util.regex.Pattern
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * 解析规则获取结果
 */
@Keep
@Suppress("unused", "RegExpRedundantEscape", "MemberVisibilityCanBePrivate")
class AnalyzeRule(
    private var ruleData: RuleDataInterface? = null,
    private val source: BaseSource? = null,
    private val preUpdateJs: Boolean = false,
    private var isFromBookInfo : Boolean = false
) : JsExtensions {

    private val book get() = ruleData as? BaseBook
    private val rssArticle get() = ruleData as? RssArticle

    private var chapter: BookChapter? = null
    private var nextChapterUrl: String? = null
    private var content: Any? = null
    private var baseUrl: String? = null
    private var redirectUrl: URL? = null
    private var isJSON: Boolean = false
    private var isRegex: Boolean = false

    private var analyzeByXPath: AnalyzeByXPath? = null
    private var analyzeByJSoup: AnalyzeByJSoup? = null
    private var analyzeByJSonPath: AnalyzeByJSonPath? = null

    private var topScopeRef: WeakReference<TopLevel>? = null
    private var evalJSCallCount = 0

    private var coroutineContext: CoroutineContext = EmptyCoroutineContext

    /**
     * 浏览器打开请求拦截（评论快照抓取等无界面场景）：
     * 默认不拦截，行为与用户点击完全一致；抓取时由调用方挂接。
     */
    var onBrowserOpenRequestedHook: ((url: String, title: String, html: String?) -> Boolean)? = null
    var onBrowserAwaitRequestedHook: ((url: String, title: String, html: String?) -> StrResponse?)? = null

    override fun onBrowserOpenRequested(url: String, title: String, html: String?): Boolean {
        return onBrowserOpenRequestedHook?.invoke(url, title, html) ?: false
    }

    override fun onBrowserAwaitRequested(
        url: String,
        title: String,
        html: String?
    ): StrResponse? {
        return onBrowserAwaitRequestedHook?.invoke(url, title, html)
    }

    /**
     * 评论“网络优先”兑底快照：网络加载失败/超时时 WebView 切换到的本地 HTML。
     * 仅评论打开链路设置，默认为空不改变任何默认行为。
     */
    var fallbackBrowserHtml: String? = null
    var fallbackReviewResourceBook: Book? = null

    override fun startBrowser(url: String, title: String, html: String?) {
        rhinoContext.ensureActive()
        if (onBrowserOpenRequested(url, title, html)) return
        io.legado.app.help.source.SourceVerificationHelp.startBrowser(
            getSource(),
            url,
            title,
            html = html,
            fallbackHtml = fallbackBrowserHtml,
            fallbackReviewResourceBook = fallbackReviewResourceBook,
        )
    }

    override fun startBrowserAwait(
        url: String,
        title: String,
        refetchAfterSuccess: Boolean,
        html: String?
    ): StrResponse {
        rhinoContext.ensureActive()
        onBrowserAwaitRequested(url, title, html)?.let { return it }
        val pair = io.legado.app.help.source.SourceVerificationHelp.getVerificationResult(
            getSource(), url, title, true, refetchAfterSuccess, html,
            fallbackHtml = fallbackBrowserHtml,
            fallbackReviewResourceBook = fallbackReviewResourceBook,
        )
        val (url2, body) = pair
        return StrResponse(url2.ifEmpty { url }, body)
    }

    private var loggedNonStandardJSON = false
    private var ruleName: String? = null
    fun setRuleName(name: String) {
        if (name.isNotBlank()) {
            ruleName = name
        }
    }

    @JvmOverloads
    fun setContent(content: Any?, baseUrl: String? = null): AnalyzeRule {
        if (content == null) throw AssertionError("内容不可空（Content cannot be null）")
        this.content = content
        isJSON = when (content) {
            is Node -> false
            else -> content.toString().isJson()
        }
        setBaseUrl(baseUrl)
        analyzeByXPath = null
        analyzeByJSoup = null
        analyzeByJSonPath = null
        return this
    }

    fun setBaseUrl(baseUrl: String?): AnalyzeRule {
        baseUrl?.let {
            this.baseUrl = baseUrl
        }
        return this
    }

    fun setRedirectUrl(url: String): URL? {
        if (url.isDataUrl()) {
            return redirectUrl
        }
        try {
            redirectUrl = URL(url)
        } catch (e: Exception) {
            log("URL($url) error\n${e.localizedMessage}")
        }
        return redirectUrl
    }

    /**
     * 获取XPath解析类
     */
    private fun getAnalyzeByXPath(o: Any): AnalyzeByXPath {
        return if (o != content) {
            AnalyzeByXPath(o)
        } else {
            if (analyzeByXPath == null) {
                analyzeByXPath = AnalyzeByXPath(content!!)
            }
            analyzeByXPath!!
        }
    }

    /**
     * 获取JSOUP解析类
     */
    private fun getAnalyzeByJSoup(o: Any): AnalyzeByJSoup {
        return if (o != content) {
            AnalyzeByJSoup(o)
        } else {
            if (analyzeByJSoup == null) {
                analyzeByJSoup = AnalyzeByJSoup(content!!)
            }
            analyzeByJSoup!!
        }
    }

    /**
     * 获取JSON解析类
     */
    private fun getAnalyzeByJSonPath(o: Any): AnalyzeByJSonPath {
        return if (o != content) {
            AnalyzeByJSonPath(o)
        } else {
            if (analyzeByJSonPath == null) {
                analyzeByJSonPath = AnalyzeByJSonPath(content!!)
            }
            analyzeByJSonPath!!
        }
    }

    /**
     * 对象型条目（Rhino 的 NativeObject、Gson 的 LinkedTreeMap）按规则类型取值。
     * 这类条目本身就是 Map，`item[rule]` 只是字面量键访问；先按 mode 分派，
     * `$.name`、`@js:`、`@Json:`、`&&` 才能取到值。
     */
    private fun getObjectItemResult(item: Map<*, *>, sourceRule: SourceRule, asList: Boolean): Any? {
        return when (sourceRule.mode) {
            Mode.Js -> evalJS(sourceRule.rule, item)
            Mode.Json -> if (asList) {
                getAnalyzeByJSonPath(item).getStringList(sourceRule.rule)
            } else {
                getAnalyzeByJSonPath(item).getString(sourceRule.rule)
            }
            // @get、{{}} 组合规则已在 makeUpRule 中拼成字面量，不能再当键名或选择器用
            else -> if (sourceRule.getParamSize() > 1) {
                sourceRule.rule
            } else {
                if (asList) item[sourceRule.rule] else item[sourceRule.rule]?.toString()
            }
        }
    }

    /**
     * 获取webJs结果
     */
    private fun getWebJsResult(jsStr: String, result: Any): String {
        if (isMainThread) {
            error("webJs must be called on a background thread")
        }
        return runBlocking {
            BackstageWebView(
                url = baseUrl,
                html = content.toString(),
                javaScript = jsStr,
                headerMap = getSource()?.getHeaderMap(true),
                tag = getSource()?.getKey(),
                cacheFirst = true,
                timeout = 10000,
                result = GSON.toJson(result),
                isRule = true
            ).getStrResponse().body.toString()
        }
    }

    /**
     * 获取文本列表
     */
    @JvmOverloads
    fun getStringList(rule: String?, mContent: Any? = null, isUrl: Boolean = false): List<String>? {
        if (rule.isNullOrEmpty()) return null
        val ruleList = splitSourceRuleCacheString(rule)
        return getStringList(ruleList, mContent, isUrl)
    }

    @JvmOverloads
    fun getStringList(
        ruleList: List<SourceRule>,
        mContent: Any? = null,
        isUrl: Boolean = false
    ): List<String>? {
        var result: Any? = null
        val content = mContent ?: this.content
        if (content != null && ruleList.isNotEmpty()) {
            result = content
            if (result is NativeObject || result is LinkedTreeMap<*, *>) {
                val item = result as Map<*, *>
                val sourceRule = ruleList.first()
                putRule(sourceRule.putMap)
                sourceRule.makeUpRule(item)
                result = getObjectItemResult(item, sourceRule, asList = true)
                result?.let {
                    if (sourceRule.replaceRegex.isNotEmpty() && it is List<*>) {
                        result = it.map { o ->
                            replaceRegex(o.toString(), sourceRule)
                        }
                    } else if (sourceRule.replaceRegex.isNotEmpty()) {
                        result = replaceRegex(result.toString(), sourceRule)
                    }
                }
            } else {
                for (sourceRule in ruleList) {
                    putRule(sourceRule.putMap)
                    sourceRule.makeUpRule(result)
                    result ?: continue
                    val rule = sourceRule.rule
                    if (rule.isNotEmpty()) {
                        result = when (sourceRule.mode) {
                            Mode.WebJs -> getWebJsResult(rule, result).let{
                                GSON.fromJsonArray<String>(it).getOrNull() ?: it
                            }
                            Mode.Js -> evalJS(rule, result)
                            Mode.Json -> getAnalyzeByJSonPath(result).getStringList(rule)
                            Mode.XPath -> getAnalyzeByXPath(result).getStringList(rule)
                            Mode.Default -> getAnalyzeByJSoup(result).getStringList(rule)
                            else -> rule
                        }
                    }
                    if (sourceRule.replaceRegex.isNotEmpty() && result is List<*>) {
                        val newList = ArrayList<String>()
                        for (item in result) {
                            newList.add(replaceRegex(item.toString(), sourceRule))
                        }
                        result = newList
                    } else if (sourceRule.replaceRegex.isNotEmpty()) {
                        result = replaceRegex(result.toString(), sourceRule)
                    }
                }
            }
        }
        if (result == null) return null
        if (result is String) {
            result = result.split("\n")
        }
        if (isUrl) {
            val urlList = ArrayList<String>()
            if (result is List<*>) {
                for (url in result) {
                    val absoluteURL = NetworkUtils.getAbsoluteURL(redirectUrl, url.toString())
                    if (absoluteURL.isNotEmpty() && !urlList.contains(absoluteURL)) {
                        urlList.add(absoluteURL)
                    }
                }
            }
            return urlList
        }
        @Suppress("UNCHECKED_CAST")
        return result as? List<String>
    }

    /**
     * 获取文本
     */
    @JvmOverloads
    fun getString(ruleStr: String?, mContent: Any? = null, isUrl: Boolean = false): String {
        if (ruleStr.isNullOrEmpty()) return ""
        val ruleList = splitSourceRuleCacheString(ruleStr)
        return getString(ruleList, mContent, isUrl)
    }

    fun getString(ruleStr: String?, unescape: Boolean): String {
        if (ruleStr.isNullOrEmpty()) return ""
        val ruleList = splitSourceRuleCacheString(ruleStr)
        return getString(ruleList, unescape = unescape)
    }

    @JvmOverloads
    fun getString(
        ruleList: List<SourceRule>,
        mContent: Any? = null,
        isUrl: Boolean = false,
        unescape: Boolean = true
    ): String {
        var result: Any? = null
        val content = mContent ?: this.content
        if (content != null && ruleList.isNotEmpty()) {
            result = content
            if (result is NativeObject || result is LinkedTreeMap<*, *>) {
                val item = result as Map<*, *>
                val sourceRule = ruleList.first()
                putRule(sourceRule.putMap)
                sourceRule.makeUpRule(item)
                result = getObjectItemResult(item, sourceRule, asList = false)?.let {
                    replaceRegex(it.toString(), sourceRule)
                }
            } else {
                for (sourceRule in ruleList) {
                    putRule(sourceRule.putMap)
                    sourceRule.makeUpRule(result)
                    result ?: continue
                    val rule = sourceRule.rule
                    if (rule.isNotBlank() || sourceRule.replaceRegex.isEmpty()) {
                        result = when (sourceRule.mode) {
                            Mode.WebJs -> getWebJsResult(rule, result)
                            Mode.Js -> evalJS(rule, result)
                            Mode.Json -> getAnalyzeByJSonPath(result).getString(rule)
                            Mode.XPath -> getAnalyzeByXPath(result).getString(rule)
                            Mode.Default -> if (isUrl) {
                                getAnalyzeByJSoup(result).getString0(rule)
                            } else {
                                getAnalyzeByJSoup(result).getString(rule)
                            }

                            else -> rule
                        }
                    }
                    if (result != null && sourceRule.replaceRegex.isNotEmpty()) {
                        result = replaceRegex(result.toString(), sourceRule)
                    }
                }
            }
        }
        if (result == null) result = ""
        val resultStr = result.toString()
        val str = if (unescape && resultStr.indexOf('&') > -1) {
            StringEscapeUtils.unescapeHtml4(resultStr)
        } else {
            resultStr
        }
        if (isUrl) {
            return if (str.isBlank()) {
                baseUrl ?: ""
            } else {
                NetworkUtils.getAbsoluteURL(redirectUrl, str)
            }
        }
        return str
    }

    /**
     * 获取Element
     */
    fun getElement(ruleStr: String): Any? {
        if (ruleStr.isEmpty()) return null
        var result: Any? = null
        val content = this.content
        val ruleList = splitSourceRule(ruleStr, true)
        if (content != null && ruleList.isNotEmpty()) {
            result = content
            for (sourceRule in ruleList) {
                putRule(sourceRule.putMap)
                sourceRule.makeUpRule(result)
                result ?: continue
                val rule = sourceRule.rule
                result = when (sourceRule.mode) {
                    Mode.Regex -> AnalyzeByRegex.getElement(
                        result.toString(),
                        rule.splitNotBlank("&&")
                    )

                    Mode.WebJs -> GSON.fromJsonObject<Map<String, Any?>>(getWebJsResult(rule, result)).getOrNull()
                    Mode.Js -> evalJS(rule, result)
                    Mode.Json -> getAnalyzeByJSonPath(result).getObject(rule)
                    Mode.XPath -> getAnalyzeByXPath(result).getElements(rule)
                    else -> getAnalyzeByJSoup(result).getElements(rule)
                }
                if (sourceRule.replaceRegex.isNotEmpty()) {
                    result = replaceRegex(result.toString(), sourceRule)
                }
            }
        }
        return result
    }

    /**
     * 获取列表
     */
    @Suppress("UNCHECKED_CAST")
    fun getElements(ruleStr: String): List<Any> {
        var result: Any? = null
        val content = this.content
        val ruleList = splitSourceRule(ruleStr, true)
        if (content != null && ruleList.isNotEmpty()) {
            result = content
            for (sourceRule in ruleList) {
                putRule(sourceRule.putMap)
                result ?: continue
                val rule = sourceRule.rule
                result = when (sourceRule.mode) {
                    Mode.Regex -> AnalyzeByRegex.getElements(
                        result.toString(),
                        rule.splitNotBlank("&&")
                    )

                    Mode.WebJs -> GSON.fromJsonArray<Map<String, Any?>>(getWebJsResult(rule, result)).getOrNull()
                    Mode.Js -> evalJS(rule, result)
                    Mode.Json -> getAnalyzeByJSonPath(result).getList(rule)
                    Mode.XPath -> getAnalyzeByXPath(result).getElements(rule)
                    else -> getAnalyzeByJSoup(result).getElements(rule)
                }
            }
        }
        result?.let {
            return it as? List<Any> ?: arrayListOf(it)
        }
        return ArrayList()
    }

    /**
     * 保存变量
     */
    private fun putRule(map: Map<String, String>) {
        for ((key, value) in map) {
            put(key, getString(value))
        }
    }

    /**
     * 正则替换
     */
    private fun replaceRegex(result: String, rule: SourceRule): String {
        if (rule.replaceRegex.isEmpty()) return result
        val replaceRegex = rule.replaceRegex
        val replacement = rule.replacement
        val regex = compileRegexCache(replaceRegex)
        if (rule.replaceFirst) {
            /* ##match##replace### 获取第一个匹配到的结果并进行替换 */
            if (regex != null) kotlin.runCatching {
                val pattern = regex.toPattern()
                val matcher = pattern.matcher(result)
                return if (matcher.find()) {
                    matcher.group(0)!!.replaceFirst(regex, replacement)
                } else {
                    ""
                }
            }
            return replacement
        } else {
            /* ##match##replace 替换*/
            if (regex != null) kotlin.runCatching {
                return result.replace(regex, replacement)
            }
            return result.replace(replaceRegex, replacement)
        }
    }

    private fun compileRegexCache(regex: String): Regex? {
        regexCache[regex]?.let { return it }
        val compiled = try {
            regex.toRegex()
        } catch (e: Exception) {
            return null
        }
        synchronized(regexCache) {
            regexCache[regex]?.let { return it }
            regexCache.put(regex, compiled)
        }
        return compiled
    }

    /**
     * getString 类规则缓存
     */
    private fun splitSourceRuleCacheString(ruleStr: String?): List<SourceRule> {
        if (ruleStr.isNullOrEmpty()) return emptyList()
        return splitSourceRule(ruleStr)
    }

    /**
     * 分解规则生成规则列表
     */
    fun splitSourceRule(ruleStr: String?, allInOne: Boolean = false): List<SourceRule> {
        if (ruleStr.isNullOrEmpty()) return emptyList()
        var mMode: Mode = Mode.Default
        var start = 0
        //仅首字符为:时为AllInOne，其实:与伪类选择器冲突，建议改成?更合理
        if (allInOne && ruleStr.startsWith(":")) {
            mMode = Mode.Regex
            isRegex = true
            start = 1
        } else if (isRegex) {
            mMode = Mode.Regex
        }
        val cacheKey = "split:$start:$mMode:$isJSON:$ruleStr"
        val templates = getOrCreateRuleTemplates(cacheKey) {
            parseRuleTemplates(ruleStr, start, mMode, isJSON)
        }
        return templates.map { SourceRule(it) }
    }

    private fun getOrCreateSingleSourceRule(rule: String): List<SourceRule> {
        val cacheKey = "single:$isJSON:$rule"
        val templates = getOrCreateRuleTemplates(cacheKey) {
            listOf(parseSingleRuleTemplate(rule, Mode.Default, isJSON))
        }
        return templates.map { SourceRule(it) }
    }

    /**
     * 规则类
     */
    inner class SourceRule private constructor(
        internal var mode: Mode,
        internal var rule: String,
        internal val putMap: Map<String, String>,
        private val ruleParam: List<String>,
        private val ruleType: List<Int>
    ) {
        internal var replaceRegex = ""
        internal var replacement = ""
        internal var replaceFirst = false
        private val getRuleType = -2
        private val jsRuleType = -1
        private val defaultRuleType = 0

        internal constructor(template: SourceRuleTemplate) : this(
            mode = template.mode,
            rule = template.rule,
            putMap = template.putMap,
            ruleParam = template.ruleParam,
            ruleType = template.ruleType
        ) {
            if (template.hasNonStandardPutJson && !loggedNonStandardJSON) {
                Debug.log("≡@put 规则 JSON 格式不规范，请改为规范格式")
                loggedNonStandardJSON = true
            }
        }

        internal constructor(ruleStr: String, mode: Mode = Mode.Default) : this(
            parseSingleRuleTemplate(ruleStr, mode, isJSON)
        )

        /**
         * 替换@get,{{ }}
         */
        fun makeUpRule(result: Any?) {
            val infoVal = StringBuilder()
            if (ruleParam.isNotEmpty()) {
                var index = ruleParam.size
                while (index-- > 0) {
                    val regType = ruleType[index]
                    when {
                        regType > defaultRuleType -> {
                            @Suppress("UNCHECKED_CAST")
                            (result as? List<String?>)?.run {
                                if (this.size > regType) {
                                    this[regType]?.let {
                                        infoVal.insert(0, it)
                                    }
                                }
                            } ?: infoVal.insert(0, ruleParam[index])
                        }

                        regType == jsRuleType -> {
                            if (isRule(ruleParam[index])) {
                                val ruleList = getOrCreateSingleSourceRule(ruleParam[index])
                                getString(ruleList).let {
                                    infoVal.insert(0, it)
                                }
                            } else {
                                when (val jsEval: Any? = evalJS(ruleParam[index], result)) {
                                    null -> Unit
                                    is String -> infoVal.insert(0, jsEval)
                                    is Double if jsEval % 1.0 == 0.0 -> infoVal.insert(
                                        0,
                                        String.format(Locale.ROOT, "%.0f", jsEval)
                                    )

                                    else -> infoVal.insert(0, jsEval.toString())
                                }
                            }
                        }

                        regType == getRuleType -> {
                            infoVal.insert(0, get(ruleParam[index]))
                        }

                        else -> infoVal.insert(0, ruleParam[index])
                    }
                }
                rule = infoVal.toString()
            }
            //分离正则表达式
            val ruleStrS = rule.split("##")
            rule = ruleStrS[0].trim()
            if (ruleStrS.size > 1) {
                replaceRegex = ruleStrS[1]
            }
            if (ruleStrS.size > 2) {
                replacement = ruleStrS[2]
            }
            if (ruleStrS.size > 3) {
                replaceFirst = true
            }
        }

        private fun isRule(ruleStr: String): Boolean {
            return ruleStr.startsWith('@') //js首个字符不可能是@，除非是装饰器，所以@开头规定为规则
                    || ruleStr.startsWith("$.")
                    || ruleStr.startsWith("$[")
                    || ruleStr.startsWith("//")
        }

        fun getParamSize(): Int {
            return ruleParam.size
        }
    }

    enum class Mode {
        XPath, Json, Default, Js, Regex, WebJs
    }

    /**
     * 保存数据
     */
    fun put(key: String, value: String): String {
        if (key == "bookName" || key == "title") {
            Debug.log("≡变量 $key 在特定情况下会被覆盖，建议使用其他键名")
        }
        chapter?.putVariable(key, value)
            ?: book?.putVariable(key, value)
            ?: ruleData?.putVariable(key, value)
            ?: source?.put(key, value)
        return value
    }

    /**
     * 获取保存的数据
     */
    fun get(key: String): String {
        when (key) {
            "bookName" -> book?.let {
                return it.name
            }

            "title" -> chapter?.let {
                return it.title
            }
        }
        return chapter?.getVariable(key)?.takeIf { it.isNotEmpty() }
            ?: book?.getVariable(key)?.takeIf { it.isNotEmpty() }
            ?: ruleData?.getVariable(key)?.takeIf { it.isNotEmpty() }
            ?: source?.get(key)?.takeIf { it.isNotEmpty() }
            ?: ""
    }

    /**
     * 执行JS
     */
    fun evalJS(jsStr: String, result: Any? = null): Any? {
        val bindings = buildScriptBindings { bindings ->
            bindings["java"] = this
            bindings["cookie"] = CookieStore
            bindings["cache"] = CacheManager
            bindings["source"] = source
            bindings["book"] = book
            bindings["result"] = result
            bindings["baseUrl"] = baseUrl
            bindings["chapter"] = chapter
            bindings["title"] = chapter?.title
            bindings["src"] = content
            bindings["nextChapterUrl"] = nextChapterUrl
            bindings["rssArticle"] = rssArticle
            bindings["fromBookInfo"] = isFromBookInfo
        }
        val topScope = source?.getShareScope(coroutineContext) ?: topScopeRef?.get()
        val scope = if (topScope == null) {
            val standardTop = RhinoScriptEngine.newStandardTopLevel()
            bindings.apply {
                chainTo(standardTop)
            }
            if (evalJSCallCount++ > 16) {
                topScopeRef = WeakReference(standardTop)
            }
            bindings
        } else {
            bindings.apply {
                chainTo(topScope)
            }
        }
        val script = compileScriptCache(jsStr)
        val result = script.eval(scope, coroutineContext)
        return result
    }

    private fun compileScriptCache(jsStr: String): CompiledScript {
        scriptCache[jsStr]?.let { return it }
        val compiled = RhinoScriptEngine.compile(jsStr)
        synchronized(scriptCache) {
            scriptCache[jsStr]?.let { return it }
            scriptCache.put(jsStr, compiled)
        }
        return compiled
    }

    override fun getSource(): BaseSource? {
        return source
    }

    override fun getNetworkDnsScope(): DnsScope = source?.getNetworkDnsScope() ?: DnsScope.READING

    override fun getTag(): String? {
        return source?.getTag() ?: ruleName
    }

    /**
     * js实现跨域访问,不能删
     */
    override fun ajax(url: Any): String? {
        return ajax(url, null)
    }

    override fun ajax(url: Any, callTimeout: Long?): String? {
        val urlStr = if (url is List<*>) {
            url.firstOrNull()?.toString().orEmpty()
        } else {
            url.toString()
        }
        val analyzeUrl = AnalyzeUrl(
            urlStr,
            source = source,
            ruleData = book,
            callTimeout = callTimeout,
            coroutineContext = coroutineContext
        )
        return kotlin.runCatching {
            analyzeUrl.getStrResponse().body
        }.onFailure {
            coroutineContext.ensureActive()
            log("ajax(${urlStr}) error\n${it.stackTraceToString()}")
            it.printOnDebug()
        }.getOrElse {
            it.stackTraceStr
        }
    }

    /**
     * 重新获取book
     */
    fun reGetBook() {
        if (!preUpdateJs) throw NoStackTraceException("只能在 preUpdateJs 中调用")
        if (isFromBookInfo) {
            log("重新获取book")
        }
        val bookSource = source as? BookSource
        val book = book as? Book
        if (bookSource == null || book == null) return
        runBlocking(coroutineContext) {
            withTimeout(1800000) {
                WebBook.preciseSearchAwait(bookSource, book.name, book.author)
                    .getOrThrow().let {
                        book.bookUrl = it.bookUrl
                        it.variableMap.forEach { entry ->
                            book.putVariable(entry.key, entry.value)
                        }
                    }
                WebBook.getBookInfoAwait(bookSource, book, false)
            }
        }
    }

    /**
     * 更新tocUrl,有些书源目录url定期更新,可以在js调用更新
     */
    fun refreshTocUrl() {
        if (!preUpdateJs) throw NoStackTraceException("只能在 preUpdateJs 中调用")
        if (isFromBookInfo) {
            log("已跳过重复加载详情页，请优化代码")
            return
        }
        val bookSource = source as? BookSource
        val book = book as? Book
        if (bookSource == null || book == null) return
        runBlocking(coroutineContext) {
            withTimeout(1800000) {
                WebBook.getBookInfoAwait(bookSource, book, false)
            }
        }
    }

    companion object {
        private const val RULE_CACHE_MAX_SIZE = 256
        private const val GET_RULE_TYPE = -2
        private const val JS_RULE_TYPE = -1
        private const val DEFAULT_RULE_TYPE = 0

        private val putPattern = Pattern.compile("@put:(\\{[^}]+?\\})", Pattern.CASE_INSENSITIVE)
        private val evalPattern =
            Pattern.compile("@get:\\{[^}]+?\\}|\\{\\{[\\w\\W]*?\\}\\}", Pattern.CASE_INSENSITIVE)
        private val regexPattern = Pattern.compile("\\$\\d{1,2}")

        /**
         * 进程级无状态编译缓存：仅缓存只读规则模板、不可变 Regex 及无作用域 CompiledScript，
         * 严禁缓存任何 Scriptable 作用域或实例绑定状态。
         */
        private val stringRuleCache = LruCache<String, List<SourceRuleTemplate>>(RULE_CACHE_MAX_SIZE)
        private val regexCache = LruCache<String, Regex>(RULE_CACHE_MAX_SIZE)
        private val scriptCache = LruCache<String, CompiledScript>(RULE_CACHE_MAX_SIZE)

        fun clearRuleCache() {
            stringRuleCache.evictAll()
            regexCache.evictAll()
            scriptCache.evictAll()
        }

        internal fun getCachedRegexForTest(regex: String): Regex? = regexCache[regex]

        internal fun getCachedScriptForTest(jsStr: String): CompiledScript? = scriptCache[jsStr]

        internal fun getCachedRuleTemplatesForTest(cacheKey: String): Any? = stringRuleCache[cacheKey]

        internal fun getRuleCacheSizeForTest(): Int = stringRuleCache.size()

        internal fun getRegexCacheSizeForTest(): Int = regexCache.size()

        internal fun getScriptCacheSizeForTest(): Int = scriptCache.size()

        internal class SourceRuleTemplate(
            val mode: Mode,
            val rule: String,
            val putMap: Map<String, String>,
            val ruleParam: List<String>,
            val ruleType: List<Int>,
            val hasNonStandardPutJson: Boolean
        )

        private fun getOrCreateRuleTemplates(
            cacheKey: String,
            builder: () -> List<SourceRuleTemplate>
        ): List<SourceRuleTemplate> {
            stringRuleCache[cacheKey]?.let { return it }
            val built = builder()
            synchronized(stringRuleCache) {
                stringRuleCache[cacheKey]?.let { return it }
                stringRuleCache.put(cacheKey, built)
            }
            return built
        }

        private fun parseRuleTemplates(
            ruleStr: String,
            initialStart: Int,
            mMode: Mode,
            isJson: Boolean
        ): List<SourceRuleTemplate> {
            val ruleList = ArrayList<SourceRuleTemplate>()
            var start = initialStart
            var tmp: String
            val jsMatcher = JS_PATTERN.matcher(ruleStr)
            while (jsMatcher.find()) {
                if (jsMatcher.start() > start) {
                    tmp = ruleStr.substring(start, jsMatcher.start()).trim { it <= ' ' }
                    if (tmp.isNotEmpty()) {
                        ruleList.add(parseSingleRuleTemplate(tmp, mMode, isJson))
                    }
                }
                ruleList.add(
                    parseSingleRuleTemplate(jsMatcher.group(2) ?: jsMatcher.group(1), Mode.Js, isJson)
                )
                start = jsMatcher.end()
            }
            val webJsMatcher = WebJS_PATTERN.matcher(ruleStr)
            while (webJsMatcher.find()) {
                if (webJsMatcher.start() > start) {
                    tmp = ruleStr.substring(start, webJsMatcher.start()).trim { it <= ' ' }
                    if (tmp.isNotEmpty()) {
                        ruleList.add(parseSingleRuleTemplate(tmp, mMode, isJson))
                    }
                }
                ruleList.add(parseSingleRuleTemplate(webJsMatcher.group(1) ?: "", Mode.WebJs, isJson))
                start = webJsMatcher.end()
            }
            if (ruleStr.length > start) {
                tmp = ruleStr.substring(start).trim { it <= ' ' }
                if (tmp.isNotEmpty()) {
                    ruleList.add(parseSingleRuleTemplate(tmp, mMode, isJson))
                }
            }
            return Collections.unmodifiableList(ruleList)
        }

        private fun parseSingleRuleTemplate(
            ruleStr: String,
            initialMode: Mode,
            isJson: Boolean
        ): SourceRuleTemplate {
            var mode = initialMode
            var rule = when {
                mode == Mode.Js || mode == Mode.Regex -> ruleStr
                ruleStr.startsWith("@CSS:", true) -> {
                    mode = Mode.Default
                    ruleStr
                }

                ruleStr.startsWith("@@") -> {
                    mode = Mode.Default
                    ruleStr.substring(2)
                }

                ruleStr.startsWith("@XPath:", true) -> {
                    mode = Mode.XPath
                    ruleStr.substring(7)
                }

                ruleStr.startsWith("@Json:", true) -> {
                    mode = Mode.Json
                    ruleStr.substring(6)
                }

                isJson || ruleStr.startsWith("$.") || ruleStr.startsWith("$[") -> {
                    mode = Mode.Json
                    ruleStr
                }

                ruleStr.startsWith("/") -> {//XPath特征很明显,无需配置单独的识别标头
                    mode = Mode.XPath
                    ruleStr
                }

                else -> ruleStr
            }
            val putMap = HashMap<String, String>()
            val (strippedRule, hasNonStandardPutJson) = splitPutRuleTemplate(rule, putMap)
            rule = strippedRule
            val ruleParam = ArrayList<String>()
            val ruleType = ArrayList<Int>()
            var start = 0
            var tmp: String
            val evalMatcher = evalPattern.matcher(rule)

            fun splitRegexIntoTemplate(segment: String) {
                var segStart = 0
                var segTmp: String
                val ruleStrArray = segment.split("##")
                val regexMatcher = regexPattern.matcher(ruleStrArray[0])

                if (regexMatcher.find()) {
                    if (mode != Mode.Js && mode != Mode.Regex) {
                        mode = Mode.Regex
                    }
                    do {
                        if (regexMatcher.start() > segStart) {
                            segTmp = segment.substring(segStart, regexMatcher.start())
                            ruleType.add(DEFAULT_RULE_TYPE)
                            ruleParam.add(segTmp)
                        }
                        segTmp = regexMatcher.group()
                        ruleType.add(segTmp.substring(1).toInt())
                        ruleParam.add(segTmp)
                        segStart = regexMatcher.end()
                    } while (regexMatcher.find())
                }
                if (segment.length > segStart) {
                    segTmp = segment.substring(segStart)
                    ruleType.add(DEFAULT_RULE_TYPE)
                    ruleParam.add(segTmp)
                }
            }

            if (evalMatcher.find()) {
                tmp = rule.substring(start, evalMatcher.start())
                if (mode != Mode.Js && mode != Mode.Regex &&
                    (evalMatcher.start() == 0 || !tmp.contains("##"))
                ) {
                    mode = Mode.Regex
                }
                do {
                    if (evalMatcher.start() > start) {
                        tmp = rule.substring(start, evalMatcher.start())
                        splitRegexIntoTemplate(tmp)
                    }
                    tmp = evalMatcher.group()
                    when {
                        tmp.startsWith("@get:", true) -> {
                            ruleType.add(GET_RULE_TYPE)
                            ruleParam.add(tmp.substring(6, tmp.lastIndex))
                        }

                        tmp.startsWith("{{") -> {
                            ruleType.add(JS_RULE_TYPE)
                            ruleParam.add(tmp.substring(2, tmp.length - 2))
                        }

                        else -> {
                            splitRegexIntoTemplate(tmp)
                        }
                    }
                    start = evalMatcher.end()
                } while (evalMatcher.find())
            }
            if (rule.length > start) {
                tmp = rule.substring(start)
                splitRegexIntoTemplate(tmp)
            }

            return SourceRuleTemplate(
                mode = mode,
                rule = rule,
                putMap = Collections.unmodifiableMap(putMap),
                ruleParam = Collections.unmodifiableList(ruleParam),
                ruleType = Collections.unmodifiableList(ruleType),
                hasNonStandardPutJson = hasNonStandardPutJson
            )
        }

        private fun splitPutRuleTemplate(
            ruleStr: String,
            putMap: HashMap<String, String>
        ): Pair<String, Boolean> {
            var vRuleStr = ruleStr
            var hasNonStandardJson = false
            val putMatcher = putPattern.matcher(vRuleStr)
            while (putMatcher.find()) {
                vRuleStr = vRuleStr.replace(putMatcher.group(), "")
                val putJsonStr = putMatcher.group(1)
                val putJson = GSONStrict.fromJsonObject<Map<String, String>>(putJsonStr)
                    .getOrNull()
                if (putJson != null) {
                    putMap.putAll(putJson)
                    continue
                }
                GSON.fromJsonObject<Map<String, String>>(putJsonStr)
                    .getOrNull()
                    ?.let {
                        hasNonStandardJson = true
                        putMap.putAll(it)
                    }
            }
            return vRuleStr to hasNonStandardJson
        }

        fun AnalyzeRule.setCoroutineContext(context: CoroutineContext): AnalyzeRule {
            coroutineContext = context.minusKey(ContinuationInterceptor)
            return this
        }

        fun AnalyzeRule.setRuleData(ruleData: RuleDataInterface?): AnalyzeRule {
            this.ruleData = ruleData
            return this
        }

        fun AnalyzeRule.setNextChapterUrl(nextChapterUrl: String?): AnalyzeRule {
            this.nextChapterUrl = nextChapterUrl
            return this
        }

        fun AnalyzeRule.setChapter(chapter: BookChapter?): AnalyzeRule {
            this.chapter = chapter
            return this
        }

    }

}
