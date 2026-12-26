package io.legado.app.ui.about

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.LocalDate

@Immutable
data class ReadRecordBentoDayBar(
    val date: LocalDate,
    val dayOfWeek: DayOfWeek,
    val readMillis: Long,
    val fraction: Float,
    val isSelectedDay: Boolean
)

@Immutable
data class ReadRecordBentoUi(
    val todayMillis: Long,
    val monthMillis: Long,
    val streakDays: Int,
    val sevenDayAvgMillis: Long,
    val readBookCount: Int,
    val hasDailyStats: Boolean,
    val isTodaySelected: Boolean,
    val bars: List<ReadRecordBentoDayBar>,
    val totalMillis: Long = 0L,
    val activeDays: Int = 0
)

/**
 * 零数据库改动的阅读统计 Bento 派生策略：
 * 基于现有日粒度阅读时长映射，计算近 7 天柱状趋势、连续阅读天数与近 7 天日均时长。
 */
object ReadRecordBentoPolicy {

    const val TREND_DAYS = 7

    fun build(
        today: LocalDate,
        dailyMap: Map<LocalDate, Long>,
        monthMillis: Long,
        readBookCount: Int,
        hasDailyStats: Boolean,
        isTodaySelected: Boolean = true,
        totalMillis: Long = 0L,
        activeDays: Int = 0
    ): ReadRecordBentoUi {
        val todayMillis = (dailyMap[today] ?: 0L).coerceAtLeast(0L)
        val safeMonthMillis = monthMillis.coerceAtLeast(0L)
        val safeTotalMillis = totalMillis.coerceAtLeast(0L)
        val safeBookCount = readBookCount.coerceAtLeast(0)
        val safeActiveDays = activeDays.coerceAtLeast(0)

        val rawDays = (TREND_DAYS - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            date to (dailyMap[date] ?: 0L).coerceAtLeast(0L)
        }
        val maxMillis = rawDays.maxOfOrNull { it.second } ?: 0L
        val sevenDayTotal = rawDays.sumOf { it.second }
        val bars = rawDays.map { (date, millis) ->
            val fraction = if (maxMillis > 0L) {
                (millis.toFloat() / maxMillis.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            ReadRecordBentoDayBar(
                date = date,
                dayOfWeek = date.dayOfWeek,
                readMillis = millis,
                fraction = fraction,
                isSelectedDay = date == today
            )
        }

        return ReadRecordBentoUi(
            todayMillis = todayMillis,
            monthMillis = safeMonthMillis,
            streakDays = computeStreakDays(today = today, dailyMap = dailyMap),
            sevenDayAvgMillis = sevenDayTotal / TREND_DAYS.toLong(),
            readBookCount = safeBookCount,
            hasDailyStats = hasDailyStats,
            isTodaySelected = isTodaySelected,
            bars = bars,
            totalMillis = safeTotalMillis,
            activeDays = safeActiveDays
        )
    }

    /**
     * 连续阅读天数：若选中日当天尚未阅读（readTime <= 0），顺延从前一天起算，避免次日清晨归零挫败感。
     */
    fun computeStreakDays(
        today: LocalDate,
        dailyMap: Map<LocalDate, Long>
    ): Int {
        var cursor = if ((dailyMap[today] ?: 0L) > 0L) today else today.minusDays(1)
        var streak = 0
        while ((dailyMap[cursor] ?: 0L) > 0L) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
