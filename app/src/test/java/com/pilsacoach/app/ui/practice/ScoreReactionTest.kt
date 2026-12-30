package com.pilsacoach.app.ui.practice

import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.ink.CellStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreReactionTest {

    private val single = SessionCard.SingleCharCard("관", "S6_C_YES")

    @Test
    fun independentCellsShowTheirScore() {
        assertEquals(ScoreReaction(1, 3, score = 80), ScoreReaction.of(1, 3, single, CellStage.BLANK, 79.6f))
        assertEquals(ScoreReaction(1, 3, score = 72), ScoreReaction.of(1, 3, single, CellStage.SENTENCE_CELL, 72f))
    }

    @Test
    fun lowScoresStayQuietOnTheCell() {
        assertNull(ScoreReaction.of(1, 3, single, CellStage.BLANK, 64f))
    }

    @Test
    fun tracedCellsNeverShowAScore() {
        assertNull(ScoreReaction.of(1, 3, single, CellStage.GUIDE, 90f))
        assertNull(ScoreReaction.of(1, 3, single, CellStage.FADE, 75f))
    }

    @Test
    fun wordsAndSentencesShowNothingOnTheCell() {
        assertNull(ScoreReaction.of(1, 3, SessionCard.WordCard("달빛"), CellStage.BLANK, 92f))
        assertNull(ScoreReaction.of(1, 3, SessionCard.SentenceCard("달빛이 곱다"), CellStage.SENTENCE_CELL, 92f))
    }
}
