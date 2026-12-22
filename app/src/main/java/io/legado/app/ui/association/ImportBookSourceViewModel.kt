package io.legado.app.ui.association

import android.app.Application
import android.net.Uri
import androidx.lifecycle.MutableLiveData
import com.jayway.jsonpath.JsonPath
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.AppPattern
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.BookListRule
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.importHttpClient as okHttpClient
import io.legado.app.help.source.SourceHelp
import io.legado.app.model.RuleUpdate
import io.legado.app.ui.common.UiErrorMapper
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.inputStream
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.isJsonArray
import io.legado.app.utils.isJsonObject
import io.legado.app.utils.isUri


internal data class BookSourceImportConflict(
    val localSource: BookSourcePart?,
    val selectedByDefault: Boolean,
    val isNew: Boolean,
    val isUpdate: Boolean
)

internal fun resolveBookSourceImportConflict(
    importedSource: BookSource,
    localCandidate: BookSourcePart?
): BookSourceImportConflict {
    val localSource = localCandidate?.takeIf {
        it.bookSourceUrl == importedSource.bookSourceUrl
    }
    val isNew = localSource == null
    val isUpdate = localSource != null && localSource.lastUpdateTime < importedSource.lastUpdateTime
    return BookSourceImportConflict(
        localSource = localSource,
        selectedByDefault = isNew || isUpdate,
        isNew = isNew,
        isUpdate = isUpdate
    )
}

internal data class BookSourceImportOptions(
    val keepName: Boolean,
    val keepGroup: Boolean,
    val keepEnable: Boolean,
    val groupName: String?,
    val addGroup: Boolean,
    val groupOverrides: Map<String, Boolean> = emptyMap()
)

internal fun isGroupEnabled(
    group: String,
    customGroups: Set<String>,
    addGroup: Boolean,
    groupOverrides: Map<String, Boolean>
): Boolean {
    groupOverrides[group]?.let { return it }
    return customGroups.isEmpty() || addGroup || group in customGroups
}

internal fun prepareBookSourceForImport(
    importedSource: BookSource,
    localCandidate: BookSourcePart?,
    options: BookSourceImportOptions
): BookSource {
    val source = importedSource.copy()
    resolveBookSourceImportConflict(source, localCandidate).localSource?.let { localSource ->
        if (options.keepName) {
            source.bookSourceName = localSource.bookSourceName
        }
        if (options.keepGroup) {
            source.bookSourceGroup = localSource.bookSourceGroup
        }
        if (options.keepEnable) {
            source.enabled = localSource.enabled
            source.enabledExplore = localSource.enabledExplore
        }
        source.customOrder = localSource.customOrder
    }
    val baseGroups = splitTrimmedGroups(source.bookSourceGroup)
    val customGroups = splitTrimmedGroups(options.groupName)
    if (baseGroups.isNotEmpty() || customGroups.isNotEmpty()) {
        val finalGroups = linkedSetOf<String>()
        baseGroups.forEach { group ->
            if (isGroupEnabled(group, customGroups, options.addGroup, options.groupOverrides)) {
                finalGroups.add(group)
            }
        }
        customGroups.forEach { group ->
            if (isGroupEnabled(group, customGroups, options.addGroup, options.groupOverrides)) {
                finalGroups.add(group)
            }
        }
        source.bookSourceGroup = finalGroups.joinToString(",").ifEmpty { null }
    }
    return source
}


internal data class BookSourceFilterResult(
    val valid: List<BookSource>,
    val skippedCount: Int
)

private fun hasAnyNonBlank(vararg values: String?): Boolean =
    values.any { !it.isNullOrBlank() }

private fun BookListRule.hasAnyRule(): Boolean = hasAnyNonBlank(
    bookList, name, author, intro, kind, lastChapter, updateTime, bookUrl, coverUrl, wordCount
)

private fun hasAnyCoreRule(source: BookSource): Boolean {
    if (hasAnyNonBlank(
            source.searchUrl,
            source.exploreUrl,
            source.exploreScreen,
            source.loginUrl,
            source.loginUi,
            source.loginCheckJs
        )
    ) {
        return true
    }
    if (source.ruleSearch?.let { !it.checkKeyWord.isNullOrBlank() || it.hasAnyRule() } == true) {
        return true
    }
    if (source.ruleExplore?.hasAnyRule() == true) {
        return true
    }
    if (source.ruleBookInfo?.let {
            hasAnyNonBlank(
                it.init, it.name, it.author, it.intro, it.kind, it.lastChapter,
                it.updateTime, it.coverUrl, it.tocUrl, it.wordCount, it.canReName, it.downloadUrls
            )
        } == true
    ) {
        return true
    }
    if (source.ruleToc?.let {
            hasAnyNonBlank(
                it.preUpdateJs, it.chapterList, it.chapterName, it.chapterUrl, it.formatJs,
                it.isVolume, it.isVip, it.isPay, it.updateTime, it.nextTocUrl
            )
        } == true
    ) {
        return true
    }
    return source.ruleContent?.let {
        hasAnyNonBlank(
            it.content, it.subContent, it.title, it.nextContentUrl, it.webJs,
            it.sourceRegex, it.replaceRegex, it.imageStyle, it.imageDecode, it.payAction, it.callBackJs
        )
    } == true
}

