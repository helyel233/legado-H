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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import io.legado.app.data.entities.BookSource
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.common.UiErrorMapper
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppListSpacing
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx

/**
 * 导入书源弹出窗口
 */
class ImportBookSourceDialog() : ComposeDialogFragment(),
    CodeDialog.Callback {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = Bundle().apply {
            putString("source", source)
            putBoolean("finishOnDismiss", finishOnDismiss)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private val viewModel by viewModels<ImportBookSourceViewModel>()
    private var editedSourceTrigger by mutableIntStateOf(0)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        childFragmentManager.setFragmentResultListener(
            ImportSourceGroupPickerDialog.RESULT_KEY,
            viewLifecycleOwner
        ) { _, result ->
            viewModel.groupName = result.getString(ImportSourceGroupPickerDialog.RESULT_GROUP)
            viewModel.isAddGroup =
                result.getBoolean(ImportSourceGroupPickerDialog.RESULT_APPEND_MODE)
            viewModel.groupOverrides.clear()
            editedSourceTrigger++
        }
    }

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
                ImportBookSourceContent()
            }
        }
    }

    private fun showGroupDialog() {
        showDialogFragment(
            ImportSourceGroupPickerDialog.create(
                initialGroup = viewModel.groupName ?: "",
                initialAppendMode = viewModel.isAddGroup,
                existingGroups = viewModel.existingGroupsState.value
            )
        )
    }

    private fun showMenuDialog(onOptionsChanged: () -> Unit = {}) {
        val labels = mutableListOf(
            getString(R.string.diy_source_group),
            getString(R.string.select_new_source),
            getString(R.string.select_update_source),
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
            title = getString(R.string.import_book_source),
            labels = labels,
            descriptions = descriptions,
            toggleIndices = setOf(3, 4, 5, 6),
            isChecked = { index ->
                when (index) {
                    3 -> AppConfig.importKeepName
                    4 -> AppConfig.importKeepGroup
                    5 -> AppConfig.importKeepEnable
                    6 -> AppConfig.importShowComment
                    else -> false
                }
            },
            onSelected = { index ->
                when (index) {
                    0 -> showGroupDialog()
                    1 -> {
                        val selectAllNew = viewModel.isSelectAllNew
                        viewModel.newSourceStatus.forEachIndexed { i, b ->
                            if (b) {
                                viewModel.selectStatus[i] = !selectAllNew
                            }
                        }
                    }
                    2 -> {
                        val selectAllUpdate = viewModel.isSelectAllUpdate
                        viewModel.updateSourceStatus.forEachIndexed { i, b ->
                            if (b) {
                                viewModel.selectStatus[i] = !selectAllUpdate
                            }
                        }
                    }
                    3 -> AppConfig.importKeepName = !AppConfig.importKeepName
                    4 -> AppConfig.importKeepGroup = !AppConfig.importKeepGroup
                    5 -> AppConfig.importKeepEnable = !AppConfig.importKeepEnable
                    6 -> AppConfig.importShowComment = !AppConfig.importShowComment
                }
                if (index >= 3) {
                    onOptionsChanged()
                }
            }
        )
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun ImportBookSourceContent() {
        val style = rememberAppDialogStyle()
        val palette = style.toMiuixPalette()
        var loadState by remember { mutableStateOf(ImportLoadState.LOADING) }
        var errorMsg by remember { mutableStateOf("") }
        var importErrorMsg by remember { mutableStateOf("") }
        var refreshTrigger by remember { mutableIntStateOf(0) }
        var keepName by remember { mutableStateOf(AppConfig.importKeepName) }
        var keepGroup by remember { mutableStateOf(AppConfig.importKeepGroup) }
        var keepEnable by remember { mutableStateOf(AppConfig.importKeepEnable) }
        var showComment by remember { mutableStateOf(AppConfig.importShowComment) }
        var customGroup by remember(editedSourceTrigger) { mutableStateOf(viewModel.groupName) }
        var addGroup by remember(editedSourceTrigger) { mutableStateOf(viewModel.isAddGroup) }
        var diffTarget by remember { mutableStateOf<Triple<Int, BookSource, BookSource>?>(null) }
        val syncOptions = {
            keepName = AppConfig.importKeepName
            keepGroup = AppConfig.importKeepGroup
            keepEnable = AppConfig.importKeepEnable
            showComment = AppConfig.importShowComment
            customGroup = viewModel.groupName
            addGroup = viewModel.isAddGroup
        }
        val conflictRefreshPending = viewModel.conflictRefreshPending
        val conflictRefreshError = viewModel.conflictRefreshError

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
            val skippedObserver = Observer<Int> { skipped ->
                if (skipped != null && skipped > 0) {
                    context?.toastOnUi(getString(R.string.import_source_skipped_invalid, skipped))
                }
            }
            viewModel.errorLiveData.observe(viewLifecycleOwner, errorObserver)
            viewModel.successLiveData.observe(viewLifecycleOwner, successObserver)
            viewModel.skippedInvalidCountLiveData.observe(viewLifecycleOwner, skippedObserver)
            onDispose {
                viewModel.errorLiveData.removeObserver(errorObserver)
                viewModel.successLiveData.removeObserver(successObserver)
                viewModel.skippedInvalidCountLiveData.removeObserver(skippedObserver)
            }
        }

        AppDialogFrame(
            title = stringResource(R.string.import_book_source),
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
                        onClick = { showGroupDialog() },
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


                if (conflictRefreshPending) {
                    Text(
                        text = getString(R.string.loading),
                        color = style.secondaryText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                } else if (!conflictRefreshError.isNullOrBlank()) {
                    Text(
                        text = appCtx.getString(R.string.ui_main_failed_recheck_source_conflicts, conflictRefreshError),
                        color = style.danger,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                if (importErrorMsg.isNotBlank()) {
                    Text(
                        text = importErrorMsg,
                        color = style.danger,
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
                        val uiTrigger = refreshTrigger + editedSourceTrigger
                        val allSources = viewModel.allSources
                        val selectStatus = viewModel.selectStatus
                        val checkSources = viewModel.checkSources
                        val customGroupSet = remember(customGroup) {
                            splitTrimmedGroups(customGroup)
                        }
                        val currentGroups = remember(uiTrigger, allSources.size, keepGroup, customGroup, conflictRefreshPending) {
                            collectCurrentGroups(allSources, checkSources, keepGroup, customGroup)
                        }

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

                        if (currentGroups.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.incoming_source_groups),
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                            )
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 120.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                uiTrigger
                                currentGroups.forEach { group ->
                                    val enabled = isGroupEnabled(
                                        group = group,
                                        customGroups = customGroupSet,
                                        addGroup = addGroup,
                                        groupOverrides = viewModel.groupOverrides
                                    )
                                    KeepOptionChip(
                                        text = group,
                                        checked = enabled,
                                        palette = palette,
                                        cornerRadius = style.actionRadius
                                    ) {
                                        viewModel.groupOverrides[group] = !enabled
                                        refreshTrigger++
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(AppListSpacing.Normal)
                        ) {
                            itemsIndexed(
                                allSources,
                                key = { index, it -> "${it.bookSourceUrl}#$index" }
                            ) { index, item ->
                                uiTrigger
                                val isChecked = selectStatus.getOrNull(index) ?: false
                                val localSource = checkSources.getOrNull(index)
                                val stateText = when {
                                    index in viewModel.manualMergedIndices -> appCtx.getString(R.string.source_diff_merged)
                                    localSource == null -> appCtx.getString(R.string.auto_task_import_new)
                                    item.lastUpdateTime > localSource.lastUpdateTime -> appCtx.getString(R.string.auto_task_import_update)
                                    else -> appCtx.getString(R.string.ui_main_added)
                                }
                                val comment = if (AppConfig.importShowComment) {
                                    item.bookSourceComment?.takeIf { it.isNotBlank() }
                                } else {
                                    null
                                }
                                val groupText = item.bookSourceGroup?.trim()?.takeIf { it.isNotEmpty() }
                                ImportSourceItemRow(
                                    name = item.bookSourceName ?: "",
                                    isChecked = isChecked,
                                    stateText = stateText,
                                    style = style,
                                    comment = comment,
                                    groupText = groupText,
                                    onCompareDiff = if (localSource != null) {
                                        {
                                            viewModel.loadFullLocalSource(item.bookSourceUrl) { fullLocal ->
                                                if (fullLocal != null) {
                                                    diffTarget = Triple(index, fullLocal, item)
                                                }
                                            }
                                        }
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
                            if (!viewModel.conflictRefreshPending) {
                                importErrorMsg = ""
                                val waitDialog = WaitDialog(requireContext())
                                waitDialog.setCancelable(false)
                                waitDialog.show()
                                viewModel.importSelect(
                                    onSuccess = {
                                        waitDialog.dismiss()
                                        dismissAllowingStateLoss()
                                    },
                                    onError = { error ->
                                        waitDialog.dismiss()
                                        val detail = UiErrorMapper.messageFor(error).text
                                        importErrorMsg = appCtx.getString(R.string.ui_main_import_failed, detail)
                                    }
                                )
                            }
                        },
                        primary = true,
                        cornerRadius = style.actionRadius
                    )
                }
            }
        )

        diffTarget?.let { (index, local, incoming) ->
            val diffs = remember(local, incoming) {
                BookSourceDiffEngine.diff(local, incoming)
            }
            BookSourceDiffDialog(
                local = local,
                incoming = incoming,
                diffs = diffs,
                onDismiss = { diffTarget = null },
                onApplyMerge = { merged ->
                    diffTarget = null
                    viewModel.applyManualMerge(index, merged)
                    editedSourceTrigger++
                }
            )
        }
    }

    override fun onCodeSave(code: String, requestId: String?) {
        requestId?.toInt()?.let {
            GSON.fromJsonObject<BookSource>(code).getOrNull()?.let { source ->
                viewModel.updateEditedSource(it, source)
                editedSourceTrigger++
            }
        }
    }
}

class ImportSourceGroupPickerDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val initialGroup = arguments?.getString(ARG_INITIAL_GROUP).orEmpty()
        val initialAppendMode = arguments?.getBoolean(ARG_INITIAL_APPEND_MODE) ?: false
        val existingGroups = arguments?.getStringArrayList(ARG_EXISTING_GROUPS).orEmpty()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var groupInput by rememberSaveable { mutableStateOf(initialGroup) }
                var appendMode by rememberSaveable { mutableStateOf(initialAppendMode) }
                val filterKey by remember(groupInput, existingGroups) {
                    derivedStateOf {
                        extractGroupFilterKey(groupInput, existingGroups)
                    }
                }
                val filteredGroups by remember(existingGroups, filterKey) {
                    derivedStateOf {
                        if (filterKey.isBlank()) {
                            existingGroups
                        } else {
                            existingGroups.filter { it.contains(filterKey, ignoreCase = true) }
                        }
                    }
                }
                val selectedGroupSet by remember(groupInput) {
                    derivedStateOf {
                        splitTrimmedGroups(groupInput)
                    }
                }

                AppDialogFrame(
                    title = stringResource(R.string.diy_edit_source_group),
                    scrollContent = false,
                    content = {
                        AppDialogTextField(
                            value = groupInput,
                            onValueChange = { groupInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(R.string.group_name),
                            placeholder = stringResource(R.string.filter_or_input_group_hint),
                            singleLine = true
                        )
                        if (existingGroups.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.existing_source_groups),
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (filteredGroups.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.no_matching_groups),
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    filteredGroups.forEach { group ->
                                        KeepOptionChip(
                                            text = group,
                                            checked = group in selectedGroupSet,
                                            palette = palette,
                                            cornerRadius = style.actionRadius
                                        ) {
                                            groupInput = mergeGroupInput(groupInput, group, existingGroups)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        KeepOptionChip(
                            text = stringResource(R.string.custom_group_summary),
                            checked = appendMode,
                            palette = palette,
                            cornerRadius = style.actionRadius
                        ) {
                            appendMode = it
                        }
                    },
                    actions = {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.cancel),
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() },
                            cornerRadius = style.actionRadius
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(android.R.string.ok),
                            palette = palette,
                            onClick = {
                                parentFragmentManager.setFragmentResult(
                                    RESULT_KEY,
                                    Bundle().apply {
                                        putString(
                                            RESULT_GROUP,
                                            splitTrimmedGroups(groupInput)
                                                .joinToString(",")
                                                .ifEmpty { null }
                                        )
                                        putBoolean(RESULT_APPEND_MODE, appendMode)
                                    }
                                )
                                dismissAllowingStateLoss()
                            },
                            primary = true,
                            cornerRadius = style.actionRadius
                        )
                    }
                )
            }
        }
    }

    companion object {
        const val RESULT_KEY = "importSourceGroupPicker"
        const val RESULT_GROUP = "group"
        const val RESULT_APPEND_MODE = "appendMode"

        private const val ARG_INITIAL_GROUP = "initialGroup"
        private const val ARG_INITIAL_APPEND_MODE = "initialAppendMode"
        private const val ARG_EXISTING_GROUPS = "existingGroups"

        fun create(
            initialGroup: String,
            initialAppendMode: Boolean,
            existingGroups: List<String>
        ): ImportSourceGroupPickerDialog {
            return ImportSourceGroupPickerDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_INITIAL_GROUP, initialGroup)
                    putBoolean(ARG_INITIAL_APPEND_MODE, initialAppendMode)
                    putStringArrayList(ARG_EXISTING_GROUPS, ArrayList(existingGroups))
                }
            }
        }
    }
}
