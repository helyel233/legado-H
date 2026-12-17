package io.legado.app.ui.book.cache

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.Book
import io.legado.app.help.book.getExportFileName
import io.legado.app.help.book.tryParesExportFileName
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixChoiceRow
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.verificationField
import splitties.init.appCtx

class ExportSectionDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var targetBook: Book? = null
    private var bookPosition: Int = -1
    private var onExportAll: (() -> Unit)? = null
    private var onExportCustom: ((epubSize: Int, epubScope: String) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    DismissWhenCallbackMissing(
                        missing = onExportAll == null || onExportCustom == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    var isCustomExport by rememberSaveable { mutableStateOf(true) }
                    var fileNameJs by rememberSaveable {
                        mutableStateOf(AppConfig.episodeExportFileName.orEmpty())
                    }
                    var helperText by remember {
                        mutableStateOf("Variable: name, author, epubIndex")
                    }
                    var hadFileNameFocus by remember { mutableStateOf(false) }
                    var epubSizeText by rememberSaveable { mutableStateOf("1") }
                    var scopeText by rememberSaveable { mutableStateOf("") }
                    var scopeError by remember { mutableStateOf<String?>(null) }

                    fun isFileNameJsValid(js: String): Boolean {
                        return tryParesExportFileName(js) && js.isNotEmpty()
                    }

                    AppDialogFrame(
                        title = stringResource(R.string.select_section_export),
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LegadoMiuixChoiceRow(
                                    text = stringResource(R.string.export_all),
                                    selected = !isCustomExport,
                                    showSelectedMark = true,
                                    palette = palette,
                                    onClick = {
                                        isCustomExport = false
                                        scopeError = null
                                    }
                                )
                                LegadoMiuixChoiceRow(
                                    text = stringResource(R.string.custom_export),
                                    selected = isCustomExport,
                                    showSelectedMark = true,
                                    palette = palette,
                                    onClick = {
                                        isCustomExport = true
                                    }
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AppDialogTextField(
                                        value = fileNameJs,
                                        onValueChange = { fileNameJs = it },
                                        modifier = Modifier.onFocusChanged { focusState ->
                                            if (focusState.isFocused) {
                                                hadFileNameFocus = true
                                            } else if (hadFileNameFocus && isFileNameJsValid(fileNameJs)) {
                                                AppConfig.episodeExportFileName = fileNameJs
                                            }
                                        },
                                        label = stringResource(R.string.export_file_name),
                                        singleLine = true,
                                        enabled = isCustomExport,
                                        trailingIcon = if (isCustomExport) {
                                            {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_play_24dp),
                                                    contentDescription = "Execute script",
                                                    tint = style.accent,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clickable {
                                                            helperText = targetBook?.let { book ->
                                                                if (isFileNameJsValid(fileNameJs)) {
                                                                    AppConfig.episodeExportFileName = fileNameJs
                                                                    "${getString(R.string.result_analyzed)}: ${
                                                                        book.getExportFileName("epub", 1, fileNameJs)
                                                                    }"
                                                                } else {
                                                                    "Error"
                                                                }
                                                            } ?: run {
                                                                AppLog.put("未找到书籍，position is $bookPosition")
                                                                "Error"
                                                            }
                                                        }
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                    Text(
                                        text = helperText,
                                        color = style.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                AppDialogTextField(
                                    value = epubSizeText,
                                    onValueChange = { raw ->
                                        epubSizeText = raw.filter { it.isDigit() }.take(6)
                                    },
                                    label = stringResource(R.string.file_contains_number),
                                    singleLine = true,
                                    enabled = isCustomExport,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AppDialogTextField(
                                        value = scopeText,
                                        onValueChange = {
                                            scopeText = it
                                            scopeError = null
                                        },
                                        label = stringResource(R.string.export_chapter_index),
                                        placeholder = "1-5,8,10-18",
                                        singleLine = true,
                                        enabled = isCustomExport,
                                        isError = scopeError != null
                                    )
                                    scopeError?.let { errorText ->
                                        Text(
                                            text = errorText,
                                            color = style.danger,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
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
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.ok),
                                palette = palette,
                                primary = true,
                                onClick = {
                                    if (!isCustomExport) {
                                        dismissAllowingStateLoss()
                                        onExportAll?.invoke()
                                        return@LegadoMiuixActionButton
                                    }
                                    if (isFileNameJsValid(fileNameJs)) {
                                        AppConfig.episodeExportFileName = fileNameJs
                                    }
                                    if (!verificationField(scopeText)) {
                                        scopeError = appCtx.getString(R.string.error_scope_input)
                                        return@LegadoMiuixActionButton
                                    }
                                    val epubSize = (epubSizeText.toIntOrNull() ?: 1).coerceAtLeast(1)
                                    dismissAllowingStateLoss()
                                    onExportCustom?.invoke(epubSize, scopeText)
                                },
                                cornerRadius = style.actionRadius
                            )
                        }
                    )
                }
            }
        }
    }

    companion object {
        fun create(
            book: Book?,
            position: Int,
            onExportAll: () -> Unit,
            onExportCustom: (epubSize: Int, epubScope: String) -> Unit
        ): ExportSectionDialog {
            return ExportSectionDialog().apply {
                this.targetBook = book
                this.bookPosition = position
                this.onExportAll = onExportAll
                this.onExportCustom = onExportCustom
            }
        }
    }
}
