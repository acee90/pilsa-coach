package com.pilsacoach.app.core.skeleton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer

class GlyphGuideDiskCodecTest {

    @Test
    fun roundTripSerializationPreservesAllFields() {
        val original = GlyphGuideData(
            fontId = "nanum_barunpen_regular",
            charCode = '능'.code,
            polylines = listOf(
                listOf(NormalizedPoint(0.2f, 0.3f), NormalizedPoint(0.8f, 0.3f)),
                listOf(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0.5f, 0.8f)),
            ),
            totalRefLength = 0.9f,
            centroidX = 0.5f,
            centroidY = 0.48f,
            boundsLeft = 0.2f,
            boundsTop = 0.3f,
            boundsRight = 0.8f,
            boundsBottom = 0.8f,
            dtSize = 4,
            distanceField = FloatArray(16) { it * 0.05f },
        )

        val bytes = GlyphGuideDiskCodec.encode(original)
        val decoded = GlyphGuideDiskCodec.decode(bytes)
        assertEquals(original, decoded)
    }

    @Test
    fun returnsNullOnAlgorithmVersionMismatchOrCorruption() {
        val original = GlyphGuideData(
            fontId = "maruburi_regular",
            charCode = '가'.code,
            polylines = emptyList(),
            totalRefLength = 0f,
            centroidX = 0.5f,
            centroidY = 0.5f,
            boundsLeft = 0f,
            boundsTop = 0f,
            boundsRight = 0f,
            boundsBottom = 0f,
            dtSize = 4,
            distanceField = FloatArray(16) { 1f },
        )

        val bytes = GlyphGuideDiskCodec.encode(original)
        // 버전 헤더(바이트 4..7)를 변조
        ByteBuffer.wrap(bytes).putInt(4, SKELETON_ALGO_VERSION + 99)
        assertNull(GlyphGuideDiskCodec.decode(bytes))

        assertNull(GlyphGuideDiskCodec.decode(byteArrayOf(1, 2, 3)))
    }
}
