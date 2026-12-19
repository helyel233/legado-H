package io.legado.app.help.glide

import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.HttpException
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.util.ContentLengthInputStream
import com.script.rhino.runScriptWithContext
import io.legado.app.data.entities.BaseSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.book.BookHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.addHeaders
import io.legado.app.help.http.dns.DnsScope
import io.legado.app.help.http.imageHttpClient as okHttpClient
import io.legado.app.help.http.okHttpClientManga
import io.legado.app.help.source.SourceHelp
import io.legado.app.model.ReadManga
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.utils.ImageUtils
import io.legado.app.utils.isWifiConnect
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import splitties.init.appCtx
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal class FailedUrlCache(
    private val maxEntries: Int = DEFAULT_MAX_FAIL_URLS,
    private val ttlMs: Long = DEFAULT_FAIL_URL_TTL_MS,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val lock = Any()
    private val map = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>): Boolean {
            return size > maxEntries
        }
    }

    fun add(url: String) {
        if (maxEntries <= 0 || ttlMs <= 0L) return
        val now = timeProvider()
        synchronized(lock) {
            map[url] = now
        }
    }

    fun contains(url: String): Boolean {
        if (maxEntries <= 0 || ttlMs <= 0L) return false
        val now = timeProvider()
        synchronized(lock) {
            val failedAt = map[url] ?: return false
            if (now - failedAt >= ttlMs) {
                map.remove(url)
                return false
            }
            return true
        }
    }

    fun remove(url: String) {
        synchronized(lock) {
            map.remove(url)
        }
    }

    fun clear() {
        synchronized(lock) {
            map.clear()
        }
    }

    fun size(): Int {
        synchronized(lock) {
            return map.size
        }
    }

    companion object {
        const val DEFAULT_MAX_FAIL_URLS = 512
        const val DEFAULT_FAIL_URL_TTL_MS = 60_000L
    }
}

