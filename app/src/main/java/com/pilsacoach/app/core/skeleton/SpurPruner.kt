package com.pilsacoach.app.core.skeleton

/**
 * 스켈레톤 분기점(8-이웃 >= 3)에서 뻗은 짧은 잔가지(spur)를 반복 제거한다.
 * 본 획이 끊기지 않도록 분기점 픽셀 자체는 보존한다.
 */
object SpurPruner {

    const val DEFAULT_MIN_SPUR_LENGTH = 7

    fun prune(source: BinaryGrid, minSpurLength: Int = DEFAULT_MIN_SPUR_LENGTH): BinaryGrid {
        if (minSpurLength <= 1) return source.copy()
        val grid = source.copy()
        val w = grid.width
        val h = grid.height

        while (true) {
            val endpoints = ArrayList<Pair<Int, Int>>()
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (grid.isForeground(x, y) && grid.count8Neighbors(x, y) == 1) {
                        endpoints.add(x to y)
                    }
                }
            }
            if (endpoints.isEmpty()) break

            var removedAny = false
            for ((sx, sy) in endpoints) {
                if (!grid.isForeground(sx, sy) || grid.count8Neighbors(sx, sy) != 1) continue
                val branch = traceSpurFromEndpoint(grid, sx, sy, minSpurLength)
                if (branch != null) {
                    for ((bx, by) in branch) {
                        grid.set(bx, by, 0)
                    }
                    removedAny = true
                }
            }

            if (!removedAny) break
        }

        return grid
    }

    /**
     * 끝점에서 시작해 [minSpurLength] 픽셀 미만 내에 분기점에 도달하면
     * 본 획을 끊지 않는 잔가지 픽셀 목록을 반환한다.
     * 독립된 짧은 선분(분기점 미도달)은 본 획일 수 있으므로 보존한다.
     */
    private fun traceSpurFromEndpoint(
        grid: BinaryGrid,
        startX: Int,
        startY: Int,
        minSpurLength: Int,
    ): List<Pair<Int, Int>>? {
        val branch = ArrayList<Pair<Int, Int>>()
        var prevX = -1
        var prevY = -1
        var currX = startX
        var currY = startY

        while (branch.size < minSpurLength) {
            branch.add(currX to currY)
            val neighbors = grid.foreground8Neighbors(currX, currY)
                .filterNot { (nx, ny) -> nx == prevX && ny == prevY }

            if (neighbors.isEmpty()) {
                // 반대쪽도 끝점인 독립 획 — 삭제하지 않는다.
                return null
            }

            val next = neighbors.first()
            val nextNeighborCount = grid.count8Neighbors(next.first, next.second)
            if (nextNeighborCount >= 3) {
                // 본 획 옆에 직교로 붙은 1px 뿌리 픽셀(예: (15,14)가 가로획 (14..16,15) 위에 놓인 경우)은
                // 제거해도 본 획이 끊기지 않으므로 잔가지에 포함해 함께 제거한다.
                if (branch.size < minSpurLength && isRedundantJunctionStub(grid, next, currX to currY)) {
                    branch.add(next)
                }
                return branch
            }
            if (neighbors.size > 1) {
                // 현재 픽셀 자체가 분기점 직전(예: 대각선 접촉 2이웃)이라면 현재 픽셀은 보존하고 직전까지만 제거
                return branch.dropLast(1).ifEmpty { null }
            }

            prevX = currX
            prevY = currY
            currX = next.first
            currY = next.second
        }

        return null
    }

    /**
     * [candidate]에서 [from]을 제외한 나머지 전경 이웃들이 서로 4-연결로 이어져 있고,
     * [candidate]의 나머지 직교(4-연결) 이웃이 1개 이하일 때만 안전한 잔가지 뿌리로 판정한다.
     */
    private fun isRedundantJunctionStub(
        grid: BinaryGrid,
        candidate: Pair<Int, Int>,
        from: Pair<Int, Int>,
    ): Boolean {
        val (cx, cy) = candidate
        val others = grid.foreground8Neighbors(cx, cy).filterNot { it == from }
        if (others.isEmpty()) return false

        val other4Count = others.count { (x, y) -> x == cx || y == cy }
        if (other4Count > 1) return false

        val remaining = others.toSet()
        val visited = HashSet<Pair<Int, Int>>()
        val queue = ArrayDeque<Pair<Int, Int>>()
        val first = others.first()
        visited.add(first)
        queue.addLast(first)

        while (queue.isNotEmpty()) {
            val (px, py) = queue.removeFirst()
            for ((dx, dy) in ORTHO_DIRS) {
                val adj = (px + dx) to (py + dy)
                if (adj in remaining && visited.add(adj)) {
                    queue.addLast(adj)
                }
            }
        }
        return visited.size == remaining.size
    }

    private val ORTHO_DIRS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
}
