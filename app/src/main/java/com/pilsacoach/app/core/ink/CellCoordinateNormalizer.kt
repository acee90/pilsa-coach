package com.pilsacoach.app.core.ink

import kotlin.math.max
import kotlin.math.min

/**
 * Android RectF 의존성을 피하기 위한 순수 Kotlin 사각형 모델.
 */
data class CellRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun contains(x: Float, y: Float): Boolean =
        x in left..right && y in top..bottom

    fun overlapArea(other: CellRect): Float {
        val ox = max(0f, min(right, other.right) - max(left, other.left))
        val oy = max(0f, min(bottom, other.bottom) - max(top, other.top))
        return ox * oy
    }
}

/**
 * 필기 칸 로컬 정규화 좌표 [0, 1] × [0, 1] ↔ 캔버스 픽셀 좌표 변환기.
 */
object CellCoordinateNormalizer {

    fun toNormalized(x: Float, y: Float, cellRect: CellRect): Pair<Float, Float> {
        val w = cellRect.width.takeIf { it > 1e-4f } ?: 1f
        val h = cellRect.height.takeIf { it > 1e-4f } ?: 1f
        return Pair((x - cellRect.left) / w, (y - cellRect.top) / h)
    }

    fun toCanvas(nx: Float, ny: Float, cellRect: CellRect): Pair<Float, Float> {
        return Pair(
            cellRect.left + nx * cellRect.width,
            cellRect.top + ny * cellRect.height,
        )
    }
}
