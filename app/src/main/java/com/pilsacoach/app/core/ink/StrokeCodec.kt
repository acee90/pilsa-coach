package com.pilsacoach.app.core.ink

import androidx.ink.brush.Brush
import androidx.ink.storage.decode
import androidx.ink.storage.encode
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import androidx.ink.strokes.StrokeInputBatch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * androidx.ink.storage 바이너리 인코딩으로 칸 정규화 좌표 [0, 1]×[0, 1] 스트로크 묶음을 직렬화/역직렬화한다.
 * Room BLOB(strokesBlob: ByteArray) 저장 및 Day 1 vs 오늘 무손실 벡터 리플레이에 사용한다.
 */
object StrokeCodec {

    private const val MAGIC = 0x5053544B // "PSTK"
    private const val VERSION = 1

    fun encodeStrokes(strokes: List<Stroke>, cellRect: CellRect): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeInt(strokes.size)

            for (stroke in strokes) {
                val normalized = normalizeBatch(stroke.inputs, cellRect)
                val encodedBatch = ByteArrayOutputStream().use { batchOut ->
                    normalized.encode(batchOut)
                    batchOut.toByteArray()
                }
                out.writeInt(encodedBatch.size)
                out.write(encodedBatch)
            }
        }
        return baos.toByteArray()
    }

    fun decodeStrokes(
        bytes: ByteArray,
        cellRect: CellRect,
        brush: Brush,
    ): List<Stroke> {
        if (bytes.isEmpty()) return emptyList()
        return runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                if (input.readInt() != MAGIC) return emptyList()
                if (input.readInt() != VERSION) return emptyList()
                val strokeCount = input.readInt()
                if (strokeCount < 0 || strokeCount > 10_000) return emptyList()

                buildList(strokeCount) {
                    repeat(strokeCount) {
                        val batchLen = input.readInt()
                        if (batchLen < 0 || batchLen > 2_000_000) return emptyList()
                        val batchBytes = ByteArray(batchLen)
                        input.readFully(batchBytes)
                        val normalizedBatch = ByteArrayInputStream(batchBytes).use { bais ->
                            StrokeInputBatch.decode(bais)
                        }
                        val canvasBatch = denormalizeBatch(normalizedBatch, cellRect)
                        if (canvasBatch.size > 0) {
                            add(Stroke(brush = brush, inputs = canvasBatch))
                        }
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun normalizeBatch(source: StrokeInputBatch, cellRect: CellRect): StrokeInputBatch {
        val target = MutableStrokeInputBatch()
        val scratch = StrokeInput()
        for (i in 0 until source.size) {
            source.populate(i, scratch)
            val (nx, ny) = CellCoordinateNormalizer.toNormalized(scratch.x, scratch.y, cellRect)
            target.add(
                type = scratch.toolType,
                x = nx,
                y = ny,
                elapsedTimeMillis = scratch.elapsedTimeMillis,
                strokeUnitLengthCm = scratch.strokeUnitLengthCm,
                pressure = scratch.pressure,
                tiltRadians = scratch.tiltRadians,
                orientationRadians = scratch.orientationRadians,
            )
        }
        return target
    }

    private fun denormalizeBatch(source: StrokeInputBatch, cellRect: CellRect): StrokeInputBatch {
        val target = MutableStrokeInputBatch()
        val scratch = StrokeInput()
        for (i in 0 until source.size) {
            source.populate(i, scratch)
            val (cx, cy) = CellCoordinateNormalizer.toCanvas(scratch.x, scratch.y, cellRect)
            target.add(
                type = scratch.toolType,
                x = cx,
                y = cy,
                elapsedTimeMillis = scratch.elapsedTimeMillis,
                strokeUnitLengthCm = scratch.strokeUnitLengthCm,
                pressure = scratch.pressure,
                tiltRadians = scratch.tiltRadians,
                orientationRadians = scratch.orientationRadians,
            )
        }
        return target
    }
}
