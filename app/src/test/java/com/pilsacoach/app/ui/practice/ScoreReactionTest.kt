package com.pilsacoach.app.ui.practice

import com.pilsacoach.app.core.ink.CellStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreReactionTest {

    @Test
    fun independentCellsShowTheirScoreAndBurstWhenGreat() {
        assertEquals(ScoreReaction(1, 3, score = 80, great = true), ScoreReaction.of(1, 3, CellStage.BLANK, 79.6f))
        assertEquals(ScoreReaction(1, 3, score = 72, great = false), ScoreReaction.of(1, 3, CellStage.SENTENCE_CELL, 72f))
    }

    @Test
    fun lowScoresStayQuietOnTheCell() {
        assertNull(ScoreReaction.of(1, 3, CellStage.BLANK, 64f))
    }

    @Test
    fun tracedCellsNeverShowANumber() {
        assertEquals(ScoreReaction(1, 3, score = null, great = true), ScoreReaction.of(1, 3, CellStage.GUIDE, 90f))
        assertNull(ScoreReaction.of(1, 3, CellStage.FADE, 75f))
    }
}
