package io.legado.app.ui.widget.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.composeActionRadius

enum class AppBadgeTone {
    Neutral,
    Accent,
    Danger
}

@Composable
fun AppChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIconRes: Int? = null,
    palette: LegadoMiuixPalette = rememberAppDialogStyle().toMiuixPalette(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
) {
    val context = LocalContext.current
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val radius = palette.actionRadius ?: context.composeActionRadius()
    val shape = RoundedCornerShape(radius)
    val baseBorderColor = if (isEInk) palette.primaryText else Color(UiCorner.borderLineColor(context))
    val targetContainerColor = when {
        selected && isEInk -> palette.accent
        selected -> palette.accent.copy(alpha = 0.16f)
        isEInk -> palette.surface
        else -> palette.surfaceVariant
    }.let { if (enabled) it else it.copy(alpha = it.alpha * 0.52f) }
    val contentColor = when {
        selected && isEInk -> palette.onAccent
        selected -> palette.accent
        else -> palette.primaryText
    }.let { if (enabled) it else it.copy(alpha = 0.52f) }
    val targetBorderColor = when {
        selected && isEInk -> palette.accent
        selected -> palette.accent.copy(alpha = 0.65f)
        else -> baseBorderColor
    }.let { if (enabled) it else it.copy(alpha = it.alpha * 0.45f) }
    val colorAnimSpec = AppSpringTokens.current<Color>(AppSpringTier.Snappy)
    val containerColor by animateColorAsState(targetContainerColor, animationSpec = colorAnimSpec, label = "chipContainer")
    val borderColor by animateColorAsState(targetBorderColor, animationSpec = colorAnimSpec, label = "chipBorder")
    val borderWidth = AppStrokeTokens.current(
        if (selected) AppStrokeTokens.Emphasis else AppStrokeTokens.Standard
    )

    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .tactilePressScale(interactionSource, pressedScale = 0.965f, enabled = enabled)
            .defaultMinSize(minHeight = AppLayoutTokens.ControlHeightCompact)
            .clip(shape)
            .background(containerColor, shape)
            .border(width = borderWidth, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AppStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: AppBadgeTone = AppBadgeTone.Neutral,
    palette: LegadoMiuixPalette = rememberAppDialogStyle().toMiuixPalette(),
    backgroundColor: Color? = null,
    contentColor: Color? = null
) {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val defaultBg = when (tone) {
        AppBadgeTone.Neutral -> if (isEInk) palette.surface else palette.surfaceVariant
        AppBadgeTone.Accent -> if (isEInk) palette.accent else palette.accent.copy(alpha = 0.14f)
        AppBadgeTone.Danger -> if (isEInk) palette.danger else palette.danger.copy(alpha = 0.14f)
    }
    val defaultFg = when (tone) {
        AppBadgeTone.Neutral -> if (isEInk) palette.primaryText else palette.secondaryText
        AppBadgeTone.Accent -> if (isEInk) palette.onAccent else palette.accent
        AppBadgeTone.Danger -> if (isEInk) palette.onAccent else palette.danger
    }
    val resolvedBg = backgroundColor ?: defaultBg
    val resolvedFg = contentColor ?: defaultFg
    val borderWidth = if (isEInk) {
        AppStrokeTokens.current(AppStrokeTokens.Standard)
    } else {
        AppStrokeTokens.Hairline
    }
    val borderColor = when {
        isEInk -> resolvedFg
        tone == AppBadgeTone.Neutral && backgroundColor == null -> palette.secondaryText.copy(alpha = 0.24f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(resolvedBg, CircleShape)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(width = borderWidth, color = borderColor, shape = CircleShape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = resolvedFg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
