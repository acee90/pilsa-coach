package com.pilsacoach.app.core.telemetry

import com.pilsacoach.app.core.database.GradedSlotRecord
import kotlinx.serialization.Serializable

@Serializable
data class TelemetryBatchPayload(
    val appVersion: String,
    val versionCode: Int,
    val deviceModel: String,
    val androidSdk: Int,
    val clientSentAt: Long,
    val smokeTest: Boolean = false,
    val attempts: List<TelemetryAttemptPayload>,
)

@Serializable
data class TelemetryAttemptPayload(
    val sessionId: Long,
    val sessionType: String,
    val fontId: String,
    val cardIndex: Int,
    val slotIndex: Int,
    val targetChar: String,
    val structureType: String,
    val choIndex: Int,
    val jungIndex: Int,
    val jongIndex: Int,
    val cellStage: String,
    val brushSizeRatio: Float,
    val inkLengthRatio: Float,
    val invalidFlag: String,
    val scoreTotal: Float,
    val scoreAlignment: Float,
    val scoreSize: Float,
    val scoreSimilarity: Float,
    val scoreZoneBalance: Float,
    val scoreTilt: Float,
    val weakMetric: String? = null,
    val tipCode: String,
    val shouldSuggestRetry: Boolean,
    val polylinesJson: String = "[]",
)

interface DebugTelemetryReporter {
    fun reportCardAttempts(
        sessionId: Long,
        sessionType: String,
        fontId: String,
        cardIndex: Int,
        records: List<GradedSlotRecord>,
    )
}
