package io.legado.app.help.http

import io.legado.app.constant.AppConst
import io.legado.app.help.CacheManager
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.progress.ProgressManager.LISTENER
import io.legado.app.help.glide.progress.ProgressResponseBody
import io.legado.app.help.http.CookieManager.cookieJarHeader
import io.legado.app.help.http.dns.AppDns
import io.legado.app.help.http.dns.DnsScope
import io.legado.app.help.http.dns.withDnsScope
import io.legado.app.help.http.dns.withoutCronet
import io.legado.app.model.ReadManga
import io.legado.app.utils.NetworkUtils
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

private data class ProxyClientKey(val proxy: String, val scope: DnsScope, val strictSourceTls: Boolean)
private val proxyClientCache = object : LinkedHashMap<ProxyClientKey, OkHttpClient>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ProxyClientKey, OkHttpClient>?): Boolean = size > 32
}
private data class ScopedClientKey(val scope: DnsScope, val strictSourceTls: Boolean)
private val scopedClients = ConcurrentHashMap<ScopedClientKey, OkHttpClient>()

val okHttpClient: OkHttpClient get() = getHttpClient(DnsScope.OTHER)
val readingHttpClient: OkHttpClient get() = getHttpClient(DnsScope.READING)
val imageHttpClient: OkHttpClient get() = getHttpClient(DnsScope.IMAGE)
val aiHttpClient: OkHttpClient get() = getHttpClient(DnsScope.AI)
val mediaHttpClient: OkHttpClient get() = getHttpClient(DnsScope.MEDIA)
val syncHttpClient: OkHttpClient get() = getHttpClient(DnsScope.SYNC)
val importHttpClient: OkHttpClient get() = getHttpClient(DnsScope.IMPORT)

fun getHttpClient(scope: DnsScope): OkHttpClient {
    val strictTls = if (scope == DnsScope.READING) AppConfig.strictSourceTls else true
    return scopedClients.getOrPut(ScopedClientKey(scope, strictTls)) {
        baseHttpClient.newBuilder()
            .withDnsScope(scope)
            .apply {
                if (scope == DnsScope.AI || scope == DnsScope.SYNC || scope == DnsScope.IMPORT) {
                    withoutCronet()
                }
                // Only book-source reading (when strictSourceTls is off) keeps relaxed TLS for broken novel sites;
                // sync, AI, import, media, image, and default/ObsoleteUrlFactory clients enforce standard TLS.
                if (scope == DnsScope.READING && !strictTls) {
                    sslSocketFactory(SSLHelper.unsafeSSLSocketFactory, SSLHelper.unsafeTrustManager)
                    hostnameVerifier(SSLHelper.unsafeHostnameVerifier)
                }
            }
            .build()
    }
}

val cookieJar by lazy {
    object : CookieJar {

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return emptyList()
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            //临时保存 书源启用cookie选项再添加到数据库
            val cookieBuilder = StringBuilder()
            cookies.forEachIndexed { index, cookie ->
                if (index > 0) cookieBuilder.append(";")
                cookieBuilder.append(cookie.name).append('=').append(cookie.value)
            }
            val domain = NetworkUtils.getSubDomain(url.toString())
            CacheManager.putMemory("${domain}_cookieJar", cookieBuilder.toString())
        }

    }
}

