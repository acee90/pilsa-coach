package com.pilsacoach.app.ui.report

import com.pilsacoach.app.core.database.ScoreDistribution
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportSummaryTest {

    @Test
    fun reportRankMapsScoreBoundaries() {
        assertEquals(ReportRank.S, ReportRank.fromScore(100f))
        assertEquals(ReportRank.S, ReportRank.fromScore(90f))
        assertEquals(ReportRank.A, ReportRank.fromScore(89.9f))
        assertEquals(ReportRank.A, ReportRank.fromScore(80f))
        assertEquals(ReportRank.B, ReportRank.fromScore(79.9f))
        assertEquals(ReportRank.B, ReportRank.fromScore(70f))
        assertEquals(ReportRank.C, ReportRank.fromScore(69.9f))
        assertEquals(ReportRank.C, ReportRank.fromScore(0f))
    }

    @Test
    fun scoreDistributionBucketsMixedScores() {
        val dist = ScoreDistribution.fromScores(
            listOf(95f, 90f, 89.9f, 80f, 75f, 70f, 69.9f, 40f),
        )
        assertEquals(2, dist.perfectCount)
        assertEquals(2, dist.steadyCount)
        assertEquals(2, dist.goodCount)
        assertEquals(2, dist.polishCount)
        assertEquals(8, dist.total)
    }

    @Test
    fun scoreDistributionHandlesEmptyScores() {
        val dist = ScoreDistribution.fromScores(emptyList())
        assertEquals(0, dist.perfectCount)
        assertEquals(0, dist.steadyCount)
        assertEquals(0, dist.goodCount)
        assertEquals(0, dist.polishCount)
        assertEquals(0, dist.total)
    }
}
