package io.legado.app.ui.book.source.manage

import android.app.Application
import android.text.TextUtils
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.toBookSource
import io.legado.app.help.source.SourceHelp
import io.legado.app.help.source.SourceRecycleBinHelp
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.cnCompare
import io.legado.app.utils.normalizeFileName
import io.legado.app.utils.outputStream
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.writeToOutputStream
import splitties.init.appCtx
import java.io.File
import java.util.Date
import java.util.Locale

/**
 * 书源管理数据修改
 * 修改数据要copy,直接修改会导致界面不刷新
 */
class BookSourceViewModel(application: Application) : BaseViewModel(application) {

    fun topSource(vararg sources: BookSourcePart) {
        execute {
            sources.sortBy { it.customOrder }
            val minOrder = appDb.bookSourceDao.minOrder - 1
            val array = sources.mapIndexed { index, it ->
                it.copy(customOrder = minOrder - index)
            }
            appDb.bookSourceDao.upOrder(array)
        }
    }

    fun bottomSource(vararg sources: BookSourcePart) {
        execute {
            sources.sortBy { it.customOrder }
            val maxOrder = appDb.bookSourceDao.maxOrder + 1
            val array = sources.mapIndexed { index, it ->
                it.copy(customOrder = maxOrder + index)
            }
            appDb.bookSourceDao.upOrder(array)
        }
    }

    fun del(sources: List<BookSourcePart>) {
        execute {
            SourceHelp.deleteBookSourceParts(sources)
        }
    }

    /**
     * 删除书源并回调被删完整实体，供 Snackbar 撤销
     */
    fun delWithUndo(sources: List<BookSourcePart>, onDeleted: (List<BookSource>) -> Unit) {
        execute {
            SourceHelp.deleteBookSourcePartsWithUndo(sources, onDeleted)
        }
    }

    /**
     * 撤销删除：把书源重新插回，并清掉回收站里对应的副本，避免"已恢复的书源还躺在回收站"
     */
    fun restoreDeleted(sources: List<BookSource>) {
        if (sources.isEmpty()) return
        execute {
            appDb.runInTransaction {
                appDb.bookSourceDao.insert(*sources.toTypedArray())
                appDb.sourceRecycleBinDao.deleteByKeys(
                    SourceRecycleBinHelp.TYPE_BOOK_SOURCE,
                    sources.map { it.bookSourceUrl }
                )
            }
        }
    }

    fun update(vararg bookSource: BookSource) {
        execute { appDb.bookSourceDao.update(*bookSource) }
    }

    fun upOrder(items: List<BookSourcePart>) {
        if (items.isEmpty()) return
        execute {
            appDb.bookSourceDao.upOrder(items)
        }
    }

    fun enable(enable: Boolean, items: List<BookSourcePart>) {
        execute {
            appDb.bookSourceDao.enable(enable, items)
        }
    }

    fun enableSelection(sources: List<BookSourcePart>) {
        execute {
            appDb.bookSourceDao.enable(true, sources)
        }
    }

    fun disableSelection(sources: List<BookSourcePart>) {
        execute {
            appDb.bookSourceDao.enable(false, sources)
        }
    }

    fun enableExplore(enable: Boolean, items: List<BookSourcePart>) {
        execute {
            appDb.bookSourceDao.enableExplore(enable, items)
        }
    }

    fun enableSelectExplore(sources: List<BookSourcePart>) {
        execute {
            appDb.bookSourceDao.enableExplore(true, sources)
        }
    }

    fun disableSelectExplore(sources: List<BookSourcePart>) {
        execute {
            appDb.bookSourceDao.enableExplore(false, sources)
        }
    }

    fun selectionAddToGroups(sources: List<BookSourcePart>, groups: String) {
        execute {
            val array = sources.map {
                it.copy().apply {
                    addGroup(groups)
                }
            }
            appDb.bookSourceDao.upGroup(array)
        }
    }

    fun selectionRemoveFromGroups(sources: List<BookSourcePart>, groups: String) {
        execute {
            val array = sources.map {
                it.copy().apply {
                    removeGroup(groups)
                }
            }
            appDb.bookSourceDao.upGroup(array)
        }
    }

    private fun saveToFile(sources: List<BookSource>, name: String, success: (file: File, name: String) -> Unit) {
        execute {
            val path = "${context.filesDir}/shareBookSource.json"
            FileUtils.delete(path)
            val file = FileUtils.createFileWithReplace(path)
            file.outputStream().buffered().use {
                GSON.writeToOutputStream(it, sources)
            }
            file
        }.onSuccess {
            success.invoke(it, name)
        }.onError {
            context.toastOnUi(it.stackTraceStr)
        }
    }

