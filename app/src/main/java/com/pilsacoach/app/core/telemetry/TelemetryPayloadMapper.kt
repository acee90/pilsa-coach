package com.pilsacoach.app.core.telemetry

import com.pilsacoach.app.core.database.GradedSlotRecord
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Pure Kotlin helper for encoding normalized stroke polylines and building telemetry payloads.
 */
object TelemetryPayloadMapper {

    private const val DEFAULT_MAX_STROKES = 24
    private const val DEFAULT_MAX_POINTS_PER_STROKE = 80

    val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encodePolylinesJson(
        polylines: List<List<NormalizedPoint>>,
        maxStrokes: Int = DEFAULT_MAX_STROKES,
        maxPointsPerStroke: Int = DEFAULT_MAX_POINTS_PER_STROKE,
    ): String {
        val compact: List<List<List<Double>>> = polylines
            .filter { it.isNotEmpty() }
            .take(maxStrokes.coerceAtLeast(0))
            .map { stroke ->
                val sampled = downsample(stroke, maxPointsPerStroke.coerceAtLeast(2))
                sampled.map { pt ->
                    listOf(round3(pt.x), round3(pt.y))
                }
            }
        return json.encodeToString(compact)
    }

    fun buildAttemptPayload(
        sessionId: Long,
        sessionType: String,
        fontId: String,
        cardIndex: Int,
        record: GradedSlotRecord,
        normalizedPolylines: List<List<NormalizedPoint>>,
    ): TelemetryAttemptPayload {
        val syllable = record.result.syllable
        val brushSizeRatio = (record.brushSizePx / record.slot.rect.width.coerceAtLeast(1f))
            .coerceIn(0.001f, 1f)
        return TelemetryAttemptPayload(
            sessionId = sessionId,
            sessionType = sessionType,
            fontId = fontId,
            cardIndex = cardIndex,
            slotIndex = record.slot.index,
            targetChar = record.slot.targetChar.toString(),
            structureType = syllable?.structureType?.name ?: "NON_HANGUL",
            choIndex = syllable?.choIndex ?: -1,
            jungIndex = syllable?.jungIndex ?: -1,
            jongIndex = syllable?.jongIndex ?: 0,
            cellStage = record.slot.cellStage.name,
            brushSizeRatio = brushSizeRatio,
            inkLengthRatio = record.result.inkLengthRatio.coerceIn(0f, 100f),
            invalidFlag = record.result.invalidFlag.name,
            scoreTotal = record.result.scoreTotal.coerceIn(0f, 100f),
            scoreAlignment = record.result.scoreAlignment.coerceIn(0f, 100f),
            scoreSize = record.result.scoreSize.coerceIn(0f, 100f),
            scoreSimilarity = record.result.scoreSimilarity.coerceIn(0f, 100f),
            scoreZoneBalance = record.result.scoreZoneBalance.coerceIn(0f, 100f),
            scoreTilt = record.result.scoreTilt.coerceIn(0f, 100f),
            weakMetric = record.result.weakMetric?.name,
            tipCode = record.result.tipCode.name,
            shouldSuggestRetry = record.result.shouldSuggestRetry,
            polylinesJson = encodePolylinesJson(normalizedPolylines),
        )
    }

    fun buildBatchPayload(
        appVersion: String,
        versionCode: Int,
        deviceModel: String,
        androidSdk: Int,
        clientSentAt: Long,
        attempts: List<TelemetryAttemptPayload>,
        smokeTest: Boolean = false,
    ): TelemetryBatchPayload = TelemetryBatchPayload(
        appVersion = appVersion,
        versionCode = versionCode,
        deviceModel = deviceModel,
        androidSdk = androidSdk,
        clientSentAt = clientSentAt,
        smokeTest = smokeTest,
        attempts = attempts,
    )

    private fun downsample(points: List<NormalizedPoint>, maxPoints: Int): List<NormalizedPoint> {
        if (points.size <= maxPoints) return points
        val lastIdx = points.lastIndex
        return List(maxPoints) { i ->
            val srcIdx = ((i.toLong() * lastIdx) / (maxPoints - 1)).toInt().coerceIn(0, lastIdx)
            points[srcIdx]
        }
    }

    private fun round3(value: Float): Double {
        val safe = if (value.isFinite()) value else 0f
        return (safe * 1000f).roundToInt() / 1000.0
    }
}