private val baseHttpClient: OkHttpClient by lazy {
    val specs = arrayListOf(
        ConnectionSpec.MODERN_TLS,
        ConnectionSpec.COMPATIBLE_TLS,
        ConnectionSpec.CLEARTEXT
    )

    val builder = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        //.cookieJar(cookieJar = cookieJar)
        .retryOnConnectionFailure(true)
        .connectionSpecs(specs)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor(OkHttpExceptionInterceptor)
        .addInterceptor { chain ->
            val request = chain.request()
            val builder = request.newBuilder()
            if (request.header(AppConst.UA_NAME) == null) {
                builder.addHeader(AppConst.UA_NAME, AppConfig.userAgent)
            } else if (request.header(AppConst.UA_NAME) == "null") {
                builder.removeHeader(AppConst.UA_NAME)
            }
            builder.addHeader("Keep-Alive", "300")
            builder.addHeader("Connection", "Keep-Alive")
            builder.addHeader("Cache-Control", "no-cache")
            chain.proceed(builder.build())
        }
        .addNetworkInterceptor { chain ->
            var request = chain.request()
            val enableCookieJar = request.header(cookieJarHeader) != null

            if (enableCookieJar) {
                val requestBuilder = request.newBuilder()
                requestBuilder.removeHeader(cookieJarHeader)
                request = CookieManager.loadRequest(requestBuilder.build())
            }

            val networkResponse = chain.proceed(request)

            if (enableCookieJar) {
                CookieManager.saveResponse(networkResponse)
            }
            networkResponse
        }
    builder.dns(AppDns.resolver(DnsScope.OTHER))
    if (AppConfig.isCronet) {
        if (Cronet.loader?.install() == true) {
            Cronet.interceptor?.let {
                builder.addInterceptor(it)
            }
        }
    }
    builder.addInterceptor(DecompressInterceptor)
    builder.build().apply {
        val okHttpName =
            OkHttpClient::class.java.name.removePrefix("okhttp3.").removeSuffix("Client")
        val executor = dispatcher.executorService as ThreadPoolExecutor
        val threadName = "$okHttpName Dispatcher"
        executor.threadFactory = ThreadFactory { runnable ->
            Thread(runnable, threadName).apply {
                isDaemon = false
                uncaughtExceptionHandler = OkhttpUncaughtExceptionHandler
            }
        }
    }
}

val okHttpClientManga by lazy {
    imageHttpClient.newBuilder().run {
        val interceptors = interceptors()
        interceptors.add(1) { chain ->
            val request = chain.request()
            val response = chain.proceed(request)
            val url = request.url.toString()
            response.newBuilder()
                .body(ProgressResponseBody(url, LISTENER, response.body))
                .build()
        }
        interceptors.add(1) { chain ->
            ReadManga.rateLimiter.withLimitBlocking {
                chain.proceed(chain.request())
            }
        }
        build()
    }
}

internal data class ParsedProxySpec(
    val type: String,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = ""
)

private val proxyPattern = Regex("^(http|socks4|socks5)://(\\[[0-9a-fA-F:]+]|[^:@\\s]+):(\\d{1,5})(?:@([^@]+)@(.*))?$", RegexOption.IGNORE_CASE)

internal fun parseProxySpec(proxy: String): ParsedProxySpec? {
    val match = proxyPattern.matchEntire(proxy.trim()) ?: return null
    val type = if (match.groupValues[1].equals("http", ignoreCase = true)) "http" else "socks"
    val host = match.groupValues[2].trim().removeSurrounding("[", "]")
    val port = match.groupValues[3].toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    if (host.isEmpty()) return null
    return ParsedProxySpec(
        type = type,
        host = host,
        port = port,
        username = match.groupValues[4],
        password = match.groupValues[5]
    )
}

/**
 * 缓存代理okHttp
 */
@JvmOverloads
fun getProxyClient(proxy: String? = null, scope: DnsScope = DnsScope.OTHER): OkHttpClient {
    if (proxy.isNullOrBlank()) {
        return getHttpClient(scope)
    }
    val strictTls = if (scope == DnsScope.READING) AppConfig.strictSourceTls else true
    val cacheKey = ProxyClientKey(proxy, scope, strictTls)
    synchronized(proxyClientCache) {
        proxyClientCache[cacheKey]?.let { return it }
    }
    val parsed = parseProxySpec(proxy) ?: return getHttpClient(scope)
    val builder = getHttpClient(scope).newBuilder().withoutCronet()
    if (parsed.type == "http") {
        // Let OkHttp resolve the proxy host using this client's DNS. The
        // destination hostname still belongs to the proxy.
        builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(parsed.host, parsed.port)))
    } else {
        builder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress(parsed.host, parsed.port)))
    }
    if (parsed.username.isNotEmpty() && parsed.password.isNotEmpty()) {
        builder.proxyAuthenticator { _, response -> //设置代理服务器账号密码
            if (response.request.header("Proxy-Authorization") != null) return@proxyAuthenticator null
            val credential: String = Credentials.basic(parsed.username, parsed.password)
            response.request.newBuilder()
                .header("Proxy-Authorization", credential)
                .build()
        }
    }
    val proxyClient = builder.build()
    return synchronized(proxyClientCache) {
        proxyClientCache.getOrPut(cacheKey) { proxyClient }
    }
}
