package com.pilsacoach.app.core.skeleton

/**
 * 표준 2-sub-iteration Zhang-Suen 세선화(Thinning) 알고리즘.
 * 이진 마스크를 1px 중심선(스켈레톤)으로 수렴시킨다.
 */
object ZhangSuenThinning {

    private const val DEFAULT_MAX_ITERATIONS = 256

    fun thin(source: BinaryGrid, maxIterations: Int = DEFAULT_MAX_ITERATIONS): BinaryGrid {
        val grid = source.copy()
        val w = grid.width
        val h = grid.height
        val toDelete = IntArray(w * h)

        var iterations = 0
        while (iterations < maxIterations) {
            iterations++
            var changed = false

            // Sub-iteration 1
            var deleteCount = 0
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    if (!grid.isForeground(x, y)) continue
                    if (shouldRemove(grid, x, y, subIteration = 1)) {
                        toDelete[deleteCount++] = y * w + x
                    }
                }
            }
            if (deleteCount > 0) {
                changed = true
                for (i in 0 until deleteCount) {
                    grid.pixels[toDelete[i]] = 0
                }
            }

            // Sub-iteration 2
            deleteCount = 0
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    if (!grid.isForeground(x, y)) continue
                    if (shouldRemove(grid, x, y, subIteration = 2)) {
                        toDelete[deleteCount++] = y * w + x
                    }
                }
            }
            if (deleteCount > 0) {
                changed = true
                for (i in 0 until deleteCount) {
                    grid.pixels[toDelete[i]] = 0
                }
            }

            if (!changed) break
        }

        return grid
    }

    private fun shouldRemove(grid: BinaryGrid, x: Int, y: Int, subIteration: Int): Boolean {
        val p2 = grid.get(x, y - 1)
        val p3 = grid.get(x + 1, y - 1)
        val p4 = grid.get(x + 1, y)
        val p5 = grid.get(x + 1, y + 1)
        val p6 = grid.get(x, y + 1)
        val p7 = grid.get(x - 1, y + 1)
        val p8 = grid.get(x - 1, y)
        val p9 = grid.get(x - 1, y - 1)

        val b = p2 + p3 + p4 + p5 + p6 + p7 + p8 + p9
        if (b < 2 || b > 6) return false

        var transitions = 0
        if (p2 == 0 && p3 == 1) transitions++
        if (p3 == 0 && p4 == 1) transitions++
        if (p4 == 0 && p5 == 1) transitions++
        if (p5 == 0 && p6 == 1) transitions++
        if (p6 == 0 && p7 == 1) transitions++
        if (p7 == 0 && p8 == 1) transitions++
        if (p8 == 0 && p9 == 1) transitions++
        if (p9 == 0 && p2 == 1) transitions++
        if (transitions != 1) return false

        return if (subIteration == 1) {
            (p2 * p4 * p6 == 0) && (p4 * p6 * p8 == 0)
        } else {
            (p2 * p4 * p8 == 0) && (p2 * p6 * p8 == 0)
        }
    }
}
