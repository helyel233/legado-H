package io.legado.app.ui.main.explore

import androidx.collection.LruCache
import com.script.rhino.runScriptWithContext
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.BaseSource
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.help.source.getExploreKindsVersion
import io.legado.app.ui.login.SourceLoginJsExtensions
import io.legado.app.utils.InfoMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

internal fun shouldRebindGlassBackground(
    lastSignature: String?,
    currentSignature: String,
    hasBackground: Boolean
): Boolean = !hasBackground || lastSignature != currentSignature

internal fun exploreKindsInFlightKey(
    sourceUrl: String,
    lastUpdateTime: Long,
    version: Long
): String = "$sourceUrl|$lastUpdateTime|$version"

internal fun normalizeExploreActionScript(action: String): String {
    var value = action.trim()
    if (value.startsWith("@js:", ignoreCase = true)) {
        return value.substring(4).trim()
    }
    if (value.startsWith("<js>", ignoreCase = true) && value.endsWith("</js>", ignoreCase = true)) {
        return value.substring(4, value.length - 5).trim()
    }
    value = when {
        value.startsWith("{\\{") && value.endsWith("}}") -> value.substring(3, value.length - 2)
        value.startsWith("{{") && value.endsWith("}}") -> value.substring(2, value.length - 2)
        value.startsWith("{") && value.endsWith("}") && isExploreExecutableObjectScript(value) ->
            value.substring(1, value.length - 1)
        else -> value
    }
    return value.trim()
}

private fun isExploreExecutableObjectScript(value: String): Boolean {
    return value.contains("java.", ignoreCase = true) ||
        value.contains("source.", ignoreCase = true) ||
        value.contains("infoMap", ignoreCase = true)
}

/**
 * 发现页书源 `InfoMap` 全局共享缓存（供发现页、书源分类求值、`WebBook` 与低内存裁剪共用）。
 */
object ExploreInfoMapStore {
    val exploreInfoMapList = LruCache<String, InfoMap>(99)

    fun getOrCreate(sourceUrl: String): InfoMap {
        return exploreInfoMapList[sourceUrl] ?: InfoMap(sourceUrl).also {
            exploreInfoMapList.put(sourceUrl, it)
        }
    }

    fun trimMemory(aggressive: Boolean) {
        val cleanKeys = exploreInfoMapList.snapshot()
            .entries
            .filter { !it.value.needSave }
            .map { it.key }
        if (cleanKeys.isEmpty()) return
        val evictCount = if (aggressive) cleanKeys.size else cleanKeys.size / 2
        for (i in 0 until evictCount) {
            val key = cleanKeys[i]
            val current = exploreInfoMapList[key]
            if (current != null && !current.needSave) {
                exploreInfoMapList.remove(key)
            }
        }
    }

    suspend fun saveDirtyNow() = coroutineScope {
        exploreInfoMapList.snapshot()
            .filter { (_, infoMap) -> infoMap.needSave }
            .map { (_, infoMap) ->
                launch(IO) { infoMap.saveNow() }
            }
            .joinAll()
    }
}

internal data class ExploreKindRow(
    val items: List<ExploreKind>,
    val weighted: Boolean,
)

/**
 * 按 Legado `FlexChildStyle`（`layout_wrapBefore` / `layout_flexBasisPercent` / `layout_flexGrow`）
 * 将发现分类切分为视觉行：
 * - 带 `flexBasisPercent > 0` 的按比例累加至 1.0 换行，行内按比例分配权重；
 * - 未指定 `flexBasisPercent` 但带 `flexGrow > 0` 的按最多 4 列均分行；
 * - 无弹性比例的默认条目连续合并为自然换行行（交由 Compose `FlowRow` 排版）。
 */
