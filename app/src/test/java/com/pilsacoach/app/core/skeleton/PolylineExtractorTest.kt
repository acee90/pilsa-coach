package com.pilsacoach.app.core.skeleton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineExtractorTest {

    @Test
    fun extractsNormalizedHorizontalLineWithAccurateMetrics() {
        val grid = BinaryGrid(101, 101)
        for (x in 20..80) {
            grid.set(x, 50, 1)
        }
        val extracted = PolylineExtractor.extract(grid, rdpEpsilon = 0.004f)
        assertEquals(1, extracted.polylines.size)
        // 직선은 RDP 단순화 후 양 끝점 2개만 남는다.
        assertEquals(2, extracted.polylines.first().size)
        assertEquals(0.6f, extracted.totalRefLength, 0.01f)
        assertEquals(0.5f, extracted.centroidX, 0.01f)
        assertEquals(0.5f, extracted.centroidY, 0.01f)
        assertEquals(0.2f, extracted.boundsLeft, 0.01f)
        assertEquals(0.8f, extracted.boundsRight, 0.01f)
    }

    @Test
    fun extractsClosedLoopWithoutDroppingEdges() {
        val grid = BinaryGrid(41, 41)
        for (i in 10..30) {
            grid.set(i, 10, 1)
            grid.set(i, 30, 1)
            grid.set(10, i, 1)
            grid.set(30, i, 1)
        }
        val extracted = PolylineExtractor.extract(grid, rdpEpsilon = 0.004f)
        assertTrue(extracted.polylines.isNotEmpty())
        extracted.polylines.flatten().forEach { pt ->
            assertTrue(pt.x in 0f..1f && pt.y in 0f..1f)
        }
        // 정사각형 둘레(한 변 0.5 × 4 = 2.0)
        assertEquals(2.0f, extracted.totalRefLength, 0.08f)
    }

    @Test
    fun rdpSimplificationReducesCollinearPoints() {
        val points = (0..10).map { i -> NormalizedPoint(i / 10f, 0.5f) }
        val simplified = PolylineExtractor.simplifyRdp(points, epsilon = 0.004f)
        assertEquals(2, simplified.size)
        assertEquals(0f, simplified.first().x, 1e-4f)
        assertEquals(1f, simplified.last().x, 1e-4f)
    }
}
