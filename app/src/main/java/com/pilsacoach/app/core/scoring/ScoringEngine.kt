package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * 획순 비강제 온디바이스 기하 5대 채점 엔진 + 무효 입력 방어(InkLengthRatio).
 * - Alignment (0.20)
 * - Size & Proportion (0.15)
 * - Shape Similarity (0.30, 양방향 Chamfer 거리 vs 기준 스켈레톤)
 * - Zone Balance (0.25, S1~S6 Reference-Relative Zone Balance)
 * - Tilt Stability (0.10)
 */
object ScoringEngine {

    const val RETRY_THRESHOLD = 70f

    private const val WEIGHT_ALIGN = 0.20f
    private const val WEIGHT_SIZE = 0.15f
    private const val WEIGHT_SHAPE = 0.30f
    private const val WEIGHT_ZONE = 0.25f
    private const val WEIGHT_TILT = 0.10f

    private const val MIN_INK_RATIO = 0.50f
    private const val MAX_INK_RATIO = 2.00f
    private const val SHORT_SIMILARITY_CAP = 30f
    private const val SHORT_TOTAL_CAP = 40f
    private const val DENSE_SIMILARITY_CAP = 35f
    private const val DENSE_TOTAL_CAP = 45f

    private const val WEAK_METRIC_PENALTY_THRESHOLD = 70f
    private const val WEAK_METRIC_PENALTY_FACTOR = 0.25f

