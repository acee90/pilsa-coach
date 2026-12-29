package com.pilsacoach.app.core.telemetry

import com.pilsacoach.app.core.skeleton.NormalizedPoint
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryPayloadMapperTest {

    @Test
    fun encodePolylinesJsonDownsamplesRoundsAndCapsStrokes() {
        val longStroke = (0 until 150).map { i ->
            val t = i / 149f
            NormalizedPoint(t, 1f - t)
        }
        val manyStrokes = listOf(longStroke) + (0 until 30).map {
            listOf(NormalizedPoint(0.12345f, 0.67891f), NormalizedPoint(0.5f, 0.5f))
        }

        val encoded = TelemetryPayloadMapper.encodePolylinesJson(manyStrokes)
        val decoded = TelemetryPayloadMapper.json.decodeFromString<List<List<List<Double>>>>(encoded)

        assertEquals(24, decoded.size)
        assertEquals(80, decoded[0].size)
        assertEquals(0.0, decoded[0].first()[0], 1e-6)
        assertEquals(1.0, decoded[0].first()[1], 1e-6)
        assertEquals(1.0, decoded[0].last()[0], 1e-6)
        assertEquals(0.0, decoded[0].last()[1], 1e-6)
        assertEquals(0.123, decoded[1][0][0], 1e-6)
        assertEquals(0.679, decoded[1][0][1], 1e-6)
    }

    @Test
    fun encodePolylinesJsonSkipsEmptyStrokes() {
        val encoded = TelemetryPayloadMapper.encodePolylinesJson(
            listOf(emptyList(), listOf(NormalizedPoint(0.25f, 0.75f))),
        )
        assertEquals("[[[0.25,0.75]]]", encoded)
    }

    @Test
    fun buildBatchPayloadRoundTripsThroughJson() {
        val attempt = TelemetryAttemptPayload(
            sessionId = 42L,
            sessionType = "DAILY_MIX",
            fontId = "gowun_dodum",
            cardIndex = 3,
            slotIndex = 2,
            targetChar = "능",
            structureType = "S5_H_YES",
            choIndex = 2,
            jungIndex = 18,
            jongIndex = 21,
            cellStage = "BLANK",
            brushSizeRatio = 0.025f,
            inkLengthRatio = 1.08f,
            invalidFlag = "NONE",
            scoreTotal = 78.5f,
            scoreAlignment = 82f,
            scoreSize = 75f,
            scoreSimilarity = 74f,
            scoreZoneBalance = 81f,
            scoreTilt = 84f,
            weakMetric = "SHAPE",
            tipCode = "SHAPE_DEVIATION",
            shouldSuggestRetry = false,
            polylinesJson = "[[[0.2,0.2],[0.8,0.2]]]",
        )
        val batch = TelemetryPayloadMapper.buildBatchPayload(
            appVersion = "0.1.0-phase1",
            versionCode = 1,
            deviceModel = "samsung SM-X810",
            androidSdk = 35,
            clientSentAt = 1735450000000L,
            attempts = listOf(attempt),
            smokeTest = false,
        )

        val encoded = TelemetryPayloadMapper.json.encodeToString(batch)
        val decoded = TelemetryPayloadMapper.json.decodeFromString<TelemetryBatchPayload>(encoded)

        assertEquals(batch, decoded)
        assertTrue(encoded.contains("\"smokeTest\":false"))
    }
}
