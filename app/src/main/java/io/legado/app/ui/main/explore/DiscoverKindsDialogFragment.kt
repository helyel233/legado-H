package io.legado.app.ui.main.explore

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppSurfaceDomain
import io.legado.app.ui.widget.compose.AppSurfaceShell
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.DismissWhenCallbackMissing
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppSurfaceState

class DiscoverKindsDialogFragment : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private var dialogHeightPx = 0
    private var composeContent: (@Composable () -> Unit)? = null
    private var onDismiss: (() -> Unit)? = null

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
                        missing = composeContent == null,
                        dismiss = ::dismissAllowingStateLoss
                    )
                    val surfaceState = rememberAppSurfaceState(AppSurfaceDomain.DIALOG)
                    AppSurfaceShell(
                        state = surfaceState,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        val content = composeContent
                        if (content != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(with(LocalDensity.current) { dialogHeightPx.toDp() })
                            ) {
                                content()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        onDismiss?.invoke()
        onDismiss = null
    }

    companion object {
        fun create(
            dialogHeightPx: Int,
            onDismiss: (() -> Unit)? = null,
            content: @Composable () -> Unit,
        ): DiscoverKindsDialogFragment {
            return DiscoverKindsDialogFragment().apply {
                this.dialogHeightPx = dialogHeightPx
                this.onDismiss = onDismiss
                this.composeContent = content
            }
        }
    }
}
