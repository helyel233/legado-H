package io.legado.app.ui.book.source.edit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.KeyboardAssist
import io.legado.app.help.CacheManager
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.source.SourceApiField
import io.legado.app.help.source.SourceApiUsageScanner
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.book.source.debug.BookSourceDebugActivity
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.dialog.UrlOptionDialog
import io.legado.app.ui.widget.dialog.VariableDialog
import io.legado.app.ui.widget.keyboard.KeyboardAssistsConfig
import io.legado.app.utils.GSON
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.sendToClip
import io.legado.app.utils.share
import io.legado.app.utils.shareWithQr
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx

/**
 * 书源编辑。表单状态收在 [BookSourceEditState]（纯数据 + 按字段撤销栈），
 * 底部工具条直接复用 [io.legado.app.ui.widget.compose.ComposeKeyboardToolBar]。
 */
class BookSourceEditActivity :
    VMBaseActivity<ViewBinding, BookSourceEditViewModel>(),
    VariableDialog.Callback {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<BookSourceEditViewModel>()

    private var state by mutableStateOf(BookSourceEditState())
    private var baselineState: BookSourceEditState = state
    private var assists by mutableStateOf<List<KeyboardAssist>>(emptyList())
    private var autoCompleteState by mutableStateOf(false)
    private var jumpRequest by mutableStateOf<JumpFieldRequest?>(null)
    private var jumpNonce = 0L
    private var fullEditFieldId: String? = null
    private var fullEditCacheKey: String? = null

    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        viewModel.importSource(it) { source ->
            fillFrom(source)
        }
    }

    private val selectDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            if (uri.isContentScheme()) {
                sendText(uri.toString())
            } else {
                sendText(uri.path.toString())
            }
        }
    }

    private val textEditLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pendingId = fullEditFieldId
        val sourceCacheKey = fullEditCacheKey
        fullEditFieldId = null
        fullEditCacheKey = null
        val data = result.data
        val returnedCacheKey = data?.getStringExtra("cacheKey")
        try {
            if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
            val key = pendingId ?: state.focusedFieldKey
            if (key == null) {
                toastOnUi(R.string.focus_lost_on_textbox)
                return@registerForActivityResult
            }
            val editedText = if (returnedCacheKey != null) {
                CacheManager.getFromMemory(returnedCacheKey) as? String
            } else {
                data?.getStringExtra("text")
            }
            val cursor = data?.getIntExtra("cursorPosition", -1) ?: -1
            if (editedText != null) {
                val selection = if (cursor in 0..editedText.length) TextRange(cursor) else TextRange(editedText.length)
                state = state.updateField(key, TextFieldValue(editedText, selection = selection))
            } else if (cursor >= 0) {
                val current = state.fields[key] ?: TextFieldValue("")
                if (cursor in 0..current.text.length) {
                    state = state.updateField(key, current.copy(selection = TextRange(cursor)))
                }
            }
        } finally {
            sourceCacheKey?.let(CacheManager::deleteMemory)
            if (returnedCacheKey != null && returnedCacheKey != sourceCacheKey) {
                CacheManager.deleteMemory(returnedCacheKey)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        autoCompleteState = viewModel.autoComplete
        initComposeContent()
        observeAssists()
        val initialRuleTab = intent.getIntExtra("initialRuleTab", -1)
        viewModel.initData(intent) {
            fillFrom(viewModel.bookSource)
            if (initialRuleTab >= 0) {
                state = state.selectTab(
                    initialRuleTab.coerceIn(
                        BookSourceEditState.TAB_BASE,
                        BookSourceEditState.TAB_CONTENT
                    )
                )
            }
            baselineState = state
        }
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (!LocalConfig.ruleHelpVersionIsLast) {
            showHelp("ruleHelp")
        }
    }

    private fun observeAssists() {
        lifecycleScope.launch {
            appDb.keyboardAssistsDao.flowByType(0).collectLatest { assists = it }
        }
    }

    private fun fillFrom(source: BookSource?) {
        state = BookSourceEditState.fromSource(source ?: BookSource())
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val bookTypeLabels = resources.getStringArray(R.array.book_type)
                BookSourceEditScreen(
                    state = state,
                    assists = assists,
                    autoComplete = autoCompleteState,
                    loginVisible = state.text(BookSourceEditState.TAB_BASE, "loginUrl").isNotBlank(),
                    bookTypeLabel = bookTypeLabels.getOrElse(state.bookSourceType) {
                        bookTypeLabels.first()
                    },
                    fieldMaxLines = AppConfig.sourceEditMaxLine,
                    showKeyboardToolBar = state.focusedFieldKey != null,
                    jumpRequest = jumpRequest,
                    onJumpHandled = { jumpRequest = null },
                    onStateChange = { state = it },
                    onFullEdit = ::onFullEditClicked,
                    onPickBookType = ::pickBookType,
                    onMenuAction = ::onMenuAction,
                    onShowHelpMenu = ::showHelpMenu,
                    onBack = ::finish
                )
            }
        }
    }

    private fun pickBookType() {
        val labels = resources.getStringArray(R.array.book_type)
        showComposeChoiceListDialog(
            title = getString(R.string.book_type),
            labels = labels.toList(),
            selectedIndex = state.bookSourceType
        ) { index ->
            state = state.copy(bookSourceType = index)
        }
    }

    private fun currentSourceOrNull(): BookSource? = runCatching {
        state.toBookSource(viewModel.bookSource ?: BookSource()) { rule, preRule, type ->
            viewModel.ruleComplete(rule, preRule, type)
        }
    }.onFailure {
        toastOnUi(it.localizedMessage ?: "Error")
    }.getOrNull()

    private fun onFullEditClicked(fieldId: String) {
        fullEditFieldId = fieldId
        state = state.focus(fieldId)
        val value = state.fields[fieldId] ?: TextFieldValue("")
        val spec = bookSourceFieldSpecs.firstOrNull { it.id == fieldId }
        val title = spec?.literalLabel ?: spec?.labelRes?.let(::getString)
        val useCache = value.text.toByteArray(Charsets.UTF_8).size > 100_000
        val cacheKey = if (useCache) {
            "book_source_editor_${System.nanoTime()}".also {
                CacheManager.putMemory(it, value.text)
            }
        } else {
            null
        }
        fullEditCacheKey = cacheKey
        textEditLauncher.launch(
            Intent(this, CodeEditActivity::class.java).apply {
                if (cacheKey != null) {
                    putExtra("cacheKey", cacheKey)
                    putExtra("writable", true)
                } else {
                    putExtra("text", value.text)
                }
                putExtra("title", title)
                putExtra("cursorPosition", value.selection.min)
            }
        )
    }

    private fun onMenuAction(action: String) {
        when (action) {
            BookSourceEditAction.FULL_EDIT -> {
                val key = state.focusedFieldKey
                if (key != null) {
                    onFullEditClicked(key)
                } else {
                    toastOnUi(R.string.please_focus_cursor_on_textbox)
                }
            }

            BookSourceEditAction.SAVE -> {
                val edited = currentSourceOrNull() ?: return
                viewModel.save(edited) {
                    baselineState = state
                    setResult(RESULT_OK, Intent().putExtra("origin", it.bookSourceUrl))
                    finish()
                }
            }

            BookSourceEditAction.DEBUG -> {
                val edited = currentSourceOrNull() ?: return
                viewModel.save(edited) { source ->
                    baselineState = state
                    startActivity<BookSourceDebugActivity> {
                        putExtra("key", source.bookSourceUrl)
                    }
                }
            }

            BookSourceEditAction.LOGIN -> {
                val edited = currentSourceOrNull() ?: return
                viewModel.save(edited) { source ->
                    baselineState = state
                    startActivity<SourceLoginActivity> {
                        putExtra("type", "bookSource")
                        putExtra("key", source.bookSourceUrl)
                    }
                }
            }

            BookSourceEditAction.SEARCH -> {
                val edited = currentSourceOrNull() ?: return
                viewModel.save(edited) { source ->
                    baselineState = state
                    SearchActivity.start(this, source)
                }
            }

            BookSourceEditAction.SOURCE_API -> showSourceApiUsage()

            BookSourceEditAction.CLEAR_COOKIE -> {
                val url = state.text(BookSourceEditState.TAB_BASE, "bookSourceUrl")
                viewModel.clearCookie(url)
            }

            BookSourceEditAction.AUTO_COMPLETE -> {
                val next = !autoCompleteState
                viewModel.autoComplete = next
                autoCompleteState = next
            }

            BookSourceEditAction.COPY -> {
                val edited = currentSourceOrNull() ?: return
                sendToClip(GSON.toJson(edited))
            }

            BookSourceEditAction.PASTE -> viewModel.pasteSource { fillFrom(it) }

            BookSourceEditAction.SET_VARIABLE -> setSourceVariable()

            BookSourceEditAction.QR_IMPORT -> qrCodeResult.launch(null)

            BookSourceEditAction.SHARE_QR -> {
                val edited = currentSourceOrNull() ?: return
                shareWithQr(
                    GSON.toJson(edited),
                    getString(R.string.share_book_source),
                    ErrorCorrectionLevel.L
                )
            }

            BookSourceEditAction.SHARE_STR -> {
                val edited = currentSourceOrNull() ?: return
                share(GSON.toJson(edited))
            }

            BookSourceEditAction.LOG -> showDialogFragment<AppLogDialog>()

            BookSourceEditAction.HELP -> showHelp("ruleHelp")
        }
    }

    private fun showSourceApiUsage() {
        val usages = SourceApiUsageScanner.scan(sourceApiFields())
        showDialogFragment(
            SourceApiUsageDialog.create(
                usages = usages,
                onJumpToField = ::jumpToField,
                onCopyUsageList = { text ->
                    sendToClip(text)
                    toastOnUi(R.string.source_api_usage_copied)
                }
            )
        )
    }

    private fun sourceApiFields(): List<SourceApiField> {
        val tabNames = listOf(
            getString(R.string.source_tab_base),
            getString(R.string.source_tab_search),
            getString(R.string.source_tab_find),
            getString(R.string.source_tab_info),
            getString(R.string.source_tab_toc),
            getString(R.string.source_tab_content)
        )
        return bookSourceFieldSpecs.map { spec ->
            SourceApiField(
                tabIndex = spec.tab,
                tabName = tabNames[spec.tab],
                key = spec.rawKey,
                value = state.text(spec.id).takeIf { it.isNotBlank() }
            )
        }
    }

    private fun jumpToField(tabIndex: Int, fieldKey: String) {
        if (tabIndex !in 0..5) return
        val targetId = BookSourceEditState.fieldId(tabIndex, fieldKey)
        if (bookSourceFieldSpecs.none { it.id == targetId }) return
        state = state.selectTab(tabIndex).focus(targetId)
        jumpRequest = JumpFieldRequest(++jumpNonce, tabIndex, targetId)
    }

    private fun setSourceVariable() {
        val edited = currentSourceOrNull() ?: return
        viewModel.save(edited) { source ->
            lifecycleScope.launch {
                val comment =
                    source.getDisplayVariableComment(appCtx.getString(R.string.ui_main_source_variables_can_be_read))
                val variable = withContext(IO) { source.getVariable() }
                showDialogFragment(
                    VariableDialog(
                        getString(R.string.set_source_variable),
                        source.getKey(),
                        variable,
                        comment
                    )
                )
            }
        }
    }

    override fun setVariable(key: String, variable: String?) {
        viewModel.bookSource?.setVariable(variable)
    }

    private fun showHelpMenu() {
        val items = mutableListOf(
            getString(R.string.assists_key_config) to "keyConfig",
            appCtx.getString(R.string.ui_main_insert_url_parameter) to "urlOption",
            appCtx.getString(R.string.ui_book_book_source_guide) to "ruleHelp",
            appCtx.getString(R.string.ui_main_js_guide) to "jsHelp",
            appCtx.getString(R.string.ui_main_regex_guide) to "regexHelp",
        )
        when (state.focusedFieldKey) {
            BookSourceEditState.fieldId(BookSourceEditState.TAB_BASE, "bookSourceGroup") -> {
                items += appCtx.getString(R.string.ui_book_insert_group) to "addGroup"
            }

            null -> Unit

            else -> {
                items += appCtx.getString(R.string.select_file) to "selectFile"
            }
        }
        showComposeChoiceListDialog(
            title = getString(R.string.help),
            labels = items.map { it.first }
        ) { index ->
            items.getOrNull(index)?.second?.let(::onHelpActionSelect)
        }
    }

    private fun onHelpActionSelect(action: String) {
        when (action) {
            "keyConfig" -> showDialogFragment(KeyboardAssistsConfig())
            "addGroup" -> alertGroups()
            "urlOption" -> UrlOptionDialog.show(this) { sendText(it) }
            "ruleHelp" -> showHelp("ruleHelp")
            "jsHelp" -> showHelp("jsHelp")
            "regexHelp" -> showHelp("regexHelp")
            "selectFile" -> selectDoc.launch {
                mode = HandleFileContract.FILE
            }
        }
    }

    private fun alertGroups() {
        lifecycleScope.launch {
            val groups = withContext(IO) {
                appDb.bookSourceDao.allGroups()
            }
            showComposeChoiceListDialog(
                title = getString(R.string.ui_book_insert_group),
                labels = groups
            ) { index ->
                groups.getOrNull(index)?.let(::sendText)
            }
        }
    }

    private fun sendText(text: String) {
        val key = state.focusedFieldKey ?: return
        if (text.isEmpty()) return
        state = state.insertTextAtFocus(key, text)
    }

    override fun finish() {
        val dirty = runCatching {
            val base = viewModel.bookSource ?: BookSource()
            val edited = state.toBookSource(base) { rule, preRule, type ->
                viewModel.ruleComplete(rule, preRule, type)
            }
            val baseline = baselineState.toBookSource(base) { rule, preRule, type ->
                viewModel.ruleComplete(rule, preRule, type)
            }
            !edited.equal(baseline) ||
                edited.eventListener != baseline.eventListener ||
                edited.customButton != baseline.customButton ||
                edited.ruleReview?.snapshotProtocol.orEmpty() != baseline.ruleReview?.snapshotProtocol.orEmpty()
        }.getOrDefault(true)
        if (dirty) {
            showComposeConfirmDialog(
                title = getString(R.string.exit),
                message = getString(R.string.exit_no_save),
                positiveText = getString(R.string.yes),
                negativeText = getString(R.string.no),
                onPositive = {},
                onNegative = {
                    super.finish()
                }
            )
        } else {
            super.finish()
        }
    }
}
