package io.legado.app.ui.widget.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.GSON
import io.legado.app.utils.showDialogFragment
import io.legado.app.ui.widget.compose.AppStrokeTokens

class UrlOptionDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var onSuccess: ((String) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                DismissWhenCallbackMissing(
                    missing = onSuccess == null,
                    dismiss = ::dismissAllowingStateLoss
                )
                UrlOptionDialogContent(
                    onDismiss = ::dismissAllowingStateLoss,
                    onConfirm = { optionJson ->
                        dismissAllowingStateLoss()
                        onSuccess?.invoke(optionJson)
                    }
                )
            }
        }
    }

    companion object {
        fun create(onSuccess: (String) -> Unit): UrlOptionDialog {
            return UrlOptionDialog().apply {
                this.onSuccess = onSuccess
            }
        }

        fun show(activity: AppCompatActivity, onSuccess: (String) -> Unit) {
            activity.showDialogFragment(create(onSuccess))
        }
    }
}

@Composable
private fun UrlOptionDialogContent(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    var useWebView by remember { mutableStateOf(false) }
    var method by remember { mutableStateOf("") }
    var charset by remember { mutableStateOf("") }
    var headers by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var retry by remember { mutableStateOf("") }
    var webJs by remember { mutableStateOf("") }
    var js by remember { mutableStateOf("") }
    var bodyJs by remember { mutableStateOf("") }
    var dnsIp by remember { mutableStateOf("") }

    AppDialogFrame(
        title = stringResource(R.string.url_option),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppDialogSwitchRow(
                    text = "useWebView",
                    checked = useWebView,
                    onCheckedChange = { useWebView = it }
                )
                AppDialogTextField(
                    value = method,
                    onValueChange = { method = it },
                    label = "method",
                    singleLine = true
                )
                PresetValueChips(
                    options = listOf("POST", "GET"),
                    selected = method,
                    onSelect = { method = it }
                )
                AppDialogTextField(
                    value = charset,
                    onValueChange = { charset = it },
                    label = "charset",
                    singleLine = true
                )
                PresetValueChips(
                    options = AppConst.charsets.toList(),
                    selected = charset,
                    onSelect = { charset = it }
                )
                AppDialogTextField(value = headers, onValueChange = { headers = it }, label = "headers", maxLines = 4)
                AppDialogTextField(value = body, onValueChange = { body = it }, label = "body", maxLines = 4)
                AppDialogTextField(value = type, onValueChange = { type = it }, label = "type", singleLine = true)
                AppDialogTextField(
                    value = retry,
                    onValueChange = { retry = it },
                    label = "retry",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                AppDialogTextField(value = webJs, onValueChange = { webJs = it }, label = "webJs", maxLines = 4)
                AppDialogTextField(value = js, onValueChange = { js = it }, label = "js", maxLines = 4)
                AppDialogTextField(value = bodyJs, onValueChange = { bodyJs = it }, label = "bodyJs", maxLines = 4)
                AppDialogTextField(value = dnsIp, onValueChange = { dnsIp = it }, label = "dnsIp", singleLine = true)
            }
        },
        actions = {
            LegadoMiuixActionButton(
                text = stringResource(R.string.cancel),
                palette = palette,
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LegadoMiuixActionButton(
                text = stringResource(R.string.ok),
                palette = palette,
                primary = true,
                onClick = {
                    val urlOption = AnalyzeUrl.UrlOption().apply {
                        useWebView(useWebView)
                        setMethod(method)
                        setCharset(charset)
                        setHeaders(headers)
                        setBody(body)
                        setRetry(retry)
                        setType(type)
                        setWebJs(webJs)
                        setJs(js)
                        setBodyJs(bodyJs)
                        setDnsIp(dnsIp)
                    }
                    onConfirm(GSON.toJson(urlOption))
                }
            )
        }
    )
}

@Composable
private fun PresetValueChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val style = rememberAppDialogStyle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            val isSelected = selected.equals(option, ignoreCase = true)
            Surface(
                onClick = { onSelect(option) },
                color = if (isSelected) style.accent.copy(alpha = 0.14f) else style.fieldSurface,
                shape = RoundedCornerShape(style.actionRadius),
                border = BorderStroke(AppStrokeTokens.Standard, if (isSelected) style.accent else style.stroke)
            ) {
                Text(
                    text = option,
                    color = if (isSelected) style.accent else style.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
