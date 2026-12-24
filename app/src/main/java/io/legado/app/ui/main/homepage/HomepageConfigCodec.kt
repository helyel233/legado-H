package io.legado.app.ui.main.homepage

import androidx.room.withTransaction
import com.google.gson.JsonParser
import io.legado.app.data.appDb
import io.legado.app.data.entities.HomepageCustomSet
import io.legado.app.data.entities.HomepageModule
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.GSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 首页配置快照，用于 JSON 导出 / 导入分享 */
data class HomepageConfigSnapshot(
    val version: Int = HomepageConfigCodec.CURRENT_VERSION,
    val layoutMode: Int = 0,
    val preloadMode: Int = 0,
    val customSets: List<HomepageCustomSet> = emptyList(),
    val modules: List<HomepageModule> = emptyList(),
)

/** 首页配置导入结果统计 */
data class HomepageImportResult(
    val importedModules: Int,
    val importedSets: Int,
    val skippedMissingSource: Int,
)

/**
 * 首页配置 JSON 编解码与导入导出仓储边界。
 * 覆盖导入前必须先完成解码与本地源匹配；有效数据为 0 时中止，绝不清零现有首页。
 */
object HomepageConfigCodec {

    const val CURRENT_VERSION = 1
    private const val SQL_CHUNK_SIZE = 500

    fun encode(snapshot: HomepageConfigSnapshot): String = GSON.toJson(snapshot)

    fun decode(json: String): Result<HomepageConfigSnapshot> = runCatching {
        require(json.isNotBlank()) { "EMPTY_JSON" }
        val element = JsonParser.parseString(json)
        require(element.isJsonObject) { "NOT_JSON_OBJECT" }
        val obj = element.asJsonObject
        val versionElem = obj.get("version")
        require(versionElem != null && versionElem.isJsonPrimitive && versionElem.asJsonPrimitive.isNumber) {
            "INVALID_VERSION"
        }
        val version = versionElem.asInt
        require(version == CURRENT_VERSION) { "UNSUPPORTED_VERSION:$version" }
        require(obj.get("customSets")?.isJsonArray == true) { "MISSING_SETS" }
        require(obj.get("modules")?.isJsonArray == true) { "MISSING_MODULES" }
        val snapshot = GSON.fromJson(obj, HomepageConfigSnapshot::class.java)
            ?: error("DECODE_NULL")
        HomepageConfigSnapshot(
            version = CURRENT_VERSION,
            layoutMode = if (snapshot.layoutMode == 1) 1 else 0,
            preloadMode = if (snapshot.preloadMode == 1) 1 else 0,
            customSets = snapshot.customSets.filter { it.id.isNotBlank() },
            modules = snapshot.modules.filter { it.id.isNotBlank() && it.sourceUrl.isNotBlank() && it.type.isNotBlank() },
        )
    }

    /** 按本地已有书源/订阅源 URL 过滤模块，返回 `(有效模块列表, 因缺源跳过的数量)` */
    fun filterByAvailableSources(
        snapshot: HomepageConfigSnapshot,
        bookSourceUrls: Set<String>,
        rssSourceUrls: Set<String>,
    ): Pair<List<HomepageModule>, Int> {
        val valid = snapshot.modules.filter {
            it.sourceUrl in bookSourceUrls || it.sourceUrl in rssSourceUrls
        }
        return valid to (snapshot.modules.size - valid.size)
    }

    suspend fun exportFromDb(): String = withContext(Dispatchers.IO) {
        val snapshot = HomepageConfigSnapshot(
            version = CURRENT_VERSION,
            layoutMode = AppConfig.homepageLayoutMode,
            preloadMode = AppConfig.homepagePreload,
            customSets = appDb.homepageCustomSetDao.all,
            modules = appDb.homepageModuleDao.all,
        )
        encode(snapshot)
    }

    suspend fun importIntoDb(
        json: String,
        replaceExisting: Boolean,
    ): Result<HomepageImportResult> = withContext(Dispatchers.IO) {
        val snapshot = decode(json).getOrElse { return@withContext Result.failure(it) }
        val bookSourceUrls = appDb.bookSourceDao.allPart.mapTo(HashSet()) { it.bookSourceUrl }
        val rssSourceUrls = appDb.rssSourceDao.all.mapTo(HashSet()) { it.sourceUrl }
        val (validModules, skipped) = filterByAvailableSources(snapshot, bookSourceUrls, rssSourceUrls)
        val referencedSetIds = validModules.mapNotNullTo(HashSet()) { it.customSetId }
        val validSets = snapshot.customSets.filter { set ->
            when {
                set.id in referencedSetIds -> true
                set.id.startsWith("src_") -> set.id.removePrefix("src_") in bookSourceUrls
                set.id.startsWith("rss_") -> set.id.removePrefix("rss_") in rssSourceUrls
                else -> true
            }
        }
        if (validModules.isEmpty() && (snapshot.modules.isNotEmpty() || validSets.isEmpty())) {
            return@withContext Result.failure(IllegalStateException("NO_VALID_ITEMS"))
        }
        runCatching {
            appDb.withTransaction {
                if (replaceExisting) {
                    appDb.homepageModuleDao.deleteAll()
                    appDb.homepageCustomSetDao.deleteAll()
                }
                if (validSets.isNotEmpty()) {
                    validSets.chunked(SQL_CHUNK_SIZE).forEach { appDb.homepageCustomSetDao.upsertAll(it) }
                }
                if (validModules.isNotEmpty()) {
                    validModules.chunked(SQL_CHUNK_SIZE).forEach { appDb.homepageModuleDao.upsertAll(it) }
                }
            }
            if (replaceExisting) {
                AppConfig.homepageLayoutMode = snapshot.layoutMode
                AppConfig.homepagePreload = snapshot.preloadMode
            }
            HomepageImportResult(
                importedModules = validModules.size,
                importedSets = validSets.size,
                skippedMissingSource = skipped,
            )
        }
    }
}
