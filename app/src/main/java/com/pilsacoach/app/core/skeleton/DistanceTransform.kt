package com.pilsacoach.app.core.skeleton

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Felzenszwalb-Huttenlocher 1D 분리 제곱 유클리드 거리 변환(Exact EDT).
 * 스켈레톤 픽셀까지의 거리를 정규화 좌표계([0, 1]) 단위로 계산해 O(1) 조회 테이블을 생성한다.
 */
object DistanceTransform {

    const val DEFAULT_DT_SIZE = 128
    private const val INF = 1e12f

    fun compute(source: BinaryGrid, dtSize: Int = DEFAULT_DT_SIZE): FloatArray {
        require(dtSize >= 2) { "dtSize must be >= 2" }
        val grid = FloatArray(dtSize * dtSize) { INF }
        var hasForeground = false

        val srcW = source.width
        val srcH = source.height
        val srcDenomX = max(1, srcW - 1).toFloat()
        val srcDenomY = max(1, srcH - 1).toFloat()
        val dstMax = dtSize - 1

        for (y in 0 until srcH) {
            for (x in 0 until srcW) {
                if (!source.isForeground(x, y)) continue
                hasForeground = true
                val dx = ((x / srcDenomX) * dstMax + 0.5f).toInt().coerceIn(0, dstMax)
                val dy = ((y / srcDenomY) * dstMax + 0.5f).toInt().coerceIn(0, dstMax)
                grid[dy * dtSize + dx] = 0f
            }
        }

        if (!hasForeground) {
            return FloatArray(dtSize * dtSize) { 1f }
        }

        val lineIn = FloatArray(dtSize)
        val lineOut = FloatArray(dtSize)
        val v = IntArray(dtSize)
        val z = FloatArray(dtSize + 1)

        // Pass 1: Columns
        for (x in 0 until dtSize) {
            for (y in 0 until dtSize) {
                lineIn[y] = grid[y * dtSize + x]
            }
            edt1d(lineIn, lineOut, dtSize, v, z)
            for (y in 0 until dtSize) {
                grid[y * dtSize + x] = lineOut[y]
            }
        }

        // Pass 2: Rows
        for (y in 0 until dtSize) {
            val rowOffset = y * dtSize
            for (x in 0 until dtSize) {
                lineIn[x] = grid[rowOffset + x]
            }
            edt1d(lineIn, lineOut, dtSize, v, z)
            for (x in 0 until dtSize) {
                grid[rowOffset + x] = sqrt(max(0f, lineOut[x])) / dstMax.toFloat()
            }
        }

        return grid
    }

    /** 정규화 좌표 (nx, ny)에서 스켈레톤까지의 최근접 거리를 O(1) 조회한다. */
    fun sample(field: FloatArray, dtSize: Int, nx: Float, ny: Float): Float {
        val clampedX = nx.coerceIn(0f, 1f) * (dtSize - 1)
        val clampedY = ny.coerceIn(0f, 1f) * (dtSize - 1)
        val ix = (clampedX + 0.5f).toInt().coerceIn(0, dtSize - 1)
        val iy = (clampedY + 0.5f).toInt().coerceIn(0, dtSize - 1)
        return field[iy * dtSize + ix]
    }

    private fun edt1d(
        f: FloatArray,
        d: FloatArray,
        n: Int,
        v: IntArray,
        z: FloatArray,
    ) {
        var k = 0
        v[0] = 0
        z[0] = -INF
        z[1] = INF

        for (q in 1 until n) {
            var s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * (q - v[k]))
            while (s <= z[k]) {
                k--
                s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * (q - v[k]))
            }
            k++
            v[k] = q
            z[k] = s
            z[k + 1] = INF
        }

        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) {
                k++
            }
            val diff = q - v[k]
            d[q] = min(INF, diff * diff + f[v[k]])
        }
    }
}
