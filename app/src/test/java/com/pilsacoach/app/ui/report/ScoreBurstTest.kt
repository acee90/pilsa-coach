package com.pilsacoach.app.ui.report

import com.pilsacoach.app.ui.components.PieceShape
import com.pilsacoach.app.ui.components.createPieces
import com.pilsacoach.app.ui.theme.CoachRed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ScoreBurstTest {

    @Test
    fun higherScoresBurstBigger() {
        assertEquals(BurstLevel.SMALL, BurstLevel.forScore(64.9f))
        assertEquals(BurstLevel.MEDIUM, BurstLevel.forScore(65f))
        assertEquals(BurstLevel.LARGE, BurstLevel.forScore(80f))
        assertTrue(BurstLevel.SMALL.pieces < BurstLevel.MEDIUM.pieces)
        assertTrue(BurstLevel.MEDIUM.pieces < BurstLevel.LARGE.pieces)
    }

    @Test
    fun redIsReservedForCircles() {
        createPieces(84, 1f, Random(1)).forEach {
            assertEquals(it.shape == PieceShape.IEUNG, it.color == CoachRed)
        }
        assertTrue(createPieces(84, 1f, Random(1), redCircles = false).none { it.color == CoachRed })
    }

    @Test
    fun piecesStartAtTheScoreAndSpreadToEverySide() {
        val pieces = createPieces(24, 1f, Random(1))
        pieces.forEach { assertEquals(0f, it.offset(0f).getDistance(), 0.001f) }
        val early = pieces.map { it.offset(0.15f) }
        assertTrue(early.any { it.x > 0 && it.y > 0 } && early.any { it.x < 0 && it.y > 0 })
        assertTrue(early.any { it.x > 0 && it.y < 0 } && early.any { it.x < 0 && it.y < 0 })
    }
}
