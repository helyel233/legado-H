package io.legado.app.ui.replace

import android.app.Application
import android.text.TextUtils
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.help.book.BookHelp
import io.legado.app.help.replace.ReplaceRuleBenchmark
import io.legado.app.help.replace.ReplaceRuleHealthItem
import io.legado.app.help.source.SourceRecycleBinHelp
import io.legado.app.utils.splitNotBlank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 替换规则数据修改
 * 修改数据要copy,直接修改会导致界面不刷新
 */
class ReplaceRuleViewModel(application: Application) : BaseViewModel(application) {

    fun update(vararg rule: ReplaceRule) {
        execute {
            appDb.replaceRuleDao.update(*rule)
        }
    }

    fun delete(rule: ReplaceRule) {
        execute {
            appDb.runInTransaction {
                SourceRecycleBinHelp.recycleReplaceRules(listOf(rule))
                appDb.replaceRuleDao.delete(rule)
            }
        }
    }

    fun toTop(rule: ReplaceRule) {
        execute {
            rule.order = appDb.replaceRuleDao.minOrder - 1
            appDb.replaceRuleDao.update(rule)
        }
    }

    fun topSelect(rules: List<ReplaceRule>) {
        execute {
            var minOrder = appDb.replaceRuleDao.minOrder - rules.size
            rules.forEach {
                it.order = ++minOrder
            }
            appDb.replaceRuleDao.update(*rules.toTypedArray())
        }
    }

    fun toBottom(rule: ReplaceRule) {
        execute {
            rule.order = appDb.replaceRuleDao.maxOrder + 1
            appDb.replaceRuleDao.update(rule)
        }
    }

    fun bottomSelect(rules: List<ReplaceRule>) {
        execute {
            var maxOrder = appDb.replaceRuleDao.maxOrder
            rules.forEach {
                it.order = maxOrder++
            }
            appDb.replaceRuleDao.update(*rules.toTypedArray())
        }
    }

    fun upOrder(rules: List<ReplaceRule>) {
        if (rules.isEmpty()) return
        val normalized = rules.mapIndexed { index, rule ->
            rule.copy(order = index + 1)
        }
        execute {
            appDb.replaceRuleDao.update(*normalized.toTypedArray())
        }
    }

    fun enableSelection(rules: List<ReplaceRule>) {
        execute {
            val array = Array(rules.size) {
                rules[it].copy(isEnabled = true)
            }
            appDb.replaceRuleDao.update(*array)
        }
    }

    fun disableSelection(rules: List<ReplaceRule>) {
        execute {
            val array = Array(rules.size) {
                rules[it].copy(isEnabled = false)
            }
            appDb.replaceRuleDao.update(*array)
        }
    }

    fun delSelection(rules: List<ReplaceRule>) {
        execute {
            appDb.runInTransaction {
                SourceRecycleBinHelp.recycleReplaceRules(rules)
                appDb.replaceRuleDao.delete(*rules.toTypedArray())
            }
        }
    }

    fun addGroup(group: String) {
        execute {
            val sources = appDb.replaceRuleDao.noGroup
            sources.forEach { source ->
                source.group = group
            }
            appDb.replaceRuleDao.update(*sources.toTypedArray())
        }
    }

    fun upGroup(oldGroup: String, newGroup: String?) {
        execute {
            val sources = appDb.replaceRuleDao.getByGroup(oldGroup)
            sources.forEach { source ->
                source.group?.splitNotBlank(",")?.toHashSet()?.let {
                    it.remove(oldGroup)
                    if (!newGroup.isNullOrEmpty())
                        it.add(newGroup)
                    source.group = TextUtils.join(",", it)
                }
            }
            appDb.replaceRuleDao.update(*sources.toTypedArray())
        }
    }

    fun disableRulesByIds(ids: Set<Long>, onDone: () -> Unit = {}) {
        if (ids.isEmpty()) return
        execute {
            val targets = appDb.replaceRuleDao.findByIds(*ids.toLongArray())
                .map { it.copy(isEnabled = false) }
            if (targets.isNotEmpty()) {
                appDb.replaceRuleDao.update(*targets.toTypedArray())
            }
        }.onSuccess {
            onDone()
        }
    }

    fun auditEnabledRules(onResult: (List<ReplaceRuleHealthItem>) -> Unit) {
        execute {
            val sample = appDb.bookDao.lastReadBook?.let { book ->
                appDb.bookChapterDao.getChapter(book.bookUrl, book.durChapterIndex)?.let { ch ->
                    BookHelp.getContent(book, ch)?.take(ReplaceRuleBenchmark.MAX_SAMPLE_CHARS)
                }
            } ?: buildString {
                repeat(40) {
                    append("第一章 风起云涌。他抬头望向远方的山峦，心中涌起一阵莫名的情绪。")
                    append("夜色如水，街边的灯光在风中摇曳，远处传来一阵低沉的钟声。")
                }
            }.take(ReplaceRuleBenchmark.MAX_SAMPLE_CHARS)
            val rules = appDb.replaceRuleDao.allEnabled
            withContext(Dispatchers.Default) {
                ReplaceRuleBenchmark.auditAll(sample, rules)
            }
        }.onSuccess {
            onResult(it)
        }.onError {
            onResult(emptyList())
        }
    }

    fun delGroup(group: String) {
        execute {
            execute {
                val sources = appDb.replaceRuleDao.getByGroup(group)
                sources.forEach { source ->
                    source.group?.splitNotBlank(",")?.toHashSet()?.let {
                        it.remove(group)
                        source.group = TextUtils.join(",", it)
                    }
                }
                appDb.replaceRuleDao.update(*sources.toTypedArray())
            }
        }
    }
}