    fun saveToFile(
        selection: List<BookSourcePart>,
        totalCount: Int,
        searchKey: String?,
        sortAscending: Boolean,
        sort: BookSourceSort,
        success: (file: File, name: String) -> Unit
    ) {
        execute {
            val selectionSize = selection.size
            val selectedRate = if (totalCount > 0) {
                selectionSize.toFloat() / totalCount.toFloat()
            } else {
                0f
            }
            val sources = if (selectedRate == 1f) {
                getBookSources(searchKey, sortAscending, sort)
            } else if (selectedRate < 0.3) {
                selection.toBookSource()
            } else {
                val keys = selection.map { it.bookSourceUrl }.toHashSet()
                val bookSources = getBookSources(searchKey, sortAscending, sort)
                bookSources.filter {
                    keys.contains(it.bookSourceUrl)
                }
            }
            val name = if (selectionSize == 1) {
                "bookSource_${selection.first().bookSourceName.normalizeFileName()}.json"
            } else {
                val timestamp = io.legado.app.utils.DateFormatPool.format("yyyyMMddHHmm", Date(), Locale.getDefault())
                "bookSource_$timestamp.json"
            }
            saveToFile(sources, name, success)
        }
    }

    private fun getBookSources(
        searchKey: String?,
        sortAscending: Boolean,
        sort: BookSourceSort
    ): List<BookSource> {
        if (searchKey == appCtx.getString(R.string.duplicate_book_source)) {
            val all = appDb.bookSourceDao.all
            val byUrl = all.associateBy { it.bookSourceUrl }
            val parts = all.map {
                BookSourcePart(
                    bookSourceUrl = it.bookSourceUrl,
                    bookSourceName = it.bookSourceName,
                    enabled = it.enabled,
                    lastUpdateTime = it.lastUpdateTime,
                    respondTime = it.respondTime
                )
            }
            val result = BookSourceDuplicateFilter.analyze(
                sources = parts,
                hostOf = { NetworkUtils.getSubDomainOrNull(it) },
                hostHeaderFormatter = { host, count ->
                    appCtx.getString(R.string.duplicate_cluster_host, host, count)
                },
                nameHeaderFormatter = { name, count ->
                    appCtx.getString(R.string.duplicate_cluster_name, name, count)
                }
            )
            return result.orderedSources.mapNotNull { byUrl[it.bookSourceUrl] }
        }
        val filterLabels = BookSourceFilterLabels(
            enabled = appCtx.getString(R.string.enabled),
            disabled = appCtx.getString(R.string.disabled),
            needLogin = appCtx.getString(R.string.need_login),
            noGroup = appCtx.getString(R.string.no_group),
            enabledExplore = appCtx.getString(R.string.enabled_explore),
            disabledExplore = appCtx.getString(R.string.disabled_explore),
            notInBookshelf = appCtx.getString(R.string.not_in_bookshelf),
        )
        return when (resolveBookSourceBuiltInFilter(searchKey, filterLabels)) {
            BookSourceBuiltInFilter.ALL -> appDb.bookSourceDao.all
            BookSourceBuiltInFilter.ENABLED -> appDb.bookSourceDao.allEnabled
            BookSourceBuiltInFilter.DISABLED -> appDb.bookSourceDao.allDisabled
            BookSourceBuiltInFilter.NEED_LOGIN -> appDb.bookSourceDao.allLogin
            BookSourceBuiltInFilter.NO_GROUP -> appDb.bookSourceDao.allNoGroup
            BookSourceBuiltInFilter.ENABLED_EXPLORE -> appDb.bookSourceDao.allEnabledExplore
            BookSourceBuiltInFilter.DISABLED_EXPLORE -> appDb.bookSourceDao.allDisabledExplore
            BookSourceBuiltInFilter.NOT_IN_BOOKSHELF -> appDb.bookSourceDao.allNotInBookshelf
            BookSourceBuiltInFilter.GROUP -> {
                val key = searchKey!!.substringAfter("group:")
                appDb.bookSourceDao.groupSearch(key)
            }
            BookSourceBuiltInFilter.SEARCH -> appDb.bookSourceDao.search(searchKey!!)
        }.let { data ->
            if (sortAscending) when (sort) {
                BookSourceSort.Weight -> data.sortedBy { it.weight }
                BookSourceSort.Name -> data.sortedWith { o1, o2 ->
                    o1.bookSourceName.cnCompare(o2.bookSourceName)
                }

                BookSourceSort.Url -> data.sortedBy { it.bookSourceUrl }
                BookSourceSort.Update -> data.sortedByDescending { it.lastUpdateTime }
                BookSourceSort.Respond -> data.sortedBy { it.respondTime }
                BookSourceSort.Enable -> data.sortedWith { o1, o2 ->
                    var sortNum = -o1.enabled.compareTo(o2.enabled)
                    if (sortNum == 0) {
                        sortNum = o1.bookSourceName.cnCompare(o2.bookSourceName)
                    }
                    sortNum
                }

                else -> data
            }
            else when (sort) {
                BookSourceSort.Weight -> data.sortedByDescending { it.weight }
                BookSourceSort.Name -> data.sortedWith { o1, o2 ->
                    o2.bookSourceName.cnCompare(o1.bookSourceName)
                }

                BookSourceSort.Url -> data.sortedByDescending { it.bookSourceUrl }
                BookSourceSort.Update -> data.sortedBy { it.lastUpdateTime }
                BookSourceSort.Respond -> data.sortedByDescending { it.respondTime }
                BookSourceSort.Enable -> data.sortedWith { o1, o2 ->
                    var sortNum = o1.enabled.compareTo(o2.enabled)
                    if (sortNum == 0) {
                        sortNum = o1.bookSourceName.cnCompare(o2.bookSourceName)
                    }
                    sortNum
                }

                else -> data.reversed()
            }
        }
    }

