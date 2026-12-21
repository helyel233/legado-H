package io.legado.app.ui.widget.compose

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.widget.ImageButton
import android.widget.ImageView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.SurfaceHierarchyDerivation
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.main.GlassMaterialPreset
import io.legado.app.lib.theme.toThemeTextColorOrNull
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.utils.ColorUtils as LegadoColorUtils

@Immutable
data class AppSettingPalette(
    val page: Color,
    val row: Int,
    val rowPressed: Int,
    val slot: Int,
    val divider: Color,
    val bottomBar: Int,
    val bottomBarText: Color,
    val border: Int?,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val danger: Color,
    val disabledText: Color,
    val onAccent: Color,
    val panelRadiusPx: Float,
    val bodyFontFamily: FontFamily,
    val titleFontFamily: FontFamily,
    val themeSignature: String
)

@Immutable
data class AppManagementPalette(
    val settings: AppSettingPalette,
    val miuix: LegadoMiuixPalette
)

@Immutable
data class AppManagementMenuAction(
    val text: CharSequence,
    val checked: Boolean = false,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun rememberAppSettingPalette(): AppSettingPalette {
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val dialogStyle = rememberAppDialogStyle()
    val rowBaseColor = tokens.colors.cardArgb
    // 文字/强调前景色按实际背景明暗推导，避免随 night 标志产生深底深字/浅底白字
    val customUiText = AppConfig.uiFontColor.toThemeTextColorOrNull()
    val customTitleText = AppConfig.titleFontColor.toThemeTextColorOrNull()
    val secondaryText = if (customUiText != null) {
        Color(customUiText).copy(alpha = 0.72f)
    } else {
        Color(tokens.colors.secondaryTextArgb)
    }
    val page = Color(tokens.colors.backgroundArgb)
    val isGlassCardHost = tokens.wallpaperVisible && tokens.glassRef.mode != GlassMaterialPreset.SOLID
    val row = if (tokens.env.isEInk) rowBaseColor else UiCorner.surfaceColor(rowBaseColor)
    val rowPressed = if (tokens.env.isEInk) rowBaseColor else UiCorner.surfaceColor(rowBaseColor, pressed = true)
    val slotBaseColor = tokens.colors.mutedArgb
    val slot = when {
        tokens.env.isEInk -> slotBaseColor
        isGlassCardHost -> LegadoColorUtils.withAlpha(
            slotBaseColor,
            translucentRowSurfaceAlpha(UiCorner.layoutAlpha())
        )
        else -> UiCorner.surfaceColor(slotBaseColor)
    }
    val divider = Color(tokens.colors.dividerArgb)
    val bottomBarBase = tokens.colors.bottomBarArgb
    val bottomBarText = Color(customUiText ?: tokens.colors.primaryTextArgb)
    val border = tokens.colors.borderArgb
    val primaryText = Color(customTitleText ?: customUiText ?: tokens.colors.titleTextArgb)
    val accent = Color(tokens.colors.accentArgb)
    val onAccent = Color(tokens.colors.onAccentArgb)
    val panelRadiusPx = tokens.corners.panelRadiusPx
    return remember(
        page,
        row,
        rowPressed,
        slot,
        divider,
        bottomBarBase,
        bottomBarText,
        border,
        primaryText,
        secondaryText,
        accent,
        onAccent,
        dialogStyle.danger,
        panelRadiusPx,
        dialogStyle.bodyFontFamily,
        dialogStyle.titleFontFamily,
        tokens.paletteSignature
    ) {
        AppSettingPalette(
            page = page,
            row = row,
            rowPressed = rowPressed,
            slot = slot,
            divider = divider,
            bottomBar = bottomBarBase,
            bottomBarText = bottomBarText,
            border = border,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accent = accent,
            danger = Color(tokens.colors.dangerArgb),
            disabledText = secondaryText.copy(alpha = 0.48f),
            onAccent = onAccent,
            panelRadiusPx = panelRadiusPx,
            bodyFontFamily = dialogStyle.bodyFontFamily,
            titleFontFamily = dialogStyle.titleFontFamily,
            themeSignature = tokens.paletteSignature
        )
    }
}

@Composable
fun rememberAppManagementPalette(): AppManagementPalette {
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val colors = rememberAppSettingPalette()
    val panelRadius = tokens.corners.panelRadiusDp.dp
    val actionRadius = tokens.corners.actionRadiusDp.dp
    val nestedSurface = remember(colors.slot, colors.accent, tokens.env.isNight, tokens.env.isEInk) {
        Color(
            SurfaceHierarchyDerivation.deriveL3ControlColor(
                slotArgb = colors.slot,
                accentArgb = colors.accent.toArgb(),
                isNight = tokens.env.isNight,
                isEInk = tokens.env.isEInk
            )
        )
    }
    return remember(colors, panelRadius, actionRadius, nestedSurface) {
        AppManagementPalette(
            settings = colors,
            miuix = LegadoMiuixPalette(
                accent = colors.accent,
                surface = Color(colors.row),
                surfaceVariant = Color(colors.slot),
                primaryText = colors.primaryText,
                secondaryText = colors.secondaryText,
                danger = colors.danger,
                onAccent = colors.onAccent,
                panelRadius = panelRadius,
                actionRadius = actionRadius,
                nestedSurface = nestedSurface
            )
        )
    }
}

@Composable
fun AppManagementLazyColumn(
    palette: AppManagementPalette,
    modifier: Modifier = Modifier,
    state: androidx.compose.foundation.lazy.LazyListState =
        androidx.compose.foundation.lazy.rememberLazyListState(),
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        AppLayoutTokens.currentPageContentPadding(),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(AppLayoutTokens.currentCardGap()),
    showFastScroller: Boolean = true,
    reserveFastScrollerSpace: Boolean = false,
    content: LazyListScope.() -> Unit
) {
    val fastScrollerSpace = if (showFastScroller && reserveFastScrollerSpace) {
        AppConfig.fastScrollerTouchTargetDp.dp
    } else {
        0.dp
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        LazyColumn(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                // Keep row actions outside the scrollbar's touch target.
                .padding(end = fastScrollerSpace),
            contentPadding = contentPadding,
            verticalArrangement = verticalArrangement,
            content = content
        )
        ComposeLazyListFastScroller(
            state = state,
            enabled = showFastScroller,
            modifier = Modifier.align(Alignment.CenterEnd),
            touchTargetWidth = AppConfig.fastScrollerTouchTargetDp.dp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppManagementCard(
    palette: AppManagementPalette,
    modifier: Modifier = Modifier,
    insidePadding: androidx.compose.foundation.layout.PaddingValues? = null,
    enabled: Boolean = true,
    drawPanelImage: Boolean = true,
    /**
     * 是否允许把卡片底换成壁纸域玻璃。默认跟随 [LocalAppManagementGlassSignature]：
     * 只有列表页（壁纸可见、非墨水屏）会提供签名，弹窗与不透明页面保持主题实底。
     * 对话框内的卡片必须显式传 false——弹窗根视图不是屏幕，按页面口径采样会错位。
     */
    glassSurface: Boolean = true,
    glassSignature: String? = LocalAppManagementGlassSignature.current,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    outerPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val panelRadiusPx = palette.settings.panelRadiusPx
    val panelRadiusDp = with(density) { panelRadiusPx.toDp() }
    val resolvedInsidePadding = insidePadding ?: PaddingValues(
        horizontal = AppLayoutTokens.concentricCardHorizontalPadding(panelRadiusDp),
        vertical = AppLayoutTokens.currentCardPaddingVertical()
    )
    val panelImage = if (drawPanelImage) {
        remember(context, panelRadiusPx, palette.settings.themeSignature) {
            UiCorner.panelImageDrawable(context, panelRadiusPx)
        }
    } else {
        null
    }
    val hapticView = rememberHapticView()
    val hapticLongClick = onLongClick?.let { callback ->
        {
            hapticView.performLongPressHaptic()
            callback()
        }
    }
    val clickableModifier = when {
        onClick != null && hapticLongClick != null -> Modifier.combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = hapticLongClick
        )
        onClick != null -> Modifier.clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
        // 只有长按（例如集合封面删图）也要能触发，combinedClickable 的 onClick 不可为空
        hapticLongClick != null -> Modifier.combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = {},
            onLongClick = hapticLongClick
        )
        else -> Modifier
    }
    val solidBackground = Modifier.appSettingPanelBackground(
        normalColor = if (pressed) palette.settings.rowPressed else palette.settings.row,
        panelImage = panelImage.takeIf { drawPanelImage },
        borderColor = palette.settings.border,
        radiusPx = panelRadiusPx
    )
    val outerModifier = modifier
        .fillMaxWidth()
        .padding(outerPadding)
    if (glassSurface && glassSignature != null) {
        val shape = RoundedCornerShape(panelRadiusDp)
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = panelRadiusPx,
            configSignature = glassSignature,
            requireWallpaperHost = true,
            modifier = outerModifier.clip(shape),
            fallback = solidBackground
        ) {
            CompositionLocalProvider(LocalMiuixContainerSurfaceColor provides Color.Unspecified) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 玻璃 drawable 没有按下态，用主题行按下色叠在玻璃之上保留触摸反馈
                        .background(
                            if (pressed) Color(palette.settings.rowPressed) else Color.Transparent
                        )
                        .then(clickableModifier)
                        .padding(resolvedInsidePadding),
                    content = content
                )
            }
        }
    } else {
        CompositionLocalProvider(LocalMiuixContainerSurfaceColor provides Color(palette.settings.row)) {
            Column(
                modifier = outerModifier
                    .then(solidBackground)
                    .then(clickableModifier)
                    .padding(resolvedInsidePadding),
                content = content
            )
        }
    }
}

