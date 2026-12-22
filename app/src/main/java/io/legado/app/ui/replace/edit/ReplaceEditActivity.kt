package io.legado.app.ui.replace.edit

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.help.replace.ReplacePreviewResult
import io.legado.app.help.replace.ReplaceRuleBenchmark
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.debug.RegexTestActivity
import io.legado.app.ui.widget.compose.AppBadgeTone
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.AppRuleSwitchRow
import io.legado.app.ui.widget.compose.AppRuleTextField
import io.legado.app.ui.widget.compose.AppStatusBadge
import io.legado.app.ui.widget.compose.AppTextField
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.GSON
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * 编辑替换规则
 */
class ReplaceEditActivity :
    VMBaseActivity<ViewBinding, ReplaceEditViewModel>() {

    companion object {

        fun startIntent(
            context: Context,
            id: Long = -1,
            pattern: String? = null,
            isRegex: Boolean = false,
            scope: String? = null
        ): Intent {
            val intent = Intent(context, ReplaceEditActivity::class.java)
            intent.putExtra("id", id)
            intent.putExtra("pattern", pattern)
            intent.putExtra("isRegex", isRegex)
            intent.putExtra("scope", scope)
            return intent
        }

    }

    private enum class ReplaceField {
        NAME, GROUP, PATTERN, REPLACEMENT, SCOPE, EXCLUDE_SCOPE, TIMEOUT
    }

    private lateinit var composeView: ComposeView
    override val binding: ViewBinding by lazy {
        composeView = ComposeView(this)
        object : ViewBinding {
            override fun getRoot(): View = composeView
        }
    }
    override val viewModel by viewModels<ReplaceEditViewModel>()

    private var nameState by mutableStateOf(TextFieldValue())
    private var groupState by mutableStateOf(TextFieldValue())
    private var patternState by mutableStateOf(TextFieldValue())
    private var isRegex by mutableStateOf(false)
    private var replacementState by mutableStateOf(TextFieldValue())
    private var scopeTitle by mutableStateOf(false)
    private var scopeContent by mutableStateOf(true)
    private var scopeState by mutableStateOf(TextFieldValue())
    private var excludeScopeState by mutableStateOf(TextFieldValue())
    private var timeoutState by mutableStateOf(TextFieldValue("3000"))
    private var sandboxSample by mutableStateOf("")
    private var previewResult by mutableStateOf<ReplacePreviewResult?>(null)
    private var focusedField: ReplaceField? = null

    private val textEditLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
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
                    title = getString(R.string.replace_rule_edit),
                    selectedCount = 0,
                    totalCount = 0,
                    topActions = listOf(
                        AppManagementAction(
                            text = getString(R.string.edit_content),
                            iconRes = R.drawable.ic_code,
                            onClick = ::onFullEditClicked
                        ),
                        AppManagementAction(
                            text = getString(R.string.action_save),
                            iconRes = R.drawable.ic_save,
                            onClick = {
                                viewModel.save(getReplaceRule()) {
                                    setResult(RESULT_OK)
                                    finish()
                                }
                            }
                        ),
                        AppManagementAction(
                            text = getString(R.string.more_menu),
                            iconRes = R.drawable.ic_more_vert,
                            menuActions = {
                                listOf(
                                    AppManagementMenuAction(
                                        text = getString(R.string.copy_rule),
                                        onClick = { sendToClip(GSON.toJson(getReplaceRule())) }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.paste_rule),
                                        onClick = {
                                            viewModel.pasteRule { upReplaceView(it) }
                                        }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.regex_test),
                                        onClick = {
                                            startActivity(
                                                RegexTestActivity.startIntent(
                                                    this@ReplaceEditActivity,
                                                    pattern = patternState.text,
                                                    replacement = replacementState.text,
                                                    isRegex = isRegex
                                                )
                                            )
                                        }
                                    ),
                                    AppManagementMenuAction(
                                        text = getString(R.string.i18n_final_regex_tutorial),
                                        onClick = { showHelp("regexHelp") }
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
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppRuleTextField(
                            value = nameState,
                            onValueChange = { nameState = it },
                            label = getString(R.string.replace_rule_summary),
                            singleLine = true,
                            style = style,
                            onFocused = { focusedField = ReplaceField.NAME }
                        )
                        AppRuleTextField(
                            value = groupState,
                            onValueChange = { groupState = it },
                            label = getString(R.string.group),
                            singleLine = true,
                            style = style,
                            onFocused = { focusedField = ReplaceField.GROUP }
                        )
                        AppRuleTextField(
                            value = patternState,
                            onValueChange = { patternState = it },
                            label = getString(R.string.replace_rule),
                            maxLines = 6,
                            style = style,
                            onFocused = { focusedField = ReplaceField.PATTERN },
                            onOpenEditor = { openCodeEditor(ReplaceField.PATTERN) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppRuleSwitchRow(
                                text = getString(R.string.use_regex),
                                checked = isRegex,
                                onCheckedChange = { isRegex = it },
                                style = style,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AppManagementIconAction(
                                iconRes = R.drawable.ic_help,
                                contentDescription = getString(R.string.help),
                                tint = palette.settings.primaryText,
                                onClick = { showHelp("regexHelp") }
                            )
                        }
                        AppRuleTextField(
                            value = replacementState,
                            onValueChange = { replacementState = it },
                            label = getString(R.string.replace_to),
                            maxLines = 6,
                            style = style,
                            onFocused = { focusedField = ReplaceField.REPLACEMENT },
                            onOpenEditor = { openCodeEditor(ReplaceField.REPLACEMENT) }
                        )
                        AppRuleSwitchRow(
                            text = getString(R.string.scope_title),
                            checked = scopeTitle,
                            onCheckedChange = { scopeTitle = it },
                            style = style
                        )
                        AppRuleSwitchRow(
                            text = getString(R.string.scope_content),
                            checked = scopeContent,
                            onCheckedChange = { scopeContent = it },
                            style = style
                        )
                        AppRuleTextField(
                            value = scopeState,
                            onValueChange = { scopeState = it },
                            label = getString(R.string.replace_scope),
                            maxLines = 4,
                            style = style,
                            onFocused = { focusedField = ReplaceField.SCOPE },
                            onOpenEditor = { openCodeEditor(ReplaceField.SCOPE) }
                        )
                        AppRuleTextField(
                            value = excludeScopeState,
                            onValueChange = { excludeScopeState = it },
                            label = getString(R.string.replace_exclude_scope),
                            maxLines = 4,
                            style = style,
                            onFocused = { focusedField = ReplaceField.EXCLUDE_SCOPE },
                            onOpenEditor = { openCodeEditor(ReplaceField.EXCLUDE_SCOPE) }
                        )
                        AppRuleTextField(
                            value = timeoutState,
                            onValueChange = { timeoutState = it },
                            label = getString(R.string.timeout_millisecond),
                            singleLine = true,
                            keyboardType = KeyboardType.Number,
                            style = style,
                            onFocused = { focusedField = ReplaceField.TIMEOUT }
                        )
                        val miuixPalette = style.toMiuixPalette()
                        LaunchedEffect(sandboxSample, patternState.text, replacementState.text, isRegex) {
                            if (sandboxSample.isEmpty() || patternState.text.isEmpty()) {
                                previewResult = null
                                return@LaunchedEffect
                            }
                            delay(250)
                            val sample = sandboxSample
                            val pattern = patternState.text
                            val replacement = replacementState.text
                            val regexFlag = isRegex
                            previewResult = withContext(Dispatchers.Default) {
                                ReplaceRuleBenchmark.preview(
                                    sample = sample,
                                    pattern = pattern,
                                    replacement = replacement,
                                    isRegex = regexFlag
                                )
                            }
                        }
                        LegadoMiuixCard(
                            color = miuixPalette.surface,
                            contentColor = style.primaryText,
                            cornerRadius = miuixPalette.panelRadius ?: 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = getString(R.string.replace_sandbox_title),
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    LegadoMiuixActionButton(
                                        text = getString(R.string.replace_sandbox_load_recent),
                                        palette = miuixPalette,
                                        minWidth = 0.dp,
                                        onClick = {
                                            viewModel.loadRecentChapterSample { text ->
                                                if (text.isNullOrEmpty()) {
                                                    toastOnUi(R.string.replace_sandbox_no_cache)
                                                } else {
                                                    sandboxSample = text
                                                }
                                            }
                                        }
                                    )
                                }
                                AppTextField(
                                    value = sandboxSample,
                                    onValueChange = {
                                        sandboxSample = it.take(ReplaceRuleBenchmark.MAX_SAMPLE_CHARS)
                                    },
                                    label = getString(R.string.replace_sandbox_sample_hint),
                                    singleLine = false,
                                    maxLines = 5,
                                    style = style
                                )
                                previewResult?.let { res ->
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        AppStatusBadge(
                                            text = getString(R.string.replace_sandbox_hits, res.hitCount),
                                            tone = AppBadgeTone.Accent,
                                            palette = miuixPalette
                                        )
                                        AppStatusBadge(
                                            text = "${res.elapsedMs}ms",
                                            tone = if (res.timedOut || res.elapsedMs > ReplaceRuleBenchmark.SLOW_THRESHOLD_MS) {
                                                AppBadgeTone.Danger
                                            } else {
                                                AppBadgeTone.Neutral
                                            },
                                            palette = miuixPalette
                                        )
                                        if (res.timedOut) {
                                            AppStatusBadge(
                                                text = getString(R.string.replace_sandbox_timeout),
                                                tone = AppBadgeTone.Danger,
                                                palette = miuixPalette
                                            )
                                        }
                                    }
                                    res.error?.let { err ->
                                        Text(
                                            text = err,
                                            color = style.danger,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (!res.timedOut && res.error == null) {
                                        Text(
                                            text = res.output,
                                            color = style.secondaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 8
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        viewModel.initData(intent) {
            upReplaceView(it)
        }
    }

    private fun onFullEditClicked() {
        val field = focusedField
        if (field == null) {
            toastOnUi(R.string.please_focus_cursor_on_textbox)
            return
        }
        openCodeEditor(field)
    }

    private fun openCodeEditor(field: ReplaceField) {
        focusedField = field
        val value = getFieldValue(field)
        textEditLauncher.launch(Intent(this, CodeEditActivity::class.java).apply {
            putExtra("text", value.text)
            putExtra("title", titleFor(field))
            putExtra("cursorPosition", value.selection.start)
        })
    }

    private fun getFieldValue(field: ReplaceField): TextFieldValue = when (field) {
        ReplaceField.NAME -> nameState
        ReplaceField.GROUP -> groupState
        ReplaceField.PATTERN -> patternState
        ReplaceField.REPLACEMENT -> replacementState
        ReplaceField.SCOPE -> scopeState
        ReplaceField.EXCLUDE_SCOPE -> excludeScopeState
        ReplaceField.TIMEOUT -> timeoutState
    }

    private fun setFieldValue(field: ReplaceField, value: TextFieldValue) {
        when (field) {
            ReplaceField.NAME -> nameState = value
            ReplaceField.GROUP -> groupState = value
            ReplaceField.PATTERN -> patternState = value
            ReplaceField.REPLACEMENT -> replacementState = value
            ReplaceField.SCOPE -> scopeState = value
            ReplaceField.EXCLUDE_SCOPE -> excludeScopeState = value
            ReplaceField.TIMEOUT -> timeoutState = value
        }
    }

    private fun titleFor(field: ReplaceField): String = when (field) {
        ReplaceField.NAME -> getString(R.string.replace_rule_summary)
        ReplaceField.GROUP -> getString(R.string.group)
        ReplaceField.PATTERN -> getString(R.string.replace_rule)
        ReplaceField.REPLACEMENT -> getString(R.string.replace_to)
        ReplaceField.SCOPE -> getString(R.string.replace_scope)
        ReplaceField.EXCLUDE_SCOPE -> getString(R.string.replace_exclude_scope)
        ReplaceField.TIMEOUT -> getString(R.string.timeout_millisecond)
    }

    private fun upReplaceView(replaceRule: ReplaceRule) {
        nameState = TextFieldValue(replaceRule.name)
        groupState = TextFieldValue(replaceRule.group.orEmpty())
        patternState = TextFieldValue(replaceRule.pattern)
        isRegex = replaceRule.isRegex
        replacementState = TextFieldValue(replaceRule.replacement)
        scopeTitle = replaceRule.scopeTitle
        scopeContent = replaceRule.scopeContent
        scopeState = TextFieldValue(replaceRule.scope.orEmpty())
        excludeScopeState = TextFieldValue(replaceRule.excludeScope.orEmpty())
        timeoutState = TextFieldValue(replaceRule.timeoutMillisecond.toString())
    }

    private fun getReplaceRule(): ReplaceRule {
        val replaceRule: ReplaceRule = viewModel.replaceRule ?: ReplaceRule()
        replaceRule.name = nameState.text
        replaceRule.group = groupState.text
        replaceRule.pattern = patternState.text
        replaceRule.isRegex = isRegex
        replaceRule.replacement = replacementState.text
        replaceRule.scopeTitle = scopeTitle
        replaceRule.scopeContent = scopeContent
        replaceRule.scope = scopeState.text
        replaceRule.excludeScope = excludeScopeState.text
        replaceRule.timeoutMillisecond = timeoutState.text.toLongOrNull() ?: 3000L
        return replaceRule
    }
}
