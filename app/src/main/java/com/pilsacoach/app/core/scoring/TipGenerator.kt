package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.hangul.HangulSyllable
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import kotlin.math.abs

data class TipOutcome(
    val tipCode: TipCode,
    val message: String,
    val overlay: WeakOverlay?,
)

/**
 * 가장 낮은 지표 1개를 바탕으로 한국어 1줄 코칭 팁과 정규화 캔버스 오버레이를 생성한다.
 */
object TipGenerator {

    fun generateInvalid(flag: InvalidInputFlag): TipOutcome = when (flag) {
        InvalidInputFlag.EMPTY_CELL -> TipOutcome(
            tipCode = TipCode.EMPTY_CELL,
            message = "글자를 먼저 써주세요.",
            overlay = null,
        )
        InvalidInputFlag.TOO_SHORT -> TipOutcome(
            tipCode = TipCode.TOO_SHORT,
            message = "획이 아직 많이 짧아요. 글자를 끝까지 써볼까요?",
            overlay = null,
        )
        InvalidInputFlag.TOO_DENSE -> TipOutcome(
            tipCode = TipCode.TOO_DENSE,
            message = "획이 많아요. 한 번씩만 가볍게 써보세요.",
            overlay = null,
        )
        InvalidInputFlag.NONE -> TipOutcome(TipCode.GREAT_JOB, "아주 잘 썼어요!", null)
    }

    fun generateForMetric(
        scoreTotal: Float,
        weakMetric: ScoringMetric,
        syllable: HangulSyllable?,
        refCentroid: NormalizedPoint,
        userCentroid: NormalizedPoint,
        refBounds: CellRect,
        userBounds: CellRect,
        zoneEval: ZoneBalanceEvaluation,
        mismatchPoints: List<NormalizedPoint>,
        dominantTiltAngleDeg: Float,
    ): TipOutcome {
        if (scoreTotal >= 85f) {
            val structLabel = syllable?.structureType?.displayName
            val msg = if (structLabel != null) {
                "균형이 아주 좋아요! '${structLabel}' 감각이 잘 잡히고 있어요."
            } else {
                "균형과 줄맞춤이 아주 깔끔해요!"
            }
            return TipOutcome(TipCode.GREAT_JOB, msg, overlay = null)
        }

        return when (weakMetric) {
            ScoringMetric.ALIGNMENT -> {
                val dx = userCentroid.x - refCentroid.x
                val dy = userCentroid.y - refCentroid.y
                val (code, msg) = if (abs(dx) >= abs(dy)) {
                    if (dx < 0f) {
                        TipCode.ALIGN_SHIFT_LEFT to "글자가 왼쪽으로 조금 치우쳤어요. 칸 중앙에 맞춰보세요."
                    } else {
                        TipCode.ALIGN_SHIFT_RIGHT to "글자가 오른쪽으로 조금 치우쳤어요. 칸 중앙에 맞춰보세요."
                    }
                } else {
                    if (dy < 0f) {
                        TipCode.ALIGN_SHIFT_UP to "글자가 위로 조금 올라갔어요. 가운데 선에 맞춰보세요."
                    } else {
                        TipCode.ALIGN_SHIFT_DOWN to "글자가 아래로 조금 내려갔어요. 가운데 선에 맞춰보세요."
                    }
                }
                TipOutcome(code, msg, WeakOverlay.CentroidArrow(from = userCentroid, to = refCentroid))
            }

            ScoringMetric.SIZE -> {
                val userArea = (userBounds.width * userBounds.height).coerceAtLeast(1e-4f)
                val refArea = (refBounds.width * refBounds.height).coerceAtLeast(1e-4f)
                val ratio = userArea / refArea
                val (code, msg) = when {
                    ratio < 0.78f -> TipCode.SIZE_TOO_SMALL to "본보기보다 조금 작아요. 칸을 좀 더 넉넉히 써보세요."
                    ratio > 1.28f -> TipCode.SIZE_TOO_LARGE to "본보기보다 조금 커요. 여유 있게 여백을 남겨보세요."
                    else -> TipCode.SIZE_ASPECT_SKEWED to "가로·세로 비율이 조금 달라졌어요. 본보기 폭을 참고해보세요."
                }
                TipOutcome(code, msg, WeakOverlay.BoundsComparison(refRect = refBounds, userRect = userBounds))
            }

            ScoringMetric.SHAPE -> TipOutcome(
                tipCode = TipCode.SHAPE_DEVIATION,
                message = "표시된 부분의 획 흐름을 본보기와 한 번 더 비교해보세요.",
                overlay = WeakOverlay.ShapeMismatchPoints(mismatchPoints),
            )

            ScoringMetric.ZONE_BALANCE -> {
                val zone = zoneEval.worstZone
                val diff = zoneEval.worstUserRatio - zoneEval.worstRefRatio
                val (code, msg) = when (zone.role) {
                    ZoneRole.JONG -> {
                        val jongLabel = syllable?.jongChar?.let { " '$it'" } ?: ""
                        if (diff < 0f) {
                            TipCode.ZONE_JONG_WEAK to "하단 받침$jongLabel 영역이 조금 작거나 비어 있어요."
                        } else {
                            TipCode.ZONE_JONG_HEAVY to "하단 받침$jongLabel 영역이 조금 크게 자리 잡았어요."
                        }
                    }
                    ZoneRole.CHO -> TipCode.ZONE_CHO_SHIFT to "${zone.label} 비중을 본보기에 맞춰 조절해보세요."
                    ZoneRole.JUNG -> TipCode.ZONE_JUNG_SHIFT to "${zone.label} 비중을 조금 더 고르게 맞춰보세요."
                    ZoneRole.GENERIC -> TipCode.ZONE_IMBALANCE to "${zone.label} 영역의 잉크 균형을 조금 맞춰보세요."
                }
                TipOutcome(code, msg, WeakOverlay.ZoneHighlightRect(rect = zone.rect, label = zone.label))
            }

            ScoringMetric.TILT -> TipOutcome(
                tipCode = TipCode.TILT_UNSTABLE,
                message = "가로·세로 획이 살짝 기울었어요. 격자선을 따라 곧게 그어보세요.",
                overlay = WeakOverlay.TiltAxisLine(angleDegrees = dominantTiltAngleDeg, center = userCentroid),
            )
        }
    }
}
