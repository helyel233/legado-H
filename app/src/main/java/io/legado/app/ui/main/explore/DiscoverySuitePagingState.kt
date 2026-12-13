package io.legado.app.ui.main.explore

import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import kotlinx.coroutines.sync.Mutex

internal data class SuiteRandomDeck(
    val signature: String,
    val mutex: Mutex = Mutex(),
    val queue: ArrayDeque<SearchBook> = ArrayDeque(),
    val seenKeys: LinkedHashSet<String> = linkedSetOf(),
    val nextPageByTarget: MutableMap<String, Int> = linkedMapOf(),
    var targetIndex: Int = 0,
    // Main 线程读、IO 线程写，加 @Volatile 保证可见性，避免重复预取。
    @Volatile var prefetching: Boolean = false
)

internal data class SuitePreparedBatch(
    val signature: String,
    val books: List<SearchBook>
)

internal data class SuiteDeckPageRequest(
    val tagUrl: String,
    val page: Int,
    val source: BookSource,
    val seed: Int
)

internal data class SuiteHorizontalPagingState(
    val signature: String,
    // nextPage/loading/exhausted 会被 Main(loadMore) 与 IO(首页加载) 访问，加 @Volatile 保证可见性。
    @Volatile var nextPage: Int = 2,
    @Volatile var loading: Boolean = false,
    @Volatile var exhausted: Boolean = false
)

internal data class SuiteRankedPagingState(
    val signature: String,
    // nextPage/loading/exhausted 会被 Main(loadMore) 与 IO(首页加载) 访问，加 @Volatile 保证可见性。
    @Volatile var nextPage: Int = 2,
    @Volatile var loading: Boolean = false,
    @Volatile var exhausted: Boolean = false
)

internal const val DISCOVERY_SUITE_SNAPSHOT_RANDOM_LIMIT = 36
internal const val DISCOVERY_SUITE_SNAPSHOT_HORIZONTAL_LIMIT = 72
internal const val DISCOVERY_SUITE_SNAPSHOT_WATERFALL_LIMIT = 24
internal const val DISCOVERY_SUITE_SNAPSHOT_RANKED_TOTAL_LIMIT = 72
internal const val RANKED_SUITE_SNAPSHOT_BOOK_LIMIT = 24
internal const val DISCOVERY_SUITE_SNAPSHOT_WIDGET_LIMIT = 20

internal fun String.limitDiscoverText(max: Int): String {
    return if (length <= max) this else "${take(max.coerceAtLeast(2) - 1)}..."
}

internal fun DiscoverySuiteWidget.validRandomTargets(): List<DiscoverySuiteWidgetTarget> {
    return targets.filter { it.sourceUrl.isNotBlank() && it.tagUrl.isNotBlank() }
}

internal fun DiscoverySuite.cacheSignature(): String {
    return widgets.joinToString(separator = "\u001D") { widget ->
        "${widget.order}\u001C${widget.cacheSignature()}"
    }
}

internal fun DiscoverySuiteWidget.cacheSignature(): String {
    return listOf(
        id,
        type,
        displayLimit.toString(),
        validRandomTargets().joinToString(separator = "\u001C") { it.suiteDeckKey() }
    ).joinToString(separator = "\u001D")
}

internal fun DiscoverySuiteWidget.snapshotBookLimit(): Int {
    return when (type) {
        DiscoverySuiteWidgetType.HorizontalBooks.value -> DISCOVERY_SUITE_SNAPSHOT_HORIZONTAL_LIMIT
        DiscoverySuiteWidgetType.WaterfallBooks.value -> DISCOVERY_SUITE_SNAPSHOT_WATERFALL_LIMIT
        DiscoverySuiteWidgetType.RankedList.value -> DISCOVERY_SUITE_SNAPSHOT_RANKED_TOTAL_LIMIT
        else -> DISCOVERY_SUITE_SNAPSHOT_RANDOM_LIMIT
    }
}

internal fun DiscoverySuiteWidget.deckSignature(): String {
    return validRandomTargets().joinToString("|") { it.suiteDeckKey() } + "|$displayLimit|$type"
}

internal fun DiscoverySuiteWidget.horizontalPagingSignature(): String {
    return validRandomTargets().firstOrNull()?.suiteDeckKey().orEmpty() + "|$type"
}

internal fun DiscoverySuiteWidget.rankedPagingKey(target: DiscoverySuiteWidgetTarget): String {
    return "$id\n${target.suiteDeckKey()}"
}

internal fun DiscoverySuiteWidget.rankedPagingSignature(target: DiscoverySuiteWidgetTarget): String {
    return "${target.suiteDeckKey()}|$type|$displayLimit"
}

internal fun DiscoverySuiteWidgetTarget.suiteDeckKey(): String {
    return "$sourceUrl\n$tagUrl"
}

internal fun DiscoverySuiteWidget.isSuiteButtonOnlyWidget(): Boolean {
    return type == DiscoverySuiteWidgetType.TagBar.value ||
        type == DiscoverySuiteWidgetType.RankButtons.value
}

internal fun SearchBook.suiteDeckKey(): String {
    return when {
        bookUrl.isNotBlank() -> "$origin|$bookUrl"
        author.isNotBlank() -> "$origin|$name|$author"
        else -> "$origin|$name"
    }
}