internal fun packExploreKindRows(kinds: List<ExploreKind>): List<ExploreKindRow> {
    if (kinds.isEmpty()) return emptyList()
    val rows = ArrayList<ExploreKindRow>()
    var currentItems = ArrayList<ExploreKind>()
    var currentWeighted = false
    var currentBasis = 0f

    fun flush() {
        if (currentItems.isNotEmpty()) {
            rows.add(ExploreKindRow(currentItems, currentWeighted))
            currentItems = ArrayList()
            currentBasis = 0f
        }
    }

    for (kind in kinds) {
        val style = kind.style()
        val basis = style.layout_flexBasisPercent
        val grow = style.layout_flexGrow
        val isWeighted = basis > 0f || grow > 0f

        if (style.layout_wrapBefore && currentItems.isNotEmpty()) {
            flush()
        }
        if (currentItems.isNotEmpty() && currentWeighted != isWeighted) {
            flush()
        }

        if (isWeighted) {
            currentWeighted = true
            val effectiveBasis = if (basis > 0f) basis else 0.25f
            if (currentItems.isNotEmpty() && currentBasis + effectiveBasis > 1.001f) {
                flush()
                currentWeighted = true
            }
            currentItems.add(kind)
            currentBasis += effectiveBasis
            if (basis >= 0.99f) {
                flush()
            }
        } else {
            currentWeighted = false
            currentItems.add(kind)
        }
    }
    flush()
    return rows
}

/**
 * 经典发现页书源分类内存缓存与 Rhino JS 求值器（脱离 RecyclerView/ViewHolder 生命周期）。
 */
internal class ExploreKindsCache {
    private val sourceCache = LruCache<String, BookSource>(32)
    private val sourceKinds = LruCache<String, List<ExploreKind>>(32)
    private val sourceKindsVersions = ConcurrentHashMap<String, Long>()
    private val inFlightKinds =
        ConcurrentHashMap<String, CompletableDeferred<Pair<BookSource?, List<ExploreKind>>>>()
    private val inFlightViewNames = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    fun clearSourceCache(url: String) {
        sourceKinds.remove(url)
        sourceCache.remove(url)
        sourceKindsVersions.remove(url)
    }

    fun hasNonEmptyKinds(url: String): Boolean = !sourceKinds.get(url).isNullOrEmpty()

    fun isStale(url: String): Boolean {
        if (sourceKinds.get(url) == null) return false
        return sourceKindsVersions[url] != getExploreKindsVersion(url)
    }

    fun getCached(url: String): Pair<BookSource?, List<ExploreKind>>? {
        val kinds = sourceKinds.get(url) ?: return null
        return sourceCache.get(url) to kinds
    }

    internal fun evictIfStale(url: String, lastUpdateTime: Long) {
        val updateTimeChanged =
            sourceCache.get(url)?.let { it.lastUpdateTime != lastUpdateTime } == true
        val versionChanged =
            sourceKinds.get(url) != null && sourceKindsVersions[url] != getExploreKindsVersion(url)
        if (updateTimeChanged || versionChanged) {
            clearSourceCache(url)
        }
    }

