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
import io.legado.app.help.source.OpmlCodec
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
import io.legado.app.utils.readBytesLimited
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
    val manualMergedIndices = mutableSetOf<Int>()
    private val opmlSourceIndices = mutableSetOf<Int>()
    val isOpmlImport: Boolean get() = opmlSourceIndices.isNotEmpty()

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

    fun applyMergedSource(index: Int, merged: RssSource) {
        if (index !in allSources.indices) return
        allSources[index] = merged
        if (index in selectStatus.indices) {
            selectStatus[index] = true
        }
        manualMergedIndices.add(index)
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
                    val incoming = allSources.getOrNull(index) ?: return@forEachIndexed
                    val local = checkSources.getOrNull(index)
                    val source = when {
                        index in manualMergedIndices -> incoming
                        index in opmlSourceIndices && local != null -> {
                            // OPML 只含标题/链接/目录，命中本地源时强制保留全部规则，仅补空白分组
                            local.copy().apply {
                                if (sourceGroup.isNullOrBlank() && !incoming.sourceGroup.isNullOrBlank()) {
                                    sourceGroup = incoming.sourceGroup
                                }
                            }
                        }
                        else -> incoming.also {
                            local?.let { existing ->
                                if (keepName) {
                                    it.sourceName = existing.sourceName
                                }
                                if (keepGroup) {
                                    it.sourceGroup = existing.sourceGroup
                                }
                                if (keepEnable) {
                                    it.enabled = existing.enabled
                                }
                                it.customOrder = existing.customOrder
                            }
                        }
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

    private fun appendOpmlSources(xml: String) {
        val parsed = OpmlCodec.parse(xml)
        val startIdx = allSources.size
        allSources.addAll(parsed)
        for (i in startIdx until allSources.size) {
            opmlSourceIndices.add(i)
        }
    }

    private suspend fun importSourceAwait(text: String) {
        manualMergedIndices.clear()
        opmlSourceIndices.clear()
        val mText = text.trim()
        when {
            OpmlCodec.looksLikeOpml(mText) -> {
                appendOpmlSources(mText)
            }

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
                val bytes = uri.inputStream(context).getOrThrow().use { inputS ->
                    inputS.readBytesLimited(MAX_LEGACY_IMPORT_BYTES)
                }
                val rawText = bytes.toString(Charsets.UTF_8)
                if (OpmlCodec.looksLikeOpml(rawText)) {
                    appendOpmlSources(rawText)
                    return
                }
                val parsed = GSON.fromJsonArrayOrObject<RssSource>(rawText).getOrThrow()
                val first = parsed.firstOrNull()
                if (first != null && first.sourceUrl.isEmpty() && parsed.size == 1) {
                    val urls = runCatching {
                        JsonParser.parseString(rawText).asJsonObject
                            .getAsJsonArray("sourceUrls")
                            ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }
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
        }.readLimitedImportText().let { bodyText ->
            if (OpmlCodec.looksLikeOpml(bodyText)) {
                appendOpmlSources(bodyText)
                return@let
            }
            GSON.fromJsonArrayOrObject<RssSource>(bodyText).getOrThrow().let { list ->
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
            allSources.forEachIndexed { index, it ->
                val has = appDb.rssSourceDao.getByKey(it.sourceUrl)
                checkSources.add(has)
                selectStatus.add(
                    if (index in opmlSourceIndices) {
                        has == null
                    } else {
                        has == null || has.lastUpdateTime < it.lastUpdateTime
                    }
                )
            }
            successLiveData.postValue(allSources.size)
        }
    }

}
