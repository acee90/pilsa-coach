package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 정규화 폴리라인([0, 1]×[0, 1])의 호 길이 균등 리샘플링 및 기하 요약 유틸.
 */
object PointResampler {

    const val DEFAULT_SAMPLE_STEP = 0.015f

    fun totalLength(polylines: List<List<NormalizedPoint>>): Float {
        var length = 0f
        for (line in polylines) {
            for (i in 0 until line.size - 1) {
                val a = line[i]
                val b = line[i + 1]
                length += hypot(b.x - a.x, b.y - a.y)
            }
        }
        return length
    }

    fun resamplePolylines(
        polylines: List<List<NormalizedPoint>>,
        step: Float = DEFAULT_SAMPLE_STEP,
    ): List<NormalizedPoint> {
        val safeStep = max(0.005f, step)
        val result = ArrayList<NormalizedPoint>()

        for (line in polylines) {
            if (line.isEmpty()) continue
            if (line.size == 1) {
                result.add(line.first())
                continue
            }

            result.add(line.first())
            var accumulated = 0f
            for (i in 0 until line.size - 1) {
                val a = line[i]
                val b = line[i + 1]
                val segLen = hypot(b.x - a.x, b.y - a.y)
                if (segLen < 1e-6f) continue

                var dist = safeStep - accumulated
                while (dist <= segLen) {
                    val t = dist / segLen
                    result.add(
                        NormalizedPoint(
                            x = a.x + (b.x - a.x) * t,
                            y = a.y + (b.y - a.y) * t,
                        ),
                    )
                    dist += safeStep
                }
                accumulated = segLen - (dist - safeStep)
            }

            val last = line.last()
            val prev = result.last()
            if (hypot(last.x - prev.x, last.y - prev.y) > safeStep * 0.25f) {
                result.add(last)
            }
        }

        return result
    }

    fun computeBounds(points: List<NormalizedPoint>): CellRect {
        if (points.isEmpty()) return CellRect(0f, 0f, 0f, 0f)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in points) {
            minX = min(minX, p.x)
            minY = min(minY, p.y)
            maxX = max(maxX, p.x)
            maxY = max(maxY, p.y)
        }
        return CellRect(minX, minY, maxX, maxY)
    }

    fun computeCentroid(points: List<NormalizedPoint>): NormalizedPoint {
        if (points.isEmpty()) return NormalizedPoint(0.5f, 0.5f)
        var sumX = 0.0
        var sumY = 0.0
        for (p in points) {
            sumX += p.x
            sumY += p.y
        }
        return NormalizedPoint(
            x = (sumX / points.size).toFloat(),
            y = (sumY / points.size).toFloat(),
        )
    }
}
