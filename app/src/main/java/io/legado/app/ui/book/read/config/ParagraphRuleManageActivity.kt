package io.legado.app.ui.book.read.config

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
import com.google.gson.reflect.TypeToken
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookParagraphRule
import io.legado.app.data.entities.ParagraphRule
import io.legado.app.data.entities.ParagraphRuleVar
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.importHttpClient as okHttpClient
import io.legado.app.model.ReadBook
import io.legado.app.ui.association.ParagraphRuleImportPolicy
import io.legado.app.ui.association.ParagraphRulePackageParser
import io.legado.app.ui.association.readLimitedImportText
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.login.SourceLoginActivity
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
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.readBytes
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

class ParagraphRuleManageActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private var bookUrl: String? = null
    private var rules by mutableStateOf<List<ParagraphRule>>(emptyList())
    private var enabledIds by mutableStateOf<Set<Long>>(emptySet())
    private var refreshOnResume = false
    private var loadJob: Job? = null

    private val importDoc = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            // Activity 结果回调在主线程：读文件与解析放 IO，写库后回主线程刷新
            lifecycleScope.launch(Dispatchers.IO) {
                val imported = kotlin.runCatching {
                    val bytes = uri.readBytes(
                        this@ParagraphRuleManageActivity,
                        ParagraphRuleImportPolicy.MAX_PACKAGE_BYTES
                    )
                    parseImportedRules(bytes.toString(Charsets.UTF_8))
                }.getOrElse { error ->
                    toastOnUi(error.localizedMessage ?: getString(R.string.wrong_format))
                    return@launch
                }
                if (imported.isEmpty()) {
                    toastOnUi(R.string.wrong_format)
                    return@launch
                }
                insertImportedRules(imported)
                withContext(Dispatchers.Main) {
                    load()
                    toastOnUi(R.string.success)
                }
            }
        }
    }

    private val exportRuleResult = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            val url = uri.toString()
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                showComposeConfirmDialog(
                    title = getString(R.string.upload_url),
                    message = url,
                    positiveText = getString(R.string.copy_text),
                    negativeText = getString(R.string.cancel),
                    onPositive = {
                        sendToClip(url)
                        toastOnUi(R.string.copy_complete)
                    }
                )
            } else {
                toastOnUi(R.string.export_success)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        bookUrl = intent.getStringExtra("bookUrl") ?: ReadBook.book?.bookUrl

        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val currentRules = rules
                val lazyListState = rememberLazyListState()
                var orderedRules by remember {
                    mutableStateOf(currentRules, referentialEqualityPolicy())
                }
                val rulesSignature = currentRules.joinToString("\u001F") { "${it.id}:${it.order}:${it.updateTime}" }
                LaunchedEffect(rulesSignature) {
                    orderedRules = currentRules
                }
                val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
                    orderedRules = orderedRules.toMutableList().apply {
                        add(to.index, removeAt(from.index))
                    }
                }

                AppManagementScaffold(
                    title = getString(R.string.paragraph_rule_manage),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.import_str),
                                        onClick = ::showImportActions
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.help),
                                        onClick = { showHelp("paragraphRuleHelp") }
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
                        val summaryText = when {
                            bookUrl == null -> getString(R.string.paragraph_rule_no_book_hint)
                            currentRules.isEmpty() -> getString(R.string.paragraph_rule_empty)
                            else -> getString(R.string.paragraph_rule_manage_summary)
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
                                text = getString(R.string.paragraph_rule_empty),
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
                                    contentType = { "paragraphRule" }
                                ) { rule ->
                                    val enabled = enabledIds.contains(rule.id)
                                    ReorderableItem(reorderState, key = rule.id) {
                                        AppManagementCard(
                                            palette = palette,
                                            onClick = { showActions(rule) }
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
                                                        .draggableHandle(onDragStopped = { persistReorder(orderedRules) })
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
                                                    Text(
                                                        text = getString(
                                                            if (enabled) R.string.paragraph_rule_enabled_for_book
                                                            else R.string.paragraph_rule_disabled_for_book
                                                        ),
                                                        color = palette.settings.secondaryText,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontFamily = palette.settings.bodyFontFamily,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(top = AppLayoutTokens.TextMetaSpacing)
                                                    )
                                                }
                                                LegadoMiuixSwitch(
                                                    checked = enabled,
                                                    onCheckedChange = { toggle(rule, it) },
                                                    palette = palette.miuix
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                AppPackageManageActionButton(
                                                    text = getString(R.string.login),
                                                    palette = palette.miuix,
                                                    onClick = { login(rule) }
                                                )
                                                AppPackageManageActionButton(
                                                    text = getString(R.string.more),
                                                    palette = palette.miuix,
                                                    onClick = { showActions(rule) }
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
                            onClick = ::showAddActions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (refreshOnResume) {
            refreshOnResume = false
            refreshReadBookIfNeeded()
        }
        load()
    }

    private fun showAddActions() {
        showComposeChoiceListDialog(
            title = getString(R.string.paragraph_rule_manage),
            labels = listOf(getString(R.string.add), getString(R.string.import_str), getString(R.string.import_on_line))
        ) { index ->
            when (index) {
                0 -> openEditRule()
                1 -> launchImportFile()
                2 -> showImportUrlDialog()
            }
        }
    }

    private fun showImportActions() {
        showComposeChoiceListDialog(
            title = getString(R.string.import_str),
            labels = listOf(getString(R.string.import_str), getString(R.string.import_on_line))
        ) { index ->
            when (index) {
                0 -> launchImportFile()
                1 -> showImportUrlDialog()
            }
        }
    }

    private fun launchImportFile() {
        importDoc.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.import_str)
            allowExtensions = arrayOf("json")
        }
    }

    private fun showImportUrlDialog() {
        showComposeTextInputDialog(
            title = getString(R.string.import_on_line),
            hint = "https://...",
            onPositive = { value ->
                val url = value.trim()
                if (url.isNotEmpty()) importRulesFromUrl(url)
            }
        )
    }

    private fun importRulesFromUrl(url: String) {
        lifecycleScope.launch {
            kotlin.runCatching {
                val text = withContext(Dispatchers.IO) {
                    okHttpClient.newCallResponseBody { url(url) }.use {
                        it.readLimitedImportText(ParagraphRuleImportPolicy.MAX_PACKAGE_BYTES)
                    }
                }
                parseImportedRules(text)
            }.onSuccess { imported ->
                if (imported.isEmpty()) {
                    toastOnUi(R.string.wrong_format)
                } else {
                    withContext(Dispatchers.IO) { insertImportedRules(imported) }
                    load()
                    toastOnUi(R.string.success)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val enabled = bookUrl?.let { appDb.paragraphRuleDao.enabledRuleIdsForBook(it).toSet() } ?: emptySet()
                val loadedRules = appDb.paragraphRuleDao.all()
                enabled to loadedRules
            }
            enabledIds = result.first
            rules = result.second
        }
    }

    private fun toggle(rule: ParagraphRule, enable: Boolean) {
        val url = bookUrl
        if (url == null) {
            toastOnUi(R.string.paragraph_rule_no_book_hint)
            return
        }
        val orderIndex = rules.indexOfFirst { it.id == rule.id }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                if (enable) {
                    appDb.paragraphRuleDao.insertBookRule(
                        BookParagraphRule(url, rule.id, true, orderIndex)
                    )
                } else {
                    appDb.paragraphRuleDao.deleteBookRule(url, rule.id)
                }
            }
            refreshReadBookIfNeeded()
            load()
        }
    }

    private fun login(rule: ParagraphRule) {
        refreshOnResume = true
        startActivity<SourceLoginActivity> {
            putExtra("bookType", -1)
            putExtra("type", "paragraphRule")
            putExtra("key", rule.id.toString())
            bookUrl?.let { putExtra("bookUrl", it) }
            putExtra("chapterIndex", ReadBook.durChapterIndex)
        }
    }

    private fun openEditRule(ruleId: Long? = null) {
        refreshOnResume = true
        startActivity<ParagraphRuleEditActivity> {
            ruleId?.let { putExtra("id", it) }
        }
    }

    private fun showActions(rule: ParagraphRule) {
        val editable = ParagraphRuleImportPolicy.isEditable(rule)
        val actions = buildList {
            if (editable) add(Action.EDIT)
            add(Action.EXPORT)
            if (editable) {
                add(Action.COPY)
                add(Action.VARS)
            }
            add(Action.DELETE)
        }
        val title = if (editable) rule.displayName() else "${rule.displayName()} · ${getString(R.string.read_only)}"
        showComposeChoiceListDialog(title, actions.map { getString(it.titleRes) }) { index ->
            when (actions.getOrNull(index)) {
                Action.EDIT -> openEditRule(rule.id)
                Action.EXPORT -> exportRule(rule)
                Action.COPY -> sendToClip(serializeRule(rule))
                Action.VARS -> editVars(rule)
                Action.DELETE -> deleteRule(rule)
                null -> Unit
            }
        }
    }

    private fun editVars(rule: ParagraphRule) {
        lifecycleScope.launch {
            val raw = withContext(Dispatchers.IO) {
                GSON.toJson(appDb.paragraphRuleDao.vars(rule.id).associate { it.name to it.value })
            }
            showComposeTextInputDialog(
                title = getString(R.string.paragraph_rule_vars),
                hint = getString(R.string.paragraph_rule_vars_json),
                initialValue = raw,
                onPositive = { text -> saveVars(rule.id, text) }
            )
        }
    }

    private fun saveVars(ruleId: Long, raw: String) {
        lifecycleScope.launch {
            kotlin.runCatching {
                val type = object : TypeToken<Map<String, String>>() {}.type
                val values: Map<String, String> = if (raw.isBlank()) emptyMap() else GSON.fromJson(raw, type)
                withContext(Dispatchers.IO) {
                    appDb.paragraphRuleDao.deleteVars(ruleId)
                    values.forEach { (key, value) ->
                        appDb.paragraphRuleDao.putVar(ParagraphRuleVar(ruleId, key, value))
                    }
                }
            }.onSuccess {
                toastOnUi(R.string.success)
                refreshReadBookIfNeeded()
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun parseImportedRules(raw: String): List<ParagraphRule> {
        return ParagraphRulePackageParser.parse(raw).entries.map { it.rule }
    }

    private fun insertImportedRules(imported: List<ParagraphRule>) {
        var order = (appDb.paragraphRuleDao.maxOrder() ?: 0) + 1
        imported.forEach { item ->
            val rule = item.copy(id = 0L, order = order++, updateTime = System.currentTimeMillis())
            appDb.paragraphRuleDao.insert(rule)
        }
    }

    private fun exportRule(rule: ParagraphRule) {
        exportRuleResult.launch {
            mode = HandleFileContract.EXPORT
            fileData = HandleFileContract.FileData(
                "paragraphRule-${rule.displayName()}.json",
                serializeRule(rule).toByteArray(),
                "application/json"
            )
        }
    }

    private fun serializeRule(rule: ParagraphRule): String = GSON.toJson(rule)

    private fun deleteRule(rule: ParagraphRule) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + rule.displayName(),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { appDb.paragraphRuleDao.deleteWithRelations(rule) }
                    refreshReadBookIfNeeded()
                    load()
                }
            }
        )
    }

    private fun persistReorder(reordered: List<ParagraphRule>) {
        if (reordered.map { it.id } == rules.map { it.id }) return
        rules = reordered
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                reordered.forEachIndexed { index, rule ->
                    if (rule.order != index) {
                        appDb.paragraphRuleDao.update(rule.copy(order = index, updateTime = System.currentTimeMillis()))
                    }
                    bookUrl?.let { url ->
                        if (enabledIds.contains(rule.id)) {
                            appDb.paragraphRuleDao.insertBookRule(BookParagraphRule(url, rule.id, true, index))
                        }
                    }
                }
            }
            refreshReadBookIfNeeded()
            load()
        }
    }

    private fun refreshReadBookIfNeeded() {
        if (bookUrl != ReadBook.book?.bookUrl) return
        ReadBook.invalidateParagraphRuleLayout()
        ReadBook.callBack?.upContent(resetPageOffset = false)
        ReadBook.loadContent(resetPageOffset = false)
    }

    private enum class Action(val titleRes: Int) {
        EDIT(R.string.edit),
        EXPORT(R.string.export_str),
        COPY(R.string.copy_rule),
        VARS(R.string.paragraph_rule_vars),
        DELETE(R.string.delete)
    }
}
