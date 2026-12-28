package com.pilsacoach.app.core.skeleton

const val SKELETON_ALGO_VERSION = 1

data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

/**
 * 글자 가이드 렌더링 및 Phase 2 채점에 공용으로 사용하는 스켈레톤/거리장 캐시 모델.
 */
data class GlyphGuideData(
    val fontId: String,
    val charCode: Int,
    val polylines: List<List<NormalizedPoint>>,
    val totalRefLength: Float,
    val centroidX: Float,
    val centroidY: Float,
    val boundsLeft: Float,
    val boundsTop: Float,
    val boundsRight: Float,
    val boundsBottom: Float,
    val dtSize: Int,
    val distanceField: FloatArray,
) {
    fun sampleDistance(nx: Float, ny: Float): Float =
        DistanceTransform.sample(distanceField, dtSize, nx, ny)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GlyphGuideData) return false
        return fontId == other.fontId &&
            charCode == other.charCode &&
            polylines == other.polylines &&
            totalRefLength == other.totalRefLength &&
            centroidX == other.centroidX &&
            centroidY == other.centroidY &&
            boundsLeft == other.boundsLeft &&
            boundsTop == other.boundsTop &&
            boundsRight == other.boundsRight &&
            boundsBottom == other.boundsBottom &&
            dtSize == other.dtSize &&
            distanceField.contentEquals(other.distanceField)
    }

    override fun hashCode(): Int {
        var result = fontId.hashCode()
        result = 31 * result + charCode
        result = 31 * result + polylines.hashCode()
        result = 31 * result + totalRefLength.hashCode()
        result = 31 * result + centroidX.hashCode()
        result = 31 * result + centroidY.hashCode()
        result = 31 * result + boundsLeft.hashCode()
        result = 31 * result + boundsTop.hashCode()
        result = 31 * result + boundsRight.hashCode()
        result = 31 * result + boundsBottom.hashCode()
        result = 31 * result + dtSize
        result = 31 * result + distanceField.contentHashCode()
        return result
    }
}
