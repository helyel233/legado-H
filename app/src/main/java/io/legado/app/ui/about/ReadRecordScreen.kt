package io.legado.app.ui.about

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.glass.GlassPanel
import io.legado.app.ui.glass.GlassSamplingDomain
import io.legado.app.ui.glass.GlassSurface
import io.legado.app.ui.glass.panelContentBaseColor
import io.legado.app.ui.glass.rememberGlassConfigSignature
import io.legado.app.ui.widget.compose.AppManagementIconAction
import io.legado.app.ui.widget.compose.appSettingPanelBackground
import io.legado.app.ui.widget.compose.rememberHasUsableBgImage
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Date
import java.util.Locale

@Immutable
data class ReadRecordScreenState(
    val dateText: String = "",
    val dateHintText: String = "",
    val showHeader: Boolean = true,
    val componentItems: List<ReadRecordComponentItem> = emptyList(),
    val overviewUi: ReadRecordOverviewUi? = null,
    val bentoUi: ReadRecordBentoUi? = null,
    val heatmapCells: List<ReadHeatmapCell> = emptyList(),
    val heatmapMonthStart: String = "",
    val heatmapMonthCenter: String = "",
    val heatmapMonthEnd: String = "",
    val heatmapEmpty: Boolean = false,
    val recentBooks: List<ReadRecordRecentBookUi> = emptyList(),
    val recentBooksEmpty: Boolean = true,
    val dailyRecords: List<ReadRecordDayUi> = emptyList(),
    val dailyRecordsEmpty: Boolean = true,
    val recentCovers: List<ReadRecordCoverUi> = emptyList(),
    val recentCoversEmpty: Boolean = true,
    val rankItems: List<ReadRecordRankUi> = emptyList(),
    val rankEmpty: Boolean = true,
    val rankHasMore: Boolean = false,
    val goalUi: ReadRecordGoalUi? = null,
    val chromeVersion: Int = 0,
)

