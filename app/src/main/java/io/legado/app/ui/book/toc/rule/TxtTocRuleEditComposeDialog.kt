package io.legado.app.ui.book.toc.rule

import android.app.Application
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.exception.NoStackTraceException
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getClipText
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.sendToClip
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import splitties.init.appCtx

class TxtTocRuleEditComposeDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private val viewModel by viewModels<ViewModel>()

    private val callback: Callback?
        get() = (parentFragment as? Callback) ?: activity as? Callback

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return super.onCreateDialog(savedInstanceState).apply {
            // 点外部取消会静默丢弃已输入的规则，只能走取消按钮或返回键
            setCanceledOnTouchOutside(false)
        }
    }

    override fun handleDialogBack(): Boolean {
        requestExit()
        return true
    }

    private fun requestExit() {
        if (!viewModel.isDirty) {
            dismissAllowingStateLoss()
            return
        }
        showComposeConfirmDialog(
            title = getString(R.string.exit),
            message = getString(R.string.exit_no_save),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = {},
            onNegative = { dismissAllowingStateLoss() }
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ruleId = arguments?.getLong(ARG_ID, 0L)?.takeIf { it != 0L }

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val context = LocalContext.current
                LaunchedEffect(ruleId) { viewModel.initData(ruleId) }

                if (viewModel.loaded) {
                    TxtTocRuleEditContent(
                        name = viewModel.ruleName,
                        onNameChange = { viewModel.ruleName = it },
                        rule = viewModel.ruleRegex,
                        onRuleChange = { viewModel.ruleRegex = it },
                        replacement = viewModel.ruleReplacement,
                        onReplacementChange = { viewModel.ruleReplacement = it },
                        example = viewModel.ruleExample,
                        onExampleChange = { viewModel.ruleExample = it },
                        onSave = {
                            val tocRule = viewModel.toTocRule()
                            if (checkValid(tocRule)) {
                                callback?.saveTxtTocRule(tocRule)
                                dismissAllowingStateLoss()
                            }
                        },
                        onCopyRule = {
                            context.sendToClip(GSON.toJson(viewModel.toTocRule()))
                        },
                        onPasteRule = { viewModel.pasteRule() },
                        onDismiss = ::requestExit
                    )
                }
            }
        }
    }

    private fun checkValid(tocRule: TxtTocRule): Boolean {
        if (tocRule.name.isEmpty()) {
            context?.toastOnUi(appCtx.getString(R.string.auto_task_name_required))
            return false
        }
        try {
            Pattern.compile(tocRule.rule, Pattern.MULTILINE)
        } catch (ex: PatternSyntaxException) {
            AppLog.put("正则语法错误或不支持(txt)：${ex.localizedMessage}", ex, true)
            return false
        }
        return true
    }

    companion object {
        private const val ARG_ID = "id"

        fun create(id: Long? = null): TxtTocRuleEditComposeDialog {
            return TxtTocRuleEditComposeDialog().apply {
                if (id != null) {
                    arguments = Bundle().apply {
                        putLong(ARG_ID, id)
                    }
                }
            }
        }
    }

    interface Callback {
        fun saveTxtTocRule(txtTocRule: TxtTocRule)
    }

    class ViewModel(application: Application) : BaseViewModel(application) {

        var tocRule: TxtTocRule? = null
            private set

        var loaded by mutableStateOf(false)
            private set
        var ruleName by mutableStateOf("")
        var ruleRegex by mutableStateOf("")
        var ruleReplacement by mutableStateOf("")
        var ruleExample by mutableStateOf("")

        private var original = fields()

        private fun fields() = listOf(ruleName, ruleRegex, ruleReplacement, ruleExample)

        /** 有未保存改动时才需要退出确认；新建规则时基准为空，填过任意一项即算改动 */
        val isDirty: Boolean
            get() = fields() != original

        fun toTocRule(): TxtTocRule =
            (tocRule ?: TxtTocRule().also { tocRule = it }).apply {
                name = ruleName
                rule = ruleRegex
                replacement = ruleReplacement
                example = ruleExample
            }

        fun initData(id: Long?) {
            if (loaded) return
            execute {
                if (id != null) tocRule = appDb.txtTocRuleDao.get(id)
            }.onFinally {
                tocRule?.let {
                    ruleName = it.name
                    ruleRegex = it.rule
                    ruleReplacement = it.replacement
                    ruleExample = it.example.orEmpty()
                    original = fields()
                }
                loaded = true
            }
        }

        fun pasteRule() {
            execute(context = Dispatchers.Main) {
                val text = context.getClipText()
                if (text.isNullOrBlank()) {
                    throw NoStackTraceException("剪贴板为空")
                }
                GSON.fromJsonObject<TxtTocRule>(text).getOrNull()
                    ?: throw NoStackTraceException("格式不对")
            }.onSuccess {
                ruleName = it.name
                ruleRegex = it.rule
                ruleReplacement = it.replacement
                ruleExample = it.example.orEmpty()
            }.onError {
                context.toastOnUi(it.localizedMessage ?: "Error")
                it.printOnDebug()
            }
        }

    }
}

@Composable
private fun TxtTocRuleEditContent(
    name: String,
    onNameChange: (String) -> Unit,
    rule: String,
    onRuleChange: (String) -> Unit,
    replacement: String,
    onReplacementChange: (String) -> Unit,
    example: String,
    onExampleChange: (String) -> Unit,
    onSave: () -> Unit,
    onCopyRule: () -> Unit,
    onPasteRule: () -> Unit,
    onDismiss: () -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()

    AppDialogFrame(
        title = stringResource(R.string.txt_toc_rule),
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppDialogTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = stringResource(R.string.name),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppDialogTextField(
                    value = rule,
                    onValueChange = onRuleChange,
                    label = stringResource(R.string.regex),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppDialogTextField(
                    value = replacement,
                    onValueChange = onReplacementChange,
                    label = stringResource(R.string.replace_to_js),
                    minLines = 2,
                    maxLines = 4
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppDialogTextField(
                    value = example,
                    onValueChange = onExampleChange,
                    label = stringResource(R.string.example),
                    singleLine = true
                )
            }
        },
        actions = {
            LegadoMiuixActionButton(
                text = stringResource(R.string.paste_rule),
                palette = palette,
                onClick = onPasteRule,
                cornerRadius = style.actionRadius
            )
            Spacer(modifier = Modifier.width(8.dp))
            LegadoMiuixActionButton(
                text = stringResource(R.string.copy_rule),
                palette = palette,
                onClick = onCopyRule,
                cornerRadius = style.actionRadius
            )
            Spacer(modifier = Modifier.width(8.dp))
            LegadoMiuixActionButton(
                text = stringResource(R.string.cancel),
                palette = palette,
                onClick = onDismiss,
                cornerRadius = style.actionRadius
            )
            Spacer(modifier = Modifier.width(8.dp))
            LegadoMiuixActionButton(
                text = stringResource(R.string.action_save),
                palette = palette,
                onClick = onSave,
                primary = true,
                cornerRadius = style.actionRadius
            )
        }
    )
}
