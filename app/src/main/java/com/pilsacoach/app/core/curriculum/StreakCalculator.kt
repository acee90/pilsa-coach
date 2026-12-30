package com.pilsacoach.app.core.curriculum

/**
 * 일일 할당량 완료(goalMet = true) 날짜(epochDay) 목록에서 현재 연속 스트릭을 계산한다.
 * 오늘 아직 완료하지 않았더라도 어제까지 완료했다면 기존 스트릭을 유지한다.
 */
object StreakCalculator {

    fun computeCurrentStreak(goalMetEpochDays: Collection<Long>, todayEpochDay: Long): Int {
        if (goalMetEpochDays.isEmpty()) return 0
        val daySet = goalMetEpochDays.toSet()

        var cursor = when {
            todayEpochDay in daySet -> todayEpochDay
            (todayEpochDay - 1L) in daySet -> todayEpochDay - 1L
            else -> return 0
        }

        var streak = 0
        while (cursor in daySet) {
            streak++
            cursor--
        }
        return streak
    }

    fun computeLongestStreak(goalMetEpochDays: Collection<Long>): Int {
        if (goalMetEpochDays.isEmpty()) return 0
        val sortedDays = goalMetEpochDays.toSortedSet().toList()
        var longest = 1
        var current = 1
        for (i in 1 until sortedDays.size) {
            if (sortedDays[i] == sortedDays[i - 1] + 1L) {
                current++
                if (current > longest) longest = current
            } else {
                current = 1
            }
        }
        return longest
    }
}
