package com.pilsacoach.app.core.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushAndNormalizationTest {

    @Test
    fun stabilizationRatioMapsToExpectedSlidingWindowMillis() {
        assertEquals(0L, PilsaBrushFactory.computeSlidingWindowMillis(0f))
        assertEquals(0L, PilsaBrushFactory.computeSlidingWindowMillis(0.01f))
        assertEquals(18L, PilsaBrushFactory.computeSlidingWindowMillis(0.5f))
        assertEquals(36L, PilsaBrushFactory.computeSlidingWindowMillis(1f))
        assertEquals(36L, PilsaBrushFactory.computeSlidingWindowMillis(1.5f))
    }

    @Test
    fun epsilonAlwaysSatisfiesInkInvariant() {
        val sizes = listOf(0.5f, 1f, 2f, 6f, 14f, 40f)
        for (size in sizes) {
            val eps = PilsaBrushFactory.computeEpsilon(size)
            assertTrue("epsilon=$eps must be > 0 for size=$size", eps > 0f)
            assertTrue("epsilon=$eps must be <= size=$size", eps <= size)
        }
    }

    @Test
    fun cellCoordinateNormalizerRoundTripsAccurately() {
        val rect = CellRect(left = 40f, top = 120f, right = 264f, bottom = 344f)
        val (nx, ny) = CellCoordinateNormalizer.toNormalized(152f, 232f, rect)
        assertEquals(0.5f, nx, 1e-4f)
        assertEquals(0.5f, ny, 1e-4f)

        val (cx, cy) = CellCoordinateNormalizer.toCanvas(nx, ny, rect)
        assertEquals(152f, cx, 1e-3f)
        assertEquals(232f, cy, 1e-3f)
    }
}
