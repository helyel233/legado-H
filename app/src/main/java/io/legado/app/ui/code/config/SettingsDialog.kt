package io.legado.app.ui.code.config

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_LINE_SEPARATOR
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_INNER
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_IN_SELECTION
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_LEADING
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeNumberPickerDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt

class SettingsDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private val callBack: CallBack?
        get() = (parentFragment as? CallBack) ?: (activity as? CallBack)

    private var fontScale by mutableIntStateOf(AppConfig.editFontScale)
    private var autoComplete by mutableStateOf(AppConfig.editAutoComplete)
    private var nonPrintableFlags by mutableIntStateOf(AppConfig.editNonPrintable)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    AppDialogFrame(
                        title = stringResource(R.string.config_settings),
                        content = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    onClick = ::openFontSizePicker,
                                    shape = RoundedCornerShape(style.actionRadius),
                                    color = style.fieldSurface
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.font_size, fontScale),
                                            color = style.primaryText,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.auto_complete),
                                        color = style.primaryText,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    LegadoMiuixSwitch(
                                        checked = autoComplete,
                                        onCheckedChange = ::updateAutoComplete,
                                        palette = palette
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.non_printable_set),
                                    color = style.secondaryText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                                )
                                NON_PRINTABLE_ITEMS.forEach { (flag, labelRes) ->
                                    val checked = nonPrintableFlags and flag != 0
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(style.actionRadius))
                                            .clickable { toggleNonPrintableFlag(flag) }
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { toggleNonPrintableFlag(flag) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = style.accent,
                                                uncheckedColor = style.secondaryText
                                            )
                                        )
                                        Text(
                                            text = stringResource(labelRes),
                                            color = style.primaryText,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.close),
                                palette = palette,
                                primary = true,
                                cornerRadius = style.actionRadius,
                                onClick = { dismissAllowingStateLoss() }
                            )
                        }
                    )
                }
            }
        }
    }

    private fun openFontSizePicker() {
        showComposeNumberPickerDialog(
            title = getString(R.string.font_scale),
            value = fontScale,
            minValue = 9,
            maxValue = 36,
            customText = getString(R.string.btn_default_s),
            onValue = { picked ->
                updateFontScale(picked)
            },
            onCustom = {
                updateFontScale(16)
            }
        )
    }

    private fun updateFontScale(value: Int) {
        putPrefInt(PreferKey.editFontScale, value)
        fontScale = value
        callBack?.upEdit(fontSize = value)
    }

    private fun updateAutoComplete(checked: Boolean) {
        putPrefBoolean(PreferKey.editAutoComplete, checked)
        autoComplete = checked
        callBack?.upEdit(autoComplete = checked)
    }

    private fun toggleNonPrintableFlag(flag: Int) {
        val next = nonPrintableFlags xor flag
        nonPrintableFlags = next
        putPrefInt(PreferKey.editNonPrintable, next)
        callBack?.upEdit(editNonPrintable = next)
    }

    companion object {
        private val NON_PRINTABLE_ITEMS = listOf(
            FLAG_DRAW_WHITESPACE_LEADING to R.string.whitespace_leading,
            FLAG_DRAW_WHITESPACE_INNER to R.string.whitespace_inner,
            FLAG_DRAW_WHITESPACE_TRAILING to R.string.whitespace_trailing,
            FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE to R.string.whitespace_empty,
            FLAG_DRAW_LINE_SEPARATOR to R.string.line_separator,
            FLAG_DRAW_WHITESPACE_IN_SELECTION to R.string.whitespace_selection
        )
    }

    interface CallBack {
        fun upEdit(
            fontSize: Int? = null,
            autoComplete: Boolean? = null,
            autoWarp: Boolean? = null,
            editNonPrintable: Int? = null
        )
    }
}
