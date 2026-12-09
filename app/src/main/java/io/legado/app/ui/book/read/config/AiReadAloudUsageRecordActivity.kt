package io.legado.app.ui.book.read.config

import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.SqliteInQueryPolicy
import io.legado.app.data.appDb
import io.legado.app.data.entities.AiReadAloudUsageRecord
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.ComposeActionListDialog
import io.legado.app.ui.widget.compose.ComposeConfirmDialog
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.imageBgTextShadow
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AiReadAloudUsageRecordActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var records by mutableStateOf<List<AiReadAloudUsageRecord>>(emptyList())
    private var selectedIds by mutableStateOf<Set<Long>>(emptySet())
    private var typeFilter by mutableStateOf("")
    private var currentBookOnly by mutableStateOf(false)
    private var loadJob: Job? = null

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                AppManagementScaffold(
                    title = getString(R.string.ra_usage_records),
                    selectedCount = selectedIds.size,
                    totalCount = records.size,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = ::topMenuActions
                        )
                    ),
                    bottomActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.delete),
                            danger = true,
                            onClick = ::deleteSelected
                        )
                    ),
                    onBack = ::finish,
                    onSelectAll = ::toggleSelectAll,
                    onInvertSelection = ::invertSelection
                ) { palette ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = buildSummaryText(),
                            color = palette.settings.secondaryText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontFamily = palette.settings.bodyFontFamily,
                            style = LocalTextStyle.current.copy(
                                shadow = imageBgTextShadow(palette.settings.secondaryText)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                        if (records.isEmpty()) {
                            ListStatePlaceholder(
                                text = getString(R.string.empty),
                                textColor = palette.settings.secondaryText,
                                accentColor = palette.settings.accent,
                                fontFamily = palette.settings.bodyFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            AppManagementLazyColumn(
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            ) {
                                items(records, key = { it.id }) { record ->
                                    AppManagementListRow(
                                        title = buildRecordTitle(record),
                                        subtitle = buildRecordSubtitle(record),
                                        palette = palette,
                                        selected = record.id in selectedIds,
                                        selectionVisible = selectedIds.isNotEmpty(),
                                        subtitleMaxLines = 4,
                                        onToggleSelection = { toggleSelection(record.id) },
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                toggleSelection(record.id)
                                            } else {
                                                showRecordActions(record)
                                            }
                                        },
                                        onLongClick = { toggleSelection(record.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        load()
    }

    private fun topMenuActions(): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(
                text = appCtx.getString(R.string.ra_cfg_filter_by_type),
                onClick = ::showTypeFilter
            ),
            AppManagementMenuAction(
                text = appCtx.getString(R.string.ra_cfg_current_book_all),
                checked = currentBookOnly,
                onClick = {
                    currentBookOnly = !currentBookOnly
                    selectedIds = emptySet()
                    load()
                }
            ),
            AppManagementMenuAction(
                text = appCtx.getString(R.string.select_all),
                onClick = ::toggleSelectAll
            ),
            AppManagementMenuAction(
                text = appCtx.getString(R.string.ra_cfg_delete_selected),
                onClick = ::deleteSelected
            ),
            AppManagementMenuAction(
                text = appCtx.getString(R.string.ra_cfg_clear_all),
                danger = true,
                onClick = ::confirmClearAll
            )
        )
    }

    private fun load() {
        loadJob?.cancel()
        val filter = typeFilter
        val bookUrl = if (currentBookOnly) ReadBook.book?.bookUrl.orEmpty() else ""
        loadJob = lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                appDb.aiReadAloudUsageRecordDao.list(filter, bookUrl)
            }
            records = loaded
            val validIds = loaded.mapTo(hashSetOf()) { it.id }
            selectedIds = selectedIds.filterTo(linkedSetOf()) { it in validIds }
        }
    }

    private fun buildSummaryText(): String {
        val totalInput = records.sumOf { it.inputTokens }
        val totalCached = records.sumOf { it.cachedInputTokens }
        val totalOutput = records.sumOf { it.outputTokens }
        val total = records.sumOf {
            it.totalTokens.takeIf { value -> value > 0 } ?: (it.inputTokens + it.outputTokens)
        }
        val typeText = typeLabel(typeFilter).takeIf { typeFilter.isNotBlank() }
            ?: appCtx.getString(R.string.ra_cfg_all_types)
        val bookText = if (currentBookOnly) {
            appCtx.getString(R.string.ra_cfg_current_book)
        } else {
            appCtx.getString(R.string.ra_cfg_all_books)
        }
        return appCtx.getString(
            R.string.ui_book_records_cached_out_total_selected,
            typeText,
            bookText,
            records.size,
            totalInput,
            totalCached,
            totalOutput,
            total,
            selectedIds.size
        )
    }

    private fun buildRecordTitle(record: AiReadAloudUsageRecord): String = buildString {
        append(typeLabel(record.type))
        append(" · ")
        append(statusLabel(record.status))
        if (record.batchName.isNotBlank()) {
            append(" · ").append(record.batchName)
        }
    }

    private fun buildRecordSubtitle(record: AiReadAloudUsageRecord): String = buildList {
        add(record.chapterTitle.ifBlank { record.bookName.ifBlank { appCtx.getString(R.string.ra_cfg_unknown_chapter) } })
        add(formatTime(record.createdAt))
        if (record.modelId.isNotBlank()) add(record.modelId)
        add(appCtx.getString(R.string.ra_cfg_input, record.inputTokens))
        if (record.cachedInputTokens > 0) add(appCtx.getString(R.string.ra_cfg_cache, record.cachedInputTokens))
        add(appCtx.getString(R.string.ra_cfg_output, record.outputTokens))
        add(
            appCtx.getString(
                R.string.i18n_final_total_tokens,
                record.totalTokens.takeIf { it > 0 } ?: (record.inputTokens + record.outputTokens)
            )
        )
        if (record.error.isNotBlank()) add(record.error)
    }.joinToString(" · ")

    private fun showTypeFilter() {
        val types = listOf(
            "" to appCtx.getString(R.string.all),
            AiReadAloudUsageRecord.TYPE_ROLE to appCtx.getString(R.string.ra_group_multi_role),
            AiReadAloudUsageRecord.TYPE_BGM to appCtx.getString(R.string.ra_cfg_background_score),
            AiReadAloudUsageRecord.TYPE_SFX to appCtx.getString(R.string.ra_cfg_sound_effect),
            AiReadAloudUsageRecord.TYPE_AUDIO to appCtx.getString(R.string.ra_cfg_audio_analysis)
        )
        showDialogFragment(
            ComposeActionListDialog.create(
                title = appCtx.getString(R.string.ra_cfg_filter_by_type),
                labels = types.map { if (it.first == typeFilter) "${it.second} ✓" else it.second },
                negativeText = getString(R.string.cancel),
                onSelected = { index ->
                    types.getOrNull(index)?.let { selected ->
                        typeFilter = selected.first
                        selectedIds = emptySet()
                        load()
                    }
                }
            )
        )
    }

    private fun toggleSelection(id: Long) {
        selectedIds = if (id in selectedIds) {
            selectedIds - id
        } else {
            selectedIds + id
        }
    }

    private fun toggleSelectAll() {
        if (records.isEmpty()) return
        selectedIds = if (selectedIds.size == records.size) {
            emptySet()
        } else {
            records.mapTo(linkedSetOf()) { it.id }
        }
    }

    private fun invertSelection() {
        if (records.isEmpty()) return
        selectedIds = records.mapNotNullTo(linkedSetOf()) { record ->
            record.id.takeIf { it !in selectedIds }
        }
    }

    private fun deleteSelected() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) {
            toastOnUi(appCtx.getString(R.string.ra_cfg_long_press_select_records_first))
            return
        }
        showDialogFragment(
            ComposeConfirmDialog.create(
                title = appCtx.getString(R.string.ra_cfg_delete_records),
                message = appCtx.getString(R.string.ra_cfg_delete_selected_usage_records, ids.size),
                positiveText = getString(R.string.delete),
                negativeText = getString(R.string.cancel),
                dangerPositive = true,
                onPositive = {
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) {
                            // SQLite 绑定参数上限 999（Android 11 及以下）：一次传入上千个 id 会抛
                            // SQLiteException，这里按 500 分片
                            SqliteInQueryPolicy.chunk(ids).forEach { chunk ->
                                appDb.aiReadAloudUsageRecordDao.deleteByIds(chunk)
                            }
                        }
                        selectedIds = emptySet()
                        load()
                    }
                }
            )
        )
    }

    private fun confirmClearAll() {
        showDialogFragment(
            ComposeConfirmDialog.create(
                title = appCtx.getString(R.string.ra_cfg_clear_records),
                message = appCtx.getString(R.string.ra_cfg_clear_all_read_aloud_ai),
                positiveText = getString(R.string.clear),
                negativeText = getString(R.string.cancel),
                dangerPositive = true,
                onPositive = {
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) {
                            appDb.aiReadAloudUsageRecordDao.clear()
                        }
                        selectedIds = emptySet()
                        load()
                    }
                }
            )
        )
    }

    private fun showRecordActions(record: AiReadAloudUsageRecord) {
        showDialogFragment(
            ComposeActionListDialog.create(
                title = typeLabel(record.type),
                labels = listOf(appCtx.getString(R.string.delete)),
                dangerIndices = setOf(0),
                negativeText = getString(R.string.cancel),
                onSelected = { index ->
                    if (index == 0) {
                        lifecycleScope.launch {
                            withContext(Dispatchers.IO) {
                                appDb.aiReadAloudUsageRecordDao.delete(record.id)
                            }
                            selectedIds = selectedIds - record.id
                            load()
                        }
                    }
                }
            )
        )
    }

    companion object {
        private val timeFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

        private fun typeLabel(type: String): String = when (type) {
            AiReadAloudUsageRecord.TYPE_ROLE -> appCtx.getString(R.string.ra_group_multi_role)
            AiReadAloudUsageRecord.TYPE_BGM -> appCtx.getString(R.string.ra_cfg_background_score)
            AiReadAloudUsageRecord.TYPE_SFX -> appCtx.getString(R.string.ra_cfg_sound_effect)
            AiReadAloudUsageRecord.TYPE_AUDIO -> appCtx.getString(R.string.ra_cfg_audio_analysis)
            else -> appCtx.getString(R.string.all)
        }

        private fun statusLabel(status: String): String = when (status) {
            AiReadAloudUsageRecord.STATUS_SUCCESS -> appCtx.getString(R.string.success)
            AiReadAloudUsageRecord.STATUS_FAILED -> appCtx.getString(R.string.dns_result_failed)
            AiReadAloudUsageRecord.STATUS_CACHE -> appCtx.getString(R.string.cache_manage_cache_selected)
            else -> status.ifBlank { appCtx.getString(R.string.unknown) }
        }

        private fun formatTime(time: Long): String {
            return if (time > 0) timeFormat.format(Date(time)) else "-"
        }
    }
}
