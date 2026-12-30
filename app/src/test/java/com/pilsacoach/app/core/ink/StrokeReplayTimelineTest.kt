package com.pilsacoach.app.core.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeReplayTimelineTest {

    @Test
    fun strokesPlayOneAfterAnotherAtRealSpeed() {
        val timeline = StrokeReplayTimeline(listOf(200L, 400L))
        assertEquals(200 + 110 + 400, timeline.totalMillis)
        assertEquals(0.5f, timeline.progress(0, 100f), 0.001f)
        assertEquals(0f, timeline.progress(1, 250f), 0.001f)
        assertEquals(0.5f, timeline.progress(1, 510f), 0.001f)
    }

    @Test
    fun longWritingIsCompressedToLimitAndEndsComplete() {
        val strokes = List(12) { 900L }
        val timeline = StrokeReplayTimeline(strokes, StrokeReplayTimeline.speedToFit(strokes, 4_000))
        assertTrue(timeline.totalMillis in 3_990..4_000)
        strokes.indices.forEach { assertEquals(1f, timeline.progress(it, timeline.totalMillis.toFloat()), 0f) }
    }

    @Test
    fun shortWritingIsNotSlowedDown() {
        assertEquals(1f, StrokeReplayTimeline.speedToFit(listOf(300L), 4_000), 0f)
    }

    @Test
    fun missingAndStalledTimesStayReadable() {
        assertEquals(60 + 110 + 1_500, StrokeReplayTimeline(listOf(0L, 60_000L)).totalMillis)
    }

    @Test
    fun emptyInputIsAlreadyFinished() {
        assertEquals(0, StrokeReplayTimeline(emptyList()).totalMillis)
    }
}
