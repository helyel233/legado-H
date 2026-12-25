package io.legado.app.ui.book.read.config

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.ui.widget.compose.AppElevationTokens
import io.legado.app.ui.widget.compose.AppStrokeTokens
import io.legado.app.ui.widget.compose.LocalLegadoTokens

/**
 * 排版滑块拖动时的顶部实时预览数值胶囊，配合非活跃面板淡出让用户直接观察正文排版变化。
 */
@Composable
internal fun ReadStyleLivePeekBanner(
    label: String,
    valueText: String,
    accentColor: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
) {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = surfaceColor,
        border = BorderStroke(
            AppStrokeTokens.current(AppStrokeTokens.Hairline),
            accentColor.copy(alpha = if (isEInk) 1f else 0.36f)
        ),
        tonalElevation = 0.dp,
        shadowElevation = AppElevationTokens.resolve(AppElevationTokens.Subtle, suppressed = isEInk)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                color = accentColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
