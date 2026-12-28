package com.pilsacoach.app.core.skeleton

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class ExtractedPolylines(
    val polylines: List<List<NormalizedPoint>>,
    val totalRefLength: Float,
    val centroidX: Float,
    val centroidY: Float,
    val boundsLeft: Float,
    val boundsTop: Float,
    val boundsRight: Float,
    val boundsBottom: Float,
)

/**
 * 1px 스켈레톤 그리드에서 연결된 폴리라인들을 추출하고 [0, 1]×[0, 1] 정규화 및 RDP 단순화를 수행한다.
 */
object PolylineExtractor {

    const val DEFAULT_RDP_EPSILON = 0.004f

    fun extract(
        grid: BinaryGrid,
        rdpEpsilon: Float = DEFAULT_RDP_EPSILON,
    ): ExtractedPolylines {
        val w = grid.width
        val h = grid.height
        val denomX = max(1, w - 1).toFloat()
        val denomY = max(1, h - 1).toFloat()

        val visitedEdges = HashSet<Long>()
        val adjacency = HashMap<Int, MutableList<Int>>()

        fun idx(x: Int, y: Int): Int = y * w + x
        fun edgeKey(a: Int, b: Int): Long {
            val lo = min(a, b).toLong()
            val hi = max(a, b).toLong()
            return (lo shl 32) or (hi and 0xFFFFFFFFL)
        }

        // 8-연결 그래프 구축 (4-연결 모서리 위에 있는 중복 대각선 우회 엣지는 제외)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!grid.isForeground(x, y)) continue
                val a = idx(x, y)
                val list = adjacency.getOrPut(a) { ArrayList(4) }
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        val ny = y + dy
                        if (!grid.isForeground(nx, ny)) continue
                        if (dx != 0 && dy != 0) {
                            // 직교 이웃을 통해 이미 연결 가능한 대각선 삼각형은 생략해 깔끔한 꺾임을 유지
                            if (grid.isForeground(x + dx, y) || grid.isForeground(x, y + dy)) {
                                continue
                            }
                        }
                        list.add(idx(nx, ny))
                    }
                }
            }
        }

        fun toNormalized(pixelIndex: Int): NormalizedPoint {
            val x = pixelIndex % w
            val y = pixelIndex / w
            return NormalizedPoint(
                x = (x / denomX).coerceIn(0f, 1f),
                y = (y / denomY).coerceIn(0f, 1f),
            )
        }

        val rawChains = ArrayList<List<NormalizedPoint>>()

        // 1. 끝점(degree == 1) 및 분기점(degree >= 3)부터 우선 추적
        val startNodes = adjacency.entries
            .filter { it.value.size != 2 }
            .sortedBy { it.key }
            .map { it.key }

        for (start in startNodes) {
            val neighbors = adjacency[start].orEmpty()
            for (firstNext in neighbors) {
                val firstEdge = edgeKey(start, firstNext)
                if (!visitedEdges.add(firstEdge)) continue

                val chain = ArrayList<NormalizedPoint>()
                chain.add(toNormalized(start))
                var prev = start
                var curr = firstNext
                chain.add(toNormalized(curr))

                while (true) {
                    val currNeighbors = adjacency[curr].orEmpty()
                    if (currNeighbors.size != 2) break
                    val candidate = currNeighbors.firstOrNull { next ->
                        next != prev && !visitedEdges.contains(edgeKey(curr, next))
                    } ?: break
                    visitedEdges.add(edgeKey(curr, candidate))
                    prev = curr
                    curr = candidate
                    chain.add(toNormalized(curr))
                }
                rawChains.add(chain)
            }
        }

        // 2. 남은 폐곡선(예: ㅇ, ㅁ — 모든 노드 degree == 2) 추적
        val sortedNodes = adjacency.keys.sorted()
        for (start in sortedNodes) {
            val neighbors = adjacency[start].orEmpty()
            for (firstNext in neighbors) {
                val firstEdge = edgeKey(start, firstNext)
                if (!visitedEdges.add(firstEdge)) continue

                val chain = ArrayList<NormalizedPoint>()
                chain.add(toNormalized(start))
                var prev = start
                var curr = firstNext
                chain.add(toNormalized(curr))

                while (curr != start) {
                    val currNeighbors = adjacency[curr].orEmpty()
                    val candidate = currNeighbors.firstOrNull { next ->
                        next != prev && !visitedEdges.contains(edgeKey(curr, next))
                    } ?: break
                    visitedEdges.add(edgeKey(curr, candidate))
                    prev = curr
                    curr = candidate
                    chain.add(toNormalized(curr))
                }
                rawChains.add(chain)
            }
        }

        // 3. 고립 점 보존
        for ((node, neighbors) in adjacency) {
            if (neighbors.isEmpty()) {
                val p = toNormalized(node)
                rawChains.add(listOf(p, p))
            }
        }

        // 4. RDP 단순화 및 통계 계산
        val simplified = rawChains.map { chain ->
            if (rdpEpsilon > 0f && chain.size > 2) {
                simplifyRdp(chain, rdpEpsilon)
            } else {
                chain
            }
        }

        var sumX = 0.0
        var sumY = 0.0
        var count = 0
        var minX = 1f
        var minY = 1f
        var maxX = 0f
        var maxY = 0f
        var totalLength = 0f

        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!grid.isForeground(x, y)) continue
                val nx = x / denomX
                val ny = y / denomY
                sumX += nx
                sumY += ny
                count++
                if (nx < minX) minX = nx
                if (ny < minY) minY = ny
                if (nx > maxX) maxX = nx
                if (ny > maxY) maxY = ny
            }
        }

        for (chain in simplified) {
            for (i in 0 until chain.size - 1) {
                val a = chain[i]
                val b = chain[i + 1]
                totalLength += hypot(b.x - a.x, b.y - a.y)
            }
        }

        if (count == 0) {
            return ExtractedPolylines(
                polylines = emptyList(),
                totalRefLength = 0f,
                centroidX = 0.5f,
                centroidY = 0.5f,
                boundsLeft = 0f,
                boundsTop = 0f,
                boundsRight = 0f,
                boundsBottom = 0f,
            )
        }

        return ExtractedPolylines(
            polylines = simplified,
            totalRefLength = totalLength,
            centroidX = (sumX / count).toFloat(),
            centroidY = (sumY / count).toFloat(),
            boundsLeft = minX,
            boundsTop = minY,
            boundsRight = maxX,
            boundsBottom = maxY,
        )
    }

    internal fun simplifyRdp(points: List<NormalizedPoint>, epsilon: Float): List<NormalizedPoint> {
        if (points.size <= 2) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true

        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.lastIndex)

        while (stack.isNotEmpty()) {
            val (start, end) = stack.removeLast()
            var maxDist = 0f
            var splitIndex = -1
            val a = points[start]
            val b = points[end]
            for (i in start + 1 until end) {
                val dist = perpendicularDistance(points[i], a, b)
                if (dist > maxDist) {
                    maxDist = dist
                    splitIndex = i
                }
            }
            if (maxDist > epsilon && splitIndex >= 0) {
                keep[splitIndex] = true
                stack.addLast(start to splitIndex)
                stack.addLast(splitIndex to end)
            }
        }

        return buildList {
            for (i in points.indices) {
                if (keep[i]) add(points[i])
            }
        }
    }

    private fun perpendicularDistance(
        p: NormalizedPoint,
        a: NormalizedPoint,
        b: NormalizedPoint,
    ): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy)
        if (len < 1e-6f) {
            return hypot(p.x - a.x, p.y - a.y)
        }
        return abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / len
    }
}
