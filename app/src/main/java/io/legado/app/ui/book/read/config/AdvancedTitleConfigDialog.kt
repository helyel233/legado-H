package io.legado.app.ui.book.read.config

import android.app.Activity.RESULT_OK
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.CacheManager
import io.legado.app.help.config.AdvancedTitleConfig
import io.legado.app.help.config.AdvancedTitlePackageManager
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.toastOnUi

class AdvancedTitleConfigDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    companion object {
        private const val ARG_ENTRY_ID = "entryId"
        private const val ARG_NAME = "name"
        private const val ARG_SPLIT_MODE = "splitMode"
        private const val ARG_DELIMITER = "delimiter"
        private const val ARG_REGEX = "regex"
        private const val ARG_HEIGHT_FACTOR = "heightFactor"

        fun edit(
            entryId: String,
            name: String,
            json: String,
            splitRule: AdvancedTitleConfig.SplitRule,
            heightFactor: Int
        ) = AdvancedTitleConfigDialog().apply {
            currentJson = json
            arguments = Bundle().apply {
                putString(ARG_ENTRY_ID, entryId)
                putString(ARG_NAME, name)
                putInt(ARG_SPLIT_MODE, splitRule.mode)
                putString(ARG_DELIMITER, splitRule.delimiter)
                putString(ARG_REGEX, splitRule.regex)
                putInt(ARG_HEIGHT_FACTOR, heightFactor.coerceIn(30, 120))
            }
        }
    }

    // 只在回调里读写、不参与组合，无需 snapshot 状态
    private var currentJson: String = ""
    private var jsonCursorPosition: Int = 0

    interface Host {
        fun onAdvancedTitleSaved(
            entryId: String,
            name: String,
            json: String,
            splitRule: AdvancedTitleConfig.SplitRule,
            heightFactor: Int
        )
    }

    private val jsonEditor = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        val cacheKey = data.getStringExtra("cacheKey")
        val text = if (cacheKey != null) {
            CacheManager.getFromMemory(cacheKey) as? String
        } else {
            data.getStringExtra("text")
        } ?: return@registerForActivityResult
        currentJson = text
        jsonCursorPosition = data.getIntExtra("cursorPosition", text.length)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val context = requireContext()
        val args = requireArguments()
        val entryId = args.getString(ARG_ENTRY_ID).orEmpty()
        val initialName = args.getString(ARG_NAME).orEmpty()
        val startRule = AdvancedTitleConfig.SplitRule(
            mode = args.getInt(ARG_SPLIT_MODE, AdvancedTitleConfig.SPLIT_DELIMITER),
            delimiter = args.getString(ARG_DELIMITER) ?: " ",
            regex = args.getString(ARG_REGEX) ?: AdvancedTitleConfig.DEFAULT_REGEX
        )
        val initialHeightFactor = args.getInt(
            ARG_HEIGHT_FACTOR,
            AdvancedTitleConfig.DEFAULT_HEIGHT_FACTOR
        )
        if (currentJson.isBlank()) {
            currentJson = runCatching {
                AdvancedTitlePackageManager.readTemplate(entryId)
            }.getOrDefault("")
        }
        val emptyText = getString(R.string.empty)
        val defaultSample = getString(R.string.advanced_title_sample_default)

        return ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var nameText by remember { mutableStateOf(initialName) }
                var useRegex by remember { mutableStateOf(startRule.mode == AdvancedTitleConfig.SPLIT_REGEX) }
                var ruleText by remember {
                    mutableStateOf(
                        if (startRule.mode == AdvancedTitleConfig.SPLIT_REGEX) startRule.regex
                        else startRule.delimiter
                    )
                }
                var sampleText by remember { mutableStateOf(defaultSample) }
                var heightText by remember {
                    mutableStateOf(initialHeightFactor.coerceIn(30, 120).toString())
                }

                fun buildRule() = AdvancedTitleConfig.SplitRule(
                    mode = if (useRegex) {
                        AdvancedTitleConfig.SPLIT_REGEX
                    } else {
                        AdvancedTitleConfig.SPLIT_DELIMITER
                    },
                    delimiter = if (useRegex) startRule.delimiter else ruleText,
                    regex = if (useRegex) ruleText else startRule.regex
                )

                val previewText = remember(useRegex, ruleText, sampleText) {
                    runCatching {
                        val parts = AdvancedTitleConfig.split(sampleText, buildRule())
                        getString(
                            R.string.advanced_title_preview_template,
                            parts.s1.ifBlank { emptyText },
                            parts.s2.ifBlank { emptyText }
                        )
                    }.getOrElse {
                        getString(R.string.advanced_title_rule_error, it.localizedMessage.orEmpty())
                    }
                }

                AppDialogFrame(
                    title = stringResource(R.string.advanced_title_edit_title),
                    content = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppDialogTextField(
                                value = nameText,
                                onValueChange = { nameText = it },
                                label = stringResource(R.string.advanced_title_name),
                                placeholder = stringResource(R.string.advanced_title_name),
                                singleLine = true
                            )
                            Text(
                                text = stringResource(R.string.advanced_title_rule_label),
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            AppDialogSwitchRow(
                                text = stringResource(R.string.advanced_title_use_regex),
                                checked = useRegex,
                                onCheckedChange = { checked ->
                                    useRegex = checked
                                    ruleText = if (checked) startRule.regex else startRule.delimiter
                                }
                            )
                            AppDialogTextField(
                                value = ruleText,
                                onValueChange = { ruleText = it },
                                singleLine = true
                            )
                            AppDialogTextField(
                                value = sampleText,
                                onValueChange = { sampleText = it },
                                label = stringResource(R.string.preview),
                                singleLine = true
                            )
                            Text(
                                text = previewText,
                                color = style.accent,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            AppDialogTextField(
                                value = heightText,
                                onValueChange = { heightText = it },
                                label = stringResource(R.string.advanced_title_height_factor_label),
                                placeholder = stringResource(R.string.advanced_title_height_factor_hint),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.advanced_title_json_label),
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.advanced_title_open_editor),
                                    palette = palette,
                                    onClick = ::openJsonEditor
                                )
                            }
                            Text(
                                text = stringResource(R.string.advanced_title_json_hint),
                                color = style.secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    },
                    actions = {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.cancel),
                            palette = palette,
                            onClick = ::dismissAllowingStateLoss
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.confirm),
                            palette = palette,
                            primary = true,
                            onClick = {
                                val name = nameText.trim()
                                if (name.isEmpty()) {
                                    context.toastOnUi(getString(R.string.advanced_title_name_required))
                                    return@LegadoMiuixActionButton
                                }
                                val json = currentJson.trim()
                                val jsonError = runCatching {
                                    AdvancedTitlePackageManager.validateJson(json)
                                }.exceptionOrNull()
                                if (jsonError != null) {
                                    context.toastOnUi(
                                        jsonError.localizedMessage
                                            ?: getString(R.string.advanced_title_invalid_json)
                                    )
                                    return@LegadoMiuixActionButton
                                }
                                val rule = buildRule()
                                val heightFactor = heightText.trim()
                                    .toIntOrNull()
                                    ?.coerceIn(30, 120)
                                    ?: AdvancedTitleConfig.DEFAULT_HEIGHT_FACTOR
                                dismissAllowingStateLoss()
                                (activity as? Host)?.onAdvancedTitleSaved(
                                    entryId,
                                    name,
                                    json,
                                    rule,
                                    heightFactor
                                )
                            }
                        )
                    }
                )
            }
        }
    }

    private fun openJsonEditor() {
        val bytes = AdvancedTitlePackageManager.utf8SizeUpTo(
            currentJson,
            AdvancedTitlePackageManager.MAX_EDITABLE_JSON_BYTES
        )
        if (bytes > AdvancedTitlePackageManager.MAX_EDITABLE_JSON_BYTES) {
            context?.toastOnUi(R.string.advanced_title_json_too_large_to_edit)
            return
        }
        // ~300KB+ JSON already crashes many devices if stuffed into Intent extras.
        jsonEditor.launch(Intent(requireContext(), CodeEditActivity::class.java).apply {
            val key = "advanced_title_edit_" + System.nanoTime()
            CacheManager.putMemory(key, currentJson)
            putExtra("cacheKey", key)
            putExtra("writable", true)
            putExtra("title", getString(R.string.advanced_title_json_label))
            putExtra("cursorPosition", jsonCursorPosition.coerceIn(0, currentJson.length))
        })
    }
}
