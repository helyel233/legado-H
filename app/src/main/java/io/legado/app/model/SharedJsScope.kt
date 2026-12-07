package io.legado.app.model

import androidx.collection.LruCache
import com.google.gson.reflect.TypeToken
import com.script.CompiledScript
import com.script.ScriptBindings
import com.script.rhino.RhinoScriptEngine
import io.legado.app.constant.AppLog
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.http.dns.DnsScope
import io.legado.app.help.http.getHttpClient
import io.legado.app.help.http.newCallResponse
import io.legado.app.utils.ACache
import io.legado.app.utils.GSON
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.isJsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.htmlunit.corejs.javascript.BaseFunction
import org.htmlunit.corejs.javascript.Context
import org.htmlunit.corejs.javascript.Scriptable
import org.htmlunit.corejs.javascript.ScriptableObject
import org.htmlunit.corejs.javascript.VarScope
import splitties.init.appCtx
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.ref.WeakReference
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext

object SharedJsScope {

    private const val MAX_JS_LIB_BYTES = 2 * 1024 * 1024
    private const val CRYPTO_JS_ASSET = "scripts/cryptojs.min.js"
    private const val SECURE_RANDOM_BINDING = "__legadoSecureRandomInt"

    private val cacheFolder = File(appCtx.cacheDir, "shareJs")
    private val aCache = ACache.get(cacheFolder)

    private val scopeMap = LruCache<String, WeakReference<ScriptBindings>>(16)
    private val keyLocks = ConcurrentHashMap<String, Any>()
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val failedPrefetchUrls = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var cryptoJsScript: CompiledScript? = null
    private val cryptoCompileLock = Any()
    private val secureRandom by lazy { SecureRandom() }

    private fun lockFor(key: String): Any {
        val existing = keyLocks[key]
        if (existing != null) return existing
        val created = Any()
        return keyLocks.putIfAbsent(key, created) ?: created
    }

    internal fun installCryptoJs(
        scope: ScriptBindings,
        coroutineContext: CoroutineContext?,
    ): Boolean {
        val cryptoJs = compiledCryptoJs() ?: return false
        cryptoJs.eval(scope, coroutineContext)
        val secureRandomFunction = object : BaseFunction() {
            override fun call(
                cx: Context,
                callScope: VarScope,
                thisObj: Scriptable,
                args: Array<Any>,
            ): Any = secureRandom.nextInt().toDouble()
        }.apply {
            parentScope = scope
            prototype = ScriptableObject.getFunctionPrototype(scope)
        }
        ScriptableObject.putProperty(scope, SECURE_RANDOM_BINDING, secureRandomFunction)
        try {
            RhinoScriptEngine.eval(SECURE_RANDOM_PATCH, scope, coroutineContext)
        } finally {
            scope.delete(SECURE_RANDOM_BINDING)
        }
        return true
    }


    fun getScope(
        jsLib: String?,
        coroutineContext: CoroutineContext?,
        dnsScope: DnsScope = DnsScope.READING,
        bookSourceScope: Boolean = false,
        scopeNamespace: String? = null,
    ): ScriptBindings? {
        if (jsLib.isNullOrBlank()) {
            return null
        }
        val key = scopeKey(jsLib, bookSourceScope, scopeNamespace)
        scopeMap[key]?.get()?.let { return it }
        return synchronized(lockFor(key)) {
            scopeMap[key]?.get()?.let { return@synchronized it }
            val scope = RhinoScriptEngine.run {
                getRuntimeScope(ScriptBindings())
            }
            val bundle = JsLibraryBundle.parse(jsLib)
            if (bundle?.usesCryptoJs != false) {
                installCryptoJs(scope, coroutineContext)
            }
            evalJsLib(jsLib, bundle, scope, coroutineContext, dnsScope)
            // 阻止隐性全局变量创建
            scope.globalThis.preventExtensions()
            scopeMap.put(key, WeakReference(scope))
            scope
        }
    }


    fun prefetch(jsLib: String?, dnsScope: DnsScope = DnsScope.READING) {
        if (jsLib.isNullOrBlank() || !jsLib.isJsonObject()) return
        if (JsLibraryBundle.parse(jsLib) != null) return
        val jsMap: Map<String, String> = runCatching {
            GSON.fromJson(
                jsLib,
                TypeToken.getParameterized(
                    Map::class.java,
                    String::class.java,
                    String::class.java
                ).type
            ) as? Map<String, String>
        }.getOrNull() ?: return
        jsMap.values.forEach { value ->
            if (!value.isAbsUrl()) return@forEach
            if (failedPrefetchUrls.contains(value)) return@forEach
            val fileName = MD5Utils.md5Encode(value)
            if (aCache.getAsString(fileName) != null) return@forEach
            prefetchScope.launch {
                runCatching {
                    synchronized(lockFor("url:$fileName")) {
                        if (aCache.getAsString(fileName) != null) return@synchronized
                        val body = downloadJsLib(value, dnsScope)
                        if (body.isNotBlank()) {
                            aCache.put(fileName, body)
                        }
                    }
                }.onFailure { e ->
                    failedPrefetchUrls.add(value)
                    AppLog.put("预下载 jsLib 失败: $value", e)
                }
            }
        }
    }

