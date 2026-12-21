package io.legado.app.ui.widget.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.legado.app.help.config.AppConfig

@Composable
fun LegadoMiuixCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    palette: LegadoMiuixPalette = rememberAppDialogStyle().toMiuixPalette()
) {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs),
        label = "miuixCheckboxProgress"
    )
    val checkPath = remember { Path() }
    val strokeWidth = AppStrokeTokens.current(AppStrokeTokens.Emphasis)
    val alpha = if (enabled) 1f else 0.45f
    val accentColor = (if (isEInk && checked) palette.primaryText else palette.accent).copy(alpha = alpha)
    val borderColor = when {
        checked -> accentColor
        isEInk -> palette.primaryText.copy(alpha = alpha)
        else -> palette.secondaryText.copy(alpha = 0.56f * alpha)
    }
    val checkColor = (if (isEInk) palette.surface else palette.onAccent).copy(alpha = progress * alpha)
    val indication = if (isEInk) null else LocalIndication.current
    val interactionModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Checkbox,
            indication = indication,
            interactionSource = remember { MutableInteractionSource() },
            onValueChange = onCheckedChange
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(if (onCheckedChange != null) Modifier.minimumInteractiveComponentSize() else Modifier)
            .then(interactionModifier)
            .size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val corner = 4.dp.toPx()
            val rectSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            if (progress > 0f) {
                drawRoundRect(
                    color = accentColor.copy(alpha = accentColor.alpha * progress),
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = CornerRadius(corner, corner)
                )
            }
            drawRoundRect(
                color = borderColor,
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokePx)
            )
            if (progress > 0.05f) {
                checkPath.reset()
                checkPath.moveTo(size.width * 0.24f, size.height * 0.52f)
                checkPath.lineTo(size.width * 0.43f, size.height * 0.71f)
                checkPath.lineTo(size.width * 0.77f, size.height * 0.31f)
                drawPath(
                    path = checkPath,
                    color = checkColor,
                    style = Stroke(
                        width = strokePx * 1.25f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
fun LegadoMiuixRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    palette: LegadoMiuixPalette = rememberAppDialogStyle().toMiuixPalette()
) {
    val isEInk = LocalLegadoTokens.current?.env?.isEInk == true || AppConfig.isEInkMode
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs),
        label = "miuixRadioProgress"
    )
    val strokeWidth = AppStrokeTokens.current(AppStrokeTokens.Emphasis)
    val alpha = if (enabled) 1f else 0.45f
    val accentColor = (if (isEInk && selected) palette.primaryText else palette.accent).copy(alpha = alpha)
    val borderColor = when {
        selected -> accentColor
        isEInk -> palette.primaryText.copy(alpha = alpha)
        else -> palette.secondaryText.copy(alpha = 0.56f * alpha)
    }
    val indication = if (isEInk) null else LocalIndication.current
    val interactionModifier = if (onClick != null) {
        Modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            indication = indication,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
            .then(interactionModifier)
            .size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val strokePx = strokeWidth.toPx()
            val radius = (size.minDimension - strokePx) / 2f
            drawCircle(
                color = borderColor,
                radius = radius,
                style = Stroke(width = strokePx)
            )
            if (progress > 0.05f) {
                drawCircle(
                    color = accentColor,
                    radius = radius * 0.54f * progress
                )
            }
        }
    }
}
