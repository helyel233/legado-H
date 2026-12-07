package io.legado.app.help.source

import io.legado.app.constant.SourceType
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.RssSource
import io.legado.app.model.SharedJsScope
import io.legado.app.help.http.dns.DnsScope
import org.htmlunit.corejs.javascript.TopLevel
import kotlin.coroutines.CoroutineContext

fun BaseSource.getShareScope(
    coroutineContext: CoroutineContext? = null,
    dnsScope: DnsScope = getNetworkDnsScope(),
): TopLevel? {
    val bookSource = this as? BookSource
    return SharedJsScope.getScope(
        jsLib = jsLib,
        coroutineContext = coroutineContext,
        dnsScope = dnsScope,
        bookSourceScope = bookSource != null,
        scopeNamespace = bookSource?.let { BookSourceStorageScope.namespace(it.bookSourceUrl) },
    )
}

fun BaseSource.getSourceType(): Int {
    return when (this) {
        is BookSource -> SourceType.book
        is RssSource -> SourceType.rss
        else -> error("unknown source type: ${this::class.simpleName}.")
    }
}
