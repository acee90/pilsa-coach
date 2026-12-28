package com.pilsacoach.app.core.skeleton

import org.junit.Assert.assertEquals
import org.junit.Test

class SpurPrunerTest {

    @Test
    fun prunesShortSpurAtTJunctionWhilePreservingMainStroke() {
        val grid = BinaryGrid(30, 30)
        // 긴 가로 본 획 (x=3..26, y=15)
        for (x in 3..26) {
            grid.set(x, 15, 1)
        }
        // 길이 4짜리 짧은 잔가지 (x=15, y=11..14)
        for (y in 11..14) {
            grid.set(15, y, 1)
        }

        val pruned = SpurPruner.prune(grid, minSpurLength = 7)

        for (y in 11..14) {
            assertEquals("Spur pixel at (15,$y) should be removed", 0, pruned.get(15, y))
        }
        for (x in 3..26) {
            assertEquals("Main stroke pixel at ($x,15) should remain", 1, pruned.get(x, 15))
        }
    }

    @Test
    fun preservesLongBranchAndIsolatedShortStroke() {
        val grid = BinaryGrid(30, 30)
        // 본 획 + 길이 10 분기 (보존)
        for (x in 3..26) grid.set(x, 15, 1)
        for (y in 5..14) grid.set(15, y, 1)
        // 독립된 길이 3 획 (보존)
        for (x in 5..7) grid.set(x, 25, 1)

        val pruned = SpurPruner.prune(grid, minSpurLength = 7)

        assertEquals(1, pruned.get(15, 5))
        assertEquals(1, pruned.get(15, 14))
        assertEquals(1, pruned.get(5, 25))
        assertEquals(1, pruned.get(7, 25))
    }
}
