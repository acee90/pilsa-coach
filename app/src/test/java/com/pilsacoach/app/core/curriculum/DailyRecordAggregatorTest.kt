package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.database.dao.DayAttemptWithFontRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyRecordAggregatorTest {

    private fun attempt(
        id: Long,
        targetChar: String,
        scoreTotal: Float,
        sessionId: Long = 1L,
        cardIndex: Int = 0,
        slotIndex: Int = 0,
        cellStage: String = "BLANK",
        sourceAttemptId: Long? = null,
        createdAt: Long = id * 1_000L,
    ) = DayAttemptWithFontRow(
        id = id,
        sessionId = sessionId,
        cardIndex = cardIndex,
        slotIndex = slotIndex,
        targetChar = targetChar,
        structureType = "S1_A_NO",
        cellStage = cellStage,
        strokesBlob = byteArrayOf(1, 2, 3),
        brushSizeRatio = 0.04f,
        scoreTotal = scoreTotal,
        weakMetric = "ALIGNMENT",
        tipCode = "ALIGN_SHIFT_LEFT",
        fontId = "nanum_barunpen",
        sourceAttemptId = sourceAttemptId,
        createdAt = createdAt,
    )

    @Test
    fun buildAttemptRecordsPreservesOriginalAndPicksHighestRewriteWithLatestTieBreak() {
        val original = attempt(id = 1, targetChar = "가", scoreTotal = 62f, createdAt = 100L)
        val rewrite1 = attempt(id = 10, targetChar = "가", scoreTotal = 84f, sourceAttemptId = 1, createdAt = 200L)
        val rewrite2 = attempt(id = 11, targetChar = "가", scoreTotal = 71f, sourceAttemptId = 1, createdAt = 300L)
        val rewrite3Tie = attempt(id = 12, targetChar = "가", scoreTotal = 84f, sourceAttemptId = 1, createdAt = 400L)

        val records = DailyRecordAggregator.buildAttemptRecords(
            dayOriginals = listOf(original, rewrite1),
            rewritesForOriginals = listOf(rewrite1, rewrite2, rewrite3Tie),
        )

        assertEquals(1, records.size)
        val rec = records.single()
        assertEquals(1L, rec.original.id)
        assertEquals(62f, rec.original.scoreTotal, 0.001f)
        assertNotNull(rec.bestRewrite)
        assertEquals(12L, rec.bestRewrite!!.id)
        assertEquals(84f, rec.bestScore, 0.001f)
        assertEquals(22f, rec.scoreGain, 0.001f)
        assertTrue(rec.isRenewed)
        assertEquals(3, rec.rewriteCount)
    }

    @Test
    fun lowerRewriteDoesNotDowngradeBestScoreOrMarkRenewed() {
        val original = attempt(id = 1, targetChar = "달", scoreTotal = 78f)
        val worse = attempt(id = 2, targetChar = "달", scoreTotal = 65f, sourceAttemptId = 1)
        val equalish = attempt(id = 3, targetChar = "달", scoreTotal = 78.03f, sourceAttemptId = 1)

        val rec = DailyRecordAggregator.buildAttemptRecords(
            dayOriginals = listOf(original),
            rewritesForOriginals = listOf(worse, equalish),
        ).single()

        assertEquals(78.03f, rec.bestScore, 0.001f)
        assertFalse(rec.isRenewed)
        assertEquals(2, rec.rewriteCount)
    }

    @Test
    fun filterAndSortUseBestScore() {
        val r1 = attempt(id = 1, targetChar = "가", scoreTotal = 58f, createdAt = 100L)
        val r1Improved = attempt(id = 10, targetChar = "가", scoreTotal = 76f, sourceAttemptId = 1, createdAt = 500L)
        val r2 = attempt(id = 2, targetChar = "고", scoreTotal = 68f, createdAt = 200L)
        val r3 = attempt(id = 3, targetChar = "관", scoreTotal = 64f, createdAt = 300L)

        val records = DailyRecordAggregator.buildAttemptRecords(
            dayOriginals = listOf(r1, r2, r3),
            rewritesForOriginals = listOf(r1Improved),
        )

        val below70 = DailyRecordAggregator.filterAndSort(
            records = records,
            filter = DayAttemptFilter.BELOW_70,
            sort = DayAttemptSort.LOWEST_SCORE,
        )
        assertEquals(listOf(3L, 2L), below70.map { it.original.id })

        val allLowest = DailyRecordAggregator.filterAndSort(
            records = records,
            filter = DayAttemptFilter.ALL,
            sort = DayAttemptSort.LOWEST_SCORE,
        )
        assertEquals(listOf(3L, 2L, 1L), allLowest.map { it.original.id })

        val chrono = DailyRecordAggregator.filterAndSort(
            records = records,
            filter = DayAttemptFilter.ALL,
            sort = DayAttemptSort.CHRONOLOGICAL,
        )
        assertEquals(listOf(1L, 2L, 3L), chrono.map { it.original.id })
    }

    @Test
    fun buildWordAndSentenceGroupsOrdersBySlotAndComputesRenewedAverage() {
        val w2 = attempt(id = 2, targetChar = "늘", scoreTotal = 60f, sessionId = 5, cardIndex = 1, slotIndex = 1, cellStage = "WORD_CELL", createdAt = 200L)
        val w1 = attempt(id = 1, targetChar = "하", scoreTotal = 80f, sessionId = 5, cardIndex = 1, slotIndex = 0, cellStage = "WORD_CELL", createdAt = 210L)
        val w2Rewrite = attempt(id = 20, targetChar = "늘", scoreTotal = 90f, sourceAttemptId = 2, createdAt = 900L)
        val loneWord = attempt(id = 3, targetChar = "봄", scoreTotal = 70f, sessionId = 5, cardIndex = 2, slotIndex = 0, cellStage = "WORD_CELL", createdAt = 300L)
        val singleSentence = attempt(id = 4, targetChar = "가", scoreTotal = 65f, sessionId = 5, cardIndex = 3, slotIndex = 0, cellStage = "SENTENCE_CELL", createdAt = 400L)

        val records = DailyRecordAggregator.buildAttemptRecords(
            dayOriginals = listOf(w2, w1, loneWord, singleSentence),
            rewritesForOriginals = listOf(w2Rewrite),
        )
        val groups = DailyRecordAggregator.buildWordAndSentenceGroups(records)

        assertEquals(2, groups.size)
        val wordGroup = groups[0]
        assertEquals("하늘", wordGroup.text)
        assertEquals(70f, wordGroup.originalAverageScore, 0.001f)
        assertEquals(85f, wordGroup.bestAverageScore, 0.001f)
        assertEquals(1, wordGroup.renewedCount)
        assertTrue(wordGroup.isRenewed)

        val sentenceGroup = groups[1]
        assertTrue(sentenceGroup.isSentence)
        assertEquals("가", sentenceGroup.text)
    }

    @Test
    fun selectLowScoreRewriteCandidatesRespectsThresholdAndMaxCount() {
        val records = DailyRecordAggregator.buildAttemptRecords(
            dayOriginals = listOf(
                attempt(id = 1, targetChar = "가", scoreTotal = 74f),
                attempt(id = 2, targetChar = "나", scoreTotal = 50f),
                attempt(id = 3, targetChar = "다", scoreTotal = 80f),
                attempt(id = 4, targetChar = "라", scoreTotal = 60f),
                attempt(id = 5, targetChar = "마", scoreTotal = 55f),
                attempt(id = 6, targetChar = "바", scoreTotal = 40f),
            ),
            rewritesForOriginals = listOf(
                attempt(id = 20, targetChar = "나", scoreTotal = 85f, sourceAttemptId = 2),
            ),
        )

        val candidates = DailyRecordAggregator.selectLowScoreRewriteCandidates(
            records = records,
            threshold = 75f,
            maxCount = 3,
        )
        assertEquals(listOf(6L, 5L, 4L), candidates)
    }

    @Test
    fun extractExternalRewritesExcludesSameDayOriginalsAndSortsNewestFirst() {
        val orig = attempt(id = 1, targetChar = "가", scoreTotal = 60f, createdAt = 100L)
        val sameDayRewrite = attempt(id = 2, targetChar = "가", scoreTotal = 75f, sourceAttemptId = 1, createdAt = 200L)
        val oldOrigRewrite1 = attempt(id = 3, targetChar = "달", scoreTotal = 82f, sourceAttemptId = 99, createdAt = 300L)
        val oldOrigRewrite2 = attempt(id = 4, targetChar = "관", scoreTotal = 88f, sourceAttemptId = 88, createdAt = 400L)

        val externals = DailyRecordAggregator.extractExternalRewrites(
            allDayAttempts = listOf(orig, sameDayRewrite, oldOrigRewrite1, oldOrigRewrite2),
            originalIds = setOf(1L),
        )
        assertEquals(listOf(4L, 3L), externals.map { it.id })
    }
}
