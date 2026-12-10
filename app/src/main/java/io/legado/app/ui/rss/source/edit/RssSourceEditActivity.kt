package io.legado.app.ui.rss.source.edit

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
import com.google.gson.Gson
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.KeyboardAssist
import io.legado.app.data.entities.RssSource
import io.legado.app.help.config.LocalConfig
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.association.ImportRssSourceDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.rss.source.debug.RssSourceDebugActivity
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.dialog.VariableDialog
import io.legado.app.ui.widget.dialog.UrlOptionDialog
import io.legado.app.ui.widget.keyboard.KeyboardAssistsConfig
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.utils.GSON
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.sendToClip
import io.legado.app.utils.share
import io.legado.app.utils.shareWithQr
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * 订阅源编辑。表单状态收在 [RssSourceEditState]（纯数据 + 按字段撤销栈），
 * 与原 XML 版的两个「视图即状态」隐患（EditEntity 列表 + EditText 焦点回写）解耦。
 */
class RssSourceEditActivity :
    VMBaseActivity<ViewBinding, RssSourceEditViewModel>(),
    VariableDialog.Callback {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<RssSourceEditViewModel>()

    private var state by mutableStateOf(RssSourceEditState())
    private var assists by mutableStateOf<List<KeyboardAssist>>(emptyList())
    private var autoCompleteState by mutableStateOf(false)
    private var fullEditFieldKey: String? = null

    private val selectDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            if (uri.isContentScheme()) sendText(uri.toString()) else sendText(uri.path.toString())
        }
    }
    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it?.let { json ->
            viewModel.importSource(json) { source -> fillFrom(source) }
        }
    }
    private val textEditLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pendingKey = fullEditFieldKey
        fullEditFieldKey = null
        if (result.resultCode != android.app.Activity.RESULT_OK) return@registerForActivityResult
        val key = pendingKey ?: state.focusedFieldKey
        if (key == null) {
            toastOnUi(R.string.focus_lost_on_textbox)
            return@registerForActivityResult
        }
        val text = result.data?.getStringExtra("text") ?: return@registerForActivityResult
        val cursor = result.data?.getIntExtra("cursorPosition", -1) ?: -1
        val selection = if (cursor in 0..text.length) TextRange(cursor) else TextRange(text.length)
        state = state.updateField(key, TextFieldValue(text, selection = selection))
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        autoCompleteState = viewModel.autoComplete
        initComposeContent()
        observeAssists()
        viewModel.initData(intent) { fillFrom(viewModel.rssSource) }
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (!LocalConfig.ruleHelpVersionIsLast) {
            showHelp("rssRuleHelp")
        }
    }

    private fun observeAssists() {
        lifecycleScope.launch {
            appDb.keyboardAssistsDao.flowByType(0).collectLatest { assists = it }
        }
    }

    private fun fillFrom(source: RssSource?) {
        state = RssSourceEditState.fromSource(
            source = source ?: RssSource(),
            typeCount = resources.getStringArray(R.array.rss_type).size,
            articleStyleCount = resources.getStringArray(R.array.layout_type).size,
        )
    }

    private fun initComposeContent() {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            LegadoComposeTheme {
                val typeLabels = resources.getStringArray(R.array.rss_type)
                val styleLabels = resources.getStringArray(R.array.layout_type)
                RssSourceEditScreen(
                    state = state,
                    assists = assists,
                    autoComplete = autoCompleteState,
                    loginVisible = !viewModel.rssSource?.loginUrl.isNullOrBlank(),
                    typeLabel = typeLabels.getOrElse(state.type) { typeLabels.first() },
                    articleStyleLabel = styleLabels.getOrElse(state.articleStyle) {
                        styleLabels.first()
                    },
                    showKeyboardToolBar = state.focusedFieldKey != null,
                    onStateChange = { state = it },
                    onFullEdit = ::onFullEditClicked,
                    onPickType = ::pickType,
                    onPickArticleStyle = ::pickArticleStyle,
                    onMenuAction = ::onMenuAction,
                    onShowHelpMenu = ::showHelpMenu,
                    onBack = ::finish
                )
            }
        }
    }

    private fun pickType() {
        val labels = resources.getStringArray(R.array.rss_type)
        showComposeChoiceListDialog(
            title = getString(R.string.book_type),
            labels = labels.toList(),
            selectedIndex = state.type
        ) { index ->
            state = state.copy(type = index)
        }
    }

    private fun pickArticleStyle() {
        val labels = resources.getStringArray(R.array.layout_type)
        showComposeChoiceListDialog(
            title = getString(R.string.layout_type),
            labels = labels.toList(),
            selectedIndex = state.articleStyle
        ) { index ->
            state = state.copy(articleStyle = index)
        }
    }

    private fun currentSource(): RssSource = state.toRssSource(
        viewModel.rssSource ?: RssSource()
    ) { rule, preRule, type -> viewModel.ruleComplete(rule, preRule, type) }

    private fun onFullEditClicked(key: String) {
        fullEditFieldKey = key
        state = state.focus(key)
        val value = state.fields[key] ?: TextFieldValue("")
        textEditLauncher.launch(
            Intent(this, CodeEditActivity::class.java).apply {
                putExtra("text", value.text)
                putExtra("title", key)
                putExtra("cursorPosition", value.selection.min)
            }
        )
    }

    private fun onMenuAction(action: String) {
        when (action) {
            RssEditAction.SAVE -> viewModel.save(currentSource()) {
                // 保存后页面立刻关闭，没有提示的话用户不确定到底存没存上
                toastOnUi(R.string.save_success)
                setResult(android.app.Activity.RESULT_OK)
                finish()
            }

            RssEditAction.DEBUG -> viewModel.save(currentSource()) { source ->
                startActivity<RssSourceDebugActivity> { putExtra("key", source.sourceUrl) }
            }

            RssEditAction.LOGIN -> viewModel.save(currentSource()) { source ->
                startActivity<SourceLoginActivity> {
                    putExtra("type", "rssSource")
                    putExtra("key", source.sourceUrl)
                }
            }

            RssEditAction.SET_VARIABLE -> setSourceVariable()
            RssEditAction.CLEAR_COOKIE -> viewModel.clearCookie(currentSource().sourceUrl)
            RssEditAction.AUTO_COMPLETE -> {
                val next = !autoCompleteState
                viewModel.autoComplete = next
                autoCompleteState = next
            }

            RssEditAction.COPY -> sendToClip(GSON.toJson(currentSource()))
            RssEditAction.QR_IMPORT -> qrCodeResult.launch(null)
            RssEditAction.PASTE -> viewModel.pasteSource { fillFrom(it) }
            RssEditAction.SHARE_STR -> share(GSON.toJson(currentSource()))
            RssEditAction.SHARE_QR -> shareWithQr(
                GSON.toJson(currentSource()),
                getString(R.string.share_rss_source),
                ErrorCorrectionLevel.L
            )

            RssEditAction.LOG -> showDialogFragment<AppLogDialog>()
            RssEditAction.HELP -> showHelp("rssRuleHelp")
            RssEditAction.FULL_EDIT -> {
                val key = state.focusedFieldKey
                if (key != null) onFullEditClicked(key) else toastOnUi(R.string.please_focus_cursor_on_textbox)
            }
        }
    }

    private fun setSourceVariable() {
        viewModel.save(currentSource()) { source ->
            lifecycleScope.launch {
                val comment = source.getDisplayVariableComment(
                    getString(R.string.ui_main_source_variables_can_be_read)
                )
                val variable = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    source.getVariable()
                }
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
        viewModel.rssSource?.setVariable(variable)
    }

    private fun showHelpMenu() {
        val items = listOf(
            getString(R.string.assists_key_config) to "keyConfig",
            getString(R.string.ui_main_insert_url_parameter) to "urlOption",
            getString(R.string.ui_main_subscription_source_guide) to "ruleHelp",
            getString(R.string.ui_main_js_guide) to "jsHelp",
            getString(R.string.ui_main_regex_guide) to "regexHelp",
            getString(R.string.select_file) to "selectFile",
        )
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
            "urlOption" -> UrlOptionDialog.show(this) { sendText(it) }
            "ruleHelp" -> showHelp("rssRuleHelp")
            "jsHelp" -> showHelp("jsHelp")
            "regexHelp" -> showHelp("regexHelp")
            "selectFile" -> selectDoc.launch { mode = HandleFileContract.FILE }
        }
    }

    /** 往当前聚焦字段插入文本；没有聚焦字段时静默丢弃（原版靠 EditText 焦点判断）。 */
    private fun sendText(text: String) {
        val key = state.focusedFieldKey ?: return
        if (text.isEmpty()) return
        state = state.insertTextAtFocus(key, text)
    }

    override fun finish() {
        val edited = currentSource()
        if (!edited.equal(viewModel.rssSource ?: RssSource())) {
            showComposeConfirmDialog(
                title = getString(R.string.exit),
                message = getString(R.string.exit_no_save),
                positiveText = getString(R.string.yes),
                negativeText = getString(R.string.no),
                onPositive = {},
                onNegative = { super.finish() }
            )
        } else {
            super.finish()
        }
    }
}
