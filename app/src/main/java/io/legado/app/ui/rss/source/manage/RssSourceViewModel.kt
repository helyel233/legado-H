package io.legado.app.ui.rss.source.manage

import android.app.Application
import android.text.TextUtils
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.help.DefaultData
import io.legado.app.help.source.OpmlCodec
import io.legado.app.help.source.SourceHelp
import io.legado.app.help.source.SourceRecycleBinHelp
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.normalizeFileName
import io.legado.app.utils.splitNotBlank
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.toastOnUi
import java.io.File
import java.util.Date
import java.util.Locale

/**
 * 订阅源管理数据修改
 * 修改数据要copy,直接修改会导致界面不刷新
 */
class RssSourceViewModel(application: Application) : BaseViewModel(application) {

    fun topSource(vararg sources: RssSource) {
        execute {
            sources.sortBy { it.customOrder }
            val minOrder = appDb.rssSourceDao.minOrder - 1
            val array = Array(sources.size) {
                sources[it].copy(customOrder = minOrder - it)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun bottomSource(vararg sources: RssSource) {
        execute {
            sources.sortBy { it.customOrder }
            val maxOrder = appDb.rssSourceDao.maxOrder + 1
            val array = Array(sources.size) {
                sources[it].copy(customOrder = maxOrder + it)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun del(vararg rssSource: RssSource) {
        execute {
            SourceHelp.deleteRssSources(rssSource.toList())
        }
    }

    /** 带撤销的删除：删除完成即回调，调用方展示 undoSnackbar，撤销窗口内可恢复 */
    fun delWithUndo(sources: List<RssSource>, onDeleted: (List<RssSource>) -> Unit) {
        execute {
            SourceHelp.deleteRssSourcesWithUndo(sources, onDeleted)
        }
    }

    /** 撤销删除：源插回原表，并从回收站清掉对应条目（否则回收站里残留已恢复的源） */
    fun restoreDeleted(sources: List<RssSource>) {
        if (sources.isEmpty()) return
        execute {
            appDb.runInTransaction {
                appDb.rssSourceDao.insert(*sources.toTypedArray())
                appDb.sourceRecycleBinDao.deleteByKeys(
                    SourceRecycleBinHelp.TYPE_RSS_SOURCE,
                    sources.map { it.sourceUrl }
                )
            }
        }
    }

    fun update(vararg rssSource: RssSource) {
        execute { appDb.rssSourceDao.update(*rssSource) }
    }

    fun upOrder() {
        execute {
            val sources = appDb.rssSourceDao.all
            for ((index: Int, source: RssSource) in sources.withIndex()) {
                source.customOrder = index + 1
            }
            appDb.rssSourceDao.update(*sources.toTypedArray())
        }
    }

    fun upOrder(sources: List<RssSource>) {
        if (sources.isEmpty()) return
        execute {
            appDb.rssSourceDao.upOrder(sources)
        }
    }

    fun enableSelection(sources: List<RssSource>) {
        execute {
            val array = Array(sources.size) {
                sources[it].copy(enabled = true)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun disableSelection(sources: List<RssSource>) {
        execute {
            val array = Array(sources.size) {
                sources[it].copy(enabled = false)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun saveToFile(sources: List<RssSource>, success: (file: File, name: String) -> Unit) {
        execute {
            val name = if (sources.size == 1) {
                "rssSource_${sources.first().sourceName.normalizeFileName()}.json"
            } else {
                val timestamp = io.legado.app.utils.DateFormatPool.format("yyyyMMddHHmm", Date(), Locale.getDefault())
                "rssSource_$timestamp.json"
            }
            val path = "${context.filesDir}/shareRssSource.json"
            FileUtils.delete(path)
            val file = FileUtils.createFileWithReplace(path)
            file.writeText(GSON.toJson(sources))
            Pair(file, name)
        }.onSuccess {
            success.invoke(it.first, it.second)
        }.onError {
            context.toastOnUi(it.stackTraceStr)
        }
    }

    fun saveToOpmlFile(sources: List<RssSource>, success: (file: File, name: String) -> Unit) {
        execute {
            val timestamp = io.legado.app.utils.DateFormatPool.format("yyyyMMddHHmm", Date(), Locale.getDefault())
            val name = "rssSources_$timestamp.opml"
            val path = "${context.filesDir}/shareRssSource.opml"
            FileUtils.delete(path)
            val file = FileUtils.createFileWithReplace(path)
            file.writeText(OpmlCodec.encode(sources))
            Pair(file, name)
        }.onSuccess {
            success.invoke(it.first, it.second)
        }.onError {
            context.toastOnUi(it.stackTraceStr)
        }
    }

    fun selectionAddToGroups(sources: List<RssSource>, groups: String) {
        execute {
            val array = Array(sources.size) {
                sources[it].copy().addGroup(groups)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun selectionRemoveFromGroups(sources: List<RssSource>, groups: String) {
        execute {
            val array = Array(sources.size) {
                sources[it].copy().removeGroup(groups)
            }
            appDb.rssSourceDao.update(*array)
        }
    }

    fun addGroup(group: String) {
        execute {
            val sources = appDb.rssSourceDao.noGroup
            sources.forEach { source ->
                source.sourceGroup = group
            }
            appDb.rssSourceDao.update(*sources.toTypedArray())
        }
    }

    fun upGroup(oldGroup: String, newGroup: String?) {
        execute {
            val sources = appDb.rssSourceDao.getByGroup(oldGroup)
            sources.forEach { source ->
                source.sourceGroup?.splitNotBlank(",")?.toHashSet()?.let {
                    it.remove(oldGroup)
                    if (!newGroup.isNullOrEmpty())
                        it.add(newGroup)
                    source.sourceGroup = TextUtils.join(",", it)
                }
            }
            appDb.rssSourceDao.update(*sources.toTypedArray())
        }
    }

    fun delGroup(group: String) {
        execute {
            val sources = appDb.rssSourceDao.getByGroup(group)
            sources.forEach { source ->
                source.sourceGroup?.splitNotBlank(",")?.toHashSet()?.let {
                    it.remove(group)
                    source.sourceGroup = TextUtils.join(",", it)
                }
            }
            appDb.rssSourceDao.update(*sources.toTypedArray())
        }
    }

    fun importDefault() {
        execute {
            DefaultData.importDefaultRssSources()
        }
    }

    fun disable(rssSource: RssSource) {
        execute {
            rssSource.enabled = false
            appDb.rssSourceDao.update(rssSource)
        }
    }

}
