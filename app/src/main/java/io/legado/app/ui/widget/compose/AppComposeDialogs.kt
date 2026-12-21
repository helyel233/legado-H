package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.lib.theme.surface.SurfaceCorners
import io.legado.app.utils.ColorUtils
import io.legado.app.ui.glass.BackdropCropGravity
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.findContentBackdropHost
import io.legado.app.ui.glass.isContentGlassAllowed
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.main.GlassMaterialPreset

@Composable
internal fun DismissWhenCallbackMissing(
    missing: Boolean,
    dismiss: () -> Unit
) {
    LaunchedEffect(missing) {
        if (missing) {
            dismiss()
        }
    }
}

@Stable
data class AppDialogStyle(
    val accent: Color,
    val onAccent: Color,
    val surface: Color,
    /** CLEAR（透明无玻璃）档的主题色半透明表面：只透底、不模糊，与底栏同口径。 */
    val clearSurface: Color,
    val fieldSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val stroke: Color,
    val danger: Color,
    val panelRadius: androidx.compose.ui.unit.Dp,
    val actionRadius: androidx.compose.ui.unit.Dp,
    val bodyFontFamily: FontFamily,
    val titleFontFamily: FontFamily
)

@Composable
fun rememberAppDialogStyle(): AppDialogStyle {
    val context = LocalContext.current
    // 禁止依赖跨 Window CompositionLocal 继承（红线 3）：独立 Dialog Window 始终直接求值。
    val tokens = rememberResolvedThemeTokens()
    val dialogScope = tokens.dialog
    val night = tokens.env.isNight
    val isEInk = tokens.env.isEInk
    val layoutAlpha = if (isEInk) {
        1f
    } else {
        dialogScope.alphaFraction
    }
    val glassSignature = rememberGlassConfigSignature()
    val dialogGlass = remember(
        context,
        glassSignature,
        dialogScope.materialMode,
        dialogScope.isCustomOverride,
        isEInk
    ) {
        !isEInk &&
            dialogScope.usesGlassSampling &&
            (GlassSurface.dialogGlassAllowed(context) ||
                (context.findContentBackdropHost() != null &&
                    isContentGlassAllowed(
                        context,
                        dialogScope.materialMode.takeIf { dialogScope.isCustomOverride }
                    )))
    }
    val uiFontPath = AppConfig.uiFontPath
    val titleFontPath = AppConfig.titleFontPath
    val panelRadius = dialogScope.panelRadiusDp.dp
    val actionRadius = dialogScope.actionRadiusDp.dp
    val baseBorderColor = tokens.colors.borderArgb ?: UiCorner.borderLineColor(context)
    val panelBorderColor = if (!isEInk && dialogScope.isCustomOverride) {
        ColorUtils.withAlpha(baseBorderColor, dialogScope.borderAlphaFraction)
    } else {
        baseBorderColor
    }
    val accent = tokens.colors.accentArgb
    val onAccent = tokens.colors.onAccentArgb
    val surfaceBase = tokens.colors.cardArgb
    val fieldSurfaceBase = tokens.colors.mutedArgb
    val primaryText = tokens.colors.primaryTextArgb
    val secondaryText = tokens.colors.secondaryTextArgb
    val dangerColor = tokens.colors.dangerArgb
    return remember(
        tokens.signature,
        dialogScope,
        layoutAlpha,
        dialogGlass,
        uiFontPath,
        titleFontPath,
        panelBorderColor
    ) {
        val fieldAlpha = when {
            isEInk -> 1f
            dialogGlass -> translucentRowSurfaceAlpha(layoutAlpha)
            else -> (layoutAlpha + if (night) 0.08f else 0.06f).coerceIn(0f, 1f)
        }
        // 文字色按对话框实际背景明暗推导，而非全局 night 标志，避免深底深字/浅底白字
        AppDialogStyle(
            accent = Color(accent),
            onAccent = Color(onAccent),
            surface = Color(ColorUtils.withAlpha(surfaceBase, layoutAlpha)),
            clearSurface = Color(GlassMaterialPreset.clearSurfaceColor(surfaceBase)),
            fieldSurface = Color(ColorUtils.withAlpha(fieldSurfaceBase, fieldAlpha)),
            primaryText = Color(primaryText),
            secondaryText = Color(secondaryText),
            stroke = Color(panelBorderColor),
            danger = Color(dangerColor),
            panelRadius = panelRadius,
            actionRadius = actionRadius,
            bodyFontFamily = FontFamily(context.uiTypeface()),
            titleFontFamily = FontFamily(context.titleTypeface())
        )
    }
}

@Composable
fun AppDialogFrame(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    scrollContent: Boolean = true,
    messageInContent: Boolean = false,
    content: @Composable () -> Unit,
    actions: @Composable () -> Unit
) = LegadoComposeTheme {
    val surfaceState = rememberAppSurfaceState(
        domain = AppSurfaceDomain.DIALOG,
        corners = SurfaceCorners.ALL,
        gravity = BackdropCropGravity.CENTER
    )
    val style = surfaceState.style
    val outerModifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 10.dp)
    val frame: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Text(
                text = title,
                color = style.primaryText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                fontFamily = style.titleFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!message.isNullOrBlank() && !messageInContent) {
                Spacer(modifier = Modifier.height(8.dp))
                AppDialogMessageText(message = message, style = style)
            }
            Spacer(modifier = Modifier.height(14.dp))
            val contentModifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
            val shouldScrollContent = scrollContent || messageInContent
            if (shouldScrollContent) {
                Column(
                    modifier = contentModifier.verticalScroll(rememberScrollState())
                ) {
                    AppDialogContent(
                        message = message,
                        messageInContent = messageInContent,
                        style = style,
                        content = content
                    )
                }
            } else {
                Column(modifier = contentModifier) {
                    AppDialogContent(
                        message = message,
                        messageInContent = messageInContent,
                        style = style,
                        content = content
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions()
            }
        }
    }
    AppSurfaceShell(
        state = surfaceState,
        modifier = outerModifier,
        content = frame
    )
}