    fun remove(jsLib: String?) {
        if (jsLib.isNullOrBlank()) {
            return
        }
        if (JsLibraryBundle.parse(jsLib) == null && jsLib.isJsonObject()) {
            val jsMap: Map<String, String> = GSON.fromJson(
                jsLib,
                TypeToken.getParameterized(
                    Map::class.java,
                    String::class.java,
                    String::class.java
                ).type
            )
            jsMap.values.forEach { value ->
                if (value.isAbsUrl()) {
                    failedPrefetchUrls.remove(value)
                    val fileName = MD5Utils.md5Encode(value)
                    aCache.remove(fileName)
                }
            }
        }
        val jsLibHash = MD5Utils.md5Encode(jsLib)
        scopeMap.snapshot().keys.forEach { key ->
            if (key.endsWith(":$jsLibHash")) {
                scopeMap.remove(key)
            }
        }
        // keyLocks 不回收：条目极小且数=不重复 jsLib 个数；删了会让持锁中的下载与新请求并发
    }

    private fun evalJsLib(
        jsLib: String,
        bundle: JsLibraryBundle?,
        scope: ScriptBindings,
        coroutineContext: CoroutineContext?,
        dnsScope: DnsScope,
    ) {
        if (bundle != null) {
            bundle.scripts.forEach { script ->
                RhinoScriptEngine.eval(script, scope, coroutineContext)
            }
        } else if (jsLib.isJsonObject()) {
            val jsMap: Map<String, String> = GSON.fromJson(
                jsLib,
                TypeToken.getParameterized(
                    Map::class.java,
                    String::class.java,
                    String::class.java
                ).type
            )
            jsMap.values.forEach { value ->
                if (value.isAbsUrl()) {
                    val js = loadLegacyUrlFragment(value, dnsScope)
                    RhinoScriptEngine.eval(js, scope, coroutineContext)
                }
            }
        } else {
            RhinoScriptEngine.eval(jsLib, scope, coroutineContext)
        }
    }

    private fun loadLegacyUrlFragment(url: String, dnsScope: DnsScope): String {
        val fileName = MD5Utils.md5Encode(url)
        aCache.getAsString(fileName)?.let { return it }
        return synchronized(lockFor("url:$fileName")) {
            aCache.getAsString(fileName) ?: downloadJsLib(url, dnsScope).also {
                aCache.put(fileName, it)
            }
        }
    }

    private fun compiledCryptoJs(): CompiledScript? {
        cryptoJsScript?.let { return it }
        synchronized(cryptoCompileLock) {
            cryptoJsScript?.let { return it }
            val script = runCatching {
                appCtx.assets.open(CRYPTO_JS_ASSET).bufferedReader().use { it.readText() }
            }.getOrNull() ?: return null
            return RhinoScriptEngine.compile(script).also { cryptoJsScript = it }
        }
    }

    private fun scopeKey(
        jsLib: String,
        bookSourceScope: Boolean,
        scopeNamespace: String?,
    ): String {
        val prefix = if (bookSourceScope) {
            require(!scopeNamespace.isNullOrBlank()) {
                "BookSource shared JS scope requires a source namespace"
            }
            "bookSource:$scopeNamespace"
        } else {
            "default"
        }
        return "$prefix:${MD5Utils.md5Encode(jsLib)}"
    }

    private fun downloadJsLib(url: String, dnsScope: DnsScope): String {
        return runBlocking {
            getHttpClient(dnsScope).newCallResponse {
                url(url)
            }.use { response ->
                if (!response.isSuccessful) {
                    throw NoStackTraceException("下载jsLib-${url}失败(${response.code})")
                }
                val body = response.body
                if (body.contentLength() > MAX_JS_LIB_BYTES) {
                    throw NoStackTraceException("jsLib-${url}体积超过2MB限制")
                }
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_JS_LIB_BYTES) {
                            throw NoStackTraceException("jsLib-${url}体积超过2MB限制")
                        }
                        out.write(buffer, 0, read)
                    }
                }
                String(out.toByteArray(), Charsets.UTF_8)
            }
        }
    }

    private const val SECURE_RANDOM_PATCH = """
        CryptoJS.lib.WordArray.random = (function(nextInt) {
            return function(nBytes) {
                var words = [];
                for (var i = 0; i < nBytes; i += 4) {
                    words.push(nextInt());
                }
                return CryptoJS.lib.WordArray.create(words, nBytes);
            };
        })(__legadoSecureRandomInt);
    """
}
