package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.scoring.ScoringMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakAndPraiseTest {

    @Test
    fun streakEmptyReturnsZero() {
        assertEquals(0, StreakCalculator.computeCurrentStreak(emptyList(), todayEpochDay = 100L))
    }

    @Test
    fun streakCountsConsecutiveDaysEndingToday() {
        val days = listOf(97L, 98L, 99L, 100L)
        assertEquals(4, StreakCalculator.computeCurrentStreak(days, todayEpochDay = 100L))
    }

    @Test
    fun streakPreservesYesterdayWhenTodayPending() {
        val days = listOf(96L, 98L, 99L)
        assertEquals(2, StreakCalculator.computeCurrentStreak(days, todayEpochDay = 100L))
    }

    @Test
    fun streakBreaksWhenGapIsTwoOrMoreDays() {
        val days = listOf(95L, 96L, 97L, 98L)
        assertEquals(0, StreakCalculator.computeCurrentStreak(days, todayEpochDay = 100L))
    }

    @Test
    fun longestStreakHandlesEmptySingleDuplicatesAndMultipleRuns() {
        assertEquals(0, StreakCalculator.computeLongestStreak(emptyList()))
        assertEquals(1, StreakCalculator.computeLongestStreak(listOf(10L)))
        assertEquals(1, StreakCalculator.computeLongestStreak(listOf(10L, 10L)))
        assertEquals(4, StreakCalculator.computeLongestStreak(listOf(2L, 3L, 5L, 6L, 7L, 8L, 8L, 10L, 11L)))
        assertEquals(3, StreakCalculator.computeLongestStreak(listOf(50L, 49L, 48L, 10L, 11L)))
    }

    @Test
    fun praiseBuilderRespectsPriorityAndMaxTwoMessages() {
        val msgs = ReportPraiseBuilder.buildMessages(
            bestImprovement = ImprovementHighlight("관", ScoringMetric.ZONE_BALANCE, delta = 7.4f),
            newlyPassed80Structures = listOf(HangulStructureType.S6_C_YES),
            sentenceLineConsistent = true,
            targetMinutes = 10,
        )
        assertEquals(2, msgs.size)
        assertTrue(msgs[0].contains("'관'"))
        assertTrue(msgs[0].contains("+7점"))
        assertTrue(msgs[1].contains(HangulStructureType.S6_C_YES.displayName))
        assertTrue(msgs[1].contains("80점"))
    }

    @Test
    fun praiseBuilderFallsBackThroughThirdAndFourthTier() {
        val tier3 = ReportPraiseBuilder.buildMessages(
            bestImprovement = ImprovementHighlight("가", ScoringMetric.SIZE, delta = 2.0f),
            newlyPassed80Structures = emptyList(),
            sentenceLineConsistent = true,
            targetMinutes = 10,
        )
        assertEquals(1, tier3.size)
        assertTrue(tier3[0].contains("줄맞춤"))

        val tier4 = ReportPraiseBuilder.buildMessages(
            bestImprovement = null,
            newlyPassed80Structures = emptyList(),
            sentenceLineConsistent = false,
            targetMinutes = 15,
        )
        assertEquals(1, tier4.size)
        assertTrue(tier4[0].contains("15분"))
    }
}
