package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

enum class HeatmapLevel(val level: Int, val rangeLabel: String) {
    NONE(0, "0자"),
    LIGHT(1, "1~15자"),
    MEDIUM(2, "16~30자"),
    HIGH(3, "31자+"),
    ;

    companion object {
        fun fromCompletedChars(completedChars: Int): HeatmapLevel = when {
            completedChars <= 0 -> NONE
            completedChars <= 15 -> LIGHT
            completedChars <= 30 -> MEDIUM
            else -> HIGH
        }
    }
}

data class HeatmapDayCell(
    val date: LocalDate,
    val epochDay: Long,
    val completedChars: Int,
    val completedMinutes: Int,
    val actualElapsedMillis: Long,
    val goalMet: Boolean,
    val level: HeatmapLevel,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isInDisplayMonth: Boolean = true,
) {
    val hasActivity: Boolean
        get() = completedChars > 0 || goalMet || actualElapsedMillis > 0L
}

data class HeatmapWeekColumn(
    val startDate: LocalDate,
    val monthLabel: String?,
    val days: List<HeatmapDayCell>,
)

data class HeatmapGridModel(
    val weeks: List<HeatmapWeekColumn>,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val activeDays: Int,
    val goalMetDays: Int,
    val totalChars: Int,
)

data class HeatmapMonthModel(
    val yearMonth: YearMonth,
    val weeks: List<List<HeatmapDayCell>>,
    val activeDays: Int,
    val goalMetDays: Int,
    val totalChars: Int,
)

object PracticeHeatmapBuilder {

    fun startOfSundayWeek(date: LocalDate): LocalDate {
        val offsetFromSunday = (date.dayOfWeek.value % 7).toLong()
        return date.minusDays(offsetFromSunday)
    }

    fun recentWeeksStartDate(today: LocalDate, weekCount: Int = 12): LocalDate {
        val safeWeeks = weekCount.coerceAtLeast(1)
        return startOfSundayWeek(today).minusWeeks((safeWeeks - 1).toLong())
    }

    fun buildRecentWeeksGrid(
        today: LocalDate,
        streaksByDay: Map<Long, DailyStreakEntity>,
        weekCount: Int = 12,
    ): HeatmapGridModel {
        val startSunday = recentWeeksStartDate(today, weekCount)
        val endSunday = startOfSundayWeek(today)
        return buildWeeklyGrid(
            startSunday = startSunday,
            endSunday = endSunday,
            today = today,
            streaksByDay = streaksByDay,
            showYearOnJanuary = false,
        )
    }

    fun buildFullPeriodGrid(
        today: LocalDate,
        earliestDate: LocalDate?,
        streaksByDay: Map<Long, DailyStreakEntity>,
        minWeeks: Int = 52,
    ): HeatmapGridModel {
        val minStart = recentWeeksStartDate(today, minWeeks)
        val startSunday = if (earliestDate != null && earliestDate.isBefore(minStart)) {
            startOfSundayWeek(earliestDate)
        } else {
            minStart
        }
        val endSunday = startOfSundayWeek(today)
        return buildWeeklyGrid(
            startSunday = startSunday,
            endSunday = endSunday,
            today = today,
            streaksByDay = streaksByDay,
            showYearOnJanuary = true,
        )
    }

    fun buildMonthGrid(
        yearMonth: YearMonth,
        today: LocalDate,
        streaksByDay: Map<Long, DailyStreakEntity>,
    ): HeatmapMonthModel {
        val firstOfMonth = yearMonth.atDay(1)
        val lastOfMonth = yearMonth.atEndOfMonth()
        val gridStart = startOfSundayWeek(firstOfMonth)
        val gridEndSunday = startOfSundayWeek(lastOfMonth)
        val gridEnd = gridEndSunday.plusDays(6)

        val rows = ArrayList<List<HeatmapDayCell>>()
        var cursor = gridStart
        var activeDays = 0
        var goalMetDays = 0
        var totalChars = 0

        while (!cursor.isAfter(gridEnd)) {
            val week = ArrayList<HeatmapDayCell>(7)
            for (dayIndex in 0 until 7) {
                val date = cursor.plusDays(dayIndex.toLong())
                val inMonth = date.year == yearMonth.year && date.month == yearMonth.month
                val cell = createCell(
                    date = date,
                    today = today,
                    streaksByDay = streaksByDay,
                    isInDisplayMonth = inMonth,
                )
                week.add(cell)
                if (inMonth && !cell.isFuture) {
                    if (cell.hasActivity) activeDays++
                    if (cell.goalMet) goalMetDays++
                    totalChars += cell.completedChars
                }
            }
            rows.add(week)
            cursor = cursor.plusWeeks(1)
        }

        return HeatmapMonthModel(
            yearMonth = yearMonth,
            weeks = rows,
            activeDays = activeDays,
            goalMetDays = goalMetDays,
            totalChars = totalChars,
        )
    }

