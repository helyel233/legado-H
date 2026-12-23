package io.legado.app.ui.rss.subscription

import android.os.Bundle
import android.view.View
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.RuleSub
import io.legado.app.model.RuleSubSyncResult
import io.legado.app.model.RuleUpdate
import io.legado.app.ui.association.ImportBookSourceDialog
import io.legado.app.ui.association.ImportReplaceRuleDialog
import io.legado.app.ui.association.ImportRssSourceDialog
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.replaceByIndex
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

data class RuleSubBatchSyncSummary(
    val total: Int,
    val updated: Int,
    val unchanged: Int,
    val failed: Int
)

/**
 * 规则订阅管理界面
 */
class RuleSubActivity : BaseActivity<ViewBinding>(),
    RuleSubEditComposeDialog.Callback {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private val ruleSubsState = mutableStateListOf<RuleSub>()
    private val searchQueryState = mutableStateOf("")
    private val syncingState = mutableStateOf(false)
    private val syncSummaryState = mutableStateOf<RuleSubBatchSyncSummary?>(null)
    private val typeLabels by lazy { resources.getStringArray(R.array.rule_type).toList() }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        initData()
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            val filteredItems = filterRuleSubs(searchQueryState.value)
            AppManagementScaffold(
                title = getString(R.string.rule_subscription),
                selectedCount = 0,
                totalCount = filteredItems.size,
                searchQuery = searchQueryState.value,
                searchHint = getString(R.string.search),
                onSearchChange = { searchQueryState.value = it },
                topActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.rss_rule_sub_sync_all),
                        iconRes = R.drawable.ic_refresh_black_24dp,
                        onClick = ::syncAllAutoUpdate
                    ),
                    AppManagementAction(
                        text = getString(R.string.add),
                        iconRes = R.drawable.ic_add,
                        onClick = ::addSubscription
                    )
                ),
                onBack = { finish() }
            ) {
                RuleSubScreen(
                    subscriptions = filteredItems,
                    typeLabels = typeLabels,
                    emptyMessage = if (searchQueryState.value.isBlank()) {
                        getString(R.string.rule_sub_empty_msg)
                    } else {
                        getString(R.string.search_result)
                    },
                    dragEnabled = searchQueryState.value.isBlank(),
                    isSyncing = syncingState.value,
                    syncSummary = syncSummaryState.value,
                    onOpen = ::openSubscription,
                    onEdit = ::editSubscription,
                    ruleSubMenuActions = ::ruleSubMenuActions,
                    onMoveBy = ::moveSubscriptionBy,
                    onMoveFinished = ::persistSubscriptionOrder
                )
            }
        }
    }

    private fun initData() {
        lifecycleScope.launch {
            appDb.ruleSubDao.flowAll().catch {
                AppLog.put("规则订阅界面获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect {
                ruleSubsState.replaceByIndex(it, ::sameRuleSubContent)
            }
        }
    }

    private fun filterRuleSubs(query: String): List<RuleSub> {
        val key = query.trim()
        if (key.isEmpty()) {
            return ruleSubsState
        }
        return ruleSubsState.filter { item ->
            item.name.contains(key, ignoreCase = true) ||
                item.url.contains(key, ignoreCase = true) ||
                typeLabels.getOrNull(item.type).orEmpty().contains(key, ignoreCase = true)
        }
    }

    private fun syncAllAutoUpdate() {
        if (syncingState.value) return
        val targets = ruleSubsState.filter { it.autoUpdate }.map { it.copy() }
        if (targets.isEmpty()) {
            toastOnUi(R.string.rss_rule_sub_sync_none_enabled)
            return
        }
        syncingState.value = true
        syncSummaryState.value = null
        lifecycleScope.launch {
            val updated = AtomicInteger(0)
            val unchanged = AtomicInteger(0)
            val failed = AtomicInteger(0)
            try {
                withContext(IO) {
                    val semaphore = Semaphore(3)
                    coroutineScope {
                        targets.forEach { sub ->
                            launch {
                                semaphore.withPermit {
                                    when (RuleUpdate.syncRuleSub(sub, force = true, silent = true)) {
                                        RuleSubSyncResult.UPDATED -> updated.incrementAndGet()
                                        RuleSubSyncResult.UNCHANGED -> unchanged.incrementAndGet()
                                        RuleSubSyncResult.FAILED -> failed.incrementAndGet()
                                    }
                                }
                            }
                        }
                    }
                }
                val summary = RuleSubBatchSyncSummary(
                    total = targets.size,
                    updated = updated.get(),
                    unchanged = unchanged.get(),
                    failed = failed.get()
                )
                syncSummaryState.value = summary
                toastOnUi(
                    getString(
                        R.string.rss_rule_sub_sync_summary,
                        summary.updated,
                        summary.unchanged,
                        summary.failed
                    )
                )
            } finally {
                syncingState.value = false
            }
        }
    }

    private fun addSubscription() {
        val order = (ruleSubsState.maxOfOrNull { it.customOrder } ?: appDb.ruleSubDao.maxOrder) + 1
        editSubscription(RuleSub(customOrder = order))
    }

    private fun openSubscription(ruleSub: RuleSub) {
        when (ruleSub.type) {
            0 -> showDialogFragment(ImportBookSourceDialog(ruleSub.url))
            1 -> showDialogFragment(ImportRssSourceDialog(ruleSub.url))
            2 -> showDialogFragment(ImportReplaceRuleDialog(ruleSub.url))
        }
    }

    private fun editSubscription(ruleSub: RuleSub) {
        showDialogFragment(RuleSubEditComposeDialog.create(ruleSub))
    }

    override fun saveRuleSub(ruleSub: RuleSub, onSaved: () -> Unit) {
        if (ruleSub.url.isBlank()) {
            toastOnUi(getString(R.string.null_url))
            return
        }
        lifecycleScope.launch {
            // ruleSubsState 是 Compose SnapshotStateList，只允许主线程访问，
            // 不能放进 withContext(IO)（与 flow 回灌的 replaceByIndex 并发会 CME）
            val itemToSave = ruleSubsState.firstOrNull { it.id == ruleSub.id }?.copy(
                name = ruleSub.name,
                url = ruleSub.url,
                type = ruleSub.type,
                customOrder = ruleSub.customOrder,
                autoUpdate = ruleSub.autoUpdate,
                updateInterval = ruleSub.updateInterval,
                silentUpdate = ruleSub.silentUpdate
            ) ?: ruleSub
            // 查重+插入在同一 Room 事务内完成，消除并发保存插入重复 url 的竞态
            val saved = withContext(IO) {
                appDb.ruleSubDao.insertIfNotDuplicate(itemToSave, itemToSave.id)
            }
            if (saved) {
                onSaved()
            } else {
                val duplicate = withContext(IO) {
                    appDb.ruleSubDao.findByUrl(itemToSave.url)
                }
                toastOnUi("${getString(R.string.url_already)}(${duplicate?.name})")
            }
        }
    }

    private fun ruleSubMenuActions(ruleSub: RuleSub): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(getString(R.string.to_top)) {
                moveSubscription(ruleSub, 0)
            },
            AppManagementMenuAction(getString(R.string.to_bottom)) {
                moveSubscription(ruleSub, ruleSubsState.lastIndex)
            },
            AppManagementMenuAction(getString(R.string.edit)) {
                editSubscription(ruleSub)
            },
            AppManagementMenuAction(
                text = getString(R.string.delete),
                danger = true,
                onClick = { delSubscription(ruleSub) }
            )
        )
    }

    private fun delSubscription(ruleSub: RuleSub) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + ruleSub.name.ifBlank { ruleSub.url },
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = {
                lifecycleScope.launch(IO) {
                    appDb.ruleSubDao.delete(ruleSub)
                }
            }
        )
    }

    private fun moveSubscription(ruleSub: RuleSub, targetIndex: Int) {
        moveSubscription(ruleSub, targetIndex, true)
    }

    private fun moveSubscriptionBy(ruleSub: RuleSub, offset: Int) {
        if (offset == 0 || ruleSubsState.size < 2) {
            return
        }
        val fromIndex = ruleSubsState.indexOfFirst { it.id == ruleSub.id }
        if (fromIndex < 0) {
            return
        }
        moveSubscription(ruleSub, (fromIndex + offset).coerceIn(0, ruleSubsState.lastIndex), false)
    }

    private fun moveSubscription(ruleSub: RuleSub, targetIndex: Int, persist: Boolean) {
        val items = ruleSubsState.map { it.copy() }.toMutableList()
        val fromIndex = items.indexOfFirst { it.id == ruleSub.id }
        if (fromIndex < 0 || items.size < 2) {
            return
        }
        val item = items.removeAt(fromIndex)
        items.add(targetIndex.coerceIn(0, items.size), item)
        items.forEachIndexed { index, sub ->
            sub.customOrder = index + 1
        }
        ruleSubsState.replaceByIndex(items, ::sameRuleSubContent)
        if (persist) {
            persistSubscriptionOrder()
        }
    }

    private fun persistSubscriptionOrder() {
        if (ruleSubsState.isEmpty()) {
            return
        }
        updateSourceSub(*ruleSubsState.map { it.copy() }.toTypedArray())
    }

    private fun updateSourceSub(vararg ruleSub: RuleSub) {
        lifecycleScope.launch(IO) {
            appDb.ruleSubDao.update(*ruleSub)
        }
    }

    private fun sameRuleSubContent(old: RuleSub, new: RuleSub): Boolean {
        return old.id == new.id &&
            old.name == new.name &&
            old.url == new.url &&
            old.type == new.type &&
            old.customOrder == new.customOrder &&
            old.autoUpdate == new.autoUpdate &&
            old.update == new.update &&
            old.updateInterval == new.updateInterval &&
            old.silentUpdate == new.silentUpdate &&
            old.js == new.js &&
            old.showRule == new.showRule &&
            old.sourceUrl == new.sourceUrl
    }

}
