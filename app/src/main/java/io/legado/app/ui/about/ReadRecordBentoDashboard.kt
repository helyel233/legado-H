package io.legado.app.ui.about

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.rememberResolvedThemeTokens
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.glass.GlassSurfaceCard
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppLayoutTokens
import io.legado.app.ui.widget.compose.AppSpringTier
import io.legado.app.ui.widget.compose.AppSpringTokens
import io.legado.app.ui.widget.compose.AppStrokeTokens
import io.legado.app.ui.widget.compose.LocalLegadoTokens
import java.time.format.TextStyle
import java.util.Locale

/**
 * 阅读记录非对称两列 Bento 仪表盘：
 * - 左大卡：今日/所选日阅读时长 + 本月累计 + 近 7 日趋势柱状图（温和弹簧生长，墨水屏降级为静态实心柱）；
 * - 右上小卡：连续阅读天数；
 * - 右下小卡：近 7 日日均时长与已读书籍数。
 */
@Composable
internal fun ReadRecordBentoDashboard(
    ui: ReadRecordBentoUi,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val themeUiPalette = rememberThemeUiPalette()
    val glassSignature = rememberGlassConfigSignature()
    val tokens = LocalLegadoTokens.current ?: rememberResolvedThemeTokens()
    val isEInk = tokens.env.isEInk || AppConfig.isEInkMode

    val primaryText = Color(tokens.colors.titleTextArgb)
    val secondaryText = Color(tokens.colors.secondaryTextArgb)
    val accentColor = Color(tokens.colors.accentArgb)
    val dividerColor = Color(tokens.colors.dividerArgb)
    val surfaceColor = Color(UiCorner.surfaceColor(themeUiPalette.cardColor))
    val cornerRadiusDp = with(density) { UiCorner.panelRadius(context).toDp() }
    val titleFont = remember(context, themeUiPalette.signature) { FontFamily(context.titleTypeface()) }
    val bodyFont = remember(context, themeUiPalette.signature) { FontFamily(context.uiTypeface()) }

    val placeholder = stringResource(R.string.read_record_placeholder)
    val todayLabel = stringResource(
        if (ui.isTodaySelected) R.string.read_record_today_label else R.string.read_record_selected_day_label
    )
    val todayValue = remember(context, ui.hasDailyStats, ui.todayMillis, placeholder) {
        if (ui.hasDailyStats) formatReadRecordDuring(context, ui.todayMillis) else placeholder
    }
    val monthValue = remember(context, ui.hasDailyStats, ui.monthMillis, placeholder) {
        if (ui.hasDailyStats) formatReadRecordDuring(context, ui.monthMillis) else placeholder
    }
    val totalValue = remember(context, ui.totalMillis) {
        formatReadRecordDuring(context, ui.totalMillis)
    }
    val avgValue = remember(context, ui.hasDailyStats, ui.sevenDayAvgMillis, placeholder) {
        if (ui.hasDailyStats) formatReadRecordDuring(context, ui.sevenDayAvgMillis) else placeholder
    }
    val monthAndTotalText = "${stringResource(R.string.read_record_bento_month_inline, monthValue)} · ${stringResource(R.string.read_record_total_label)} $totalValue"
    val booksAndActiveText = if (ui.activeDays > 0) {
        "${stringResource(R.string.read_record_bento_books_value, ui.readBookCount)} · ${stringResource(R.string.read_record_active_days_value, ui.activeDays)}"
    } else {
        stringResource(R.string.read_record_bento_books_value, ui.readBookCount)
    }
    val cardGap = AppLayoutTokens.currentCardGap()

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compactStacked = density.fontScale >= 1.3f || maxWidth < 340.dp
        if (compactStacked) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(cardGap)
            ) {
                BentoHeroTrendCard(
                    todayLabel = todayLabel,
                    todayValue = todayValue,
                    monthAndTotalText = monthAndTotalText,
                    bars = ui.bars,
                    cornerRadiusDp = cornerRadiusDp,
                    surfaceColor = surfaceColor,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accentColor = accentColor,
                    dividerColor = dividerColor,
                    titleFont = titleFont,
                    bodyFont = bodyFont,
                    glassSignature = glassSignature,
                    isEInk = isEInk,
                    fillHeight = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(cardGap)
                ) {
                    BentoStreakCard(
                        streakDays = ui.streakDays,
                        cornerRadiusDp = cornerRadiusDp,
                        surfaceColor = surfaceColor,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accentColor = accentColor,
                        titleFont = titleFont,
                        bodyFont = bodyFont,
                        glassSignature = glassSignature,
                        isEInk = isEInk,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    BentoAvgCard(
                        avgValue = avgValue,
                        booksAndActiveText = booksAndActiveText,
                        cornerRadiusDp = cornerRadiusDp,
                        surfaceColor = surfaceColor,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        titleFont = titleFont,
                        bodyFont = bodyFont,
                        glassSignature = glassSignature,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(cardGap)
            ) {
                BentoHeroTrendCard(
                    todayLabel = todayLabel,
                    todayValue = todayValue,
                    monthAndTotalText = monthAndTotalText,
                    bars = ui.bars,
                    cornerRadiusDp = cornerRadiusDp,
                    surfaceColor = surfaceColor,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accentColor = accentColor,
                    dividerColor = dividerColor,
                    titleFont = titleFont,
                    bodyFont = bodyFont,
                    glassSignature = glassSignature,
                    isEInk = isEInk,
                    fillHeight = true,
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(cardGap)
                ) {
                    BentoStreakCard(
                        streakDays = ui.streakDays,
                        cornerRadiusDp = cornerRadiusDp,
                        surfaceColor = surfaceColor,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accentColor = accentColor,
                        titleFont = titleFont,
                        bodyFont = bodyFont,
                        glassSignature = glassSignature,
                        isEInk = isEInk,
                        modifier = Modifier.fillMaxWidth()
                    )
                    BentoAvgCard(
                        avgValue = avgValue,
                        booksAndActiveText = booksAndActiveText,
                        cornerRadiusDp = cornerRadiusDp,
                        surfaceColor = surfaceColor,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        titleFont = titleFont,
                        bodyFont = bodyFont,
                        glassSignature = glassSignature,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoHeroTrendCard(
    todayLabel: String,
    todayValue: String,
    monthAndTotalText: String,
    bars: List<ReadRecordBentoDayBar>,
    cornerRadiusDp: Dp,
    surfaceColor: Color,
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color,
    dividerColor: Color,
    titleFont: FontFamily,
    bodyFont: FontFamily,
    glassSignature: String,
    isEInk: Boolean,
    fillHeight: Boolean,
    modifier: Modifier = Modifier
) {
    GlassSurfaceCard(
        modifier = modifier,
        cornerRadius = cornerRadiusDp,
        fillColor = surfaceColor,
        contentColor = primaryText,
        insidePadding = PaddingValues(16.dp),
        configSignature = glassSignature
    ) {
        Text(
            text = todayLabel,
            color = secondaryText,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = bodyFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = todayValue,
            color = primaryText,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = titleFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = monthAndTotalText,
            color = secondaryText,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = bodyFont,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (fillHeight) {
            Spacer(modifier = Modifier.weight(1f, fill = true))
        }
        Spacer(modifier = Modifier.height(14.dp))
        BentoSevenDayTrendBars(
            bars = bars,
            accentColor = accentColor,
            trackColor = dividerColor.copy(alpha = if (isEInk) 0.55f else 0.35f),
            labelColor = secondaryText,
            selectedLabelColor = primaryText,
            bodyFont = bodyFont,
            isEInk = isEInk
        )
    }
}

@Composable
private fun BentoStreakCard(
    streakDays: Int,
    cornerRadiusDp: Dp,
    surfaceColor: Color,
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color,
    titleFont: FontFamily,
    bodyFont: FontFamily,
    glassSignature: String,
    isEInk: Boolean,
    modifier: Modifier = Modifier
) {
    GlassSurfaceCard(
        modifier = modifier,
        cornerRadius = cornerRadiusDp,
        fillColor = surfaceColor,
        contentColor = primaryText,
        insidePadding = PaddingValues(14.dp),
        configSignature = glassSignature
    ) {
        Text(
            text = stringResource(R.string.read_record_bento_streak_label),
            color = secondaryText,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = bodyFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.read_record_bento_streak_value, streakDays),
            color = if (streakDays > 0 && !isEInk) accentColor else primaryText,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = titleFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(
                if (streakDays > 0) {
                    R.string.read_record_bento_streak_keep
                } else {
                    R.string.read_record_bento_streak_start
                }
            ),
            color = secondaryText,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = bodyFont,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BentoAvgCard(
    avgValue: String,
    booksAndActiveText: String,
    cornerRadiusDp: Dp,
    surfaceColor: Color,
    primaryText: Color,
    secondaryText: Color,
    titleFont: FontFamily,
    bodyFont: FontFamily,
    glassSignature: String,
    modifier: Modifier = Modifier
) {
    GlassSurfaceCard(
        modifier = modifier,
        cornerRadius = cornerRadiusDp,
        fillColor = surfaceColor,
        contentColor = primaryText,
        insidePadding = PaddingValues(14.dp),
        configSignature = glassSignature
    ) {
        Text(
            text = stringResource(R.string.read_record_bento_avg_label),
            color = secondaryText,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = bodyFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = avgValue,
            color = primaryText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            fontFamily = titleFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = booksAndActiveText,
            color = secondaryText,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = bodyFont,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BentoSevenDayTrendBars(
    bars: List<ReadRecordBentoDayBar>,
    accentColor: Color,
    trackColor: Color,
    labelColor: Color,
    selectedLabelColor: Color,
    bodyFont: FontFamily,
    isEInk: Boolean
) {
    val springSpec = AppSpringTokens.current<Float>(AppSpringTier.Gentle, disabled = isEInk)
    val animatedFractions = List(ReadRecordBentoPolicy.TREND_DAYS) { index ->
        val fraction by animateFloatAsState(
            targetValue = bars.getOrNull(index)?.fraction ?: 0f,
            animationSpec = springSpec,
            label = "bento_bar_$index"
        )
        fraction
    }
    val strokeWidthDp = AppStrokeTokens.current(AppStrokeTokens.Standard)
    val locale = Locale.getDefault()

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp) // ui-token-ignore: fixed-decoration
        ) {
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * 0.46f).coerceIn(4.dp.toPx(), 14.dp.toPx())
            val cornerPx = if (isEInk) 0f else barWidth * 0.45f
            val minActiveHeight = 5.dp.toPx()
            val minEmptyHeight = 3.dp.toPx()
            val eInkStrokePx = strokeWidthDp.toPx()

            bars.forEachIndexed { index, bar ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f
                val fraction = animatedFractions[index].coerceIn(0f, 1f)
                val barHeight = if (bar.readMillis > 0L) {
                    (size.height * fraction).coerceAtLeast(minActiveHeight)
                } else {
                    minEmptyHeight
                }
                val top = (size.height - barHeight).coerceAtLeast(0f)
                val fill = when {
                    bar.readMillis <= 0L -> trackColor
                    isEInk -> selectedLabelColor
                    bar.isSelectedDay -> accentColor
                    else -> accentColor.copy(alpha = 0.52f)
                }
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
                if (isEInk && bar.isSelectedDay) {
                    drawRoundRect(
                        color = selectedLabelColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = eInkStrokePx)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { bar ->
                val shortName = remember(bar.dayOfWeek, locale) {
                    bar.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
                }
                Text(
                    text = shortName,
                    color = if (bar.isSelectedDay) selectedLabelColor else labelColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (bar.isSelectedDay) FontWeight.SemiBold else FontWeight.Normal,
                    fontFamily = bodyFont,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
