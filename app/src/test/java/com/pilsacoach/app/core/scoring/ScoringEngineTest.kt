package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.skeleton.BinaryGrid
import com.pilsacoach.app.core.skeleton.DistanceTransform
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {

    private fun buildNeungGuide(): GlyphGuideData {
        // 합성 '능' 스켈레톤: 상단 ㄴ(y=0.16..0.32), 중단 ㅡ(y=0.50), 하단 ㅇ 사각고리(y=0.72..0.88)
        val polylines = listOf(
            // ㄴ
            listOf(NormalizedPoint(0.28f, 0.16f), NormalizedPoint(0.28f, 0.31f), NormalizedPoint(0.72f, 0.31f)),
            // ㅡ
            listOf(NormalizedPoint(0.20f, 0.50f), NormalizedPoint(0.80f, 0.50f)),
            // ㅇ (하단 받침)
            listOf(
                NormalizedPoint(0.36f, 0.72f),
                NormalizedPoint(0.64f, 0.72f),
                NormalizedPoint(0.64f, 0.88f),
                NormalizedPoint(0.36f, 0.88f),
                NormalizedPoint(0.36f, 0.72f),
            ),
        )
        return buildGuideFromPolylines("test_font", '능', polylines)
    }

    private fun buildGuideFromPolylines(
        fontId: String,
        ch: Char,
        polylines: List<List<NormalizedPoint>>,
    ): GlyphGuideData {
        val gridSize = 128
        val grid = BinaryGrid(gridSize, gridSize)
        val resampled = PointResampler.resamplePolylines(polylines, step = 0.008f)
        for (pt in resampled) {
            val gx = (pt.x * (gridSize - 1)).toInt().coerceIn(0, gridSize - 1)
            val gy = (pt.y * (gridSize - 1)).toInt().coerceIn(0, gridSize - 1)
            grid.set(gx, gy, 1)
        }
        val dt = DistanceTransform.compute(grid, gridSize)
        val bounds = PointResampler.computeBounds(resampled)
        val centroid = PointResampler.computeCentroid(resampled)
        return GlyphGuideData(
            fontId = fontId,
            charCode = ch.code,
            polylines = polylines,
            totalRefLength = PointResampler.totalLength(polylines),
            centroidX = centroid.x,
            centroidY = centroid.y,
            boundsLeft = bounds.left,
            boundsTop = bounds.top,
            boundsRight = bounds.right,
            boundsBottom = bounds.bottom,
            dtSize = gridSize,
            distanceField = dt,
        )
    }

    @Test
    fun exactReferenceTraceScoresHigh() {
        val guide = buildNeungGuide()
        val result = ScoringEngine.scoreCharacter('능', guide, guide.polylines)

        assertEquals(InvalidInputFlag.NONE, result.invalidFlag)
        assertTrue("Expected high total score, got ${result.scoreTotal}", result.scoreTotal >= 90f)
        assertTrue(!result.shouldSuggestRetry)
        assertEquals(TipCode.GREAT_JOB, result.tipCode)
    }

    @Test
    fun emptyInputReturnsEmptyCellFlag() {
        val guide = buildNeungGuide()
        val result = ScoringEngine.scoreCharacter('능', guide, emptyList())
        assertEquals(InvalidInputFlag.EMPTY_CELL, result.invalidFlag)
        assertEquals(0f, result.scoreTotal, 1e-4f)
        assertTrue(result.shouldSuggestRetry)
    }

    @Test
    fun shortAndDenseStrokesTriggerInkLengthCaps() {
        val guide = buildNeungGuide()
        val tooShort = listOf(listOf(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.58f, 0.5f)))
        val shortRes = ScoringEngine.scoreCharacter('능', guide, tooShort)
        assertEquals(InvalidInputFlag.TOO_SHORT, shortRes.invalidFlag)
        assertTrue(shortRes.scoreSimilarity <= 30f)
        assertTrue(shortRes.scoreTotal <= 40f)
        assertTrue(shortRes.shouldSuggestRetry)

        val denseLines = (0..12).map { i ->
            val y = 0.2f + i * 0.05f
            listOf(NormalizedPoint(0.15f, y), NormalizedPoint(0.85f, y))
        }
        val denseRes = ScoringEngine.scoreCharacter('능', guide, denseLines)
        assertEquals(InvalidInputFlag.TOO_DENSE, denseRes.invalidFlag)
        assertTrue(denseRes.scoreSimilarity <= 35f)
        assertTrue(denseRes.scoreTotal <= 45f)
        assertTrue(denseRes.shouldSuggestRetry)
    }

    @Test
    fun shiftedStrokeReducesAlignmentAndReportsDirection() {
        val guide = buildNeungGuide()
        val shiftedMild = guide.polylines.map { line ->
            line.map { pt -> NormalizedPoint((pt.x + 0.10f).coerceIn(0f, 1f), pt.y) }
        }
        val shiftedRight = guide.polylines.map { line ->
            line.map { pt -> NormalizedPoint((pt.x + 0.20f).coerceIn(0f, 1f), pt.y) }
        }
        val exactRes = ScoringEngine.scoreCharacter('능', guide, guide.polylines)
        val mildRes = ScoringEngine.scoreCharacter('능', guide, shiftedMild)
        val shiftedRes = ScoringEngine.scoreCharacter('능', guide, shiftedRight)

        assertTrue(
            "Mild 10% shift should clearly lower alignment: ${mildRes.scoreAlignment}",
            mildRes.scoreAlignment < 65f,
        )
        assertTrue(
            "Alignment should drop sharply when shifted: exact=${exactRes.scoreAlignment}, shifted=${shiftedRes.scoreAlignment}",
            shiftedRes.scoreAlignment < exactRes.scoreAlignment - 60f,
        )
        assertTrue(shiftedRes.scoreAlignment < 30f)
    }

    @Test
    fun singleStrokeDisplacementTriggersTailErrorAndWeakPenalty() {
        val guide = buildNeungGuide()
        val displacedMiddle = guide.polylines.mapIndexed { idx, line ->
            val dy = if (idx == 1) 0.12f else 0f
            line.map { pt -> NormalizedPoint(pt.x, (pt.y + dy).coerceIn(0f, 1f)) }
        }
        val res = ScoringEngine.scoreCharacter('능', guide, displacedMiddle)
        val unweightedAvg =
            0.20f * res.scoreAlignment +
                0.15f * res.scoreSize +
                0.30f * res.scoreSimilarity +
                0.25f * res.scoreZoneBalance +
                0.10f * res.scoreTilt
        val minMetric = minOf(
            res.scoreAlignment,
            res.scoreSize,
            res.scoreSimilarity,
            res.scoreZoneBalance,
            res.scoreTilt,
        )

        assertTrue("Expected tail error to pull similarity down: ${res.scoreSimilarity}", res.scoreSimilarity < 75f)
        if (minMetric < 70f) {
            assertTrue(
                "Expected weak-metric penalty: total=${res.scoreTotal}, unweighted=$unweightedAvg",
                res.scoreTotal < unweightedAvg,
            )
        }
    }

    @Test
    fun shrunkStrokeReducesSizeScore() {
        val guide = buildNeungGuide()
        val shrunk = guide.polylines.map { line ->
            line.map { pt ->
                NormalizedPoint(
                    0.5f + (pt.x - 0.5f) * 0.45f,
                    0.5f + (pt.y - 0.5f) * 0.45f,
                )
            }
        }
        val res = ScoringEngine.scoreCharacter('능', guide, shrunk)
        assertTrue("Size score should drop for shrunk stroke: ${res.scoreSize}", res.scoreSize < 65f)
    }

    @Test
    fun distortedShapeReducesSimilarityMonotonically() {
        val guide = buildNeungGuide()
        val slightlyDistorted = guide.polylines.mapIndexed { idx, line ->
            val offset = if (idx == 1) 0.12f else 0f
            line.map { pt -> NormalizedPoint(pt.x, (pt.y + offset).coerceIn(0f, 1f)) }
        }
        val heavilyDistorted = listOf(
            listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.8f, 0.8f)),
            listOf(NormalizedPoint(0.8f, 0.2f), NormalizedPoint(0.2f, 0.8f)),
        )
        val exact = ScoringEngine.scoreCharacter('능', guide, guide.polylines)
        val slight = ScoringEngine.scoreCharacter('능', guide, slightlyDistorted)
        val heavy = ScoringEngine.scoreCharacter('능', guide, heavilyDistorted)

        assertTrue(
            "exact=${exact.scoreSimilarity} should exceed slight=${slight.scoreSimilarity}",
            exact.scoreSimilarity > slight.scoreSimilarity,
        )
        assertTrue(
            "slight=${slight.scoreSimilarity} should exceed heavy=${heavy.scoreSimilarity}",
            slight.scoreSimilarity > heavy.scoreSimilarity,
        )
    }

    @Test
    fun missingJongseongInS5TriggersZoneWeakAndHighlightRect() {
        val guide = buildNeungGuide()
        // 하단 받침(ㅇ) 없이 상단 ㄴ과 중단 ㅡ만 작성
        val missingJong = listOf(
            listOf(NormalizedPoint(0.28f, 0.16f), NormalizedPoint(0.28f, 0.31f), NormalizedPoint(0.72f, 0.31f)),
            listOf(NormalizedPoint(0.20f, 0.50f), NormalizedPoint(0.80f, 0.50f)),
        )
        val res = ScoringEngine.scoreCharacter('능', guide, missingJong)
        assertEquals(InvalidInputFlag.NONE, res.invalidFlag)
        assertTrue("Zone balance should drop sharply, got ${res.scoreZoneBalance}", res.scoreZoneBalance < 60f)

        val zoneEval = ZonePartitioner.evaluate(
            res.syllable?.structureType,
            PointResampler.resamplePolylines(guide.polylines),
            PointResampler.resamplePolylines(missingJong),
        )
        assertEquals(ZoneRole.JONG, zoneEval.worstZone.role)
        assertTrue(zoneEval.worstZone.rect.top >= 0.65f)
        assertTrue(zoneEval.worstUserRatio < zoneEval.worstRefRatio)
    }

    @Test
    fun tiltedStrokesReduceTiltStabilityScore() {
        val guide = buildNeungGuide()
        val angleRad = Math.toRadians(18.0)
        val c = kotlin.math.cos(angleRad).toFloat()
        val s = kotlin.math.sin(angleRad).toFloat()
        val tilted = guide.polylines.map { line ->
            line.map { pt ->
                val dx = pt.x - 0.5f
                val dy = pt.y - 0.5f
                NormalizedPoint(
                    (0.5f + dx * c - dy * s).coerceIn(0f, 1f),
                    (0.5f + dx * s + dy * c).coerceIn(0f, 1f),
                )
            }
        }
        val exact = ScoringEngine.scoreCharacter('능', guide, guide.polylines)
        val tiltedRes = ScoringEngine.scoreCharacter('능', guide, tilted)
        assertTrue(
            "Tilt score should drop on 18deg rotation: exact=${exact.scoreTilt}, tilted=${tiltedRes.scoreTilt}",
            tiltedRes.scoreTilt < exact.scoreTilt - 30f,
        )
    }

    @Test
    fun sentenceAggregateMetricsDecreaseWithMisalignmentAndHeightVariance() {
        val aligned = mapOf(
            0 to listOf(
                CellRect(0.2f, 0.2f, 0.8f, 0.85f),
                CellRect(0.2f, 0.21f, 0.8f, 0.84f),
                CellRect(0.2f, 0.2f, 0.8f, 0.86f),
            ),
        )
        val uneven = mapOf(
            0 to listOf(
                CellRect(0.2f, 0.1f, 0.8f, 0.95f),
                CellRect(0.2f, 0.35f, 0.8f, 0.60f),
                CellRect(0.2f, 0.12f, 0.8f, 0.92f),
            ),
        )
        val goodMetrics = ScoringEngine.scoreSentenceAggregate(aligned)
        val badMetrics = ScoringEngine.scoreSentenceAggregate(uneven)

        assertTrue(goodMetrics.lineAlignmentScore > badMetrics.lineAlignmentScore + 20f)
        assertTrue(goodMetrics.sizeConsistencyScore > badMetrics.sizeConsistencyScore + 20f)
    }
}
