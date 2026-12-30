package com.pilsacoach.app.core.curriculum

import org.junit.Assert.assertEquals
import org.junit.Test

class ReportHighlightPickerTest {

    private fun pick(attempts: List<Pair<String, Float>>, max: Int = 6) =
        ReportHighlightPicker.pick(attempts, { it.first }, { it.second }, max)

    @Test
    fun keepsBestAttemptPerCharInWritingOrder() {
        val picked = pick(listOf("가" to 60f, "능" to 90f, "가" to 80f, "관" to 85f))
        assertEquals(listOf("능" to 90f, "가" to 80f, "관" to 85f), picked)
    }

    @Test
    fun dropsLowestScoresBeyondLimit() {
        val picked = pick(listOf("가" to 50f, "능" to 90f, "달" to 70f), max = 2)
        assertEquals(listOf("능", "달"), picked.map { it.first })
    }

    @Test
    fun emptySessionHasNoHighlights() {
        assertEquals(emptyList<Pair<String, Float>>(), pick(emptyList()))
    }
}
