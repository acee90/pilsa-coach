package com.pilsacoach.app.core.database

import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.scoring.EmaCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmaCalculatorTest {

    @Test
    fun firstSampleSeedsEmaDirectly() {
        val next = EmaCalculator.updateEma(previousEma = 0f, previousCount = 0, newScore = 72f)
        assertEquals(72f, next, 1e-4f)
    }

    @Test
    fun subsequentSampleUsesAlpha025() {
        // 0.75 * 80 + 0.25 * 60 = 60 + 15 = 75
        val next = EmaCalculator.updateEma(previousEma = 80f, previousCount = 3, newScore = 60f)
        assertEquals(75f, next, 1e-4f)
    }

    @Test
    fun onlyIndependentStagesUpdateEma() {
        assertFalse(EmaCalculator.shouldUpdateEma(CellStage.GUIDE))
        assertFalse(EmaCalculator.shouldUpdateEma(CellStage.FADE))
        assertTrue(EmaCalculator.shouldUpdateEma(CellStage.BLANK))
        assertTrue(EmaCalculator.shouldUpdateEma(CellStage.WORD_CELL))
        assertTrue(EmaCalculator.shouldUpdateEma(CellStage.SENTENCE_CELL))

        assertFalse(EmaCalculator.shouldUpdateEma("GUIDE"))
        assertFalse(EmaCalculator.shouldUpdateEma("FADE"))
        assertTrue(EmaCalculator.shouldUpdateEma("BLANK"))
        assertTrue(EmaCalculator.shouldUpdateEma("WORD_CELL"))
        assertTrue(EmaCalculator.shouldUpdateEma("SENTENCE_CELL"))
        assertTrue(EmaCalculator.shouldUpdateEma("DIAGNOSTIC"))
    }
}
