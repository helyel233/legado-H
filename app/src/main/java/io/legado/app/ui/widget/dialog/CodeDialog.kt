package io.legado.app.ui.widget.dialog

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.toMiuixPalette
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import io.legado.app.R
import io.legado.app.help.IntentData
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.widget.code.CodeView
import io.legado.app.ui.widget.code.addJsPattern
import io.legado.app.ui.widget.code.addJsonPattern
import io.legado.app.ui.widget.code.addLegadoPattern
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState
import io.legado.app.utils.disableEdit

class CodeDialog() : ComposeDialogFragment() {

    constructor(code: String, disableEdit: Boolean = true, requestId: String? = null) : this() {
        arguments = Bundle().apply {
            putBoolean("disableEdit", disableEdit)
            putString("code", IntentData.put(code))
            putString("requestId", requestId)
        }
    }

    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val viewModel by viewModels<CodeViewModel>()
    private var codeViewRef: CodeView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val disableEdit = arguments?.getBoolean("disableEdit") == true
        val initialCode = viewModel.resolveInitialCode(arguments?.getString("code"))
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val surfaceState = rememberAppSurfaceState(
                        domain = AppSurfaceDomain.DIALOG,
                        corners = SurfaceCorners.ALL
                    )
                    val style = surfaceState.style
                    AppSurfaceShell(
                        state = surfaceState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .imePadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        if (disableEdit) R.string.code_view else R.string.code_edit
                                    ),
                                    color = style.primaryText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                val palette = style.toMiuixPalette()
                                if (!disableEdit) {
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.action_save),
                                        palette = palette,
                                        primary = true,
                                        minWidth = 0.dp,
                                        cornerRadius = style.actionRadius,
                                        onClick = {
                                            val code = codeViewRef?.text?.toString()
                                            if (code != null) {
                                                val requestId = arguments?.getString("requestId")
                                                (parentFragment as? Callback)?.onCodeSave(code, requestId)
                                                    ?: (activity as? Callback)?.onCodeSave(code, requestId)
                                            }
                                            dismissAllowingStateLoss()
                                        }
                                    )
                                }
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.close),
                                    palette = palette,
                                    minWidth = 0.dp,
                                    cornerRadius = style.actionRadius,
                                    onClick = { dismissAllowingStateLoss() }
                                )
                            }
                            AndroidView(
                                factory = { ctx ->
                                    CodeView(ctx).apply {
                                        background = null
                                        gravity = Gravity.TOP or Gravity.START
                                        setTextColor(style.primaryText.toArgb())
                                        if (disableEdit) {
                                            disableEdit()
                                        }
                                        addLegadoPattern()
                                        addJsonPattern()
                                        addJsPattern()
                                        setText(initialCode)
                                        // 随改随存，配置变更后不依赖 onDestroyView 的时机
                                        doAfterTextChanged { editable ->
                                            viewModel.code = editable?.toString().orEmpty()
                                        }
                                        codeViewRef = this
                                    }
                                },
                                update = { view ->
                                    view.setTextColor(style.primaryText.toArgb())
                                    codeViewRef = view
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        codeViewRef = null
        super.onDestroyView()
    }

    class CodeViewModel : ViewModel() {
        var code: String? = null

        /** IntentData.get 读走即删，命中缓存后不再回读，否则配置变更后编辑器会清空 */
        fun resolveInitialCode(rawKey: String?): String =
            code ?: rawKey?.let { IntentData.get<String>(it) }.orEmpty().also { code = it }
    }

    interface Callback {

        fun onCodeSave(code: String, requestId: String?)

    }
}
