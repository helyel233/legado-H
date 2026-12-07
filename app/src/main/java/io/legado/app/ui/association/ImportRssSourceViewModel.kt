package io.legado.app.ui.association

import android.app.Application
import androidx.core.net.toUri
import androidx.lifecycle.MutableLiveData
import com.google.gson.JsonParser
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.AppPattern
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.config.AppConfig
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.importHttpClient as okHttpClient
import io.legado.app.help.source.SourceHelp
import io.legado.app.model.RuleUpdate
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonArrayOrObject
import io.legado.app.utils.inputStream
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.isJsonArray
import io.legado.app.utils.isJsonObject
import io.legado.app.utils.isUri
import io.legado.app.utils.splitNotBlank
import io.legado.app.ui.common.UiErrorMapper

class ImportRssSourceViewModel(app: Application) : BaseViewModel(app) {
    var isAddGroup = false
    var groupName: String? = null
    val errorLiveData = MutableLiveData<String>()
    val successLiveData = MutableLiveData<Int>()

    val allSources = arrayListOf<RssSource>()
    val checkSources = arrayListOf<RssSource?>()
    val selectStatus = androidx.compose.runtime.mutableStateListOf<Boolean>()

    /** 已触发导入的源串，防止 Dialog 视图重建后重复导入 */
    private var importedSourceKey: String? = null

    val isSelectAll: Boolean
        get() {
            selectStatus.forEach {
                if (!it) {
                    return false
                }
            }
            return true
        }

    val selectCount: Int
        get() {
            var count = 0
            selectStatus.forEach {
                if (it) {
                    count++
                }
            }
            return count
        }

    fun importSelect(finally: () -> Unit) {
        execute {
            val group = groupName?.trim()
            val keepName = AppConfig.importKeepName
            val keepGroup = AppConfig.importKeepGroup
            val keepEnable = AppConfig.importKeepEnable
            val selectSource = arrayListOf<RssSource>()
            selectStatus.forEachIndexed { index, b ->
                if (b) {
                    // selectStatus 与 allSources 可能因并发导入短暂不等长
                    val source = allSources.getOrNull(index) ?: return@forEachIndexed
                    checkSources[index]?.let {
                        if (keepName) {
                            source.sourceName = it.sourceName
                        }
                        if (keepGroup) {
                            source.sourceGroup = it.sourceGroup
                        }
                        if (keepEnable) {
                            source.enabled = it.enabled
                        }
                        source.customOrder = it.customOrder
                    }
                    if (!group.isNullOrEmpty()) {
                        if (isAddGroup) {
                            val groups = linkedSetOf<String>()
                            source.sourceGroup?.splitNotBlank(AppPattern.splitGroupRegex)?.let {
                                groups.addAll(it)
                            }
                            groups.add(group)
                            source.sourceGroup = groups.joinToString(",")
                        } else {
                            source.sourceGroup = group
                        }
                    }
                    selectSource.add(source)
                }
            }
            SourceHelp.insertRssSource(*selectSource.toTypedArray())
        }.onFinally {
            finally.invoke()
        }
    }

    fun importSource(text: String) {
        // 防重复导入：Dialog 视图重建（配置变化/恢复）会再次触发，旧写法会往
        // allSources/selectStatus 追加重复条目
        if (importedSourceKey == text) return
        importedSourceKey = text
        execute {
            importSourceAwait(text)
        }.onError {
            errorLiveData.postValue(UiErrorMapper.messageFor(it).text)
            AppLog.put("ImportError:${it.localizedMessage}", it)
        }.onSuccess {
            comparisonSource()
        }
    }

    private suspend fun importSourceAwait(text: String) {
        val mText = text.trim()
        when {
            mText.isJsonObject() -> {
                val urls = runCatching {
                    JsonParser.parseString(mText).asJsonObject
                        .getAsJsonArray("sourceUrls")
                        ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }
                }.getOrNull()
                var anySuccess = false
                if (!urls.isNullOrEmpty()) {
                    // 逐个导入：旧写法任一路失败就整体吞掉转数组解析，用户看到误导性
                    // 「不是订阅源」，且已成功的来源也丢
                    urls.forEach { url ->
                        runCatching { importSourceUrl(url) }
                            .onSuccess { anySuccess = true }
                            .onFailure { AppLog.put("导入订阅源失败: $url", it) }
                    }
                }
                if (!anySuccess) {
                    GSON.fromJsonArrayOrObject<RssSource>(mText).getOrThrow().let {
                        val source = it.firstOrNull() ?: return@let
                        if (source.sourceUrl.isEmpty()) {
                            throw NoStackTraceException("不是订阅源")
                        }
                        allSources.addAll(it)
                    }
                }
            }

            mText.isJsonArray() -> {
                GSON.fromJsonArray<RssSource>(mText).getOrThrow().let {
                    val source = it.firstOrNull() ?: return@let
                    if (source.sourceUrl.isEmpty()) {
                        throw NoStackTraceException("不是订阅源")
                    }
                    allSources.addAll(it)
                }
            }

            mText.isAbsUrl() -> {
                importSourceUrl(mText)
            }

            mText.isUri() -> {
                val uri = mText.toUri()
                val parsed = uri.inputStream(context).getOrThrow().use { inputS ->
                    GSON.fromJsonArrayOrObject<RssSource>(inputS).getOrThrow()
                }
                val first = parsed.firstOrNull()
                if (first != null && first.sourceUrl.isEmpty() && parsed.size == 1) {
                    val urls = runCatching {
                        uri.inputStream(context).getOrThrow().use { inputS ->
                            val bytes = inputS.readBytes()
                            if (bytes.size > 1_048_576) return@runCatching null
                            JsonParser.parseString(bytes.toString(Charsets.UTF_8)).asJsonObject
                                .getAsJsonArray("sourceUrls")
                                ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }
                        }
                    }.getOrNull()
                    var anySuccess = false
                    urls?.forEach { url ->
                        runCatching { importSourceUrl(url) }
                            .onSuccess { anySuccess = true }
                            .onFailure { AppLog.put("导入订阅源失败: $url", it) }
                    }
                    if (!anySuccess) {
                        throw NoStackTraceException("不是订阅源")
                    }
                } else if (first != null) {
                    allSources.addAll(parsed)
                }
            }

            else -> throw NoStackTraceException(context.getString(R.string.wrong_format))
        }
    }

    private suspend fun importSourceUrl(url: String) {
        RuleUpdate.cacheRssSourceMap[url]?.also {
            allSources.addAll(it)
            RuleUpdate.cacheRssSourceMap.remove(url)
            return
        }
        okHttpClient.newCallResponseBody {
            if (url.endsWith("#requestWithoutUA")) {
                url(url.substringBeforeLast("#requestWithoutUA"))
                header(AppConst.UA_NAME, "null")
            } else {
                url(url)
            }
        }.useLimitedImportStream { body ->
            GSON.fromJsonArrayOrObject<RssSource>(body).getOrThrow().let { list ->
                val source = list.firstOrNull() ?: return@let
                if (source.sourceUrl.isEmpty()) {
                    throw NoStackTraceException("不是订阅源")
                }
                allSources.addAll(list)
            }
        }
    }

    private fun comparisonSource() {
        execute {
            allSources.forEach {
                val has = appDb.rssSourceDao.getByKey(it.sourceUrl)
                checkSources.add(has)
                selectStatus.add(has == null || has.lastUpdateTime < it.lastUpdateTime)
            }
            successLiveData.postValue(allSources.size)
        }
    }

}
