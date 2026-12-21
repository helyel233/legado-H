package io.legado.app.ui.widget.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 列表加载指示尺寸预设。
 */
enum class AppLoadingSize(
    val indicatorSize: Dp,
    val strokeWidth: Dp
) {
    Small(indicatorSize = 16.dp, strokeWidth = 1.8.dp),
    Medium(indicatorSize = 36.dp, strokeWidth = 2.dp)
}

/**
 * 列表三态占位组件：空态 / 错误态（可带重试动作）。
 * 颜色由调用方传入（如 palette.secondaryText / palette.accent），不绑定具体主题桥，
 * 供搜索、RSS、各管理页等 Compose 列表统一使用。
 */
@Composable
fun ListStatePlaceholder(
    text: String,
    textColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    hint: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    fontFamily: FontFamily? = null,
    compact: Boolean = false,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
        modifier = modifier
            .then(
                if (compact) {
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                } else {
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                }
            )
    ) {
        Text(
            text = text,
            color = textColor,
            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )
        hint?.let {
            Text(
                text = it,
                color = textColor.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
        }
        if (actionText != null && onAction != null) {
            val palette = rememberAppDialogStyle().toMiuixPalette().copy(
                accent = accentColor,
                primaryText = textColor
            )
            LegadoMiuixActionButton(
                text = actionText,
                palette = palette,
                prominentOutline = true,
                onClick = onAction
            )
        }
    }
}

/**
 * 列表加载指示（居中/行内），支持 [AppLoadingSize.Small] / [AppLoadingSize.Medium] 与可选提示文案。
 */
@Composable
fun ListLoadingIndicator(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: AppLoadingSize = AppLoadingSize.Medium,
    label: String? = null,
    labelColor: Color? = null,
    progress: (() -> Float)? = null
) {
    val indicator: @Composable () -> Unit = {
        if (progress != null) {
            CircularProgressIndicator(
                progress = progress,
                modifier = Modifier.size(size.indicatorSize),
                color = accentColor,
                strokeWidth = size.strokeWidth
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(size.indicatorSize),
                color = accentColor,
                strokeWidth = size.strokeWidth
            )
        }
    }
    if (label.isNullOrBlank()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            indicator()
        }
        return
    }
    val resolvedLabelColor = labelColor ?: accentColor
    if (size == AppLoadingSize.Small) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            indicator()
            Text(
                text = label,
                color = resolvedLabelColor,
                style = MaterialTheme.typography.bodySmall
            )
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            indicator()
            Text(
                text = label,
                color = resolvedLabelColor,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}
