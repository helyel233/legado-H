package io.legado.app.ui.association

import android.annotation.SuppressLint
import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import androidx.lifecycle.Observer
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppListSpacing
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialogWithChecks
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.showDialogFragment
import splitties.init.appCtx

/**
 * 导入rss源弹出窗口
 */
class ImportRssSourceDialog() : ComposeDialogFragment(),
    CodeDialog.Callback {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = Bundle().apply {
            putString("source", source)
            putBoolean("finishOnDismiss", finishOnDismiss)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private val viewModel by viewModels<ImportRssSourceViewModel>()

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (arguments?.getBoolean("finishOnDismiss") == true) {
            activity?.finish()
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val source = arguments?.getString("source")
        if (source.isNullOrEmpty()) {
            dismissAllowingStateLoss()
        } else {
            viewModel.importSource(source)
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ImportRssSourceContent()
            }
        }
    }

    private fun showGroupDialog(onOptionsChanged: () -> Unit = {}) {
        showComposeTextFormDialogWithChecks(
            title = getString(R.string.diy_edit_source_group),
            labels = listOf(getString(R.string.group_name)),
            initialValues = listOf(viewModel.groupName ?: ""),
            checkboxLabels = listOf(getString(R.string.custom_group_summary)),
            checkedIndices = if (viewModel.isAddGroup) setOf(0) else emptySet(),
            positiveText = getString(android.R.string.ok),
            negativeText = getString(R.string.cancel),
            onPositive = { values, checked ->
                viewModel.isAddGroup = checked.getOrNull(0) ?: false
                viewModel.groupName = values.getOrNull(0)
                onOptionsChanged()
            }
        )
    }

    private fun showMenuDialog(onOptionsChanged: () -> Unit = {}) {
        val labels = mutableListOf(
            getString(R.string.diy_source_group),
            getString(R.string.keep_original_name),
            getString(R.string.keep_group),
            getString(R.string.keep_enable),
            getString(R.string.show_source_comment)
        )
        val descriptions = List(labels.size) { index ->
            if (index == 0) {
                viewModel.groupName?.takeIf { it.isNotBlank() } ?: ""
            } else {
                ""
            }
        }
        showComposeActionListDialog(
            title = getString(R.string.import_rss_source),
            labels = labels,
            descriptions = descriptions,
            toggleIndices = setOf(1, 2, 3, 4),
            isChecked = { index ->
                when (index) {
                    1 -> AppConfig.importKeepName
                    2 -> AppConfig.importKeepGroup
                    3 -> AppConfig.importKeepEnable
                    4 -> AppConfig.importShowComment
                    else -> false
                }
            },
            onSelected = { index ->
                when (index) {
                    0 -> showGroupDialog(onOptionsChanged)
                    1 -> AppConfig.importKeepName = !AppConfig.importKeepName
                    2 -> AppConfig.importKeepGroup = !AppConfig.importKeepGroup
                    3 -> AppConfig.importKeepEnable = !AppConfig.importKeepEnable
                    4 -> AppConfig.importShowComment = !AppConfig.importShowComment
                }
                if (index >= 1) {
                    onOptionsChanged()
                }
            }
        )
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun ImportRssSourceContent() {
        val style = rememberAppDialogStyle()
        val palette = style.toMiuixPalette()
        var loadState by remember { mutableStateOf(ImportLoadState.LOADING) }
        var errorMsg by remember { mutableStateOf("") }
        var refreshTrigger by remember { mutableIntStateOf(0) }
        var keepName by remember { mutableStateOf(AppConfig.importKeepName) }
        var keepGroup by remember { mutableStateOf(AppConfig.importKeepGroup) }
        var keepEnable by remember { mutableStateOf(AppConfig.importKeepEnable) }
        var showComment by remember { mutableStateOf(AppConfig.importShowComment) }
        var customGroup by remember { mutableStateOf(viewModel.groupName) }
        var addGroup by remember { mutableStateOf(viewModel.isAddGroup) }
        var diffTargetIndex by remember { mutableStateOf<Int?>(null) }
        val syncOptions = {
            keepName = AppConfig.importKeepName
            keepGroup = AppConfig.importKeepGroup
            keepEnable = AppConfig.importKeepEnable
            showComment = AppConfig.importShowComment
            customGroup = viewModel.groupName
            addGroup = viewModel.isAddGroup
        }

        DisposableEffect(Unit) {
            val errorObserver = Observer<String> {
                loadState = ImportLoadState.ERROR
                errorMsg = it ?: ""
            }
            val successObserver = Observer<Int> { count ->
                if (count != null && count > 0) {
                    loadState = ImportLoadState.SUCCESS
                    refreshTrigger++
                } else {
                    loadState = ImportLoadState.ERROR
                    errorMsg = getString(R.string.wrong_format)
                }
            }
            viewModel.errorLiveData.observe(viewLifecycleOwner, errorObserver)
            viewModel.successLiveData.observe(viewLifecycleOwner, successObserver)
            onDispose {
                viewModel.errorLiveData.removeObserver(errorObserver)
                viewModel.successLiveData.removeObserver(successObserver)
            }
        }

        AppDialogFrame(
            title = stringResource(R.string.import_rss_source),
            scrollContent = false,
            content = {
                // Menu row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegadoMiuixActionButton(
                        text = getString(R.string.diy_source_group),
                        palette = palette,
                        onClick = { showGroupDialog(syncOptions) },
                        cornerRadius = style.actionRadius
                    )
                    LegadoMiuixActionButton(
                        text = getString(R.string.more),
                        palette = palette,
                        onClick = { showMenuDialog(syncOptions) },
                        cornerRadius = style.actionRadius
                    )
                }

                // 保留选项状态一览，可直接点按切换，高亮为已开启
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeepOptionChip(
                        text = getString(R.string.keep_original_name),
                        checked = keepName,
                        palette = palette,
                        cornerRadius = style.actionRadius
                    ) {
                        AppConfig.importKeepName = it
                        keepName = it
                    }
                    KeepOptionChip(
                        text = getString(R.string.keep_group),
                        checked = keepGroup,
                        palette = palette,
                        cornerRadius = style.actionRadius
                    ) {
                        AppConfig.importKeepGroup = it
                        keepGroup = it
                    }
                    KeepOptionChip(
                        text = getString(R.string.keep_enable),
                        checked = keepEnable,
                        palette = palette,
                        cornerRadius = style.actionRadius
                    ) {
                        AppConfig.importKeepEnable = it
                        keepEnable = it
                    }
                    KeepOptionChip(
                        text = getString(R.string.show_source_comment),
                        checked = showComment,
                        palette = palette,
                        cornerRadius = style.actionRadius
                    ) {
                        AppConfig.importShowComment = it
                        showComment = it
                    }
                }

                if (!customGroup.isNullOrBlank()) {
                    Text(
                        text = customGroup + if (addGroup) stringResource(R.string.custom_group_add_suffix) else "",
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                when (loadState) {
                    ImportLoadState.LOADING -> {
                        Text(
                            text = getString(R.string.loading),
                            color = style.secondaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp)
                        )
                    }
                    ImportLoadState.ERROR -> {
                        Text(
                            text = errorMsg,
                            color = style.primaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp)
                        )
                    }
                    ImportLoadState.SUCCESS -> {
                        refreshTrigger
                        val allSources = viewModel.allSources
                        val selectStatus = viewModel.selectStatus
                        val checkSources = viewModel.checkSources

                        val selectAllText = if (viewModel.isSelectAll) {
                            getString(R.string.select_cancel_count, viewModel.selectCount, allSources.size)
                        } else {
                            getString(R.string.select_all_count, viewModel.selectCount, allSources.size)
                        }
                        Text(
                            text = selectAllText,
                            color = style.accent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val selectAll = viewModel.isSelectAll
                                    viewModel.selectStatus.forEachIndexed { index, b ->
                                        if (b != !selectAll) {
                                            viewModel.selectStatus[index] = !selectAll
                                        }
                                    }
                                    refreshTrigger++
                                }
                                .padding(vertical = 6.dp)
                        )

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(AppListSpacing.Normal)
                        ) {
                            itemsIndexed(
                                allSources,
                                key = { index, it -> "${it.sourceUrl}#$index" }
                            ) { index, item ->
                                val isChecked = selectStatus.getOrNull(index) ?: false
                                val localSource = checkSources.getOrNull(index)
                                val stateText = when {
                                    index in viewModel.manualMergedIndices -> appCtx.getString(R.string.source_diff_merged)
                                    localSource == null -> appCtx.getString(R.string.auto_task_import_new)
                                    item.lastUpdateTime > localSource.lastUpdateTime -> appCtx.getString(R.string.auto_task_import_update)
                                    else -> appCtx.getString(R.string.ui_main_added)
                                }
                                val comment = if (AppConfig.importShowComment) {
                                    item.sourceComment?.takeIf { it.isNotBlank() }
                                } else {
                                    null
                                }
                                ImportSourceItemRow(
                                    name = item.sourceName ?: "",
                                    isChecked = isChecked,
                                    stateText = stateText,
                                    style = style,
                                    comment = comment,
                                    onCompareDiff = if (localSource != null) {
                                        { diffTargetIndex = index }
                                    } else {
                                        null
                                    },
                                    onCodeView = {
                                        showDialogFragment(
                                            CodeDialog(
                                                GSON.toJson(item),
                                                disableEdit = false,
                                                requestId = index.toString()
                                            )
                                        )
                                    },
                                    onCheckedChange = { checked ->
                                        if (index in selectStatus.indices) {
                                            viewModel.selectStatus[index] = checked
                                            refreshTrigger++
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(R.string.cancel),
                    palette = palette,
                    onClick = { dismissAllowingStateLoss() },
                    cornerRadius = style.actionRadius
                )
                if (loadState == ImportLoadState.SUCCESS) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.ok),
                        palette = palette,
                        onClick = {
                            val waitDialog = WaitDialog(requireContext())
                            waitDialog.show()
                            viewModel.importSelect {
                                waitDialog.dismiss()
                                dismissAllowingStateLoss()
                            }
                        },
                        primary = true,
                        cornerRadius = style.actionRadius
                    )
                }
            }
        )
        val targetIdx = diffTargetIndex
        if (targetIdx != null) {
            val local = viewModel.checkSources.getOrNull(targetIdx)
            val incoming = viewModel.allSources.getOrNull(targetIdx)
            if (local != null && incoming != null) {
                val diffs = remember(local, incoming) { diffRssSource(local, incoming) }
                RssSourceDiffDialog(
                    local = local,
                    incoming = incoming,
                    diffs = diffs,
                    onDismiss = { diffTargetIndex = null },
                    onApplyMerge = { merged ->
                        viewModel.applyMergedSource(targetIdx, merged)
                        refreshTrigger++
                        diffTargetIndex = null
                    }
                )
            } else {
                diffTargetIndex = null
            }
        }
    }

    override fun onCodeSave(code: String, requestId: String?) {
        requestId?.toInt()?.let {
            GSON.fromJsonObject<RssSource>(code).getOrNull()?.let { source ->
                viewModel.allSources[it] = source
                viewModel.manualMergedIndices.remove(it)
            }
        }
    }
}
