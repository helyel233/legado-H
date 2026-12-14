package io.legado.app.help.source

import com.script.rhino.runScriptWithContext
import io.legado.app.constant.BookSourceType
import io.legado.app.constant.BookType
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind
import io.legado.app.help.CacheManager
import io.legado.app.ui.main.explore.ExploreInfoMapStore.exploreInfoMapList
import io.legado.app.utils.ACache
import io.legado.app.utils.GSON
import io.legado.app.utils.InfoMap
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.isJsonArray
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 采用md5作为key可以在分类修改后自动重新计算,不需要手动刷新
 */

private val mutexMap by lazy { ConcurrentHashMap<String, Mutex>() }
private val exploreKindsMap by lazy { ConcurrentHashMap<String, List<ExploreKind>>() }
private val exploreKindsVersions by lazy { ConcurrentHashMap<String, AtomicLong>() }
private val exploreKindsKeysBySource by lazy { ConcurrentHashMap<String, MutableSet<String>>() }
private val aCache by lazy { ACache.get("explore") }

fun getExploreKindsVersion(sourceUrl: String): Long {
    return exploreKindsVersions[sourceUrl]?.get() ?: 0L
}

private fun trackExploreKindsKey(sourceUrl: String, key: String) {
    exploreKindsKeysBySource
        .computeIfAbsent(sourceUrl) { ConcurrentHashMap.newKeySet() }
        .add(key)
}

/**
 * 统一失效单个书源的发现分类缓存：
 * 1. 递增该源版本号，通知经典/现代/弹窗等所有 UI 层缓存立即感知过期
 * 2. 清理该源已记录的全部内存与磁盘分类缓存键，避免切换源内站点后残留旧键
 */
fun invalidateExploreKinds(sourceUrl: String) {
    if (sourceUrl.isBlank()) return
    exploreKindsVersions.computeIfAbsent(sourceUrl) { AtomicLong(0L) }.incrementAndGet()
    val trackedKeys = exploreKindsKeysBySource.remove(sourceUrl) ?: return
    trackedKeys.forEach { key ->
        exploreKindsMap.remove(key)
        runCatching { aCache.remove(key) }
    }
}

internal fun BookSource.getExploreKindsKey(): String {
    val loginInfoHash = CacheManager.get("userInfo_$bookSourceUrl")
        ?.let { MD5Utils.md5Encode16(it) }
        .orEmpty()
    val infoMapHash = exploreInfoMapList[bookSourceUrl]?.let { map ->
        if (map.isEmpty()) "" else MD5Utils.md5Encode16(
            map.entries.sortedBy { it.key }.joinToString("\u001F") { "${it.key}=${it.value}" }
        )
    } ?: CacheManager.get("infoMap_$bookSourceUrl")
        ?.let { MD5Utils.md5Encode16(it) }
        .orEmpty()
    val sourceState = listOf(
        MD5Utils.md5Encode16(getVariable()),
        loginInfoHash,
        infoMapHash,
        get("type"),
        get("order"),
        get("hostIndex"),
        get("host")
    ).joinToString("|")
    return MD5Utils.md5Encode(
        listOf(
            bookSourceUrl,
            exploreUrl.orEmpty(),
            jsLib.orEmpty(),
            lastUpdateTime.toString(),
            sourceState
        ).joinToString("\n")
    )
}

suspend fun BookSourcePart.exploreKinds(): List<ExploreKind> {
    val source = withContext(Dispatchers.IO) { getBookSource() } ?: return emptyList()
    return source.exploreKinds()
}