    fun scoreCharacter(
        targetChar: Char,
        guide: GlyphGuideData,
        userPolylines: List<List<NormalizedPoint>>,
        expectedBaselineY: Float? = null,
    ): CharacterScoreResult {
        val syllable = HangulDecomposer.decompose(targetChar)
        val userPoints = PointResampler.resamplePolylines(userPolylines)
        if (userPoints.isEmpty()) {
            val tip = TipGenerator.generateInvalid(InvalidInputFlag.EMPTY_CELL)
            return CharacterScoreResult(
                targetChar = targetChar,
                syllable = syllable,
                invalidFlag = InvalidInputFlag.EMPTY_CELL,
                inkLengthRatio = 0f,
                scoreTotal = 0f,
                scoreAlignment = 0f,
                scoreSize = 0f,
                scoreSimilarity = 0f,
                scoreZoneBalance = 0f,
                scoreTilt = 0f,
                weakMetric = null,
                tipCode = tip.tipCode,
                tipMessage = tip.message,
                shouldSuggestRetry = true,
                weakOverlay = null,
            )
        }

        val refLength = max(0.05f, guide.totalRefLength)
        val userLength = PointResampler.totalLength(userPolylines)
        val inkLengthRatio = userLength / refLength

        val invalidFlag = when {
            inkLengthRatio < MIN_INK_RATIO -> InvalidInputFlag.TOO_SHORT
            inkLengthRatio > MAX_INK_RATIO -> InvalidInputFlag.TOO_DENSE
            else -> InvalidInputFlag.NONE
        }

        val refPoints = PointResampler.resamplePolylines(guide.polylines)
        val refCentroid = NormalizedPoint(guide.centroidX, guide.centroidY)
        val refBounds = CellRect(
            left = guide.boundsLeft,
            top = guide.boundsTop,
            right = guide.boundsRight,
            bottom = guide.boundsBottom,
        )
        val userCentroid = PointResampler.computeCentroid(userPoints)
        val userBounds = PointResampler.computeBounds(userPoints)

        // 1. Alignment (중심 · 줄맞춤 편차)
        val centroidError = hypot(userCentroid.x - refCentroid.x, userCentroid.y - refCentroid.y)
        val alignError = if (expectedBaselineY != null) {
            val baselineError = abs(userBounds.bottom - expectedBaselineY)
            centroidError * 0.7f + baselineError * 0.3f
        } else {
            centroidError
        }
        val scoreAlignment = softScore(alignError, freeMargin = 0.015f, scale = 0.11f)

        // 2. Size & Proportion (크기 일관성)
        val refW = max(0.05f, refBounds.width)
        val refH = max(0.05f, refBounds.height)
        val userW = max(0.02f, userBounds.width)
        val userH = max(0.02f, userBounds.height)
        val sizeRelError = (abs(userW - refW) / refW + abs(userH - refH) / refH) * 0.5f
        val aspectError = abs(ln((userW / userH) / (refW / refH)))
        val scoreSize = softScore(sizeRelError * 0.7f + aspectError * 0.3f, freeMargin = 0.04f, scale = 0.24f)

        // 3. Shape Similarity (중심/스케일 약보정 + 양방향 Chamfer + 상위 20% 꼬리 오차 반영)
        val refDiag = max(0.05f, hypot(refW, refH))
        val userDiag = max(0.05f, hypot(userW, userH))
        val clampedScale = (refDiag / userDiag).coerceIn(0.90f, 1.12f)
        val userCenter = NormalizedPoint(userBounds.centerX, userBounds.centerY)
        val refCenter = NormalizedPoint(refBounds.centerX, refBounds.centerY)
        val alignedUser = userPoints.map { pt ->
            NormalizedPoint(
                x = (refCenter.x + (pt.x - userCenter.x) * clampedScale).coerceIn(0f, 1f),
                y = (refCenter.y + (pt.y - userCenter.y) * clampedScale).coerceIn(0f, 1f),
            )
        }

        val userToRefDists = alignedUser.map { guide.sampleDistance(it.x, it.y) }
        val effectiveUserToRef = blendedMeanAndTail(userToRefDists)
        val refToUserDists = refPoints.map { rp ->
            var best = Float.POSITIVE_INFINITY
            for (up in alignedUser) {
                val d = hypot(rp.x - up.x, rp.y - up.y)
                if (d < best) best = d
            }
            rp to best
        }
        val effectiveRefToUser = blendedMeanAndTail(refToUserDists.map { it.second })
        val bidirectionalChamfer = (effectiveUserToRef + effectiveRefToUser) * 0.5f
        var scoreSimilarity = softScore(bidirectionalChamfer, freeMargin = 0.012f, scale = 0.075f)

        val mismatchPoints = refToUserDists
            .sortedByDescending { it.second }
            .take(max(3, (refToUserDists.size * 0.2f).toInt()))
            .filter { it.second > 0.02f }
            .map { it.first }

        // 4. Zone Balance (S1~S6 Reference-Relative Zone Balance)
        val zoneEval = ZonePartitioner.evaluate(syllable?.structureType, refPoints, userPoints)
        val scoreZoneBalance = softScore(zoneEval.l1Error, freeMargin = 0.03f, scale = 0.19f)

        // 5. Tilt Stability (수평·수직 기준축 대비 기울어짐 편차)
        val (scoreTilt, dominantTiltDeg) = computeTiltStability(userPolylines)

        // 무효 입력 캡 적용
        when (invalidFlag) {
            InvalidInputFlag.TOO_SHORT -> scoreSimilarity = min(scoreSimilarity, SHORT_SIMILARITY_CAP)
            InvalidInputFlag.TOO_DENSE -> scoreSimilarity = min(scoreSimilarity, DENSE_SIMILARITY_CAP)
            else -> Unit
        }

        var scoreTotal =
            WEIGHT_ALIGN * scoreAlignment +
                WEIGHT_SIZE * scoreSize +
                WEIGHT_SHAPE * scoreSimilarity +
                WEIGHT_ZONE * scoreZoneBalance +
                WEIGHT_TILT * scoreTilt

        // 단일 지표가 크게 무너진 경우 평균으로 희석되지 않도록 페널티 적용
        val minMetricScore = minOf(scoreAlignment, scoreSize, scoreSimilarity, scoreZoneBalance, scoreTilt)
        if (minMetricScore < WEAK_METRIC_PENALTY_THRESHOLD) {
            scoreTotal -= (WEAK_METRIC_PENALTY_THRESHOLD - minMetricScore) * WEAK_METRIC_PENALTY_FACTOR
        }

        scoreTotal = when (invalidFlag) {
            InvalidInputFlag.TOO_SHORT -> min(scoreTotal, SHORT_TOTAL_CAP)
            InvalidInputFlag.TOO_DENSE -> min(scoreTotal, DENSE_TOTAL_CAP)
            else -> scoreTotal
        }.coerceIn(0f, 100f)

        val metricScores = listOf(
            ScoringMetric.ALIGNMENT to scoreAlignment,
            ScoringMetric.SIZE to scoreSize,
            ScoringMetric.SHAPE to scoreSimilarity,
            ScoringMetric.ZONE_BALANCE to scoreZoneBalance,
            ScoringMetric.TILT to scoreTilt,
        )
        val weakMetric = metricScores.minByOrNull { it.second }?.first ?: ScoringMetric.SHAPE

        val tipOutcome = if (invalidFlag != InvalidInputFlag.NONE) {
            TipGenerator.generateInvalid(invalidFlag)
        } else {
            TipGenerator.generateForMetric(
                scoreTotal = scoreTotal,
                weakMetric = weakMetric,
                syllable = syllable,
                refCentroid = refCentroid,
                userCentroid = userCentroid,
                refBounds = refBounds,
                userBounds = userBounds,
                zoneEval = zoneEval,
                mismatchPoints = mismatchPoints,
                dominantTiltAngleDeg = dominantTiltDeg,
            )
        }

        return CharacterScoreResult(
            targetChar = targetChar,
            syllable = syllable,
            invalidFlag = invalidFlag,
            inkLengthRatio = inkLengthRatio,
            scoreTotal = scoreTotal,
            scoreAlignment = scoreAlignment,
            scoreSize = scoreSize,
            scoreSimilarity = scoreSimilarity,
            scoreZoneBalance = scoreZoneBalance,
            scoreTilt = scoreTilt,
            weakMetric = if (scoreTotal >= 85f && invalidFlag == InvalidInputFlag.NONE) null else weakMetric,
            tipCode = tipOutcome.tipCode,
            tipMessage = tipOutcome.message,
            shouldSuggestRetry = scoreTotal < RETRY_THRESHOLD || invalidFlag != InvalidInputFlag.NONE,
            weakOverlay = tipOutcome.overlay,
        )
    }

