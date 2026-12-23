package io.legado.app.model

import io.legado.app.data.entities.RssSource
import io.legado.app.help.source.RssSourceDiagnosisEngine
import io.legado.app.help.source.SourceFailureReason
import io.legado.app.help.source.sortUrls
import io.legado.app.model.rss.Rss
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout

/**
 * 订阅源批量校验。
 *
 * 失败源集合 [failedUrls] 为纯内存态，不污染用户 sourceGroup 分组。
 */
object CheckRssSource {

    /** 并发数取保守值：部分分类页规则会借 WebView 池渲染，并发太高互相排队反而慢 */
    private const val CONCURRENT_COUNT = 4

    private var job: Job? = null
    private val _failedUrls = MutableStateFlow<Set<String>>(emptySet())
    val failedUrls: StateFlow<Set<String>> = _failedUrls.asStateFlow()

    fun isRunning(): Boolean = job?.isActive == true

    fun start(scope: CoroutineScope, sources: List<RssSource>) {
        stop()
        if (sources.isEmpty()) return
        _failedUrls.value = emptySet()
        job = scope.launch {
            try {
                val semaphore = Semaphore(CONCURRENT_COUNT)
                coroutineScope {
                    sources.forEach { source ->
                        launch {
                            semaphore.withPermit {
                                check(source)
                            }
                        }
                    }
                }
            } finally {
                Debug.finishRssChecking()
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        Debug.finishRssChecking()
    }

    /** 校验单个订阅源，结果写入 [Debug] 消息缓存与 [failedUrls]；返回是否成功 */
    suspend fun check(rssSource: RssSource): Boolean {
        val startMs = System.currentTimeMillis()
        Debug.startChecking(rssSource.sourceUrl)
        return try {
            withTimeout(CheckSource.timeout) {
                val sort = rssSource.sortUrls().first()
                Rss.getArticlesAwait(sort.first, sort.second, rssSource, 1)
            }
            val elapsed = System.currentTimeMillis() - startMs
            _failedUrls.update { it - rssSource.sourceUrl }
            Debug.updateFinalMessage(
                rssSource.sourceUrl,
                RssSourceDiagnosisEngine.formatCheckMessage(true, elapsed, SourceFailureReason.NONE)
            )
            true
        } catch (e: Throwable) {
            // 整体被取消（离开页面/手动停止）时不能伪装成「校验失败」
            currentCoroutineContext().ensureActive()
            val elapsed = System.currentTimeMillis() - startMs
            val reason = RssSourceDiagnosisEngine.classifyThrowable(e)
            _failedUrls.update { it + rssSource.sourceUrl }
            Debug.updateFinalMessage(
                rssSource.sourceUrl,
                RssSourceDiagnosisEngine.formatCheckMessage(false, elapsed, reason)
            )
            false
        }
    }
}