    fun addGroup(group: String) {
        execute {
            val sources = appDb.bookSourceDao.noGroup
            sources.forEach { source ->
                source.bookSourceGroup = group
            }
            appDb.bookSourceDao.update(*sources.toTypedArray())
        }
    }

    fun upGroup(oldGroup: String, newGroup: String?) {
        execute {
            val sources = appDb.bookSourceDao.getByGroup(oldGroup)
            sources.forEach { source ->
                source.bookSourceGroup?.splitNotBlank(",")?.toHashSet()?.let {
                    it.remove(oldGroup)
                    if (!newGroup.isNullOrEmpty())
                        it.add(newGroup)
                    source.bookSourceGroup = TextUtils.join(",", it)
                }
            }
            appDb.bookSourceDao.update(*sources.toTypedArray())
        }
    }

    fun delGroup(group: String) {
        execute {
            execute {
                val sources = appDb.bookSourceDao.getByGroup(group)
                sources.forEach { source ->
                    source.removeGroup(group)
                }
                appDb.bookSourceDao.update(*sources.toTypedArray())
            }
        }
    }

}

internal enum class BookSourceBuiltInFilter {
    ALL,
    ENABLED,
    DISABLED,
    NEED_LOGIN,
    NO_GROUP,
    ENABLED_EXPLORE,
    DISABLED_EXPLORE,
    NOT_IN_BOOKSHELF,
    GROUP,
    SEARCH,
}

internal data class BookSourceFilterLabels(
    val enabled: String,
    val disabled: String,
    val needLogin: String,
    val noGroup: String,
    val enabledExplore: String,
    val disabledExplore: String,
    val notInBookshelf: String,
)

internal fun resolveBookSourceBuiltInFilter(
    searchKey: String?,
    labels: BookSourceFilterLabels,
): BookSourceBuiltInFilter = when {
    searchKey.isNullOrEmpty() -> BookSourceBuiltInFilter.ALL
    searchKey == labels.enabled -> BookSourceBuiltInFilter.ENABLED
    searchKey == labels.disabled -> BookSourceBuiltInFilter.DISABLED
    searchKey == labels.needLogin -> BookSourceBuiltInFilter.NEED_LOGIN
    searchKey == labels.noGroup -> BookSourceBuiltInFilter.NO_GROUP
    searchKey == labels.enabledExplore -> BookSourceBuiltInFilter.ENABLED_EXPLORE
    searchKey == labels.disabledExplore -> BookSourceBuiltInFilter.DISABLED_EXPLORE
    searchKey == labels.notInBookshelf -> BookSourceBuiltInFilter.NOT_IN_BOOKSHELF
    searchKey.startsWith("group:") -> BookSourceBuiltInFilter.GROUP
    else -> BookSourceBuiltInFilter.SEARCH
}
