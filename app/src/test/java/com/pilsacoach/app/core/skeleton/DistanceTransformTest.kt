package com.pilsacoach.app.core.skeleton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceTransformTest {

    @Test
    fun distanceIsZeroOnSkeletonAndIncreasesMonotonically() {
        val grid = BinaryGrid(65, 65)
        grid.set(32, 32, 1)

        val field = DistanceTransform.compute(grid, dtSize = 65)

        val d0 = DistanceTransform.sample(field, 65, 0.5f, 0.5f)
        val d1 = DistanceTransform.sample(field, 65, 0.6f, 0.5f)
        val d2 = DistanceTransform.sample(field, 65, 0.75f, 0.5f)
        val d3 = DistanceTransform.sample(field, 65, 0.9f, 0.5f)

        assertEquals(0f, d0, 1e-4f)
        assertTrue(d1 > d0)
        assertTrue(d2 > d1)
        assertTrue(d3 > d2)
        assertEquals(0.25f, d2, 0.02f)
    }
}
