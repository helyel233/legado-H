package io.legado.app.ui.widget.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.AppConfig

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    hint: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    isError: Boolean = !errorText.isNullOrBlank(),
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else if (minLines > 1) Int.MAX_VALUE else 1,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = keyboardType,
        imeAction = imeAction
    ),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    textStyle: TextStyle? = null,
    style: AppDialogStyle = rememberAppDialogStyle(),
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    showClearButton: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    AppTextFieldContainer(
        textIsEmpty = value.isEmpty(),
        onClear = if (showClearButton && value.isNotEmpty() && enabled && !readOnly) {
            { onValueChange("") }
        } else {
            null
        },
        modifier = modifier,
        label = label,
        hint = hint,
        supportingText = supportingText,
        errorText = errorText,
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        textStyle = textStyle,
        style = style,
        trailingIcon = trailingIcon
    ) { resolvedTextStyle, resolvedMaxLines, onFocusChange, accessibleDesc ->
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged {
                    onFocusChange(it.isFocused)
                    if (it.isFocused) onFocused?.invoke()
                }
                .semantics {
                    if (accessibleDesc.isNotBlank()) {
                        contentDescription = accessibleDesc
                    }
                },
            minLines = if (singleLine) 1 else minLines,
            maxLines = resolvedMaxLines,
            singleLine = singleLine,
            enabled = enabled,
            readOnly = readOnly,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            cursorBrush = SolidColor(style.accent),
            textStyle = resolvedTextStyle,
            decorationBox = { innerTextField ->
                Box(
                    contentAlignment = if (minLines > 1 && !singleLine) Alignment.TopStart else Alignment.CenterStart
                ) {
                    if (value.isEmpty() && !hint.isNullOrEmpty()) {
                        Text(
                            text = hint,
                            color = style.secondaryText.copy(alpha = 0.72f),
                            style = resolvedTextStyle,
                            maxLines = resolvedMaxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
fun AppTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    hint: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    isError: Boolean = !errorText.isNullOrBlank(),
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else if (minLines > 1) Int.MAX_VALUE else 1,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = keyboardType,
        imeAction = imeAction
    ),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    textStyle: TextStyle? = null,
    style: AppDialogStyle = rememberAppDialogStyle(),
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    showClearButton: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    AppTextFieldContainer(
        textIsEmpty = value.text.isEmpty(),
        onClear = if (showClearButton && value.text.isNotEmpty() && enabled && !readOnly) {
            { onValueChange(TextFieldValue("")) }
        } else {
            null
        },
        modifier = modifier,
        label = label,
        hint = hint,
        supportingText = supportingText,
        errorText = errorText,
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        textStyle = textStyle,
        style = style,
        trailingIcon = trailingIcon
    ) { resolvedTextStyle, resolvedMaxLines, onFocusChange, accessibleDesc ->
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged {
                    onFocusChange(it.isFocused)
                    if (it.isFocused) onFocused?.invoke()
                }
                .semantics {
                    if (accessibleDesc.isNotBlank()) {
                        contentDescription = accessibleDesc
                    }
                },
            minLines = if (singleLine) 1 else minLines,
            maxLines = resolvedMaxLines,
            singleLine = singleLine,
            enabled = enabled,
            readOnly = readOnly,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            cursorBrush = SolidColor(style.accent),
            textStyle = resolvedTextStyle,
            decorationBox = { innerTextField ->
                Box(
                    contentAlignment = if (minLines > 1 && !singleLine) Alignment.TopStart else Alignment.CenterStart
                ) {
                    if (value.text.isEmpty() && !hint.isNullOrEmpty()) {
                        Text(
                            text = hint,
                            color = style.secondaryText.copy(alpha = 0.72f),
                            style = resolvedTextStyle,
                            maxLines = resolvedMaxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun AppTextFieldContainer(
    textIsEmpty: Boolean,
    onClear: (() -> Unit)?,
    modifier: Modifier,
    label: String,
    hint: String?,
    supportingText: String?,
    errorText: String?,
    isError: Boolean,
    singleLine: Boolean,
    minLines: Int,
    maxLines: Int,
    enabled: Boolean,
    textStyle: TextStyle?,
    style: AppDialogStyle,
    trailingIcon: (@Composable () -> Unit)?,
    input: @Composable androidx.compose.foundation.layout.RowScope.(
        resolvedTextStyle: TextStyle,
        resolvedMaxLines: Int,
        onFocusChange: (Boolean) -> Unit,
        accessibleDesc: String
    ) -> Unit
) {
    val palette = style.toMiuixPalette()
    val resolvedFieldColor = resolveL3ControlSurfaceColor(
        baseColor = style.fieldSurface,
        containerColor = LocalMiuixContainerSurfaceColor.current,
        palette = palette,
        isNight = AppConfig.isNightTheme,
        isEInk = AppConfig.isEInkMode
    ).let { if (enabled) it else it.copy(alpha = it.alpha * 0.65f) }
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(style.actionRadius)
    val borderColor = when {
        isError -> style.danger
        isFocused && enabled -> style.accent
        else -> style.stroke
    }
    val borderWidth = AppStrokeTokens.current(
        if (isError || (isFocused && enabled)) AppStrokeTokens.Emphasis else AppStrokeTokens.Standard
    )
    val resolvedMaxLines = if (singleLine) 1 else maxLines.coerceAtLeast(minLines)
    val baseTextStyle = textStyle ?: MaterialTheme.typography.bodyMedium.copy(
        color = style.primaryText,
        fontFamily = style.bodyFontFamily
    )
    val resolvedTextStyle = if (enabled) {
        baseTextStyle
    } else {
        baseTextStyle.copy(color = baseTextStyle.color.copy(alpha = 0.55f))
    }
    val accessibleDesc = label.ifBlank { hint.orEmpty() }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        label.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = if (isError) style.danger else style.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = AppLayoutTokens.ControlHeightProminent),
            shape = shape,
            color = resolvedFieldColor,
            contentColor = style.primaryText,
            border = BorderStroke(borderWidth, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 32.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = if (minLines > 1 && !singleLine) Alignment.Top else Alignment.CenterVertically
            ) {
                input(
                    resolvedTextStyle,
                    resolvedMaxLines,
                    { isFocused = it },
                    accessibleDesc
                )
                if (!textIsEmpty && onClear != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    AppManagementIconAction(
                        iconRes = R.drawable.ic_baseline_close,
                        contentDescription = stringResource(R.string.clear),
                        tint = style.secondaryText,
                        onClick = onClear,
                        modifier = Modifier.size(32.dp)
                    )
                }
                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    trailingIcon()
                }
            }
        }
        val helper = errorText?.takeIf { it.isNotBlank() } ?: supportingText?.takeIf { it.isNotBlank() }
        if (helper != null) {
            Text(
                text = helper,
                color = if (!errorText.isNullOrBlank()) style.danger else style.secondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
