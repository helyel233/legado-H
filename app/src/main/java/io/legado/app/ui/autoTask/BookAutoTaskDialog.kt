package io.legado.app.ui.autoTask

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.LocalConfig
import io.legado.app.model.AutoTask
import io.legado.app.model.AutoTaskBookConfig
import io.legado.app.model.AutoTaskBookSettings
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi

/** Shows the shared book-update task editor used by details and bookshelf entry points. */
fun AppCompatActivity.showBookAutoTaskDialog(
    book: Book,
    onSaved: (() -> Unit)? = null
) {
    if (book.isLocal || book.bookUrl.isBlank() || book.origin.isBlank()) return

    val fallbackHours = LocalConfig.bookAutoTaskIntervalHours
        .coerceIn(
            AutoTaskBookSettings.MIN_INTERVAL_HOURS,
            AutoTaskBookSettings.MAX_INTERVAL_HOURS
        )
    val settings = AutoTaskBookConfig.load(book.bookUrl, fallbackHours)
    val displayName = book.name.ifBlank { book.bookUrl }

    showDialogFragment(
        BookAutoTaskComposeDialog.create(
            initialSettings = settings,
            fallbackHours = fallbackHours
        ) { nextSettings ->
            runCatching {
                AutoTask.upsert(
                    AutoTaskBookConfig.buildRule(
                        book = book,
                        settings = nextSettings,
                        name = getString(R.string.auto_task_book_update_name, displayName)
                    )
                )
                LocalConfig.bookAutoTaskIntervalHours = nextSettings.intervalHours
            }.onSuccess {
                toastOnUi(
                    if (nextSettings.enabled) {
                        R.string.auto_task_book_update_saved
                    } else {
                        R.string.auto_task_book_update_deleted
                    }
                )
                onSaved?.invoke()
            }.onFailure { error ->
                toastOnUi(
                    getString(
                        R.string.auto_task_failed,
                        error.localizedMessage ?: getString(R.string.error)
                    )
                )
            }
        }
    )
}

class BookAutoTaskComposeDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var initialSettings: AutoTaskBookSettings? = null
    private var fallbackHours: Int = 1
    private var onConfirm: ((AutoTaskBookSettings) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val init = initialSettings
                    DismissWhenCallbackMissing(
                        missing = init == null || onConfirm == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    val safeInit = init ?: return@LegadoComposeTheme
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    var enabled by rememberSaveable { mutableStateOf(safeInit.enabled) }
                    var notifyEnabled by rememberSaveable { mutableStateOf(safeInit.notifyEnabled) }
                    var cacheEnabled by rememberSaveable { mutableStateOf(safeInit.cacheEnabled) }
                    var intervalText by rememberSaveable {
                        mutableStateOf(safeInit.intervalHours.toString())
                    }

                    AppDialogFrame(
                        title = stringResource(R.string.auto_task_book_update),
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppDialogSwitchRow(
                                    text = stringResource(R.string.auto_task_enable),
                                    checked = enabled,
                                    onCheckedChange = { enabled = it }
                                )
                                AppDialogSwitchRow(
                                    text = stringResource(R.string.auto_task_notify_switch),
                                    checked = notifyEnabled,
                                    onCheckedChange = { notifyEnabled = it }
                                )
                                AppDialogSwitchRow(
                                    text = stringResource(R.string.auto_task_cache_switch),
                                    checked = cacheEnabled,
                                    onCheckedChange = { cacheEnabled = it }
                                )
                                AppDialogTextField(
                                    value = intervalText,
                                    onValueChange = { raw ->
                                        intervalText = raw.filter(Char::isDigit).take(4)
                                    },
                                    label = "${stringResource(R.string.auto_task_interval)} (${stringResource(R.string.time_hour)})",
                                    placeholder = "1",
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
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
                                    val hours = intervalText.trim()
                                        .toIntOrNull()
                                        ?.coerceIn(
                                            AutoTaskBookSettings.MIN_INTERVAL_HOURS,
                                            AutoTaskBookSettings.MAX_INTERVAL_HOURS
                                        )
                                        ?: fallbackHours
                                    dismissAllowingStateLoss()
                                    onConfirm?.invoke(
                                        AutoTaskBookSettings(
                                            enabled = enabled,
                                            notifyEnabled = notifyEnabled,
                                            cacheEnabled = cacheEnabled,
                                            intervalHours = hours
                                        )
                                    )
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
            initialSettings: AutoTaskBookSettings,
            fallbackHours: Int,
            onConfirm: (AutoTaskBookSettings) -> Unit
        ): BookAutoTaskComposeDialog {
            return BookAutoTaskComposeDialog().apply {
                this.initialSettings = initialSettings
                this.fallbackHours = fallbackHours
                this.onConfirm = onConfirm
            }
        }
    }
}