    /**
     * 문장 모드 행별 베이스라인 정렬(lineAlignmentScore)과 글자 높이 일관성(sizeConsistencyScore)을 집계한다.
     */
    fun scoreSentenceAggregate(slotBoundsByRow: Map<Int, List<CellRect>>): SentenceAggregateMetrics {
        val baselineStdDevs = ArrayList<Float>()
        val heights = ArrayList<Float>()

        for (boundsList in slotBoundsByRow.values) {
            val valid = boundsList.filter { it.height > 0.02f }
            if (valid.isEmpty()) continue
            valid.forEach { heights.add(it.height) }

            if (valid.size >= 2) {
                val meanBottom = valid.map { it.bottom }.average().toFloat()
                val variance = valid.map { (it.bottom - meanBottom).let { d -> d * d } }.average().toFloat()
                baselineStdDevs.add(sqrt(variance))
            }
        }

        val lineAlignmentScore = if (baselineStdDevs.isEmpty()) {
            100f
        } else {
            val avgStd = baselineStdDevs.average().toFloat()
            softScore(avgStd, freeMargin = 0.01f, scale = 0.08f)
        }

        val sizeConsistencyScore = if (heights.size < 2) {
            100f
        } else {
            val meanH = heights.average().toFloat().coerceAtLeast(1e-4f)
            val stdH = sqrt(heights.map { (it - meanH).let { d -> d * d } }.average().toFloat())
            val cv = stdH / meanH
            softScore(cv, freeMargin = 0.03f, scale = 0.17f)
        }

        return SentenceAggregateMetrics(
            lineAlignmentScore = lineAlignmentScore,
            sizeConsistencyScore = sizeConsistencyScore,
        )
    }

    private fun computeTiltStability(polylines: List<List<NormalizedPoint>>): Pair<Float, Float> {
        var weightSum = 0f
        var absDevSum = 0f
        var signedSum = 0f

        for (line in polylines) {
            for (i in 0 until line.size - 1) {
                val a = line[i]
                val b = line[i + 1]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val len = hypot(dx, dy)
                if (len < 0.04f) continue

                val angleDeg = Math.toDegrees(atan2(abs(dy).toDouble(), abs(dx).toDouble())).toFloat()
                val (absDev, signedDev) = when {
                    angleDeg <= 25f -> {
                        val s = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        val normalizedSigned = when {
                            s > 90f -> s - 180f
                            s < -90f -> s + 180f
                            else -> s
                        }
                        angleDeg to normalizedSigned
                    }
                    angleDeg >= 65f -> {
                        val dev = 90f - angleDeg
                        val sign = if (dx * dy >= 0f) 1f else -1f
                        dev to (dev * sign)
                    }
                    else -> continue
                }

                weightSum += len
                absDevSum += absDev * len
                signedSum += signedDev * len
            }
        }

        if (weightSum <= 0f) return 90f to 0f
        val meanAbsDeg = absDevSum / weightSum
        val meanSignedDeg = signedSum / weightSum
        val score = softScore(meanAbsDeg, freeMargin = 1.0f, scale = 6.5f)
        return score to meanSignedDeg
    }

    private fun blendedMeanAndTail(distances: List<Float>): Float {
        if (distances.isEmpty()) return 0f
        val mean = distances.average().toFloat()
        val tailCount = max(1, (distances.size * 0.2f).toInt())
        val tailMean = distances.sortedDescending().take(tailCount).average().toFloat()
        return mean * 0.65f + tailMean * 0.35f
    }

    internal fun softScore(
        error: Float,
        freeMargin: Float,
        scale: Float,
        power: Float = 1.6f,
    ): Float {
        val excess = max(0f, error - freeMargin)
        if (excess <= 0f) return 100f
        val ratio = excess / max(1e-5f, scale)
        return (100f * exp(-ratio.pow(power))).coerceIn(0f, 100f)
    }
}
