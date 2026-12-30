package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class PracticeHeatmapTest {

    @Test
    fun heatmapLevelMapsBoundaryCounts() {
        assertEquals(HeatmapLevel.NONE, HeatmapLevel.fromCompletedChars(-1))
        assertEquals(HeatmapLevel.NONE, HeatmapLevel.fromCompletedChars(0))
        assertEquals(HeatmapLevel.LIGHT, HeatmapLevel.fromCompletedChars(1))
        assertEquals(HeatmapLevel.LIGHT, HeatmapLevel.fromCompletedChars(15))
        assertEquals(HeatmapLevel.MEDIUM, HeatmapLevel.fromCompletedChars(16))
        assertEquals(HeatmapLevel.MEDIUM, HeatmapLevel.fromCompletedChars(30))
        assertEquals(HeatmapLevel.HIGH, HeatmapLevel.fromCompletedChars(31))
        assertEquals(HeatmapLevel.HIGH, HeatmapLevel.fromCompletedChars(120))
    }

    @Test
    fun startOfSundayWeekReturnsSundayForEveryWeekday() {
        assertEquals(
            LocalDate.of(2026, 12, 27),
            PracticeHeatmapBuilder.startOfSundayWeek(LocalDate.of(2026, 12, 27)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 27),
            PracticeHeatmapBuilder.startOfSundayWeek(LocalDate.of(2026, 12, 28)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 27),
            PracticeHeatmapBuilder.startOfSundayWeek(LocalDate.of(2026, 12, 30)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 27),
            PracticeHeatmapBuilder.startOfSundayWeek(LocalDate.of(2027, 1, 2)),
        )
        assertEquals(
            DayOfWeek.SUNDAY,
            PracticeHeatmapBuilder.startOfSundayWeek(LocalDate.of(2026, 11, 15)).dayOfWeek,
        )
    }

    @Test
    fun buildRecentWeeksGridCreates12WeeksMarksFutureAndAggregatesNonFutureOnly() {
        val today = LocalDate.of(2026, 12, 30) // Wednesday
        val pastActive = today.minusDays(3)
        val pastNonGoal = today.minusDays(10)
        val futureDate = today.plusDays(1) // Thursday in same week

        val streaks = mapOf(
            pastActive.toEpochDay() to DailyStreakEntity(pastActive.toEpochDay(), 10, 600_000L, 20, true),
            pastNonGoal.toEpochDay() to DailyStreakEntity(pastNonGoal.toEpochDay(), 0, 120_000L, 8, false),
            futureDate.toEpochDay() to DailyStreakEntity(futureDate.toEpochDay(), 15, 900_000L, 40, true),
        )

        val grid = PracticeHeatmapBuilder.buildRecentWeeksGrid(
            today = today,
            streaksByDay = streaks,
            weekCount = 12,
        )

        assertEquals(12, grid.weeks.size)
        assertTrue(grid.weeks.all { it.days.size == 7 })
        assertEquals(DayOfWeek.SUNDAY, grid.startDate.dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY, grid.endDate.dayOfWeek)
        assertEquals(2, grid.activeDays)
        assertEquals(1, grid.goalMetDays)
        assertEquals(28, grid.totalChars)

        val allCells = grid.weeks.flatMap { it.days }
        val todayCell = allCells.first { it.date == today }
        assertTrue(todayCell.isToday)
        assertFalse(todayCell.isFuture)

        val futureCell = allCells.first { it.date == futureDate }
        assertTrue(futureCell.isFuture)
        assertEquals(0, futureCell.completedChars)
        assertFalse(futureCell.goalMet)
        assertEquals(HeatmapLevel.NONE, futureCell.level)
    }

    @Test
    fun buildRecentWeeksGridSuppressesOverlappingFirstColumnLabel() {
        // 2026-12-30 (Wed) -> 12 weeks starts on 2026-10-11 (Sun), second week starts 2026-10-18
        val noOverlap = PracticeHeatmapBuilder.buildRecentWeeksGrid(
            today = LocalDate.of(2026, 12, 30),
            streaksByDay = emptyMap(),
            weekCount = 12,
        )
        assertEquals("10월", noOverlap.weeks[0].monthLabel)

        // Pick a date whose 12-week window places dayOfMonth == 1 inside column 1 (2026-11-01 is Sunday)
        // Column 0 = 2026-10-25..2026-10-31, Column 1 = 2026-11-01..2026-11-07
        val overlap = PracticeHeatmapBuilder.buildRecentWeeksGrid(
            today = LocalDate.of(2027, 1, 13),
            streaksByDay = emptyMap(),
            weekCount = 12,
        )
        assertNull(overlap.weeks[0].monthLabel)
        assertEquals("11월", overlap.weeks[1].monthLabel)
    }

    @Test
    fun buildFullPeriodGridExtendsToEarliestDateAndLabelsJanuaryWithYear() {
        val today = LocalDate.of(2026, 12, 30)
        val earliest = LocalDate.of(2025, 6, 18) // Older than 52 weeks
        val grid = PracticeHeatmapBuilder.buildFullPeriodGrid(
            today = today,
            earliestDate = earliest,
            streaksByDay = mapOf(
                earliest.toEpochDay() to DailyStreakEntity(earliest.toEpochDay(), 10, 300_000L, 35, true),
            ),
            minWeeks = 52,
        )

        assertTrue(grid.weeks.size > 52)
        assertEquals(PracticeHeatmapBuilder.startOfSundayWeek(earliest), grid.startDate)
        assertTrue(grid.weeks.any { it.monthLabel == "26년 1월" })
        assertEquals(1, grid.activeDays)
        assertEquals(1, grid.goalMetDays)
        assertEquals(35, grid.totalChars)
    }

    @Test
    fun buildMonthGridSeparatesOutOfMonthAndFutureDays() {
        val ym = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 15)
        val prevMonthDay = LocalDate.of(2026, 11, 30)
        val activeDay = LocalDate.of(2026, 12, 10)
        val futureDay = LocalDate.of(2026, 12, 20)

        val month = PracticeHeatmapBuilder.buildMonthGrid(
            yearMonth = ym,
            today = today,
            streaksByDay = mapOf(
                prevMonthDay.toEpochDay() to DailyStreakEntity(prevMonthDay.toEpochDay(), 10, 100_000L, 25, true),
                activeDay.toEpochDay() to DailyStreakEntity(activeDay.toEpochDay(), 5, 180_000L, 12, false),
                futureDay.toEpochDay() to DailyStreakEntity(futureDay.toEpochDay(), 10, 100_000L, 50, true),
            ),
        )

        assertEquals(5, month.weeks.size) // Dec 2026 spans 5 Sunday-Saturday rows
        assertTrue(month.weeks.all { it.size == 7 })
        assertEquals(1, month.activeDays)
        assertEquals(0, month.goalMetDays)
        assertEquals(12, month.totalChars)

        val flat = month.weeks.flatten()
        assertFalse(flat.first { it.date == prevMonthDay }.isInDisplayMonth)
        assertTrue(flat.first { it.date == activeDay }.isInDisplayMonth)
        assertTrue(flat.first { it.date == futureDay }.isFuture)
    }

    @Test
    fun formatElapsedDurationAndKoreanDates() {
        assertEquals("-", PracticeHeatmapBuilder.formatElapsedDuration(0L, 0))
        assertEquals("10분", PracticeHeatmapBuilder.formatElapsedDuration(0L, 10))
        assertEquals("1초", PracticeHeatmapBuilder.formatElapsedDuration(400L))
        assertEquals("45초", PracticeHeatmapBuilder.formatElapsedDuration(45_000L))
        assertEquals("3분", PracticeHeatmapBuilder.formatElapsedDuration(180_000L))
        assertEquals("3분 15초", PracticeHeatmapBuilder.formatElapsedDuration(195_000L))
        assertEquals("1시간", PracticeHeatmapBuilder.formatElapsedDuration(3_600_000L))
        assertEquals("1시간 5분", PracticeHeatmapBuilder.formatElapsedDuration(3_900_000L))

        assertEquals("2026년 12월 30일 (수)", PracticeHeatmapBuilder.formatKoreanDate(LocalDate.of(2026, 12, 30)))
        assertEquals("2026년 12월", PracticeHeatmapBuilder.formatKoreanMonth(YearMonth.of(2026, 12)))
    }
}
