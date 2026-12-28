package com.pilsacoach.app.core.ink

import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.Stroke

/**
 * androidx.ink.geometry.Intersection 기반 획 단위 지우개.
 * startErase / endErase에서 previousPoint를 반드시 초기화해 획 간 의도치 않은 연결 삭제를 막는다.
 */
class StrokeEraser(
    private val eraserPaddingPx: Float = DEFAULT_ERASER_PADDING_PX,
) {
    private var previousPoint: MutableVec? = null

    fun startErase() {
        previousPoint = null
    }

    fun endErase() {
        previousPoint = null
    }

    /**
     * 현재 포인터 좌표 (x, y)를 지나는 지우개 세그먼트와 교차하는 [Stroke]를 제거한 새 리스트를 반환한다.
     */
    fun eraseAt(x: Float, y: Float, strokes: List<Stroke>): List<Stroke> {
        val current = MutableVec(x, y)
        val prev = previousPoint
        previousPoint = current

        if (strokes.isEmpty()) return strokes
        val start = prev ?: current
        val segment = MutableSegment(start, current)
        val parallelogram = MutableParallelogram()
            .populateFromSegmentAndPadding(segment, eraserPaddingPx)

        val remaining = strokes.filterNot { stroke ->
            stroke.shape.intersects(parallelogram, AffineTransform.IDENTITY)
        }
        return if (remaining.size == strokes.size) strokes else remaining
    }

    companion object {
        const val DEFAULT_ERASER_PADDING_PX = 20f
    }
}
