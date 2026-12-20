package io.legado.app.ui.widget.compose

import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.legado.app.R
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.ui.glass.BackdropCropGravity

/**
 * 统一底部抽屉外壳：消费 [rememberAppSurfaceState]（`AppSurfaceDomain.SHEET` + `SurfaceCorners.TOP`）
 * 并提供遮罩、可选标题区、键盘/导航栏避让与返回键关闭。
 */
@Composable
fun AppBottomSheetFrame(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    maxHeightFraction: Float = 0.88f,
    useDialogWindow: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceState = rememberAppSurfaceState(
        domain = AppSurfaceDomain.SHEET,
        corners = SurfaceCorners.TOP,
        gravity = BackdropCropGravity.BOTTOM
    )
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * maxHeightFraction.coerceIn(0.3f, 0.96f)
    if (useDialogWindow) {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.let { window ->
                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setDimAmount(0f)
                }
            }
            BottomSheetBody(
                surfaceState = surfaceState,
                maxHeight = maxHeight,
                onDismissRequest = onDismissRequest,
                modifier = modifier,
                title = title,
                subtitle = subtitle,
                contentPadding = contentPadding,
                content = content
            )
        }
    } else {
        SheetBackHandler(onBack = onDismissRequest)
        BottomSheetBody(
            surfaceState = surfaceState,
            maxHeight = maxHeight,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            title = title,
            subtitle = subtitle,
            contentPadding = contentPadding,
            content = content
        )
    }
}

@Composable
private fun BottomSheetBody(
    surfaceState: AppSurfaceState,
    maxHeight: Dp,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    title: String?,
    subtitle: String?,
    contentPadding: PaddingValues,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = surfaceState.style
    val closeLabel = stringResource(R.string.close)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(if (surfaceState.tokens.env.isEInk) Color.Transparent else Color.Black.copy(alpha = 0.32f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = closeLabel,
                    onClick = onDismissRequest
                )
        )
        AppSurfaceShell(
            state = surfaceState,
            modifier = modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentPadding = contentPadding
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        color = style.primaryText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .semantics { heading() }
                            .padding(bottom = if (subtitle.isNullOrBlank()) 10.dp else 4.dp)
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = style.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                content()
            }
        }
    }
}

/**
 * 统一模态对话框外壳（标准标题/内容/操作栏结构）：托管 [Dialog] 窗口、宽度档位与墨水屏去暗化。
 */
@Composable
fun AppDialogFrame(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    size: AppDialogSize = AppDialogSize.Form,
    scrollContent: Boolean = true,
    messageInContent: Boolean = false,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable () -> Unit,
    actions: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        DisableDialogDimInEInk()
        AppDialogFrame(
            title = title,
            modifier = modifier
                .fillMaxWidth(size.widthFraction)
                .widthIn(max = size.maxWidthDp.dp),
            message = message,
            scrollContent = scrollContent,
            messageInContent = messageInContent,
            content = content,
            actions = actions
        )
    }
}

/**
 * 统一模态对话框外壳（自定义内容体结构）：托管 [Dialog] 窗口与 [AppSurfaceShell] 材质外壳。
 */
@Composable
fun AppDialogFrame(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    size: AppDialogSize = AppDialogSize.Management,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceState = rememberAppSurfaceState(AppSurfaceDomain.DIALOG)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        DisableDialogDimInEInk()
        AppSurfaceShell(
            state = surfaceState,
            modifier = modifier
                .fillMaxWidth(size.widthFraction)
                .widthIn(max = size.maxWidthDp.dp),
            contentPadding = contentPadding,
            content = content
        )
    }
}

@Composable
private fun DisableDialogDimInEInk() {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
        if (isEInk) {
            dialogWindow?.let { window ->
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setDimAmount(0f)
            }
        }
    }
}

@Composable
private fun SheetBackHandler(onBack: () -> Unit) {
    val activity = LocalContext.current.findAppCompatActivity() ?: return
    val currentOnBack by rememberUpdatedState(onBack)
    DisposableEffect(activity) {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                currentOnBack()
            }
        }
        activity.onBackPressedDispatcher.addCallback(callback)
        onDispose {
            callback.remove()
        }
    }
}