private fun isValidBookSource(source: BookSource): Boolean {
    if (source.bookSourceUrl.isBlank()) return false
    return source.bookSourceName.isNotBlank() || hasAnyCoreRule(source)
}

internal fun splitTrimmedGroups(groupText: String?): Set<String> {
    if (groupText.isNullOrBlank()) return emptySet()
    val groups = linkedSetOf<String>()
    groupText.split(AppPattern.splitGroupRegex).forEach { part ->
        val trimmed = part.trim()
        if (trimmed.isNotEmpty()) {
            groups.add(trimmed)
        }
    }
    return groups
}

internal fun collectCurrentGroups(
    sources: List<BookSource>,
    localSources: List<BookSourcePart?>,
    keepGroup: Boolean,
    customGroup: String?
): List<String> {
    val groups = linkedSetOf<String>()
    sources.forEachIndexed { index, source ->
        val local = localSources.getOrNull(index)
            ?.takeIf { it.bookSourceUrl == source.bookSourceUrl }
        val sourceGroup = if (keepGroup && local != null) {
            local.bookSourceGroup
        } else {
            source.bookSourceGroup
        }
        groups.addAll(splitTrimmedGroups(sourceGroup))
    }
    groups.addAll(splitTrimmedGroups(customGroup))
    return groups.toList()
}

private val GROUP_SEPARATORS = charArrayOf(',', '，', ';', '；')

// 已完整选中的分组不触发过滤，避免点选一个后其余分组消失
internal fun extractGroupFilterKey(
    groupInput: String,
    existingGroups: Collection<String>
): String {
    val lastSep = groupInput.lastIndexOfAny(GROUP_SEPARATORS)
    val trailing = if (lastSep >= 0) {
        groupInput.substring(lastSep + 1).trim()
    } else {
        groupInput.trim()
    }
    return if (trailing.isEmpty() || trailing in existingGroups) "" else trailing
}

internal fun mergeGroupInput(
    currentInput: String,
    clickedGroup: String,
    existingGroups: Collection<String> = emptyList()
): String {
    val target = clickedGroup.trim()
    if (target.isEmpty()) return currentInput
    val lastSep = currentInput.lastIndexOfAny(GROUP_SEPARATORS)
    val prefixPart = if (lastSep >= 0) currentInput.substring(0, lastSep) else ""
    val trailing = if (lastSep >= 0) {
        currentInput.substring(lastSep + 1).trim()
    } else {
        currentInput.trim()
    }
    val groups = linkedSetOf<String>()
    groups.addAll(splitTrimmedGroups(prefixPart))
    val trailingIsFilter = trailing.isNotEmpty() &&
        trailing !in existingGroups &&
        target.contains(trailing, ignoreCase = true)
    if (trailing.isNotEmpty() && !trailingIsFilter) {
        groups.add(trailing)
    }
    if (!groups.remove(target)) {
        groups.add(target)
    }
    return groups.joinToString(",")
}

internal fun filterValidBookSources(items: List<BookSource>): BookSourceFilterResult {
    val valid = items.filter(::isValidBookSource)
    return BookSourceFilterResult(valid = valid, skippedCount = items.size - valid.size)
}

class ImportBookSourceViewModel(app: Application) : BaseViewModel(app) {
    var isAddGroup = false
    var groupName: String? = null
    val groupOverrides = mutableMapOf<String, Boolean>()
    val errorLiveData = MutableLiveData<String>()
    val successLiveData = MutableLiveData<Int>()
    val skippedInvalidCountLiveData = MutableLiveData<Int>()
    private var importJob: Coroutine<*>? = null
    private var importGeneration = 0L

    val allSources = arrayListOf<BookSource>()
    val checkSources = arrayListOf<BookSourcePart?>()
    val manualMergedIndices = mutableSetOf<Int>()
    val selectStatus = androidx.compose.runtime.mutableStateListOf<Boolean>()
    val newSourceStatus = arrayListOf<Boolean>()
    val updateSourceStatus = arrayListOf<Boolean>()

    private val _existingGroupsState =
        androidx.compose.runtime.mutableStateOf<List<String>>(emptyList())
    val existingGroupsState: androidx.compose.runtime.State<List<String>> = _existingGroupsState

