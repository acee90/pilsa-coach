package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.ink.CellStage

/**
 * 한글 구조/자모 약점 통계 EMA 계산기 (alpha = 0.25).
 * 3칸 연습에서는 ③번 빈 칸(BLANK)만 EMA에 반영하며 ① 가이드 / ② 페이드는 참고 지표로만 저장한다.
 */
object EmaCalculator {

    const val ALPHA = 0.25f

    fun updateEma(
        previousEma: Float,
        previousCount: Int,
        newScore: Float,
    ): Float {
        val safeScore = newScore.coerceIn(0f, 100f)
        if (previousCount <= 0) return safeScore
        return ((1f - ALPHA) * previousEma + ALPHA * safeScore).coerceIn(0f, 100f)
    }

    fun shouldUpdateEma(cellStage: CellStage): Boolean = when (cellStage) {
        CellStage.BLANK,
        CellStage.WORD_CELL,
        CellStage.SENTENCE_CELL -> true
        CellStage.GUIDE,
        CellStage.FADE -> false
    }

    fun shouldUpdateEma(cellStageName: String): Boolean = when (cellStageName) {
        CellStage.BLANK.name,
        CellStage.WORD_CELL.name,
        CellStage.SENTENCE_CELL.name,
        "DIAGNOSTIC" -> true
        else -> false
    }
}