class OkHttpStreamFetcher(
    private val url: GlideUrl,
    private val options: Options,
) :
    DataFetcher<InputStream>, okhttp3.Callback {
    private var stream: InputStream? = null
    private var responseBody: ResponseBody? = null
    private var callback: DataFetcher.DataCallback<in InputStream>? = null
    private var source: BaseSource? = null
    private val manga = options.get(OkHttpModelLoader.mangaOption) == true
    private val coroutineContext = SupervisorJob()
    private val coroutineScope = CoroutineScope(coroutineContext)
    private lateinit var analyzedUrl: GlideUrl

    /** 漫画图片在书籍缓存目录里的落盘路径，null 表示不参与文件缓存 */
    private val cachePath: String? =
        if (manga) options.get(OkHttpModelLoader.mangaImageCacheOption) else null

    /** 本次数据来自书籍缓存文件（而非网络） */
    private var fromBookCache = false

    /** 本请求是否登记为这张图的下载方（决定失败/完成时谁负责唤醒等待者） */
    private val ownsDownload = AtomicBoolean(false)

    /** Glide 已取消本次加载 */
    @Volatile
    private var isCancelled = false

    @Volatile
    private var call: Call? = null

    companion object {
        // loadData 在 Glide 线程读取，onResponse/onFailure 在 OkHttp 回调线程写入，需有界 TTL LRU 缓存
        internal val failUrl = FailedUrlCache()

        /** 单张图片下载的最长等待时间：等同一文件的下载落盘 */
        private const val WAIT_DOWNLOAD_MS = 10_000L
    }

    override fun loadData(priority: Priority, callback: DataFetcher.DataCallback<in InputStream>) {
        this.callback = callback
        // 书籍图片缓存命中就直接读本地：预取写下的同一份文件，页面显示时不再重复下载
        val cached = readBookCache()
        if (cached != null) {
            deliverBookCache(cached)
            return
        }
        // 同一张图已有别的请求在下载：异步等待落盘，不占住 Glide 的取数线程
        val other = registerOrAwaitDownload()
        if (other != null) {
            Coroutine.async(coroutineScope, executeContext = IO) {
                withTimeoutOrNull(WAIT_DOWNLOAD_MS) { other.await() }
                readBookCache()?.let {
                    deliverBookCache(it)
                    return@async
                }
                if (isCancelled) return@async
                val retry = registerOrAwaitDownload()
                if (retry != null) {
                    withTimeoutOrNull(WAIT_DOWNLOAD_MS) { retry.await() }
                    readBookCache()?.let {
                        deliverBookCache(it)
                        return@async
                    }
                }
                if (isCancelled) {
                    finishDownload()
                    return@async
                }
                startNetworkRequest()
            }
            return
        }
        startNetworkRequest()
    }

    private fun deliverBookCache(input: InputStream) {
        if (isCancelled) {
            runCatching { input.close() }
            return
        }
        fromBookCache = true
        stream = input
        callback?.onDataReady(input)
    }

    private fun registerOrAwaitDownload(): CompletableDeferred<Unit>? {
        if (isCancelled) return null
        val path = cachePath ?: return null
        val other = BookHelp.registerImageDownload(File(path))
        if (other == null) {
            ownsDownload.set(true)
            // 防止登记与 cancel() 交错导致取消方错过释放
            if (isCancelled) {
                finishDownload()
            }
        }
        return other
    }

    private fun startNetworkRequest() {
        val callback = callback ?: run {
            finishDownload()
            return
        }
        if (failUrl.contains(url.toStringUrl())) {
            finishDownload()
            callback.onLoadFailed(NoStackTraceException("跳过加载失败的图片"))
            return
        }
        val loadOnlyWifi = options.get(OkHttpModelLoader.loadOnlyWifiOption) ?: false
        if (loadOnlyWifi && !appCtx.isWifiConnect) {
            finishDownload()
            callback.onLoadFailed(NoStackTraceException("只在wifi加载图片"))
            return
        }

        try {
            options.get(OkHttpModelLoader.sourceOriginOption)?.let { sourceUrl ->
                source = SourceHelp.getSource(sourceUrl)
            }

            analyzedUrl = AnalyzeUrl(
                url.toString(),
                dnsScope = DnsScope.IMAGE,
                source = source,
                coroutineContext = coroutineContext
            ).getGlideUrl()

            val requestBuilder = Request.Builder().url(analyzedUrl.toStringUrl())
            requestBuilder.addHeaders(analyzedUrl.headers)
            // 兜底:部分图床(CDN/WAF)会校验浏览器请求头,缺失时补默认 Accept 与 User-Agent
            analyzedUrl.headers?.let { headerMap ->
                if (headerMap.keys.none { it.equals("Accept", true) }) {
                    requestBuilder.header(
                        "Accept",
                        "image/avif,image/webp,image/apng,image/*,*/*;q=0.8"
                    )
                }
                if (headerMap.keys.none { it.equals("User-Agent", true) }) {
                    requestBuilder.header("User-Agent", AppConfig.userAgent)
                }
            }
            val request: Request = requestBuilder.build()
            if (isCancelled) {
                finishDownload()
                return
            }
            call = if (manga) {
                okHttpClientManga.newCall(request)
            } else {
                okHttpClient.newCall(request)
            }
            call?.enqueue(this)
        } catch (e: CancellationException) {
            finishDownload()
            throw e
        } catch (e: Exception) {
            finishDownload()
            callback.onLoadFailed(e)
        }
    }

    override fun cleanup() {
        isCancelled = true
        kotlin.runCatching {
            stream?.close()
        }
        responseBody?.close()
        coroutineContext.cancel()
        finishDownload()
        callback = null
    }

    override fun cancel() {
        isCancelled = true
        call?.cancel()
        coroutineContext.cancel()
        finishDownload()
    }

    override fun getDataClass(): Class<InputStream> = InputStream::class.java

    override fun getDataSource(): DataSource =
        if (fromBookCache) DataSource.LOCAL else DataSource.REMOTE

    private fun readBookCache(): InputStream? {
        val path = cachePath ?: return null
        val file = File(path)
        if (file.length() <= 0) return null
        return runCatching { file.inputStream() }.onFailure { it.printOnDebug() }.getOrNull()
    }

    private fun finishDownload() {
        val path = cachePath ?: return
        if (!ownsDownload.compareAndSet(true, false)) return
        BookHelp.finishImageDownload(File(path))
    }

    private fun writeBookCache(bytes: ByteArray) {
        val path = cachePath ?: return
        runCatching {
            BookHelp.writeImageFile(File(path), bytes)
        }.onFailure { it.printOnDebug() }
        finishDownload()
    }

    override fun onFailure(call: Call, e: IOException) {
        finishDownload()
        callback?.onLoadFailed(e)
    }

    override fun onResponse(call: Call, response: Response) {
        responseBody = response.body
        if (!response.isSuccessful) {
            if (!manga) {
                failUrl.add(url.toStringUrl())
            }
            finishDownload()
            callback?.onLoadFailed(HttpException(response.message, response.code))
            return
        }
        // 漫画图片要落到书籍缓存文件，必须整段读出并通过真图校验
        if (manga && cachePath != null) {
            Coroutine.async(coroutineScope, executeContext = IO) {
                var validBytes: ByteArray? = null
                try {
                    val decoded = runCatching {
                        val raw = responseBody?.bytes() ?: return@runCatching null
                        runScriptWithContext(coroutineContext) {
                            ImageUtils.decode(
                                url.toString(),
                                raw,
                                isCover = false,
                                source,
                                ReadManga.book
                            )
                        }
                    }.onFailure {
                        if (it is CancellationException) throw it
                        it.printOnDebug()
                    }.getOrNull()
                    if (decoded != null && BookHelp.checkImage(decoded)) {
                        writeBookCache(decoded)
                        validBytes = decoded
                    }
                } finally {
                    finishDownload()
                }
                if (!isCancelled) {
                    onStreamReady(validBytes?.inputStream())
                }
            }
            return
        }
        if (ImageUtils.skipDecode(source, !manga)) {
            onStreamReady(responseBody!!.byteStream())
            return
        }
        Coroutine.async(coroutineScope, executeContext = IO) {
            val decodeResult = runScriptWithContext(coroutineContext) {
                if (manga) {
                    ImageUtils.decode(
                        url.toString(),
                        responseBody!!.bytes(),
                        isCover = false,
                        source,
                        ReadManga.book
                    )?.inputStream()
                } else {
                    ImageUtils.decode(
                        analyzedUrl.toStringUrl(), responseBody!!.byteStream(),
                        isCover = true, source
                    )
                }
            }
            onStreamReady(decodeResult)
        }
    }

    private fun onStreamReady(inputStream: InputStream?) {
        if (inputStream == null) {
            if (!manga) {
                failUrl.add(url.toStringUrl())
            }
            callback?.onLoadFailed(NoStackTraceException("封面二次解密失败"))
        } else {
            if (!manga) {
                failUrl.remove(url.toStringUrl())
            }
            val contentLength: Long =
                if (inputStream is ByteArrayInputStream) inputStream.available().toLong()
                else responseBody!!.contentLength()
            stream = ContentLengthInputStream.obtain(inputStream, contentLength)
            callback?.onDataReady(stream)
        }
    }
}