@Composable
fun ReadRecordScreen(
    state: ReadRecordScreenState,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 0.dp,
    applyStatusBarPaddingToHeader: Boolean = false,
    onDateClick: () -> Unit,
    onComponentMenuClick: () -> Unit,
    onRecentBookClick: (Int) -> Unit,
    onRecentBookLongClick: (Int) -> Unit,
    onDailyLongClick: (Int) -> Unit,
    onRecentCoverClick: (Int) -> Unit,
    onRecentCoverLongClick: (Int) -> Unit,
    onRankMoreClick: () -> Unit,
    onRankClick: (Int) -> Unit,
    onRankLongClick: (Int) -> Unit,
    onGoalEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
        val context = LocalContext.current
        val themeUiPalette = rememberThemeUiPalette()
        val glassSignature = rememberGlassConfigSignature()
        val hasUsableBgImage = rememberHasUsableBgImage() && !AppConfig.isEInkMode
        val primaryArgb = context.primaryTextColor
        val secondaryArgb = context.secondaryTextColor
        val accentArgb = context.accentColor
        val primaryText = Color(primaryArgb)
        val secondaryText = Color(secondaryArgb)
        val titleFont = remember(context, themeUiPalette.signature) { FontFamily(context.titleTypeface()) }
        val bodyFont = remember(context, themeUiPalette.signature) { FontFamily(context.uiTypeface()) }
        val headerShadow = remember(hasUsableBgImage, primaryArgb) {
            if (!hasUsableBgImage) {
                null
            } else {
                val shadowColor = if (androidx.core.graphics.ColorUtils.calculateLuminance(primaryArgb) > 0.5) {
                    Color.Black.copy(alpha = 0.70f)
                } else {
                    Color.White.copy(alpha = 0.70f)
                }
                Shadow(color = shadowColor, offset = Offset(1f, 1f), blurRadius = 4f)
            }
        }
        val panelGlassActive = remember(context, glassSignature, state.chromeVersion) {
            GlassSurface.pageGlassAllowed(context)
        }
        val heatmapBaseColor = remember(themeUiPalette.cardColor, panelGlassActive, state.chromeVersion) {
            panelContentBaseColor(
                panelFillColor = themeUiPalette.cardColor,
                cardGlassActive = panelGlassActive,
                layoutAlpha = UiCorner.layoutAlpha()
            )
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = io.legado.app.ui.widget.compose.AppLayoutTokens.currentDetailHorizontal(),
                    end = io.legado.app.ui.widget.compose.AppLayoutTokens.currentDetailHorizontal(),
                    top = topContentPadding + 12.dp,
                    bottom = bottomContentPadding + 24.dp
                )
        ) {
            if (state.showHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (applyStatusBarPaddingToHeader) it.statusBarsPadding() else it },
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.dateText,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                color = primaryText,
                                fontFamily = titleFont,
                                shadow = headerShadow
                            ),
                            modifier = Modifier.clickable(onClick = onDateClick)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.dateHintText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = secondaryText,
                                fontFamily = bodyFont,
                                shadow = headerShadow
                            )
                        )
                    }
                    AppManagementIconAction(
                        iconRes = R.drawable.ic_more_vert,
                        contentDescription = stringResource(R.string.read_record_customize_components),
                        tint = primaryText,
                        onClick = onComponentMenuClick
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            val enabledItems = state.componentItems.filter { it.enabled }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                enabledItems.forEach { item ->
                    when (item.type) {
                        ReadRecordComponentType.OVERVIEW -> {
                            val bentoUi = state.bentoUi
                            if (bentoUi != null) {
                                ReadRecordBentoDashboard(ui = bentoUi)
                            } else {
                                state.overviewUi?.let { ui ->
                                    ReadRecordOverviewCard(ui = ui)
                                }
                            }
                        }

                        ReadRecordComponentType.HEATMAP -> {
                            ReadRecordPanelCard(
                                cardColor = themeUiPalette.cardColor,
                                themeSignature = themeUiPalette.signature,
                                glassSignature = glassSignature
                            ) {
                                Text(
                                    text = stringResource(R.string.read_record_heatmap),
                                    color = primaryText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = titleFont
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.read_record_heatmap_range),
                                    color = secondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = bodyFont
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.heatmapMonthStart,
                                        color = secondaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = bodyFont,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = state.heatmapMonthCenter,
                                        color = secondaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = bodyFont,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = state.heatmapMonthEnd,
                                        color = secondaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = bodyFont,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                AndroidView(
                                    factory = { ctx -> ReadHeatmapView(ctx) },
                                    update = { view ->
                                        view.submit(state.heatmapCells, accentArgb, heatmapBaseColor)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                )
                                if (state.heatmapEmpty) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.read_record_stats_waiting),
                                        color = secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = bodyFont
                                    )
                                }
                            }
                        }

                        ReadRecordComponentType.RECENT_BOOKS -> {
                            ReadRecordPanelCard(
                                cardColor = themeUiPalette.cardColor,
                                themeSignature = themeUiPalette.signature,
                                glassSignature = glassSignature
                            ) {
                                Text(
                                    text = stringResource(R.string.read_record_recent_books),
                                    color = primaryText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = titleFont
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                ReadRecordRecentBooksList(
                                    items = state.recentBooks,
                                    onClick = onRecentBookClick,
                                    onLongClick = onRecentBookLongClick
                                )
                                if (state.recentBooksEmpty) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.read_record_empty_recent_books),
                                        color = secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = bodyFont
                                    )
                                }
                            }
                        }

                        ReadRecordComponentType.DAILY_RECORDS -> {
                            ReadRecordPanelCard(
                                cardColor = themeUiPalette.cardColor,
                                themeSignature = themeUiPalette.signature,
                                glassSignature = glassSignature
                            ) {
                                Text(
                                    text = stringResource(R.string.read_record_recent_days),
                                    color = primaryText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = titleFont
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                ReadRecordDailyList(
                                    items = state.dailyRecords,
                                    onLongClick = onDailyLongClick
                                )
                                if (state.dailyRecordsEmpty) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.read_record_empty_daily),
                                        color = secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = bodyFont
                                    )
                                }
                            }
                        }

                        ReadRecordComponentType.RECENT_COVERS -> {
                            ReadRecordPanelCard(
                                cardColor = themeUiPalette.cardColor,
                                themeSignature = themeUiPalette.signature,
                                glassSignature = glassSignature
                            ) {
                                Text(
                                    text = stringResource(R.string.read_record_recent_covers),
                                    color = primaryText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = titleFont
                                )
                                if (state.recentCovers.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    ReadRecordCoverRow(
                                        items = state.recentCovers,
                                        onClick = onRecentCoverClick,
                                        onLongClick = onRecentCoverLongClick
                                    )
                                }
                                if (state.recentCoversEmpty) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.read_record_empty_recent_books),
                                        color = secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = bodyFont
                                    )
                                }
                            }
                        }

                        ReadRecordComponentType.READ_RANK -> {
                            ReadRecordPanelCard(
                                cardColor = themeUiPalette.cardColor,
                                themeSignature = themeUiPalette.signature,
                                glassSignature = glassSignature
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.read_record_read_rank),
                                        color = primaryText,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = titleFont,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (state.rankHasMore) {
                                        AppManagementIconAction(
                                            iconRes = R.drawable.ic_arrow_right,
                                            contentDescription = stringResource(R.string.read_record_view_all_rank),
                                            tint = secondaryText,
                                            onClick = onRankMoreClick
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                ReadRecordRankList(
                                    items = state.rankItems,
                                    onClick = onRankClick,
                                    onLongClick = onRankLongClick
                                )
                                if (state.rankEmpty) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.read_record_rank_empty),
                                        color = secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = bodyFont
                                    )
                                }
                            }
                        }

                        ReadRecordComponentType.GOAL_CARD -> {
                            ReadRecordPanelCard(
                                cardColor = themeUiPalette.cardColor,
                                themeSignature = themeUiPalette.signature,
                                glassSignature = glassSignature
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.read_record_goal_card),
                                        color = primaryText,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = titleFont,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AppManagementIconAction(
                                        iconRes = R.drawable.ic_edit,
                                        contentDescription = stringResource(R.string.edit),
                                        tint = secondaryText,
                                        onClick = onGoalEditClick
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                state.goalUi?.let { ui ->
                                    ReadRecordGoalCardContent(ui = ui)
                                }
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun ReadRecordPanelCard(
    cardColor: Int,
    themeSignature: String,
    glassSignature: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    val surfaceColor = UiCorner.surfaceColor(cardColor)
    val borderColor = UiCorner.panelBorderColor(context)
    val radiusPx = UiCorner.panelRadius(context)
    val panelImage = remember(context, radiusPx, themeSignature) {
        UiCorner.panelImageDrawable(context, radiusPx)
    }
    GlassPanel(
        domain = GlassSamplingDomain.WALLPAPER,
        cornerRadiusPx = radiusPx,
        configSignature = glassSignature,
        modifier = Modifier.fillMaxWidth(),
        fallback = Modifier.appSettingPanelBackground(
            normalColor = surfaceColor,
            panelImage = panelImage,
            borderColor = borderColor,
            radiusPx = radiusPx
        ),
        requireWallpaperHost = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content
        )
    }
}

data class ReadRecordDashboard(
    val today: LocalDate,
    val todayTime: Long,
    val monthTime: Long,
    val totalTime: Long,
    val activeDays: Int,
    val heatmapCells: List<ReadHeatmapCell>,
    val recentBooks: List<RecentReadBook>,
    val dailyTimeline: List<DailyReadSummary>,
    val hasDailyStats: Boolean,
    val recentCoverItems: List<ReadRecentVisualItem>,
    val rankItems: List<ReadRecordRankItem>,
    val goalConfig: ReadRecordGoalConfig,
    val readBookCount: Int,
    val latestRecentReadTime: Long,
    val dailyMap: Map<LocalDate, Long> = emptyMap()
)

data class RecentReadBook(
    val book: Book,
    val totalReadTime: Long
)

data class DailyReadSummary(
    val date: LocalDate,
    val readTime: Long
)

internal fun buildReadRecordDashboard(selectedDate: LocalDate): ReadRecordDashboard {
    val today = selectedDate
    val month = YearMonth.from(today)
    val readRecordMap = appDb.readRecordDao.allShow.associateBy { it.bookName }
    val totalTime = appDb.readRecordDao.allTime
    val dailyStats = appDb.readRecordDailyDao.allDesc.mapNotNull { record ->
        runCatching {
            DailyReadSummary(
                date = LocalDate.parse(record.date),
                readTime = record.readTime
            )
        }.getOrNull()
    }.sortedByDescending { it.date }
    val dailyMap = dailyStats.associate { it.date to it.readTime }
    val recentBooks = appDb.readRecentBookDao.recentBooks(6)
        .map { book ->
            RecentReadBook(
                book = book,
                totalReadTime = readRecordMap[book.name]?.readTime ?: 0L
            )
        }
    val heatmapStart = today.minusDays(111)
    val heatmapCells = (0L..111L).map { offset ->
        val date = heatmapStart.plusDays(offset)
        ReadHeatmapCell(date, dailyMap[date] ?: 0L)
    }
    return ReadRecordDashboard(
        today = today,
        todayTime = dailyMap[today] ?: 0L,
        monthTime = dailyStats.filter { YearMonth.from(it.date) == month }.sumOf { it.readTime },
        totalTime = totalTime,
        activeDays = dailyStats.count { it.readTime > 0L },
        heatmapCells = heatmapCells,
        recentBooks = recentBooks,
        dailyTimeline = dailyStats.take(14),
        hasDailyStats = dailyStats.isNotEmpty(),
        recentCoverItems = ReadRecordWidgetStore.loadRecentVisualItems(5),
        rankItems = ReadRecordWidgetStore.buildRankItems(),
        goalConfig = ReadRecordWidgetStore.loadGoalConfig(),
        readBookCount = appDb.readRecordDao.allShow.size,
        latestRecentReadTime = appDb.readRecentBookDao.latestReadTime() ?: 0L,
        dailyMap = dailyMap
    )
}

internal fun ReadRecordDashboard.toOverviewUi(context: Context): ReadRecordOverviewUi {
    val placeholder = context.getString(R.string.read_record_placeholder)
    return ReadRecordOverviewUi(
        todayValue = if (hasDailyStats) formatReadRecordDuring(context, todayTime) else placeholder,
        todayLabel = if (today == LocalDate.now()) {
            context.getString(R.string.read_record_today_label)
        } else {
            context.getString(R.string.read_record_selected_day_label)
        },
        monthValue = if (hasDailyStats) formatReadRecordDuring(context, monthTime) else placeholder,
        monthLabel = context.getString(R.string.read_record_month_label),
        totalValue = formatReadRecordDuring(context, totalTime),
        totalLabel = context.getString(R.string.read_record_total_label),
        activeDaysValue = context.getString(R.string.read_record_active_days_value, activeDays),
        activeDaysLabel = context.getString(R.string.read_record_active_days_label)
    )
}

internal fun ReadRecordDashboard.toBentoUi(): ReadRecordBentoUi {
    val resolvedDailyMap = dailyMap.ifEmpty { heatmapCells.associate { it.date to it.readTime } }
    return ReadRecordBentoPolicy.build(
        today = today,
        dailyMap = resolvedDailyMap,
        monthMillis = monthTime,
        readBookCount = readBookCount,
        hasDailyStats = hasDailyStats,
        isTodaySelected = today == LocalDate.now(),
        totalMillis = totalTime,
        activeDays = activeDays
    )
}

internal fun buildReadRecordGoalUi(
    context: Context,
    goalConfig: ReadRecordGoalConfig,
    todayTime: Long,
    totalTime: Long,
    readBookCount: Int
): ReadRecordGoalUi {
    val todayText = formatReadRecordDuring(context, todayTime)
    val totalText = formatReadRecordDuring(context, totalTime)
    val goalMs = goalConfig.dailyGoalMinutes * 60L * 1000L
    val percent = if (goalMs <= 0L) 0 else ((todayTime * 100) / goalMs).toInt().coerceIn(0, 100)
    return ReadRecordGoalUi(
        userName = goalConfig.userName.orEmpty(),
        avatar = goalConfig.avatar,
        todayText = context.getString(R.string.read_record_goal_today, todayText),
        totalText = context.getString(R.string.read_record_goal_total, totalText),
        booksText = context.getString(R.string.read_record_goal_books, readBookCount),
        progressText = context.getString(
            R.string.read_record_goal_target_progress,
            todayText,
            formatReadRecordDuring(context, goalMs)
        ),
        progressPercent = percent
    )
}

internal fun buildReadRecordRecentBookMeta(
    context: Context,
    book: Book,
    lastOpenFormatter: SimpleDateFormat
): String {
    val parts = mutableListOf<String>()
    book.durChapterTitle?.trim()?.takeIf { it.isNotEmpty() }?.let {
        parts += context.getString(R.string.read_record_current_chapter, it)
    }
    parts += context.getString(
        R.string.read_record_last_open,
        lastOpenFormatter.format(Date(book.durChapterTime))
    )
    return parts.joinToString(" · ")
}

internal fun buildReadRecordDaySubtitle(context: Context, date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> context.getString(R.string.read_record_today_word)
        today.minusDays(1) -> context.getString(R.string.read_record_yesterday_word)
        else -> date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    }
}

internal fun formatReadRecordDuring(context: Context, mss: Long): String {
    val days = mss / (1000 * 60 * 60 * 24)
    val hours = mss % (1000 * 60 * 60 * 24) / (1000 * 60 * 60)
    val minutes = mss % (1000 * 60 * 60) / (1000 * 60)
    val seconds = mss % (1000 * 60) / 1000
    val d = if (days > 0) context.getString(R.string.duration_day, days) else ""
    val h = if (hours > 0) context.getString(R.string.duration_hour, hours) else ""
    val m = if (minutes > 0) context.getString(R.string.duration_minute, minutes) else ""
    val s = if (seconds > 0 && days == 0L && hours == 0L) {
        context.getString(R.string.duration_second, seconds)
    } else {
        ""
    }
    val time = "$d$h$m$s"
    return if (time.isBlank()) context.getString(R.string.duration_zero) else time
}