    private val pendingConflictIndicesState =
        androidx.compose.runtime.mutableStateOf<Set<Int>>(emptySet())
    private val conflictRefreshErrorsState =
        androidx.compose.runtime.mutableStateOf<Map<Int, String>>(emptyMap())
    private val conflictRefreshTokens = mutableMapOf<Int, Long>()
    private var nextConflictRefreshToken = 0L

    val conflictRefreshPending: Boolean
        get() = pendingConflictIndicesState.value.isNotEmpty()

    val conflictRefreshError: String?
        get() = conflictRefreshErrorsState.value.values.firstOrNull()

    val isSelectAll: Boolean
        get() {
            selectStatus.forEach {
                if (!it) {
                    return false
                }
            }
            return true
        }

    val isSelectAllNew: Boolean
        get() {
            newSourceStatus.forEachIndexed { index, b ->
                if (b && !selectStatus[index]) {
                    return false
                }
            }
            return true
        }

    val isSelectAllUpdate: Boolean
        get() {
            updateSourceStatus.forEachIndexed { index, b ->
                if (b && !selectStatus[index]) {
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

    fun loadExistingGroups() {
        execute {
            appDb.bookSourceDao.allGroups()
        }.onSuccess { groups ->
            _existingGroupsState.value = groups
        }
    }

    fun importSelect(onSuccess: () -> Unit, onError: (Throwable) -> Unit) {
        executeLazy {
            val options = BookSourceImportOptions(
                keepName = AppConfig.importKeepName,
                keepGroup = AppConfig.importKeepGroup,
                keepEnable = AppConfig.importKeepEnable,
                groupName = groupName,
                addGroup = isAddGroup,
                groupOverrides = groupOverrides.toMap()
            )
            val selectSource = arrayListOf<BookSource>()
            selectStatus.forEachIndexed { index, b ->
                if (b) {
                    val importedSource = allSources[index]
                    if (index in manualMergedIndices) {
                        selectSource.add(importedSource)
                    } else {
                        val localSource = appDb.bookSourceDao
                            .getBookSourcePart(importedSource.bookSourceUrl)
                        selectSource.add(
                            prepareBookSourceForImport(importedSource, localSource, options)
                        )
                    }
                }
            }
            SourceHelp.insertBookSource(*selectSource.toTypedArray())
            ContentProcessor.upReplaceRules()
        }.onSuccess {
            onSuccess()
        }.onError {
            AppLog.put("ImportError:${it.localizedMessage}", it)
            onError(it)
        }.start()
    }

    fun loadFullLocalSource(url: String, onLoaded: (BookSource?) -> Unit) {
        execute {
            appDb.bookSourceDao.getBookSource(url)
        }.onSuccess {
            onLoaded(it)
        }.onError {
            onLoaded(null)
        }
    }

    fun applyManualMerge(index: Int, merged: BookSource) {
        manualMergedIndices.add(index)
        updateEditedSource(index, merged, preserveManualMerge = true)
    }

    fun updateEditedSource(
        index: Int,
        source: BookSource,
        preserveManualMerge: Boolean = false
    ) {
        if (index !in allSources.indices ||
            index !in checkSources.indices ||
            index !in newSourceStatus.indices ||
            index !in updateSourceStatus.indices ||
            index !in selectStatus.indices
        ) {
            return
        }
        val resetSelection = allSources[index].bookSourceUrl != source.bookSourceUrl
        if (!preserveManualMerge || resetSelection) {
            manualMergedIndices.remove(index)
        }
        allSources[index] = source
        checkSources[index] = null
        newSourceStatus[index] = false
        updateSourceStatus[index] = false
        conflictRefreshErrorsState.value = conflictRefreshErrorsState.value - index
        pendingConflictIndicesState.value = pendingConflictIndicesState.value + index
        val token = ++nextConflictRefreshToken
        conflictRefreshTokens[index] = token
        executeLazy {
            appDb.bookSourceDao.getBookSourcePart(source.bookSourceUrl)
        }.onSuccess { localSource ->
            if (conflictRefreshTokens[index] != token || allSources.getOrNull(index) !== source) {
                return@onSuccess
            }
            applyConflict(index, resolveBookSourceImportConflict(source, localSource), resetSelection)
            conflictRefreshTokens.remove(index)
            pendingConflictIndicesState.value = pendingConflictIndicesState.value - index
            conflictRefreshErrorsState.value = conflictRefreshErrorsState.value - index
        }.onError {
            if (conflictRefreshTokens[index] != token || allSources.getOrNull(index) !== source) {
                return@onError
            }
            conflictRefreshTokens.remove(index)
            pendingConflictIndicesState.value = pendingConflictIndicesState.value - index
            conflictRefreshErrorsState.value = conflictRefreshErrorsState.value + (
                index to UiErrorMapper.messageFor(it).text
            )
        }.start()
    }

    internal fun resetImportState() {
        allSources.clear()
        checkSources.clear()
        manualMergedIndices.clear()
        selectStatus.clear()
        newSourceStatus.clear()
        updateSourceStatus.clear()
        groupOverrides.clear()
        skippedInvalidCountLiveData.value = 0
        pendingConflictIndicesState.value = emptySet()
        conflictRefreshErrorsState.value = emptyMap()
        conflictRefreshTokens.clear()
        nextConflictRefreshToken++
    }

    internal fun beginImportGeneration(): Long = ++importGeneration

    internal fun isCurrentImportGeneration(generation: Long): Boolean =
        generation == importGeneration

    fun importSource(text: String) {
        loadExistingGroups()
        importJob?.cancel()
        val generation = beginImportGeneration()
        resetImportState()
        importJob = execute {
            val parsedSources = ArrayList<BookSource>()
            var skippedCount = 0
            fun appendFiltered(items: List<BookSource>) {
                val result = filterValidBookSources(items)
                skippedCount += result.skippedCount
                parsedSources.addAll(result.valid)
            }
            val mText = text.trim()
            when {
                mText.isJsonObject() -> {
                    kotlin.runCatching {
                        val json = JsonPath.parse(mText)
                        json.read<List<String>>("$.sourceUrls")
                    }.onSuccess { listUrl ->
                        listUrl.forEach { url ->
                            importSourceUrl(url, ::appendFiltered)
                        }
                    }.onFailure {
                        GSON.fromJsonObject<BookSource>(mText).getOrThrow().let {
                            appendFiltered(listOf(it))
                        }
                    }
                }

                mText.isJsonArray() -> GSON.fromJsonArray<BookSource>(mText).getOrThrow()
                    .let(::appendFiltered)

                mText.isAbsUrl() -> {
                    importSourceUrl(mText, ::appendFiltered)
                }

                mText.isUri() -> {
                    val uri = Uri.parse(mText)
                    uri.inputStream(context).getOrThrow().use { inputS ->
                        GSON.fromJsonArray<BookSource>(inputS).getOrThrow().let(::appendFiltered)
                    }
                }

                else -> throw NoStackTraceException(context.getString(R.string.wrong_format))
            }
            if (parsedSources.isEmpty()) {
                throw NoStackTraceException("不是书源")
            }
            val conflicts = parsedSources.map { importedSource ->
                val localSource = appDb.bookSourceDao.getBookSourcePart(importedSource.bookSourceUrl)
                resolveBookSourceImportConflict(importedSource, localSource)
            }
            Triple(parsedSources, conflicts, skippedCount)
        }.onError {
            if (!isCurrentImportGeneration(generation)) return@onError
            errorLiveData.value = UiErrorMapper.messageFor(it).text
            AppLog.put("ImportError:${it.localizedMessage}", it)
        }.onSuccess { (parsedSources, conflicts, skippedCount) ->
            if (!isCurrentImportGeneration(generation)) return@onSuccess
            allSources.addAll(parsedSources)
            conflicts.forEach { conflict ->
                checkSources.add(conflict.localSource)
                selectStatus.add(conflict.selectedByDefault)
                newSourceStatus.add(conflict.isNew)
                updateSourceStatus.add(conflict.isUpdate)
            }
            if (skippedCount > 0) {
                skippedInvalidCountLiveData.value = skippedCount
            }
            successLiveData.value = allSources.size
        }
    }

    private suspend fun importSourceUrl(
        url: String,
        onItems: (List<BookSource>) -> Unit
    ) {
        RuleUpdate.cacheBookSourceMap[url]?.also {
            onItems(it)
            RuleUpdate.cacheBookSourceMap.remove(url)
            return
        }
        okHttpClient.newCallResponseBody {
            if (url.endsWith("#requestWithoutUA")) {
                url(url.substringBeforeLast("#requestWithoutUA"))
                header(AppConst.UA_NAME, "null")
            } else {
                url(url)
            }
        }.useLimitedImportStream {
            GSON.fromJsonArray<BookSource>(it).getOrThrow().let(onItems)
        }
    }

    private fun applyConflict(
        index: Int,
        conflict: BookSourceImportConflict,
        resetSelection: Boolean
    ) {
        checkSources[index] = conflict.localSource
        newSourceStatus[index] = conflict.isNew
        updateSourceStatus[index] = conflict.isUpdate
        if (resetSelection) {
            selectStatus[index] = conflict.selectedByDefault
        }
    }

}