@Composable
fun AppManagementListRow(
    title: String,
    palette: AppManagementPalette,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    selectionVisible: Boolean = true,
    animatedSelection: Boolean = false,
    reserveSelectionSlot: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
    switchChecked: Boolean? = null,
    onSwitchChange: ((Boolean) -> Unit)? = null,
    titleMaxLines: Int = 2,
    subtitleMaxLines: Int = 1,
    minHeight: Dp = 0.dp,
    drawPanelImage: Boolean = true,
    glassSurface: Boolean = true,
    glassSignature: String? = LocalAppManagementGlassSignature.current,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    moreActions: List<AppManagementMenuAction> = emptyList(),
    onDelete: (() -> Unit)? = null,
    moreIndicatorColor: Color? = null,
    headerContent: (@Composable ColumnScope.() -> Unit)? = null,
    trailingBeforeSwitch: (@Composable RowScope.() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    outerPadding: PaddingValues = PaddingValues(0.dp)
) {
    AppManagementCard(
        palette = palette,
        modifier = modifier.fillMaxWidth(),
        insidePadding = PaddingValues(
            horizontal = AppLayoutTokens.currentCardPaddingHorizontal(),
            vertical = AppLayoutTokens.currentCardPaddingVertical()
        ),
        drawPanelImage = drawPanelImage,
        glassSurface = glassSurface,
        glassSignature = glassSignature,
        onClick = onClick,
        onLongClick = onLongClick,
        outerPadding = outerPadding
    ) {
        headerContent?.invoke(this)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (minHeight > 0.dp) {
                        Modifier.defaultMinSize(minHeight = minHeight)
                    } else {
                        Modifier
                    }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingContent?.invoke()
            AppManagementSelectionSlot(
                visible = selectionVisible && onToggleSelection != null,
                animated = animatedSelection,
                reserveSpace = reserveSelectionSlot,
                selected = selected,
                palette = palette,
                onToggleSelection = onToggleSelection
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 0.dp)
            ) {
                Text(
                    text = title,
                    color = palette.settings.primaryText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    fontFamily = palette.settings.bodyFontFamily,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
                subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        color = palette.settings.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = palette.settings.bodyFontFamily,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = AppLayoutTokens.TextMetaSpacing)
                    )
                }
            }
            trailingBeforeSwitch?.invoke(this)
            if (switchChecked != null && onSwitchChange != null) {
                LegadoMiuixSwitch(
                    checked = switchChecked,
                    onCheckedChange = onSwitchChange,
                    palette = palette.miuix
                )
            }
            onEdit?.let {
                AppManagementIconAction(
                    iconRes = R.drawable.ic_edit,
                    contentDescription = stringResource(R.string.edit),
                    tint = palette.settings.primaryText,
                    onClick = it
                )
            }
            if (moreActions.isNotEmpty()) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppManagementMoreActionButton(
                        actionsProvider = { moreActions },
                        palette = palette,
                        contentDescription = stringResource(R.string.more_menu),
                        modifier = Modifier.fillMaxSize()
                    )
                    moreIndicatorColor?.let { color ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }
            } else {
                onMore?.let {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppManagementIconAction(
                            iconRes = R.drawable.ic_more_vert,
                            contentDescription = stringResource(R.string.more_menu),
                            tint = palette.settings.primaryText,
                            onClick = it
                        )
                        moreIndicatorColor?.let { color ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        }
                    }
                }
            }
            onDelete?.let {
                AppManagementIconAction(
                    iconRes = R.drawable.ic_outline_delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = palette.settings.danger,
                    onClick = it
                )
            }
        }
    }
}

