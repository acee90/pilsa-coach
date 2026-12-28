package com.pilsacoach.app.core.skeleton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZhangSuenThinningTest {

    @Test
    fun thinHorizontalBarConvergesToSinglePixelCenterline() {
        val grid = BinaryGrid(40, 20)
        for (y in 7..13) {
            for (x in 5..34) {
                grid.set(x, y, 1)
            }
        }
        val thinned = ZhangSuenThinning.thin(grid)
        assertTrue(thinned.foregroundCount() in 20..32)
        // 중앙 행 y=10 근처에 1px 두께로 수렴
        for (x in 10..29) {
            var columnOnes = 0
            for (y in 0 until thinned.height) {
                columnOnes += thinned.get(x, y)
            }
            assertEquals("Expected 1px thickness at x=$x", 1, columnOnes)
        }
    }

    @Test
    fun thinVerticalBarConvergesToSinglePixelCenterline() {
        val grid = BinaryGrid(20, 40)
        for (y in 5..34) {
            for (x in 7..13) {
                grid.set(x, y, 1)
            }
        }
        val thinned = ZhangSuenThinning.thin(grid)
        for (y in 10..29) {
            var rowOnes = 0
            for (x in 0 until thinned.width) {
                rowOnes += thinned.get(x, y)
            }
            assertEquals("Expected 1px thickness at y=$y", 1, rowOnes)
        }
    }

    @Test
    fun thinClosedSquarePreservesLoop() {
        val grid = BinaryGrid(32, 32)
        // 4px 두께 ㅁ 모양
        for (i in 6..25) {
            for (t in 0..3) {
                grid.set(i, 6 + t, 1)
                grid.set(i, 25 - t, 1)
                grid.set(6 + t, i, 1)
                grid.set(25 - t, i, 1)
            }
        }
        val thinned = ZhangSuenThinning.thin(grid)
        assertTrue(thinned.foregroundCount() > 40)
        // 내부가 비어 있는지 확인
        assertEquals(0, thinned.get(16, 16))
        // 4면 모두 존재
        var topCount = 0
        var bottomCount = 0
        for (x in 10..21) {
            for (y in 5..11) topCount += thinned.get(x, y)
            for (y in 20..26) bottomCount += thinned.get(x, y)
        }
        assertTrue(topCount >= 10)
        assertTrue(bottomCount >= 10)
    }

    @Test
    fun thinLShapeRemainsConnected() {
        val grid = BinaryGrid(32, 32)
        for (x in 5..25) {
            for (y in 5..9) grid.set(x, y, 1)
        }
        for (y in 5..25) {
            for (x in 21..25) grid.set(x, y, 1)
        }
        val thinned = ZhangSuenThinning.thin(grid)
        assertEquals(1, countConnectedComponents(thinned))
    }

    private fun countConnectedComponents(grid: BinaryGrid): Int {
        val visited = BooleanArray(grid.width * grid.height)
        var components = 0
        val queue = ArrayDeque<Pair<Int, Int>>()

        for (y in 0 until grid.height) {
            for (x in 0 until grid.width) {
                val idx = y * grid.width + x
                if (!grid.isForeground(x, y) || visited[idx]) continue
                components++
                visited[idx] = true
                queue.addLast(x to y)
                while (queue.isNotEmpty()) {
                    val (cx, cy) = queue.removeFirst()
                    for ((nx, ny) in grid.foreground8Neighbors(cx, cy)) {
                        val nIdx = ny * grid.width + nx
                        if (!visited[nIdx]) {
                            visited[nIdx] = true
                            queue.addLast(nx to ny)
                        }
                    }
                }
            }
        }
        return components
    }
}
