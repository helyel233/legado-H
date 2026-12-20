package io.legado.app.ui.config

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.pkg.ParamStylePreset
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.LegadoSegmentedControl
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.SegmentedControlTone
import io.legado.app.ui.widget.compose.SegmentedOption
import io.legado.app.ui.widget.compose.appSettingPanelBackground
import java.util.Locale

@Composable
internal fun StudioLivePreviewCard(
    palette: AppManagementPalette,
    glassSignature: String?,
    previewCornerScale: Float,
    previewLayoutAlpha: Int,
    isEInkMode: Boolean,
    glassMode: String,
    glassOptions: List<SegmentedOption<String>>,
    glassLevel: Int,
    stylePresetId: String?,
    presetMatched: Boolean,
    paramDirty: Boolean,
    onCornerScaleDrag: (Int) -> Unit,
    onCornerScaleCommit: () -> Unit,
    onLayoutAlphaDrag: (Int) -> Unit,
    onLayoutAlphaCommit: () -> Unit,
    onSelectGlassMode: (String) -> Unit,
    onGlassLevelDrag: (Int) -> Unit,
    onGlassLevelCommit: () -> Unit
) {
    val tokens = LocalLegadoTokens.current
    val previewRadii = remember(previewCornerScale) {
        resolveStudioPreviewRadii(previewCornerScale)
    }
    val alphaFactor = remember(previewLayoutAlpha) {
        resolveStudioPreviewAlphaFactor(previewLayoutAlpha)
    }
    var quickDrawerExpanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val panelRadius = previewRadii.panelRadiusDp.dp
    val panelRadiusPx = with(density) { panelRadius.toPx() }
    val actionRadius = previewRadii.actionRadiusDp.dp
    val innerRadius = previewRadii.innerRadiusDp.dp
    val panelShape = RoundedCornerShape(panelRadius)
    val slotShape = RoundedCornerShape(actionRadius)
    val innerShape = RoundedCornerShape(innerRadius)
    val pillShape = if (previewRadii.isSquare) RoundedCornerShape(0.dp) else CircleShape

    val bgColor = Color(tokens?.colors?.backgroundArgb ?: palette.settings.page.value.toInt())
    val primaryColor = Color(tokens?.colors?.primaryArgb ?: palette.settings.accent.value.toInt())
    val cardColor = Color(tokens?.colors?.cardArgb ?: palette.settings.row)
    val bottomColor = Color(tokens?.colors?.bottomBarArgb ?: palette.settings.bottomBar)
    val accentColor = palette.settings.accent

    val paletteSig = tokens?.paletteSignature
    val themeSig = palette.settings.themeSignature
    val uiFontPath = remember(paletteSig, themeSig) { AppConfig.uiFontPath }
    val titleFontPath = remember(paletteSig, themeSig) { AppConfig.titleFontPath }
    val uiFontState by rememberPinnedPreviewTypeface(uiFontPath)
    val titleFontState by rememberPinnedPreviewTypeface(titleFontPath)
    val bodyFamily = remember(uiFontState.typeface, palette.settings.bodyFontFamily) {
        uiFontState.typeface?.let { FontFamily(it) } ?: palette.settings.bodyFontFamily
    }
    val titleFamily = remember(titleFontState.typeface, palette.settings.titleFontFamily) {
        titleFontState.typeface?.let { FontFamily(it) } ?: palette.settings.titleFontFamily
    }
    val uiFontLabel = remember(uiFontPath, uiFontState) {
        AppearanceKitPolicy.resolveStudioFontLabel(uiFontPath, uiFontState.sourceKind, uiFontState.familyName, uiFontState.displayName)
    }
    val titleFontLabel = remember(titleFontPath, titleFontState) {
        AppearanceKitPolicy.resolveStudioFontLabel(titleFontPath, titleFontState.sourceKind, titleFontState.familyName, titleFontState.displayName)
    }

    val topBarEffectiveAlpha = (0.85f * alphaFactor).coerceIn(0.12f, 1f)
    val effectiveTopBarColor = Color(
        ColorUtils.blendARGB(bgColor.toArgb(), primaryColor.toArgb(), topBarEffectiveAlpha)
    )
    val topBarTitleColor = if (isEInkMode) {
        if (ColorUtils.calculateLuminance(effectiveTopBarColor.toArgb()) > 0.5) Color.Black else Color.White
    } else {
        if (ColorUtils.calculateLuminance(effectiveTopBarColor.toArgb()) > 0.55) {
            palette.settings.primaryText
        } else {
            Color.White.copy(alpha = 0.94f)
        }
    }

    val previewTitleColor = if (isEInkMode) palette.settings.primaryText else palette.settings.accent
    val presetLabel = ParamStylePreset.resolveRuntimePresetLabel(presetMatched, stylePresetId, glassMode)
    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    bgColor.copy(
                        alpha = if (glassSignature != null) 0.35f * alphaFactor else alphaFactor
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.appearance_studio_preview_title),
                        color = previewTitleColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = palette.settings.titleFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (quickDrawerExpanded) "收起快速微调 ▴" else "快速微调 ▾",
                        color = previewTitleColor,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable { quickDrawerExpanded = !quickDrawerExpanded }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = previewTitleColor.copy(alpha = if (presetMatched) 0.12f else 0.16f),
                        // ui-token-ignore: preview-canvas
                        border = BorderStroke(
                            0.6.dp,
                            previewTitleColor.copy(alpha = if (presetMatched) 0.35f else 0.6f)
                        )
                    ) {
                        Text(
                            text = presetLabel,
                            color = previewTitleColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                    if (paramDirty) {
                        Surface(
                            shape = CircleShape,
                            color = palette.settings.divider.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = "未保存微调",
                                color = palette.settings.secondaryText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(slotShape)
                    .background(primaryColor.copy(alpha = topBarEffectiveAlpha))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                    Text(
                        text = "我的书架",
                        color = topBarTitleColor,
                        fontFamily = titleFamily,
                        fontSize = 11.sp, // visual-token-ignore: preview-canvas
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(pillShape)
                            .background(accentColor)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .heightIn(min = 46.dp)
                            .clip(innerShape)
                            .background(accentColor.copy(alpha = (0.28f * alphaFactor).coerceIn(0.08f, 0.5f)))
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(slotShape)
                            .background(cardColor.copy(alpha = (0.88f * alphaFactor).coerceIn(0.12f, 1f)))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "书海漫游 · 第一章",
                            color = palette.settings.primaryText,
                            fontFamily = titleFamily,
                            fontSize = 12.sp, // visual-token-ignore: preview-canvas
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "正文字体效果预览 AaBb 123",
                            color = palette.settings.secondaryText,
                            fontFamily = bodyFamily,
                            fontSize = 10.5.sp, // visual-token-ignore: preview-canvas
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(pillShape)
                        .background(bottomColor.copy(alpha = (0.90f * alphaFactor).coerceIn(0.12f, 1f)))
                )
                val fontStripBg = if (isEInkMode) {
                    Color(palette.settings.row)
                } else {
                    cardColor.copy(alpha = (0.68f * alphaFactor).coerceIn(0.24f, 0.92f))
                }
                val fontStripBorder = if (isEInkMode) {
                    palette.settings.primaryText.copy(alpha = 0.45f)
                } else {
                    palette.settings.divider.copy(alpha = 0.7f)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(slotShape)
                        .background(fontStripBg)
                        // ui-token-ignore: preview-canvas
                        .border(0.6.dp, fontStripBorder, slotShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "标题：$titleFontLabel",
                        color = palette.settings.primaryText,
                        fontFamily = titleFamily,
                        fontSize = 11.sp, // visual-token-ignore: preview-canvas
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(11.dp)
                            .background(fontStripBorder)
                    )
                    Text(
                        text = "正文：$uiFontLabel",
                        color = palette.settings.primaryText,
                        fontFamily = bodyFamily,
                        fontSize = 11.sp, // visual-token-ignore: preview-canvas
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                AnimatedVisibility(visible = quickDrawerExpanded) {
                    val cornerStep = cornerScaleToSliderStep(previewCornerScale)
                    val glassSliderEnabled = isStudioGlassSliderEnabled(isEInkMode, glassMode)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(color = palette.settings.divider, thickness = 0.5.dp)
                        StudioSliderItem(
                            title = stringResource(R.string.ui_corner_scale),
                            valueText = String.format(Locale.US, "%.1fx", previewCornerScale),
                            value = cornerStep,
                            range = 0..30,
                            palette = palette,
                            onValueChange = onCornerScaleDrag,
                            onValueChangeFinished = onCornerScaleCommit
                        )
                        StudioSliderItem(
                            title = stringResource(R.string.ui_layout_alpha),
                            valueText = stringResource(R.string.ui_layout_alpha_value, previewLayoutAlpha),
                            value = previewLayoutAlpha.coerceIn(0, 100),
                            range = 0..100,
                            palette = palette,
                            onValueChange = onLayoutAlphaDrag,
                            onValueChangeFinished = onLayoutAlphaCommit
                        )
                        if (!isEInkMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "材质档位",
                                    color = palette.settings.primaryText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = presetLabel,
                                    color = if (presetMatched) palette.settings.accent else palette.settings.secondaryText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            LegadoSegmentedControl(
                                options = glassOptions,
                                selectedValue = if (presetMatched) stylePresetId.orEmpty() else "",
                                palette = palette.miuix,
                                onSelected = onSelectGlassMode,
                                tone = SegmentedControlTone.SurfaceThumb,
                                fontSize = MaterialTheme.typography.labelSmall.fontSize
                            )
                            if (glassSliderEnabled) {
                                StudioSliderItem(
                                    title = stringResource(R.string.explore_glass_level),
                                    valueText = "$glassLevel%",
                                    value = glassLevel.coerceIn(0, 100),
                                    range = 0..100,
                                    enabled = true,
                                    palette = palette,
                                    onValueChange = onGlassLevelDrag,
                                    onValueChangeFinished = onGlassLevelCommit
                                )
                            }
                        }
                    }
                }
            }
        }
    if (glassSignature != null) {
        GlassPanel(
            domain = GlassSamplingDomain.WALLPAPER,
            cornerRadiusPx = panelRadiusPx,
            configSignature = glassSignature,
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape),
            fallback = Modifier.appSettingPanelBackground(
                normalColor = palette.settings.row,
                borderColor = palette.settings.border,
                panelImage = null,
                radiusPx = panelRadiusPx
            ),
            requireWallpaperHost = true
        ) { body() }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .appSettingPanelBackground(
                    normalColor = palette.settings.row,
                    borderColor = palette.settings.border,
                    panelImage = null,
                    radiusPx = panelRadiusPx
                )
        ) { body() }
    }
}

@Composable
private fun StudioSliderItem(
    title: String,
    valueText: String,
    value: Int,
    range: IntRange,
    palette: AppManagementPalette,
    enabled: Boolean = true,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = if (enabled) palette.settings.primaryText else palette.settings.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                color = if (enabled) palette.settings.accent else palette.settings.secondaryText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        AppThemedStepperSlider(
            value = value,
            range = range,
            onValueChange = onValueChange,
            palette = palette.miuix,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished
        )
    }
}