    fun formatElapsedDuration(actualElapsedMillis: Long, fallbackMinutes: Int = 0): String {
        if (actualElapsedMillis > 0L) {
            val totalSeconds = (actualElapsedMillis / 1000L).coerceAtLeast(1L)
            return when {
                totalSeconds < 60L -> "${totalSeconds}초"
                totalSeconds < 3600L -> {
                    val minutes = totalSeconds / 60L
                    val seconds = totalSeconds % 60L
                    if (seconds == 0L) "${minutes}분" else "${minutes}분 ${seconds}초"
                }
                else -> {
                    val hours = totalSeconds / 3600L
                    val minutes = (totalSeconds % 3600L) / 60L
                    if (minutes == 0L) "${hours}시간" else "${hours}시간 ${minutes}분"
                }
            }
        }
        return if (fallbackMinutes > 0) "${fallbackMinutes}분" else "-"
    }

    fun formatKoreanDate(date: LocalDate): String {
        val weekday = koreanWeekday(date.dayOfWeek)
        return "${date.year}년 ${date.monthValue}월 ${date.dayOfMonth}일 ($weekday)"
    }

    fun formatKoreanMonth(yearMonth: YearMonth): String =
        "${yearMonth.year}년 ${yearMonth.monthValue}월"

    fun koreanWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
        DayOfWeek.SUNDAY -> "일"
    }

    private fun buildWeeklyGrid(
        startSunday: LocalDate,
        endSunday: LocalDate,
        today: LocalDate,
        streaksByDay: Map<Long, DailyStreakEntity>,
        showYearOnJanuary: Boolean,
    ): HeatmapGridModel {
        val rawColumns = ArrayList<Pair<LocalDate, List<HeatmapDayCell>>>()
        var cursor = startSunday
        var activeDays = 0
        var goalMetDays = 0
        var totalChars = 0

        while (!cursor.isAfter(endSunday)) {
            val days = ArrayList<HeatmapDayCell>(7)
            for (dayIndex in 0 until 7) {
                val date = cursor.plusDays(dayIndex.toLong())
                val cell = createCell(
                    date = date,
                    today = today,
                    streaksByDay = streaksByDay,
                    isInDisplayMonth = true,
                )
                days.add(cell)
                if (!cell.isFuture) {
                    if (cell.hasActivity) activeDays++
                    if (cell.goalMet) goalMetDays++
                    totalChars += cell.completedChars
                }
            }
            rawColumns.add(cursor to days)
            cursor = cursor.plusWeeks(1)
        }

        val secondColHasFirstOfMonth = rawColumns.getOrNull(1)
            ?.second
            ?.any { it.date.dayOfMonth == 1 } == true

        val columns = rawColumns.mapIndexed { index, (weekStart, days) ->
            val firstOfMonth = days.firstOrNull { it.date.dayOfMonth == 1 }?.date
            val monthLabel = when {
                index == 0 -> {
                    when {
                        firstOfMonth != null -> formatMonthHeaderLabel(firstOfMonth, showYearOnJanuary)
                        !secondColHasFirstOfMonth -> formatMonthHeaderLabel(weekStart, showYearOnJanuary && weekStart.monthValue == 1)
                        else -> null
                    }
                }
                firstOfMonth != null -> formatMonthHeaderLabel(firstOfMonth, showYearOnJanuary)
                else -> null
            }
            HeatmapWeekColumn(
                startDate = weekStart,
                monthLabel = monthLabel,
                days = days,
            )
        }

        return HeatmapGridModel(
            weeks = columns,
            startDate = startSunday,
            endDate = endSunday.plusDays(6),
            activeDays = activeDays,
            goalMetDays = goalMetDays,
            totalChars = totalChars,
        )
    }

    private fun formatMonthHeaderLabel(date: LocalDate, showYearOnJanuary: Boolean): String =
        if (showYearOnJanuary && date.monthValue == 1) {
            "${date.year % 100}년 1월"
        } else {
            "${date.monthValue}월"
        }

    private fun createCell(
        date: LocalDate,
        today: LocalDate,
        streaksByDay: Map<Long, DailyStreakEntity>,
        isInDisplayMonth: Boolean,
    ): HeatmapDayCell {
        val epochDay = date.toEpochDay()
        val isFuture = date.isAfter(today)
        val entity = if (isFuture) null else streaksByDay[epochDay]
        val completedChars = entity?.completedChars ?: 0
        val completedMinutes = entity?.completedMinutes ?: 0
        val elapsedMillis = entity?.actualElapsedMillis ?: 0L
        val goalMet = entity?.goalMet ?: false
        val level = if (isFuture) HeatmapLevel.NONE else HeatmapLevel.fromCompletedChars(completedChars)

        return HeatmapDayCell(
            date = date,
            epochDay = epochDay,
            completedChars = completedChars,
            completedMinutes = completedMinutes,
            actualElapsedMillis = elapsedMillis,
            goalMet = goalMet,
            level = level,
            isToday = date == today,
            isFuture = isFuture,
            isInDisplayMonth = isInDisplayMonth,
        )
    }
}
