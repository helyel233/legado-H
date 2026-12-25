package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.book.info.compose.loadCoverThemeColor
import io.legado.app.ui.book.info.compose.peekCachedCoverThemeColor
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.widget.compose.AppHapticType
import io.legado.app.ui.widget.compose.AppStrokeTokens
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import io.legado.app.ui.widget.compose.isTactileMotionDisabled
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.rememberSemanticHaptic
import io.legado.app.ui.widget.compose.tactilePressScale
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.CoverImageView

/**
 * 书架顶部「最近在读」焦点续读卡：
 * - 非 E-Ink 下使用光学通透玻璃底座 + 单卡片封面环境光晕（Q6 严格限定单焦点面）；
 * - E-Ink 下退化为高对比度实底线框卡，关闭按压缩放、震动与封面环境光。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookshelfHeroSpotlightCard(
    hero: BookshelfHeroUi,
    glassSignature: String,
    onResumeClick: (BookshelfBookItemUi) -> Unit,
    onLongClick: (BookshelfBookItemUi) -> Unit,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null
) {
    val context = LocalContext.current
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val themePalette = rememberThemeUiPalette()
    val dialogStyle = rememberAppDialogStyle()
    val isEInk = tokens.env.isEInk
    val isDark = tokens.env.isNight
    val cardScope = tokens.bookshelfCard
    val cardRadius = cardScope.panelRadiusDp.coerceAtLeast(12f).dp
    val actionCorner = cardScope.actionRadiusDp.coerceAtLeast(4f).dp
    val surfaceFill = Color(cardScope.resolveSurfaceColorIfActive(themePalette.cardColor, isEInk))
    val primaryText = Color(tokens.colors.titleTextArgb)
    val secondaryText = Color(tokens.colors.secondaryTextArgb)
    val accentColor = Color(tokens.colors.accentArgb)
    val titleFontFamily = remember(context, tokens.paletteSignature) {
        FontFamily(context.titleTypeface())
    }
    val bodyFontFamily = remember(context, tokens.paletteSignature) {
        FontFamily(context.uiTypeface())
    }
    val appearanceVersion = LocalBookshelfAppearanceVersion.current
    val coverRequest = remember(hero.item.display, appearanceVersion) {
        hero.item.display.toCoverRequest()
    }
    val shouldExtractCover = !isEInk &&
        !(AppConfig.useDefaultCover && !coverRequest.forcePath) &&
        !coverRequest.path.isNullOrBlank()
    val cachedExtracted = if (shouldExtractCover) {
        peekCachedCoverThemeColor(coverRequest.path)
    } else {
        null
    }
    var ambientArgb by remember(coverRequest.path, shouldExtractCover, tokens.colors.accentArgb, isDark) {
        mutableIntStateOf(
            BookCoverCraftPolicy.sanitizeAmbientGlowArgb(
                extractedArgb = cachedExtracted,
                fallbackAccentArgb = tokens.colors.accentArgb,
                isDark = isDark
            )
        )
    }
    LaunchedEffect(coverRequest.path, coverRequest.sourceOrigin, shouldExtractCover, tokens.colors.accentArgb, isDark) {
        if (shouldExtractCover && cachedExtracted == null) {
            val extracted = loadCoverThemeColor(
                context = context,
                coverPath = coverRequest.path,
                sourceOrigin = coverRequest.sourceOrigin,
                loadOnlyWifi = AppConfig.loadCoverOnlyWifi
            )
            ambientArgb = BookCoverCraftPolicy.sanitizeAmbientGlowArgb(
                extractedArgb = extracted,
                fallbackAccentArgb = tokens.colors.accentArgb,
                isDark = isDark
            )
        }
    }
    val tactileDisabled = isEInk || isTactileMotionDisabled()
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberSemanticHaptic()
    val cardModifier = modifier
        .fillMaxWidth()
        .tactilePressScale(
            interactionSource = interactionSource,
            pressedScale = 0.975f,
            enabled = !isEInk
        )
        .combinedClickable(
            interactionSource = interactionSource,
            indication = if (tactileDisabled) LocalIndication.current else null,
            hapticFeedbackEnabled = false,
            onClick = { onResumeClick(hero.item) },
            onLongClick = {
                haptic(AppHapticType.Threshold)
                onLongClick(hero.item)
            }
        )
    if (isEInk) {
        Surface(
            modifier = cardModifier,
            shape = RoundedCornerShape(cardRadius),
            color = Color(themePalette.cardColor),
            contentColor = primaryText,
            border = BorderStroke(AppStrokeTokens.Standard, primaryText.copy(alpha = 0.65f)),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            HeroSpotlightContent(
                hero = hero,
                isEInk = true,
                actionCorner = actionCorner,
                primaryText = primaryText,
                secondaryText = secondaryText,
                accentColor = accentColor,
                titleFontFamily = titleFontFamily,
                bodyFontFamily = bodyFontFamily,
                buttonPalette = dialogStyle.toMiuixPalette(),
                fragment = fragment,
                lifecycle = lifecycle,
                onResumeClick = onResumeClick
            )
        }
    } else {
        GlassSurfaceCard(
            modifier = cardModifier,
            cornerRadius = cardRadius,
            fillColor = surfaceFill,
            contentColor = primaryText,
            insidePadding = PaddingValues(0.dp),
            screenAligned = false,
            configSignature = glassSignature
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(ambientArgb).copy(alpha = if (isDark) 0.22f else 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                HeroSpotlightContent(
                    hero = hero,
                    isEInk = false,
                    actionCorner = actionCorner,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accentColor = accentColor,
                    titleFontFamily = titleFontFamily,
                    bodyFontFamily = bodyFontFamily,
                    buttonPalette = dialogStyle.toMiuixPalette(),
                    fragment = fragment,
                    lifecycle = lifecycle,
                    onResumeClick = onResumeClick
                )
            }
        }
    }
}

@Composable
private fun HeroSpotlightContent(
    hero: BookshelfHeroUi,
    isEInk: Boolean,
    actionCorner: Dp,
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color,
    titleFontFamily: FontFamily,
    bodyFontFamily: FontFamily,
    buttonPalette: LegadoMiuixPalette,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    onResumeClick: (BookshelfBookItemUi) -> Unit
) {
    val display = hero.item.display
    val progressSummary = if (hero.remainingChapters > 0) {
        "${hero.progressPercentText} · ${stringResource(R.string.bookshelf_hero_remaining_chapters, hero.remainingChapters)}"
    } else {
        hero.progressPercentText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookshelfComposeCover(
            item = hero.item,
            modifier = Modifier
                .width(68.dp)
                .aspectRatio(0.75f)
                .bookSpineRealismOverlay(
                    enabled = !isEInk,
                    cornerRadius = CoverImageView.CoverStyle.LIST.radiusDp.dp
                ),
            fragment = fragment,
            lifecycle = lifecycle,
            fillBounds = true,
            style = CoverImageView.CoverStyle.LIST
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.bookshelf_hero_continue_reading),
                color = accentColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                fontFamily = bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = display.name,
                color = primaryText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = titleFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            display.durChapterTitle?.takeIf { it.isNotBlank() }?.let { chapterTitle ->
                Text(
                    text = chapterTitle,
                    color = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            BookCoverProgressMicroBar(
                progress = hero.progressFraction,
                accentColor = accentColor,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = progressSummary,
                    color = secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = bodyFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                LegadoMiuixActionButton(
                    text = stringResource(R.string.bookshelf_hero_resume),
                    palette = buttonPalette,
                    onClick = { onResumeClick(hero.item) },
                    primary = true,
                    minWidth = 72.dp,
                    minHeight = 36.dp,
                    insidePadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    cornerRadius = actionCorner
                )
            }
        }
    }
}
