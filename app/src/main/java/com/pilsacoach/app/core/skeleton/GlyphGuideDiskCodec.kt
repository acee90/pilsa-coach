package com.pilsacoach.app.core.skeleton

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * [GlyphGuideData]를 L2 디스크 캐시용 컴팩트 바이너리로 직렬화/역직렬화한다.
 * 알고리즘 버전 헤더([SKELETON_ALGO_VERSION]) 불일치 또는 손상 파일은 null을 반환해 안전하게 재계산한다.
 */
object GlyphGuideDiskCodec {

    private const val MAGIC = 0x50494C53 // "PILS"

    fun encode(data: GlyphGuideData): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(SKELETON_ALGO_VERSION)
            out.writeUTF(data.fontId)
            out.writeInt(data.charCode)
            out.writeFloat(data.totalRefLength)
            out.writeFloat(data.centroidX)
            out.writeFloat(data.centroidY)
            out.writeFloat(data.boundsLeft)
            out.writeFloat(data.boundsTop)
            out.writeFloat(data.boundsRight)
            out.writeFloat(data.boundsBottom)

            out.writeInt(data.polylines.size)
            for (line in data.polylines) {
                out.writeInt(line.size)
                for (pt in line) {
                    out.writeFloat(pt.x)
                    out.writeFloat(pt.y)
                }
            }

            out.writeInt(data.dtSize)
            out.writeInt(data.distanceField.size)
            for (v in data.distanceField) {
                out.writeFloat(v)
            }
        }
        return baos.toByteArray()
    }

    fun decode(bytes: ByteArray): GlyphGuideData? {
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                if (input.readInt() != MAGIC) return null
                if (input.readInt() != SKELETON_ALGO_VERSION) return null
                val fontId = input.readUTF()
                val charCode = input.readInt()
                val totalRefLength = input.readFloat()
                val centroidX = input.readFloat()
                val centroidY = input.readFloat()
                val boundsLeft = input.readFloat()
                val boundsTop = input.readFloat()
                val boundsRight = input.readFloat()
                val boundsBottom = input.readFloat()

                val lineCount = input.readInt()
                if (lineCount < 0 || lineCount > 10_000) return null
                val polylines = ArrayList<List<NormalizedPoint>>(lineCount)
                for (i in 0 until lineCount) {
                    val pointCount = input.readInt()
                    if (pointCount < 0 || pointCount > 50_000) return null
                    val pts = ArrayList<NormalizedPoint>(pointCount)
                    for (j in 0 until pointCount) {
                        pts.add(NormalizedPoint(input.readFloat(), input.readFloat()))
                    }
                    polylines.add(pts)
                }

                val dtSize = input.readInt()
                val fieldLen = input.readInt()
                if (dtSize < 2 || fieldLen != dtSize * dtSize) return null
                val field = FloatArray(fieldLen)
                for (i in 0 until fieldLen) {
                    field[i] = input.readFloat()
                }

                GlyphGuideData(
                    fontId = fontId,
                    charCode = charCode,
                    polylines = polylines,
                    totalRefLength = totalRefLength,
                    centroidX = centroidX,
                    centroidY = centroidY,
                    boundsLeft = boundsLeft,
                    boundsTop = boundsTop,
                    boundsRight = boundsRight,
                    boundsBottom = boundsBottom,
                    dtSize = dtSize,
                    distanceField = field,
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
