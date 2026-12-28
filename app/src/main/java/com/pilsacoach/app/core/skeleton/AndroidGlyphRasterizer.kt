package com.pilsacoach.app.core.skeleton

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * 목표 글리프를 256×256 ALPHA_8 비트맵에 중앙 정렬(여백 12%)로 렌더링해 이진 그리드로 변환한다.
 */
object AndroidGlyphRasterizer {

    const val RASTER_SIZE = 256
    private const val PADDING_RATIO = 0.12f
    private const val ALPHA_THRESHOLD = 110

    fun rasterize(
        targetChar: Char,
        typeface: Typeface,
        size: Int = RASTER_SIZE,
    ): BinaryGrid {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ALPHA_8)
        try {
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                color = 0xFFFFFFFF.toInt()
                textAlign = Paint.Align.LEFT
            }

            val glyph = targetChar.toString()
            val usable = size * (1f - 2f * PADDING_RATIO)
            val bounds = Rect()

            // 초기 크기로 바운딩 박스를 측정한 뒤 가용 정사각 영역에 맞도록 정밀 스케일링
            paint.textSize = usable
            paint.getTextBounds(glyph, 0, glyph.length, bounds)

            val rawW = max(1, bounds.width()).toFloat()
            val rawH = max(1, bounds.height()).toFloat()
            val scale = min(usable / rawW, usable / rawH)
            paint.textSize = usable * scale
            paint.getTextBounds(glyph, 0, glyph.length, bounds)

            val drawX = (size - bounds.width()) / 2f - bounds.left
            val drawY = (size - bounds.height()) / 2f - bounds.top
            canvas.drawText(glyph, drawX, drawY, paint)

            val rowBytes = bitmap.rowBytes
            val buffer = ByteBuffer.allocate(rowBytes * size)
            bitmap.copyPixelsToBuffer(buffer)
            val raw = buffer.array()

            val grid = BinaryGrid(size, size)
            for (y in 0 until size) {
                val rowOffset = y * rowBytes
                val dstOffset = y * size
                for (x in 0 until size) {
                    val alpha = raw[rowOffset + x].toInt() and 0xFF
                    if (alpha > ALPHA_THRESHOLD) {
                        grid.pixels[dstOffset + x] = 1
                    }
                }
            }
            return grid
        } finally {
            bitmap.recycle()
        }
    }
}
