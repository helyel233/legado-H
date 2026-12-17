package io.legado.app.ui.book.read.config

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.book.highlight.HighlightImport
import io.legado.app.help.book.highlight.HighlightMatcher
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.help.book.highlight.HighlightRuleSearch
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.help.source.SourceRecycleBinHelp
import io.legado.app.model.ReadBook
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppManagementLazyColumn
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppPackageManageActionButton
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.ListStatePlaceholder
import io.legado.app.ui.widget.compose.imageBgTextShadow
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.sendToClip
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Uses the same cards, action buttons and drag ordering as paragraph-rule management. */
class HighlightRuleManageActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var allRules by mutableStateOf<List<HighlightRule>>(emptyList())
    private var query by mutableStateOf("")
    private var bookUrl: String? = null
    private var busy by mutableStateOf(false)
    private var loaded by mutableStateOf(false)
    private var loading by mutableStateOf(true)
    private var loadVersion = 0
    private var loadJob: Job? = null
    private val canInteract get() = loaded && !loading && !busy

    private val importFile = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let(::importUri)
    }
    private val exportFile = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            if (uri.scheme == "http" || uri.scheme == "https") {
                showComposeConfirmDialog(
                    getString(R.string.upload_url),
                    uri.toString(),
                    positiveText = getString(R.string.copy_text),
                    onPositive = { sendToClip(uri.toString()) }
                )
            } else {
                toastOnUi(R.string.export_success)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        bookUrl = intent.getStringExtra("bookUrl") ?: ReadBook.book?.bookUrl
        query = savedInstanceState?.getString("query").orEmpty()

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val visibleRules = HighlightRuleSearch.filter(allRules, query)
                val interact = canInteract
                val lazyListState = rememberLazyListState()
                var orderedRules by remember {
                    mutableStateOf(visibleRules, referentialEqualityPolicy())
                }
                val visibleSignature = visibleRules.joinToString("\u001F") { "${it.id}:${it.hashCode()}" }
                LaunchedEffect(visibleSignature) {
                    orderedRules = visibleRules
                }
                val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
                    orderedRules = orderedRules.toMutableList().apply {
                        add(to.index, removeAt(from.index))
                    }
                }

                AppManagementScaffold(
                    title = getString(R.string.highlight_rule_manage),
                    selectedCount = 0,
                    totalCount = 0,
                    searchQuery = query,
                    searchHint = getString(R.string.highlight_rule_search_hint),
                    onSearchChange = { query = it.take(512) },
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.import_str),
                                        onClick = ::pickFile
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.export_str),
                                        onClick = ::exportCurrentRules
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.help),
                                        onClick = {
                                            showComposeConfirmDialog(
                                                getString(R.string.highlight_rule_manage),
                                                getString(R.string.highlight_rule_help) + "\n\n" +
                                                    getString(R.string.highlight_rule_render_hint),
                                                positiveText = getString(R.string.ok),
                                                showNegative = false,
                                                onPositive = {}
                                            )
                                        }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.reader_assets_title),
                                        onClick = { startActivity<ReaderAssetManageActivity>() }
                                    )
                                )
                            }
                        )
                    ),
                    onBack = ::finish
                ) { palette ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        val summaryText = if (query.isBlank()) {
                            getString(R.string.highlight_rule_summary, allRules.size, allRules.count { it.enabled })
                        } else {
                            getString(R.string.highlight_rule_search_summary, visibleRules.size, allRules.size)
                        }
                        Text(
                            text = summaryText,
                            color = palette.settings.secondaryText,
                            fontFamily = palette.settings.bodyFontFamily,
                            style = MaterialTheme.typography.labelMedium.copy(shadow = imageBgTextShadow(palette.settings.secondaryText)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        if (orderedRules.isEmpty()) {
                            ListStatePlaceholder(
                                text = getString(
                                    when {
                                        !loaded && loading -> R.string.highlight_rule_loading
                                        !loaded -> R.string.highlight_rule_load_failed
                                        query.isNotBlank() -> R.string.highlight_rule_search_empty
                                        else -> R.string.highlight_rule_empty
                                    }
                                ),
                                textColor = palette.settings.secondaryText,
                                accentColor = palette.settings.accent,
                                fontFamily = palette.settings.bodyFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            AppManagementLazyColumn(
                                palette = palette,
                                state = lazyListState,
                                modifier = Modifier.weight(1f),
                                contentPadding = AppLayoutTokens.pageContentPadding(top = 4.dp, bottom = 8.dp)
                            ) {
                                items(
                                    items = orderedRules,
                                    key = { it.id },
                                    contentType = { "highlightRule" }
                                ) { rule ->
                                    ReorderableItem(reorderState, key = rule.id) {
                                        AppManagementCard(
                                            palette = palette,
                                            enabled = interact,
                                            onClick = { actions(rule) }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_drag_handle),
                                                    contentDescription = stringResource(R.string.sort),
                                                    tint = palette.settings.secondaryText,
                                                    modifier = Modifier
                                                        .padding(end = 8.dp)
                                                        .size(22.dp)
                                                        .draggableHandle(
                                                            enabled = interact,
                                                            onDragStopped = { commitReorder(orderedRules) }
                                                        )
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = rule.displayName(),
                                                        color = palette.settings.primaryText,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        fontFamily = palette.settings.bodyFontFamily,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val info = buildRuleInfo(rule)
                                                    if (info.isNotBlank()) {
                                                        Text(
                                                            text = info,
                                                            color = palette.settings.secondaryText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontFamily = palette.settings.bodyFontFamily,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(top = AppLayoutTokens.TextMetaSpacing)
                                                        )
                                                    }
                                                }
                                                LegadoMiuixSwitch(
                                                    checked = rule.enabled,
                                                    onCheckedChange = { toggle(rule) },
                                                    palette = palette.miuix,
                                                    enabled = interact
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                AppPackageManageActionButton(
                                                    text = getString(R.string.edit),
                                                    palette = palette.miuix,
                                                    enabled = interact,
                                                    onClick = { edit(rule) }
                                                )
                                                AppPackageManageActionButton(
                                                    text = getString(R.string.more),
                                                    palette = palette.miuix,
                                                    enabled = interact,
                                                    onClick = { actions(rule) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        LegadoMiuixActionButton(
                            text = getString(R.string.add),
                            palette = palette.miuix,
                            enabled = interact,
                            onClick = ::addActions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
        if (savedInstanceState == null) intent.data?.let(::importUri)
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun buildRuleInfo(rule: HighlightRule): String {
        val scope = when {
            rule.global -> getString(R.string.highlight_rule_global)
            rule.bookUrl == bookUrl && bookUrl != null -> getString(R.string.highlight_rule_this_book)
            rule.bookUrl == null -> getString(R.string.highlight_rule_unbound)
            else -> getString(R.string.highlight_rule_other_book)
        }
        return listOf(
            rule.groupName,
            scope,
            if (rule.titleOnly) getString(R.string.highlight_rule_title) else "",
            if (rule.importWarning.isNotBlank()) getString(R.string.highlight_rule_has_notice) else ""
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private fun addActions() = showComposeChoiceListDialog(
        getString(R.string.highlight_rule_manage),
        listOf(getString(R.string.add), getString(R.string.import_str))
    ) {
        when (it) {
            0 -> edit(null)
            1 -> pickFile()
        }
    }

    private fun pickFile() {
        if (!canInteract) return
        importFile.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.highlight_rule_manage)
            allowExtensions = arrayOf("red")
        }
    }

    private fun importUri(uri: Uri) {
        work {
            val report = withContext(Dispatchers.IO) { HighlightImport.importUri(uri, bookUrl) }
            showComposeConfirmDialog(
                getString(R.string.import_str),
                report.summary(),
                positiveText = getString(R.string.ok),
                showNegative = false,
                onPositive = {}
            )
        }
    }

    private fun edit(rule: HighlightRule?) {
        if (!canInteract) return
        startActivity<HighlightRuleEditActivity> {
            rule?.let { putExtra("id", it.id) }
            bookUrl?.let { putExtra("bookUrl", it) }
        }
    }

    private fun toggle(rule: HighlightRule) {
        if (!canInteract) return
        val bindHint = getString(R.string.highlight_rule_bind_hint)
        work {
            withContext(Dispatchers.IO) {
                HighlightRules.store.update(rule.id) { current ->
                    if (!current.enabled) {
                        HighlightMatcher.validationError(current)?.let { error(it) }
                        require(current.global || current.bookUrl != null) { bindHint }
                    }
                    current.copy(enabled = !current.enabled)
                }
            }
        }
    }

    private fun actions(rule: HighlightRule) {
        if (!canInteract) return
        val labels = listOf(
            getString(R.string.edit),
            getString(R.string.highlight_rule_scope),
            getString(R.string.export_str),
            getString(R.string.highlight_rule_notice),
            getString(R.string.delete)
        )
        showComposeChoiceListDialog(rule.displayName(), labels) { index ->
            when (index) {
                0 -> edit(rule)
                1 -> showComposeChoiceListDialog(
                    getString(R.string.highlight_rule_scope),
                    listOf(getString(R.string.highlight_rule_global), getString(R.string.highlight_rule_this_book))
                ) {
                    if (it == 1 && bookUrl == null) {
                        toastOnUi(R.string.highlight_rule_bind_hint)
                    } else {
                        work {
                            withContext(Dispatchers.IO) {
                                val global = it == 0
                                HighlightRules.store.update(rule.id) { current ->
                                    current.copy(global = global, bookUrl = if (global) null else bookUrl)
                                }
                            }
                        }
                    }
                }
                2 -> exportRules(listOf(rule))
                3 -> showComposeConfirmDialog(
                    rule.displayName(),
                    listOfNotNull(
                        rule.importWarning.takeIf { it.isNotBlank() },
                        HighlightMatcher.validationError(rule),
                        getString(R.string.highlight_rule_render_hint)
                    ).joinToString("\n\n"),
                    positiveText = getString(R.string.ok),
                    showNegative = false,
                    onPositive = {}
                )
                4 -> showComposeConfirmDialog(
                    getString(R.string.delete),
                    getString(R.string.sure_del) + "\n" + rule.displayName(),
                    onPositive = {
                        work {
                            withContext(Dispatchers.IO) {
                                SourceRecycleBinHelp.recycleHighlightRules(listOf(rule))
                                HighlightRules.store.delete(rule.id)
                            }
                        }
                    }
                )
            }
        }
    }

    private fun exportRules(rules: List<HighlightRule>) {
        if (!canInteract || rules.isEmpty()) return
        work(changesRules = false) {
            val bytes = withContext(Dispatchers.IO) { HighlightRules.store.export(rules) }
            exportFile.launch {
                mode = HandleFileContract.EXPORT
                fileData = HandleFileContract.FileData(
                    getString(R.string.i18n_final_highlight_rules_file),
                    bytes,
                    "application/octet-stream"
                )
            }
        }
    }

    private fun exportCurrentRules() {
        if (!canInteract || allRules.isEmpty()) return
        if (query.isBlank()) {
            exportRules(allRules)
            return
        }
        val all = allRules
        val results = HighlightRuleSearch.filter(all, query)
        showComposeChoiceListDialog(
            getString(R.string.export_str),
            listOf(
                getString(R.string.highlight_rule_export_all, all.size),
                getString(R.string.highlight_rule_export_results, results.size)
            )
        ) { index ->
            if (index == 0) exportRules(all)
            else if (results.isEmpty()) toastOnUi(R.string.highlight_rule_search_empty)
            else exportRules(results)
        }
    }

    private fun commitReorder(reordered: List<HighlightRule>) {
        val visibleIds = HighlightRuleSearch.filter(allRules, query).map { it.id }
        val newIds = reordered.map { it.id }
        if (newIds == visibleIds || newIds.isEmpty()) return
        work { withContext(Dispatchers.IO) { HighlightRules.store.reorder(newIds) } }
    }

    private fun work(changesRules: Boolean = true, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        cancelLoad()
        lifecycleScope.launch {
            try {
                block()
                if (changesRules) setResult(RESULT_OK)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage ?: getString(R.string.wrong_format))
            } finally {
                try {
                    // Keep actions blocked until the list reflects the completed write.
                    acceptRules(withContext(Dispatchers.IO) { HighlightRules.store.all() })
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    toastOnUi(error.localizedMessage)
                } finally {
                    busy = false
                }
            }
        }
    }

    private fun load() {
        if (busy) return
        cancelLoad()
        loading = true
        val version = loadVersion
        loadJob = lifecycleScope.launch {
            try {
                val rules = withContext(Dispatchers.IO) { HighlightRules.store.all() }
                if (version == loadVersion) acceptRules(rules)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                if (version == loadVersion) loading = false
            }
        }
    }

    private fun cancelLoad() {
        loadVersion++
        loadJob?.cancel()
        loadJob = null
        loading = false
    }

    private fun acceptRules(rules: List<HighlightRule>) {
        allRules = rules
        loaded = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("query", query)
        super.onSaveInstanceState(outState)
    }
}