    suspend fun loadExploreKinds(source: BookSourcePart): Pair<BookSource?, List<ExploreKind>> {
        val url = source.bookSourceUrl
        evictIfStale(url, source.lastUpdateTime)
        val inFlightKey = exploreKindsInFlightKey(
            sourceUrl = url,
            lastUpdateTime = source.lastUpdateTime,
            version = getExploreKindsVersion(url)
        )
        val cachedSource = sourceCache.get(url)
        val cachedKinds = sourceKinds.get(url)?.takeIf { it.isNotEmpty() }
        if (cachedSource != null && cachedKinds != null) {
            return cachedSource to cachedKinds
        }
        inFlightKinds[inFlightKey]?.let { existing ->
            return try {
                existing.await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                sourceCache.get(url) to
                    (sourceKinds.get(url)?.takeIf { it.isNotEmpty() } ?: emptyList())
            }
        }
        val deferred = CompletableDeferred<Pair<BookSource?, List<ExploreKind>>>()
        val prev = inFlightKinds.putIfAbsent(inFlightKey, deferred)
        if (prev != null) {
            return try {
                prev.await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                sourceCache.get(url) to
                    (sourceKinds.get(url)?.takeIf { it.isNotEmpty() } ?: emptyList())
            }
        }
        try {
            evictIfStale(url, source.lastUpdateTime)
            val bookSource = sourceCache.get(url) ?: withContext(IO) {
                source.getBookSource()
            }?.also {
                sourceCache.put(url, it)
            }
            var kinds = sourceKinds.get(url)?.takeIf { it.isNotEmpty() }
                ?: bookSource?.exploreKinds()
                ?: emptyList()
            if (kinds.isEmpty() && bookSource != null) {
                bookSource.clearExploreKindsCache()
                kinds = bookSource.exploreKinds()
            }
            sourceKinds.put(url, kinds)
            sourceKindsVersions[url] = getExploreKindsVersion(url)
            val result = bookSource to kinds
            deferred.complete(result)
            return result
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightKinds.remove(inFlightKey)
        }
    }

    suspend fun refreshExploreKinds(source: BookSourcePart): Pair<BookSource?, List<ExploreKind>> {
        val url = source.bookSourceUrl
        clearSourceCache(url)
        val bookSource = withContext(IO) {
            source.getBookSource()
        }?.also {
            sourceCache.put(url, it)
        }
        val kinds = if (bookSource != null) {
            withContext(IO) {
                bookSource.clearExploreKindsCache()
                bookSource.exploreKinds()
            }
        } else {
            withContext(IO) {
                source.clearExploreKindsCache()
            }
            emptyList()
        }
        sourceKinds.put(url, kinds)
        sourceKindsVersions[url] = getExploreKindsVersion(url)
        return bookSource to kinds
    }

    suspend fun evalUiJs(
        jsStr: String,
        source: BookSource?,
        infoMap: InfoMap,
        infoVersion: Int = 0,
    ): String? {
        val target = source ?: return null
        val cacheKey = "${target.bookSourceUrl}\u001F$jsStr\u001F$infoVersion"
        inFlightViewNames[cacheKey]?.let { return it.await() }
        val deferred = CompletableDeferred<String?>()
        val prev = inFlightViewNames.putIfAbsent(cacheKey, deferred)
        if (prev != null) {
            return prev.await()
        }
        try {
            val result = try {
                withContext(IO) {
                    runScriptWithContext {
                        target.evalJS(jsStr) {
                            put("infoMap", infoMap)
                        }.toString()
                    }
                }
            } catch (e: Exception) {
                AppLog.put(target.getTag() + " exploreUi err:" + (e.localizedMessage ?: e.toString()), e)
                null
            }
            deferred.complete(result)
            return result
        } finally {
            inFlightViewNames.remove(cacheKey)
        }
    }

    suspend fun evalButtonClick(
        jsStr: String,
        source: BaseSource?,
        infoMap: InfoMap,
        name: String,
        java: SourceLoginJsExtensions,
        reUiCount: AtomicInteger? = null,
        onStateChanged: (() -> Unit)? = null,
        forceRefresh: Boolean = false
    ) {
        val target = source ?: return
        val sourceKey = target.getKey()
        val beforeVersion = getExploreKindsVersion(sourceKey)
        val beforeReUi = reUiCount?.get() ?: 0
        val script = normalizeExploreActionScript(jsStr)
        try {
            withContext(IO) {
                runScriptWithContext {
                    target.evalJS(script) {
                        put("java", java)
                        put("infoMap", infoMap)
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.put("ExploreUI Button $name JavaScript error", e)
        }
        if (onStateChanged != null &&
            (forceRefresh || getExploreKindsVersion(sourceKey) != beforeVersion) &&
            (reUiCount == null || reUiCount.get() == beforeReUi)
        ) {
            withContext(Main) {
                onStateChanged()
            }
        }
    }
}
