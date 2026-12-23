package io.legado.app.ui.rss.article

import android.app.Application
import android.content.Intent
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssReadRecord
import io.legado.app.data.entities.RssSource
import io.legado.app.help.source.removeSortCache

private val filterTokenRegex = Regex("""\s+""")

internal fun filterRssArticles(
    articles: List<RssArticle>,
    unreadOnly: Boolean,
    query: String
): List<RssArticle> {
    val base = if (unreadOnly) articles.filter { !it.read } else articles
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return base
    val tokens = trimmed.split(filterTokenRegex).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return base
    return base.filter { article ->
        val title = article.title
        val desc = article.description.orEmpty()
        tokens.all { token ->
            title.contains(token, ignoreCase = true) || desc.contains(token, ignoreCase = true)
        }
    }
}

internal fun filterReadRecords(
    records: List<RssReadRecord>,
    query: String
): List<RssReadRecord> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return records
    val tokens = trimmed.split(filterTokenRegex).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return records
    return records.filter { item ->
        val title = item.title.orEmpty()
        val link = item.record
        val origin = item.origin
        tokens.all { token ->
            title.contains(token, ignoreCase = true) ||
                link.contains(token, ignoreCase = true) ||
                origin.contains(token, ignoreCase = true)
        }
    }
}

class RssSortViewModel(application: Application) : BaseViewModel(application) {
    var url: String? = null
    var sortUrl: String? = null
    var rssSource: RssSource? = null
    var order = System.currentTimeMillis()
    val articleStyle get() = rssSource?.articleStyle
    var searchKey: String? = null
    var sourceName: String? = null

    fun initData(intent: Intent, finally: () -> Unit) {
        execute {
            url = intent.getStringExtra("sourceUrl")
            url?.let { url ->
                rssSource = appDb.rssSourceDao.getByKey(url)
                rssSource?.let {
                    sourceName = it.sourceName
                } ?: let {
                    rssSource = RssSource(sourceUrl = url)
                }
            }
            sortUrl = intent.getStringExtra("sortUrl") ?: sortUrl
            searchKey = intent.getStringExtra("key")
        }.onFinally {
            finally()
        }
    }

    fun switchLayout() {
        rssSource?.let {
            if (it.articleStyle < 4) {
                it.articleStyle += 1
            } else {
                it.articleStyle = 0
            }
            execute {
                appDb.rssSourceDao.update(it)
            }
        }
    }

    fun clearArticles() {
        execute {
            url?.let {
                appDb.rssArticleDao.delete(it)
            }
            order = System.currentTimeMillis()
        }.onSuccess {

        }
    }

    fun markAllRead(articles: List<RssArticle>, onDone: (() -> Unit)? = null) {
        if (articles.isEmpty()) return
        execute {
            val now = System.currentTimeMillis()
            val records = articles.map { it.toRecord().copy(read = true, readTime = now) }
            appDb.rssReadRecordDao.markAllReadPreservingProgress(records, now)
        }.onSuccess {
            onDone?.invoke()
        }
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

    fun clearSortCache(onFinally: () -> Unit) {
        execute {
            rssSource?.removeSortCache()
        }.onFinally {
            onFinally.invoke()
        }
    }

    fun getRecords(origin: String? = null): List<RssReadRecord> {
        origin?.let {
            return appDb.rssReadRecordDao.getRecordsByOrigin(it)
        }
        return appDb.rssReadRecordDao.getRecords()
    }

    fun loadRecords(origin: String? = null, onLoaded: (List<RssReadRecord>) -> Unit) {
        execute {
            getRecords(origin)
        }.onSuccess {
            onLoaded(it)
        }
    }

    fun countRecords(origin: String? = null): Int {
        origin?.let {
            return appDb.rssReadRecordDao.countRecordsByOrigin(it)
        }
        return appDb.rssReadRecordDao.countRecords
    }

    fun deleteRecord(record: RssReadRecord, onDeleted: () -> Unit) {
        execute {
            appDb.rssReadRecordDao.deleteRecord(record.record, record.origin)
        }.onSuccess {
            onDeleted()
        }
    }

    fun deleteAllRecord(origin: String? = null) {
        execute {
            origin?.let {
                appDb.rssReadRecordDao.deleteRecordsByOrigin(it)
                return@execute
            }
            appDb.rssReadRecordDao.deleteAllRecord()
        }
    }

}
