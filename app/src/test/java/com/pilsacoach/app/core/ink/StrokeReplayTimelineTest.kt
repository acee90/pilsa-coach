package com.pilsacoach.app.core.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeReplayTimelineTest {

    @Test
    fun strokesPlayOneAfterAnotherAtRealSpeed() {
        val timeline = StrokeReplayTimeline(listOf(listOf(200L, 400L)))
        assertEquals(200 + 110 + 400, timeline.totalMillis)
        assertEquals(0.5f, timeline.progress(0, 0, 100f), 0.001f)
        assertEquals(0f, timeline.progress(0, 1, 250f), 0.001f)
        assertEquals(0.5f, timeline.progress(0, 1, 510f), 0.001f)
    }

    @Test
    fun nextCellStartsAfterLongerPause() {
        val timeline = StrokeReplayTimeline(listOf(listOf(200L), listOf(200L)))
        assertEquals(200 + 260 + 200, timeline.totalMillis)
        assertEquals(0f, timeline.progress(1, 0, 460f), 0.001f)
        assertEquals(0.5f, timeline.progress(1, 0, 560f), 0.001f)
    }

    @Test
    fun longWritingIsCompressedToLimitAndEndsComplete() {
        val cells = List(6) { List(8) { 500L } }
        val timeline = StrokeReplayTimeline.fitting(cells, maxMillis = 6_000)
        assertTrue(timeline.totalMillis in 5_990..6_000)
        cells.indices.forEach { c ->
            cells[c].indices.forEach { s ->
                assertEquals(1f, timeline.progress(c, s, timeline.totalMillis.toFloat()), 0f)
            }
        }
    }

    @Test
    fun shortWritingIsNotSlowedDown() {
        assertEquals(1f, StrokeReplayTimeline.speedToFit(listOf(listOf(300L)), 6_000), 0f)
    }

    @Test
    fun missingAndStalledTimesStayReadable() {
        val timeline = StrokeReplayTimeline(listOf(listOf(0L, 60_000L)))
        assertEquals(60 + 110 + 1_500, timeline.totalMillis)
    }

    @Test
    fun emptyInputIsAlreadyFinished() {
        assertEquals(0, StrokeReplayTimeline(emptyList()).totalMillis)
        assertEquals(0, StrokeReplayTimeline(listOf(emptyList())).totalMillis)
    }
}
