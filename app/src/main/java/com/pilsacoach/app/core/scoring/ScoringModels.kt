package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.hangul.HangulSyllable
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.skeleton.NormalizedPoint

enum class ScoringMetric(val displayName: String, val shortLabel: String) {
    ALIGNMENT("중심·줄맞춤", "정렬"),
    SIZE("크기·비율", "크기"),
    SHAPE("형태 유사도", "형태"),
    ZONE_BALANCE("초·중·종성 균형", "균형"),
    TILT("기울기 안정성", "기울기"),
}

enum class InvalidInputFlag {
    NONE,
    EMPTY_CELL,
    TOO_SHORT,
    TOO_DENSE,
}

enum class TipCode {
    EMPTY_CELL,
    TOO_SHORT,
    TOO_DENSE,
    ALIGN_SHIFT_LEFT,
    ALIGN_SHIFT_RIGHT,
    ALIGN_SHIFT_UP,
    ALIGN_SHIFT_DOWN,
    SIZE_TOO_SMALL,
    SIZE_TOO_LARGE,
    SIZE_ASPECT_SKEWED,
    SHAPE_DEVIATION,
    ZONE_JONG_WEAK,
    ZONE_JONG_HEAVY,
    ZONE_CHO_SHIFT,
    ZONE_JUNG_SHIFT,
    ZONE_IMBALANCE,
    TILT_UNSTABLE,
    GREAT_JOB,
}

/**
 * 캔버스 칸 위(정규화 좌표 [0, 1]×[0, 1])에 그려지는 최약 지표 시각적 하이라이트 오버레이.
 */
sealed interface WeakOverlay {
    data class ZoneHighlightRect(val rect: CellRect, val label: String) : WeakOverlay
    data class CentroidArrow(val from: NormalizedPoint, val to: NormalizedPoint) : WeakOverlay
    data class BoundsComparison(val refRect: CellRect, val userRect: CellRect) : WeakOverlay
    data class ShapeMismatchPoints(val points: List<NormalizedPoint>) : WeakOverlay
    data class TiltAxisLine(val angleDegrees: Float, val center: NormalizedPoint) : WeakOverlay
}

data class CharacterScoreResult(
    val targetChar: Char,
    val syllable: HangulSyllable?,
    val invalidFlag: InvalidInputFlag,
    val inkLengthRatio: Float,
    val scoreTotal: Float,
    val scoreAlignment: Float,
    val scoreSize: Float,
    val scoreSimilarity: Float,
    val scoreZoneBalance: Float,
    val scoreTilt: Float,
    val weakMetric: ScoringMetric?,
    val tipCode: TipCode,
    val tipMessage: String,
    val shouldSuggestRetry: Boolean,
    val weakOverlay: WeakOverlay?,
)

data class SentenceAggregateMetrics(
    val lineAlignmentScore: Float,
    val sizeConsistencyScore: Float,
)
