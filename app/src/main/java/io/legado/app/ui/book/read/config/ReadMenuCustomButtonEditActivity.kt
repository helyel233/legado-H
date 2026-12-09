package io.legado.app.ui.book.read.config

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReadMenuCustomButton
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppRuleSwitchRow
import io.legado.app.ui.widget.compose.AppRuleTextField
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getClipText
import io.legado.app.utils.postEvent
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReadMenuCustomButtonEditActivity : BaseActivity<ViewBinding>() {

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }

    private enum class EditField {
        NAME, LOGIN_URL, LOGIN_UI, TIMEOUT, SCRIPT, JS_LIB
    }

    private var button = ReadMenuCustomButton()
    private var loading by mutableStateOf(true)
    private var saving by mutableStateOf(false)
    private var nameState by mutableStateOf(TextFieldValue())
    private var loginUrlState by mutableStateOf(TextFieldValue())
    private var loginUiState by mutableStateOf(TextFieldValue())
    private var enabledCookieJar by mutableStateOf(false)
    private var timeoutState by mutableStateOf(TextFieldValue("3000"))
    private var scriptState by mutableStateOf(TextFieldValue())
    private var jsLibState by mutableStateOf(TextFieldValue())
    private var focusedField: EditField? = null

    private val textEditLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val field = focusedField ?: return@registerForActivityResult
            val current = getFieldValue(field)
            val newText = result.data?.getStringExtra("text") ?: current.text
            val cursor = result.data?.getIntExtra("cursorPosition", -1)
                ?.takeIf { it in 0..newText.length }
                ?: newText.length
            setFieldValue(field, TextFieldValue(text = newText, selection = TextRange(cursor)))
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            LegadoComposeTheme {
                val style = rememberAppDialogStyle()
                AppManagementScaffold(
                    title = getString(R.string.read_menu_custom_button_edit),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.edit_content),
                            iconRes = R.drawable.ic_code,
                            onClick = { runWhenReady(::onFullEditClicked) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.action_save),
                            iconRes = R.drawable.ic_save,
                            onClick = { runWhenReady(::save) }
                        ),
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.copy_rule),
                                        enabled = !loading,
                                        onClick = { runWhenReady { sendToClip(GSON.toJson(getButton())) } }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.paste_rule),
                                        enabled = !loading,
                                        onClick = { runWhenReady(::pasteButton) }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.help),
                                        onClick = { showHelp("readMenuCustomButtonHelp") }
                                    )
                                )
                            }
                        )
                    ),
                    onBack = ::finish
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppRuleTextField(
                            value = nameState,
                            onValueChange = { if (!loading) nameState = it },
                            label = getString(R.string.name),
                            singleLine = true,
                            style = style,
                            onFocused = { focusedField = EditField.NAME }
                        )
                        AppRuleTextField(
                            value = loginUrlState,
                            onValueChange = { if (!loading) loginUrlState = it },
                            label = getString(R.string.login_url),
                            maxLines = 6,
                            style = style,
                            onFocused = { focusedField = EditField.LOGIN_URL },
                            onOpenEditor = { runWhenReady { openCodeEditor(EditField.LOGIN_URL) } }
                        )
                        AppRuleTextField(
                            value = loginUiState,
                            onValueChange = { if (!loading) loginUiState = it },
                            label = getString(R.string.login_ui),
                            maxLines = 8,
                            style = style,
                            onFocused = { focusedField = EditField.LOGIN_UI },
                            onOpenEditor = { runWhenReady { openCodeEditor(EditField.LOGIN_UI) } }
                        )
                        AppRuleSwitchRow(
                            text = getString(R.string.auto_save_cookie),
                            checked = enabledCookieJar,
                            onCheckedChange = { if (!loading) enabledCookieJar = it },
                            style = style
                        )
                        AppRuleTextField(
                            value = timeoutState,
                            onValueChange = { if (!loading) timeoutState = it },
                            label = getString(R.string.timeout_millisecond),
                            singleLine = true,
                            keyboardType = KeyboardType.Number,
                            style = style,
                            onFocused = { focusedField = EditField.TIMEOUT }
                        )
                        AppRuleTextField(
                            value = scriptState,
                            onValueChange = { if (!loading) scriptState = it },
                            label = getString(R.string.read_menu_button_script),
                            minLines = 4,
                            maxLines = 14,
                            style = style,
                            onFocused = { focusedField = EditField.SCRIPT },
                            onOpenEditor = { runWhenReady { openCodeEditor(EditField.SCRIPT) } }
                        )
                        AppRuleTextField(
                            value = jsLibState,
                            onValueChange = { if (!loading) jsLibState = it },
                            label = "jsLib",
                            minLines = 3,
                            maxLines = 12,
                            style = style,
                            onFocused = { focusedField = EditField.JS_LIB },
                            onOpenEditor = { runWhenReady { openCodeEditor(EditField.JS_LIB) } }
                        )
                    }
                }
            }
        }

        val id = intent.getLongExtra("id", 0L)
        lifecycleScope.launch {
            button = withContext(Dispatchers.IO) {
                appDb.readMenuCustomButtonDao.get(id)
            } ?: ReadMenuCustomButton()
            bindButton()
        }
    }

    private fun runWhenReady(action: () -> Unit) {
        if (loading) {
            toastOnUi(R.string.data_loading)
            return
        }
        action()
    }

    private fun bindButton() {
        nameState = TextFieldValue(button.name)
        loginUrlState = TextFieldValue(button.loginUrl)
        loginUiState = TextFieldValue(button.loginUi)
        enabledCookieJar = button.enabledCookieJar
        timeoutState = TextFieldValue(button.validTimeout().toString())
        scriptState = TextFieldValue(button.script)
        jsLibState = TextFieldValue(button.jsLib)
        loading = false
    }

    private fun onFullEditClicked() {
        val field = focusedField
        if (field == null) {
            toastOnUi(R.string.please_focus_cursor_on_textbox)
            return
        }
        openCodeEditor(field)
    }

    private fun openCodeEditor(field: EditField) {
        focusedField = field
        val value = getFieldValue(field)
        textEditLauncher.launch(Intent(this, CodeEditActivity::class.java).apply {
            putExtra("text", value.text)
            putExtra("title", titleFor(field))
            putExtra("cursorPosition", value.selection.start)
        })
    }

    private fun getFieldValue(field: EditField): TextFieldValue = when (field) {
        EditField.NAME -> nameState
        EditField.LOGIN_URL -> loginUrlState
        EditField.LOGIN_UI -> loginUiState
        EditField.TIMEOUT -> timeoutState
        EditField.SCRIPT -> scriptState
        EditField.JS_LIB -> jsLibState
    }

    private fun setFieldValue(field: EditField, value: TextFieldValue) {
        when (field) {
            EditField.NAME -> nameState = value
            EditField.LOGIN_URL -> loginUrlState = value
            EditField.LOGIN_UI -> loginUiState = value
            EditField.TIMEOUT -> timeoutState = value
            EditField.SCRIPT -> scriptState = value
            EditField.JS_LIB -> jsLibState = value
        }
    }

    private fun titleFor(field: EditField): String = when (field) {
        EditField.NAME -> getString(R.string.name)
        EditField.LOGIN_URL -> getString(R.string.login_url)
        EditField.LOGIN_UI -> getString(R.string.login_ui)
        EditField.TIMEOUT -> getString(R.string.timeout_millisecond)
        EditField.SCRIPT -> getString(R.string.read_menu_button_script)
        EditField.JS_LIB -> "jsLib"
    }

    private fun pasteButton() {
        val raw = getClipText()
        val imported = GSON.fromJsonObject<ReadMenuCustomButton>(raw).getOrNull()
        if (imported == null) {
            toastOnUi(R.string.wrong_format)
            return
        }
        button = imported.copy(id = button.id, order = button.order, updateTime = System.currentTimeMillis())
        bindButton()
    }

    private fun getButton(): ReadMenuCustomButton = button.copy(
        name = nameState.text.trim(),
        loginUrl = loginUrlState.text,
        loginUi = loginUiState.text,
        enabledCookieJar = enabledCookieJar,
        timeoutMillisecond = timeoutState.text.toLongOrNull() ?: 3000L,
        script = scriptState.text,
        jsLib = jsLibState.text,
        updateTime = System.currentTimeMillis()
    )

    private fun save() {
        if (saving) return
        val edited = getButton()
        if (edited.name.isBlank() || edited.script.isBlank()) {
            toastOnUi(R.string.read_menu_custom_button_save_invalid)
            return
        }
        saving = true
        lifecycleScope.launch {
            try {
                val id = withContext(Dispatchers.IO) {
                    if (edited.id == 0L) {
                        val order = (appDb.readMenuCustomButtonDao.maxOrder() ?: 0) + 1
                        appDb.readMenuCustomButtonDao.insert(edited.copy(order = order))
                    } else {
                        appDb.readMenuCustomButtonDao.update(edited)
                        edited.id
                    }
                }
                postEvent(EventBus.READ_MENU_BUTTON_CHANGED, true)
                setResult(Activity.RESULT_OK, Intent().putExtra("id", id))
                finish()
            } finally {
                saving = false
            }
        }
    }
}