@Composable
private fun AppManagementSelectionSlot(
    visible: Boolean,
    animated: Boolean,
    reserveSpace: Boolean,
    selected: Boolean,
    palette: AppManagementPalette,
    onToggleSelection: (() -> Unit)?
) {
    if (!animated && !reserveSpace && !visible) {
        return
    }
    val targetWidth = if (visible || reserveSpace) 36.dp else 0.dp
    val width by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs),
        label = "managementSelectionSlotWidth"
    )
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs),
        label = "managementSelectionSlot"
    )
    Box(
        modifier = Modifier.width(if (animated) width else targetWidth),
        contentAlignment = Alignment.CenterStart
    ) {
        if (visible || progress > 0.01f) {
            AppManagementCheckbox(
                selected = selected,
                palette = palette,
                onToggleSelection = onToggleSelection.takeIf { visible },
                modifier = Modifier.graphicsLayer {
                    alpha = if (animated) progress else 1f
                    translationX = if (animated) (1f - progress) * -8.dp.toPx() else 0f
                }
            )
        }
    }
}

@Composable
private fun AppManagementCheckbox(
    selected: Boolean,
    palette: AppManagementPalette,
    onToggleSelection: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val checkedProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = AppMotionTokens.currentTween(AppMotionTokens.FastMs),
        label = "managementCheckboxChecked"
    )
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(MaterialTheme.shapes.small)
            .background(palette.settings.accent.copy(alpha = checkedProgress))
            .border(
                width = AppStrokeTokens.Emphasis,
                color = if (selected) {
                    palette.settings.accent
                } else {
                    palette.settings.secondaryText.copy(alpha = 0.46f)
                },
                shape = MaterialTheme.shapes.small
            )
            .toggleable(
                value = selected,
                enabled = onToggleSelection != null,
                role = Role.Checkbox,
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onToggleSelection?.invoke() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_check),
            contentDescription = null,
            tint = palette.settings.onAccent,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    alpha = checkedProgress
                }
        )
    }
}