@Composable
private fun AppDialogContent(
    message: String?,
    messageInContent: Boolean,
    style: AppDialogStyle,
    content: @Composable () -> Unit
) {
    if (!message.isNullOrBlank() && messageInContent) {
        AppDialogMessageText(message = message, style = style)
    }
    content()
}

@Composable
private fun AppDialogMessageText(
    message: String,
    style: AppDialogStyle
) {
    SelectionContainer {
        Text(
            text = message,
            color = style.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = 20.sp
        )
    }
}

@Composable
fun AppDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    minLines: Int = 1,
    maxLines: Int = if (minLines > 1) Int.MAX_VALUE else 1,
    singleLine: Boolean = false,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    placeholder: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    textStyle: TextStyle? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    focusRequester: FocusRequester? = null
) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        hint = placeholder,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        readOnly = readOnly,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = textStyle,
        isError = isError,
        focusRequester = focusRequester,
        trailingIcon = trailingIcon
    )
}

@Composable
fun AppDialogSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    val switchCardColor = resolveL3ControlSurfaceColor(
        baseColor = style.fieldSurface,
        containerColor = LocalMiuixContainerSurfaceColor.current,
        palette = palette,
        isNight = AppConfig.isNightTheme,
        isEInk = AppConfig.isEInkMode
    )
    LegadoMiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        color = switchCardColor,
        contentColor = style.primaryText,
        cornerRadius = style.actionRadius,
        insidePadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = if (checked) style.primaryText else style.secondaryText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(10.dp))
            LegadoMiuixSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                palette = palette
            )
        }
    }
}

@Composable
fun AppDialogOptionGroup(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = style.accent,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { index, label ->
                LegadoMiuixChoiceRow(
                    text = label,
                    selected = selectedIndex == index,
                    palette = palette,
                    onClick = { onSelected(index) },
                    minHeight = 40.dp,
                    compact = true
                )
            }
        }
    }
}

@Composable
fun AppDialogSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showStepper: Boolean = false,
    step: Int = 1,
    valueFormatter: (Int) -> String = { it.toString() },
    onValueChangeFinished: (() -> Unit)? = null
) {
    val style = rememberAppDialogStyle()
    val palette = style.toMiuixPalette()
    val safeStep = step.coerceAtLeast(1)
    val safeValue = value.coerceIn(range)
    val displayValue = valueFormatter(safeValue)
    val sliderCardColor = resolveL3ControlSurfaceColor(
        baseColor = style.fieldSurface,
        containerColor = LocalMiuixContainerSurfaceColor.current,
        palette = palette,
        isNight = AppConfig.isNightTheme,
        isEInk = AppConfig.isEInkMode
    )
    LegadoMiuixCard(
        modifier = modifier.fillMaxWidth(),
        color = sliderCardColor,
        contentColor = style.primaryText,
        cornerRadius = style.actionRadius,
        insidePadding = PaddingValues(
            horizontal = if (compact) 11.dp else 13.dp,
            vertical = if (compact) 8.dp else 10.dp
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    color = style.primaryText,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = displayValue,
                    color = style.secondaryText,
                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))
            AppThemedStepperSlider(
                value = safeValue,
                range = range,
                onValueChange = { onValueChange(it.coerceIn(range)) },
                palette = palette,
                step = safeStep,
                onValueChangeFinished = onValueChangeFinished
            )
        }
    }
}

data class AppDialogSliderItem(
    val title: String,
    val value: Int,
    val range: IntRange,
    val onValueChange: (Int) -> Unit,
    val showStepper: Boolean = false,
    val step: Int = 1,
    val valueFormatter: (Int) -> String = { it.toString() },
    val onValueChangeFinished: (() -> Unit)? = null
)

@Composable
fun AppDialogSliderGrid(
    items: List<AppDialogSliderItem>,
    modifier: Modifier = Modifier,
    minTwoColumnWidth: Dp = 330.dp
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val twoColumns = maxWidth >= minTwoColumnWidth
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (twoColumns) {
                items.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            AppDialogSliderRow(
                                title = item.title,
                                value = item.value,
                                range = item.range,
                                onValueChange = item.onValueChange,
                                modifier = Modifier.weight(1f),
                                compact = true,
                                showStepper = item.showStepper,
                                step = item.step,
                                valueFormatter = item.valueFormatter,
                                onValueChangeFinished = item.onValueChangeFinished
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items.forEach { item ->
                    AppDialogSliderRow(
                        title = item.title,
                        value = item.value,
                        range = item.range,
                        onValueChange = item.onValueChange,
                        showStepper = item.showStepper,
                        step = item.step,
                        valueFormatter = item.valueFormatter,
                        onValueChangeFinished = item.onValueChangeFinished
                    )
                }
            }
        }
    }
}
