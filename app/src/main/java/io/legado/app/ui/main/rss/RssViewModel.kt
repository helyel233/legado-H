package io.legado.app.ui.main.rss

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.script.rhino.runScriptWithContext
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssSource
import io.legado.app.help.source.SourceHelp
import io.legado.app.help.source.extractJsFromRule
import io.legado.app.help.source.sortUrls
import io.legado.app.help.webView.WebViewPool
import io.legado.app.model.rss.Rss
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger

data class RssBatchRefreshState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Int = 0
)

class RssViewModel(application: Application) : BaseViewModel(application) {

    private val _batchRefreshState = MutableStateFlow(RssBatchRefreshState())
    val batchRefreshState: StateFlow<RssBatchRefreshState> = _batchRefreshState.asStateFlow()
    private var batchRefreshJob: Job? = null

    fun refreshAllEnabled(sources: List<RssSource>) {
        val targets = filterRefreshableSources(sources)
        if (targets.isEmpty()) {
            context.toastOnUi(R.string.rss_source_empty)
            return
        }
        batchRefreshJob?.cancel()
        _batchRefreshState.value = RssBatchRefreshState(running = true, done = 0, total = targets.size, failed = 0)
        batchRefreshJob = viewModelScope.launch(Dispatchers.IO) {
            val semaphore = Semaphore(4)
            val doneCount = AtomicInteger(0)
            val failedCount = AtomicInteger(0)
            try {
                coroutineScope {
                    targets.forEach { source ->
                        launch {
                            semaphore.withPermit {
                                val ok = try {
                                    withTimeout(15_000L) {
                                        val sort = source.sortUrls().firstOrNull { it.second.isNotBlank() }
                                            ?: ("" to source.sourceUrl)
                                        val result = Rss.getArticlesAwait(
                                            sortName = sort.first,
                                            sortUrl = sort.second,
                                            rssSource = source,
                                            page = 1,
                                            webViewPoolScope = WebViewPool.Scope.RSS
                                        )
                                        val articles = result.first
                                        var order = System.currentTimeMillis()
                                        articles.forEach { it.order = order-- }
                                        if (articles.isNotEmpty()) {
                                            appDb.rssArticleDao.insert(*articles.toTypedArray())
                                            if (!source.ruleNextPage.isNullOrEmpty()) {
                                                appDb.rssArticleDao.clearOld(source.sourceUrl, sort.first, order)
                                            }
                                        }
                                    }
                                    true
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                    false
                                }
                                val done = doneCount.incrementAndGet()
                                val failed = if (ok) failedCount.get() else failedCount.incrementAndGet()
                                _batchRefreshState.value = RssBatchRefreshState(
                                    running = true,
                                    done = done,
                                    total = targets.size,
                                    failed = failed
                                )
                            }
                        }
                    }
                }
            } finally {
                val finalDone = doneCount.get()
                val finalFailed = failedCount.get()
                _batchRefreshState.value = RssBatchRefreshState(
                    running = false,
                    done = finalDone,
                    total = targets.size,
                    failed = finalFailed
                )
            }
        }
    }

    fun cancelRefreshAll() {
        batchRefreshJob?.cancel()
        batchRefreshJob = null
    }

    fun toggleArticleRead(article: RssArticle, onDone: ((Boolean) -> Unit)? = null) {
        val targetRead = !article.read
        execute {
            appDb.rssReadRecordDao.toggleReadPreservingProgress(
                article.toRecord(),
                targetRead,
                System.currentTimeMillis()
            )
            targetRead
        }.onSuccess {
            onDone?.invoke(it)
        }
    }

    fun topSource(vararg sources: RssSource) {
        execute {
            sources.sortBy { it.customOrder }
            val minOrder = appDb.rssSourceDao.minOrder - 1
            val array = Array(sources.size) {
                sources[it].copy(customOrder = minOrder - it)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun bottomSource(vararg sources: RssSource) {
        execute {
            sources.sortBy { it.customOrder }
            val maxOrder = appDb.rssSourceDao.maxOrder + 1
            val array = Array(sources.size) {
                sources[it].copy(customOrder = maxOrder + it)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun del(vararg rssSource: RssSource) {
        execute {
            SourceHelp.deleteRssSources(rssSource.toList())
        }
    }

    fun disable(rssSource: RssSource) {
        execute {
            rssSource.enabled = false
            appDb.rssSourceDao.update(rssSource)
        }
    }

    fun getSingleUrl(rssSource: RssSource, onSuccess: (url: String) -> Unit) {
        execute {
            var sortUrl = rssSource.sortUrl
            if (!sortUrl.isNullOrBlank()) {
                if (sortUrl.startsWith("<js>", false)
                    || sortUrl.startsWith("@js:", false)
                ) {
                    val jsStr = sortUrl.extractJsFromRule().orEmpty()
                    val result = runScriptWithContext {
                        rssSource.evalJS(jsStr)?.toString()
                    }
                    if (!result.isNullOrBlank()) {
                        sortUrl = result
                    }
                }
                if (sortUrl.contains("::")) {
                    return@execute sortUrl.split("::")[1]
                } else {
                    return@execute sortUrl
                }
            }
            rssSource.sourceUrl
        }.timeout(10000)
            .onSuccess {
                onSuccess.invoke(it)
            }.onError {
                context.toastOnUi(it.localizedMessage)
            }
    }

    fun  launchRssWithHtml(rssSource: RssSource, noStartHtml: () -> Unit, isStartHtml: (html: String) -> Unit) {
        execute {
            val startHtml = rssSource.startHtml ?: return@execute null
            return@execute when {
                startHtml.startsWith("@js:") -> runScriptWithContext {
                    rssSource.evalJS(startHtml.substring(4)).toString()
                }

                startHtml.startsWith("<js>") -> runScriptWithContext {
                    rssSource.evalJS(startHtml.extractJsFromRule().orEmpty()).toString()
                }

                else -> startHtml
            }
        }.timeout(10000)
            .onSuccess {
                if (it.isNullOrBlank()) {
                    noStartHtml.invoke()
                } else {
                    isStartHtml.invoke(it)
                }
            }.onError {
                context.toastOnUi(it.localizedMessage)
            }
    }


}