@Composable
fun AppManagementMoreActionButton(
    actionsProvider: () -> List<AppManagementMenuAction>,
    palette: AppManagementPalette,
    modifier: Modifier = Modifier,
    iconRes: Int = R.drawable.ic_more_vert,
    contentDescription: String? = null,
    tint: Color = palette.settings.primaryText
) {
    var popupHandle by remember { mutableStateOf<ModernActionPopup.Handle?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            popupHandle?.dismiss()
            popupHandle = null
        }
    }
    AndroidView(
        factory = { context ->
            ImageButton(context).apply {
                val padding = (8 * resources.displayMetrics.density).toInt()
                background = null
                scaleType = ImageView.ScaleType.CENTER
                setPadding(padding, padding, padding, padding)
            }
        },
        update = { button ->
            button.setImageResource(iconRes)
            button.contentDescription = contentDescription
            button.setColorFilter(tint.toArgb())
            button.setOnClickListener { view ->
                val actions = actionsProvider().filter { it.text.isNotBlank() }
                if (actions.isEmpty()) return@setOnClickListener
                popupHandle = ModernActionPopup.show(
                    anchor = view,
                    actions = actions.map { action ->
                        ModernActionPopup.Action(
                            title = action.text.toString(),
                            checked = action.checked,
                            enabled = action.enabled,
                            invoke = action.onClick
                        )
                    },
                    previousPopup = popupHandle
                )
            }
        },
        modifier = modifier.size(36.dp)
    )
}

@Composable
fun AppManagementIconAction(
    iconRes: Int,
    contentDescription: String?,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(36.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.42f),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun AppManagementIconAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(36.dp),
        content = content
    )
}

