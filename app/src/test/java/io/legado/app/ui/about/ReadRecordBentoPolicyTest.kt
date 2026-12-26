package io.legado.app.ui.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadRecordBentoPolicyTest {

    private val baseDate = LocalDate.of(2026, 12, 25)

    @Test
    fun `empty daily map yields zero bars and zero streak`() {
        val ui = ReadRecordBentoPolicy.build(
            today = baseDate,
            dailyMap = emptyMap(),
            monthMillis = 0L,
            readBookCount = 0,
            hasDailyStats = false
        )

        assertEquals(7, ui.bars.size)
        assertTrue(ui.bars.all { it.fraction == 0f && it.readMillis == 0L })
        assertTrue(ui.bars.last().isSelectedDay)
        assertFalse(ui.bars.first().isSelectedDay)
        assertEquals(0, ui.streakDays)
        assertEquals(0L, ui.sevenDayAvgMillis)
        assertFalse(ui.hasDailyStats)
    }

    @Test
    fun `streak counts consecutive days including today and stops at gap`() {
        val daily = mapOf(
            baseDate to 1_800_000L,
            baseDate.minusDays(1) to 3_600_000L,
            baseDate.minusDays(2) to 900_000L,
            baseDate.minusDays(4) to 2_400_000L
        )

        val streak = ReadRecordBentoPolicy.computeStreakDays(baseDate, daily)

        assertEquals(3, streak)
    }

    @Test
    fun `streak preserves yesterday run when today has no reading yet`() {
        val daily = mapOf(
            baseDate to 0L,
            baseDate.minusDays(1) to 1_200_000L,
            baseDate.minusDays(2) to 2_400_000L
        )

        val streak = ReadRecordBentoPolicy.computeStreakDays(baseDate, daily)

        assertEquals(2, streak)
    }

    @Test
    fun `bars normalize relative to seven day max and compute daily average`() {
        val daily = mapOf(
            baseDate.minusDays(6) to 700_000L,
            baseDate.minusDays(3) to 1_400_000L,
            baseDate to 2_800_000L
        )

        val ui = ReadRecordBentoPolicy.build(
            today = baseDate,
            dailyMap = daily,
            monthMillis = 9_000_000L,
            readBookCount = 12,
            hasDailyStats = true,
            isTodaySelected = false
        )

        assertEquals(7, ui.bars.size)
        assertEquals(0.25f, ui.bars[0].fraction, 0.0001f)
        assertEquals(0.50f, ui.bars[3].fraction, 0.0001f)
        assertEquals(1.00f, ui.bars[6].fraction, 0.0001f)
        assertEquals(700_000L, ui.sevenDayAvgMillis)
        assertEquals(9_000_000L, ui.monthMillis)
        assertEquals(12, ui.readBookCount)
        assertFalse(ui.isTodaySelected)
    }
}