suspend fun BookSource.exploreKinds(): List<ExploreKind> {
    val exploreKindsKey = getExploreKindsKey()
    exploreKindsMap[exploreKindsKey]?.let { return it }
    val exploreUrl = exploreUrl
    if (exploreUrl.isNullOrBlank()) {
        return emptyList()
    }
    val mutex = mutexMap.computeIfAbsent(bookSourceUrl) { Mutex() }
    mutex.withLock {
        val lockedKey = getExploreKindsKey()
        exploreKindsMap[lockedKey]?.let { return it }
        trackExploreKindsKey(bookSourceUrl, lockedKey)
        val kinds = arrayListOf<ExploreKind>()
        var failed = false
        withContext(Dispatchers.IO) {
            kotlin.runCatching {
                val ruleStr = when {
                    exploreUrl.startsWith("@js:", true) -> {
                        val exploreInfoMap = exploreInfoMapList[bookSourceUrl] ?: InfoMap(bookSourceUrl).also {
                            exploreInfoMapList.put(bookSourceUrl, it)
                        }
                        aCache.getAsString(lockedKey)
                            ?.takeIf { it.isNotBlank() && exploreInfoMap.hasPersisted() }
                            ?: run {
                                runScriptWithContext {
                                    evalJS(exploreUrl.substring(4)) {
                                        put("infoMap", exploreInfoMap)
                                    }?.toString()?.trim().orEmpty()
                                }.also { rule ->
                                    if (rule.isValidExploreKindsRule()) {
                                        val postEvalKey = getExploreKindsKey()
                                        trackExploreKindsKey(bookSourceUrl, postEvalKey)
                                        aCache.put(postEvalKey, rule)
                                    }
                                    // 分类 JS 的 infoMap 副作用必须立即持久化，避免重启后缓存命中却读到空 map
                                    exploreInfoMap.saveNow()
                                }
                            }
                    }
                    exploreUrl.startsWith("<js>", true) -> {
                        val exploreInfoMap = exploreInfoMapList[bookSourceUrl] ?: InfoMap(bookSourceUrl).also {
                            exploreInfoMapList.put(bookSourceUrl, it)
                        }
                        aCache.getAsString(lockedKey)
                            ?.takeIf { it.isNotBlank() && exploreInfoMap.hasPersisted() }
                            ?: run {
                                runScriptWithContext {
                                    evalJS(exploreUrl.substring(4, exploreUrl.lastIndexOf("<"))) {
                                        put("infoMap", exploreInfoMap)
                                    }?.toString()?.trim().orEmpty()
                                }.also { rule ->
                                    if (rule.isValidExploreKindsRule()) {
                                        val postEvalKey = getExploreKindsKey()
                                        trackExploreKindsKey(bookSourceUrl, postEvalKey)
                                        aCache.put(postEvalKey, rule)
                                    }
                                    exploreInfoMap.saveNow()
                                }
                            }
                    }
                    else -> exploreUrl
                }
                if (!ruleStr.isValidExploreKindsRule()) {
                    return@runCatching
                }
                if (ruleStr.isJsonArray()) {
                    GSON.fromJsonArray<ExploreKind>(ruleStr).getOrThrow().let {
                        kinds.addAll(it)
                    }
                } else {
                    ruleStr.split("(&&|\n)+".toRegex()).forEach { kindStr ->
                        val kindCfg = kindStr.split("::")
                        kinds.add(ExploreKind(kindCfg.first(), kindCfg.getOrNull(1)))
                    }
                }
            }.onFailure {
                if (it is CancellationException) throw it
                failed = true
                kinds.add(ExploreKind("ERROR:${it.localizedMessage}", it.stackTraceToString()))
                it.printOnDebug()
            }
        }
        if (!failed) {
            val finalKey = getExploreKindsKey()
            trackExploreKindsKey(bookSourceUrl, finalKey)
            exploreKindsMap[finalKey] = kinds
        }
        return kinds
    }
}

private fun String.isValidExploreKindsRule(): Boolean {
    val rule = trim()
    if (rule.isBlank()) return false
    if (rule.equals("null", ignoreCase = true)) return false
    if (rule.equals("undefined", ignoreCase = true)) return false
    return true
}

suspend fun BookSourcePart.clearExploreKindsCache() {
    withContext(Dispatchers.IO) {
        val source = getBookSource() ?: return@withContext
        source.clearExploreKindsCache()
    }
}

suspend fun BookSource.clearExploreKindsCache() {
    withContext(Dispatchers.IO) {
        invalidateExploreKinds(bookSourceUrl)
        val exploreKindsKey = getExploreKindsKey()
        runCatching { aCache.remove(exploreKindsKey) }
        exploreKindsMap.remove(exploreKindsKey)
    }
}

fun BookSource.exploreKindsJson(): String {
    val exploreKindsKey = getExploreKindsKey()
    return aCache.getAsString(exploreKindsKey)?.takeIf { it.isJsonArray() }
        ?: exploreUrl.takeIf { it.isJsonArray() }
        ?: ""
}

fun BookSource.getBookType(): Int {
    return when (bookSourceType) {
        BookSourceType.file -> BookType.text or BookType.webFile
        BookSourceType.image -> BookType.image
        BookSourceType.audio -> BookType.audio
        BookSourceType.video -> BookType.video
        else -> BookType.text
    }
}