@Composable
fun AppSettingSectionTitle(
    title: CharSequence?,
    palette: AppSettingPalette,
    modifier: Modifier = Modifier,
    collapsible: Boolean = false,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
    inCard: Boolean = true
) {
    if (title.isNullOrBlank()) return
    val horizontalPad = if (inCard) {
        AppLayoutTokens.RowPaddingHorizontal
    } else {
        AppLayoutTokens.SectionTitleOutsideHorizontal
    }
    val topPad = if (inCard) 16.dp else 8.dp
    val bottomPad = if (inCard) 8.dp else 6.dp
    if (!collapsible || onToggle == null) {
        Text(
            text = title.toString(),
            color = palette.accent,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            fontFamily = palette.titleFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
                .fillMaxWidth()
                .padding(start = horizontalPad, top = topPad, end = horizontalPad, bottom = bottomPad)
        )
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                // 不标 Button 时 TalkBack 只念「文本」，用户不知道可点；
                // 展开/收起状态由行尾文字表达，这里补的是可交互语义
                role = Role.Button,
                onClick = onToggle
            )
            .padding(
                start = horizontalPad,
                top = if (inCard) 12.dp else topPad,
                end = horizontalPad,
                bottom = bottomPad
            )
    ) {
        Text(
            text = title.toString(),
            color = palette.accent,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            fontFamily = palette.titleFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(if (expanded) R.string.collapse else R.string.expand),
            color = palette.accent,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            painter = painterResource(
                if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more
            ),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
    }
}

fun Modifier.appSettingPanelBackground(
    normalColor: Int,
    panelImage: Drawable?,
    borderColor: Int?,
    radiusPx: Float
): Modifier {
    return drawWithCache {
        val clampedRadius = radiusPx.coerceIn(0f, minOf(size.width, size.height) / 2f)
        val fillPath = Path().apply {
            addRoundRect(RectF(0f, 0f, size.width, size.height), clampedRadius, clampedRadius, Path.Direction.CW)
        }
        val strokeWidth = 1f
        val inset = strokeWidth / 2f
        val strokeRadius = (clampedRadius - inset).coerceAtLeast(0f)
        val strokePath = Path().apply {
            addRoundRect(
                RectF(
                    inset,
                    inset,
                    (size.width - inset).coerceAtLeast(inset),
                    (size.height - inset).coerceAtLeast(inset)
                ),
                strokeRadius,
                strokeRadius,
                Path.Direction.CW
            )
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = normalColor
        }
        val strokePaint = borderColor?.let { color ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                this.color = color
            }
        }
        onDrawBehind {
            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas
                nativeCanvas.drawPath(fillPath, fillPaint)
                panelImage?.let { drawable ->
                    drawable.bounds = Rect(0, 0, size.width.toInt(), size.height.toInt())
                    drawable.draw(nativeCanvas)
                }
                strokePaint?.let { nativeCanvas.drawPath(strokePath, it) }
            }
        }
    }
}

fun Modifier.appSettingRowDecoration(
    pressed: Boolean,
    pressedColor: Int,
    dividerColor: Color,
    showDivider: Boolean,
    radiusPx: Float,
    isFirst: Boolean = false,
    isLast: Boolean,
    danger: Boolean = false,
    dangerColor: Color = Color.Transparent,
    /**
     * 从搜索结果深链跳进来时，给目标行打的临时底色。
     * 传 Color.Transparent 表示不高亮；透明度由调用方做动画，这里只负责绘制。
     */
    highlightColor: Color = Color.Transparent
): Modifier {
    return drawWithCache {
        val path = Path()
        val rect = RectF(0f, 0f, size.width, size.height)
        val top = if (isFirst) radiusPx else 0f
        val bottom = if (isLast) radiusPx else 0f
        path.addRoundRect(
            rect,
            floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom),
            Path.Direction.CW
        )
        val pressedPaint = if (pressed) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = pressedColor
            }
        } else {
            null
        }
        val dangerPaint = if (danger) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = dangerColor.copy(alpha = 0.10f).toArgb()
            }
        } else {
            null
        }
        val highlightPaint = if (highlightColor.alpha > 0f) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = highlightColor.toArgb()
            }
        } else {
            null
        }
        val dividerInset = 16.dp.toPx()
        onDrawBehind {
            if (dangerPaint != null || pressedPaint != null || highlightPaint != null) {
                drawIntoCanvas { canvas ->
                    val nativeCanvas = canvas.nativeCanvas
                    highlightPaint?.let { nativeCanvas.drawPath(path, it) }
                    dangerPaint?.let { nativeCanvas.drawPath(path, it) }
                    pressedPaint?.let { nativeCanvas.drawPath(path, it) }
                }
            }
            if (showDivider) {
                val y = size.height - 1f
                drawLine(
                    color = dividerColor,
                    start = Offset(dividerInset, y),
                    end = Offset(size.width - dividerInset, y),
                    strokeWidth = 1f
                )
            }
        }
    }
}
