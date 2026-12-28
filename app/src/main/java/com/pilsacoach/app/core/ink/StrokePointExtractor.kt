package com.pilsacoach.app.core.ink

import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.pilsacoach.app.core.skeleton.NormalizedPoint

/**
 * Android Jetpack Ink [Stroke] 목록을 채점 엔진 입력용 정규화 폴리라인([0, 1]×[0, 1])으로 변환한다.
 */
object StrokePointExtractor {

    fun extractNormalizedPolylines(
        strokes: List<Stroke>,
        cellRect: CellRect,
    ): List<List<NormalizedPoint>> {
        val scratch = StrokeInput()
        return strokes.mapNotNull { stroke ->
            val inputs = stroke.inputs
            if (inputs.size == 0) return@mapNotNull null
            val points = ArrayList<NormalizedPoint>(inputs.size)
            for (i in 0 until inputs.size) {
                inputs.populate(i, scratch)
                val (nx, ny) = CellCoordinateNormalizer.toNormalized(scratch.x, scratch.y, cellRect)
                points.add(NormalizedPoint(nx, ny))
            }
            points
        }
    }
}
