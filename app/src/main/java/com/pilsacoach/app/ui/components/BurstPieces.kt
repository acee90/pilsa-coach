package com.pilsacoach.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PrintDot
import com.pilsacoach.app.ui.theme.PrintGreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** 튀어 나가는 한글 획 조각. */
internal enum class PieceShape { HORIZONTAL, VERTICAL, GIYEOK, SIOT, IEUNG }

internal class BurstPiece(
    val shape: PieceShape,
    val color: Color,
    private val angle: Float,
    private val speed: Float,
    private val gravity: Float,
    val size: Float,
    val strokeWidth: Float,
    private val startRotation: Float,
    private val spin: Float,
) {
    /** 터진 지 [seconds]초 뒤의 위치(dp). 빠르게 튀어 나갔다가 느려지며 떨어진다. */
    fun offset(seconds: Float): Offset {
        val travelled = speed * (1f - exp(-DRAG * seconds)) / DRAG
        return Offset(cos(angle) * travelled, sin(angle) * travelled + gravity * seconds * seconds / 2f)
    }

    fun rotation(seconds: Float): Float = startRotation + spin * seconds

    private companion object {
        const val DRAG = 3.6f
    }
}

/**
 * @param reach 퍼지는 거리의 배율. 1이면 화면을 채울 만큼 튄다.
 * @param scale 조각 크기와 떨어지는 힘의 배율
 * @param redCircles 선생님이 쳐 주는 빨간 동그라미를 섞을지. 필기 칸 위에는 빨간색을 쓰지 않는다.
 */
internal fun createPieces(
    count: Int,
    reach: Float,
    random: Random,
    scale: Float = 1f,
    redCircles: Boolean = true,
): List<BurstPiece> = List(count) { i ->
    val shape = PieceShape.entries[i % PieceShape.entries.size]
    BurstPiece(
        shape = shape,
        color = if (redCircles && shape == PieceShape.IEUNG) CoachRed else PIECE_COLORS[random.nextInt(PIECE_COLORS.size)],
        // 고르게 퍼지도록 방향을 나눠 놓고 조금씩 흔든다.
        angle = ((i + random.nextFloat()) / count * 2.0 * PI).toFloat(),
        speed = (450f + random.nextFloat() * 1_000f) * reach,
        gravity = 420f * scale,
        size = (16f + random.nextFloat() * 20f) * scale,
        strokeWidth = 5.5f * scale,
        startRotation = random.nextFloat() * 50f - 25f,
        spin = random.nextFloat() * 420f - 210f,
    )
}

private val PIECE_COLORS = listOf(InkPrimary, InkPrimary, PrintGreen, PrintGreen, PrintDot)

/** 원점에 조각 하나를 그린다. */
internal fun DrawScope.drawPiece(piece: BurstPiece, alpha: Float) {
    val r = piece.size * density / 2f
    val stroke = Stroke(width = piece.strokeWidth * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(points: List<Offset>) {
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
        drawPath(path, piece.color, alpha = alpha, style = stroke)
    }
    when (piece.shape) {
        PieceShape.HORIZONTAL -> line(listOf(Offset(-r, 0f), Offset(r, 0f)))
        PieceShape.VERTICAL -> line(listOf(Offset(0f, -r), Offset(0f, r)))
        PieceShape.GIYEOK -> line(listOf(Offset(-r, -r), Offset(r, -r), Offset(r * 0.7f, r)))
        PieceShape.SIOT -> {
            line(listOf(Offset(0f, -r), Offset(-r, r)))
            line(listOf(Offset(0f, -r * 0.2f), Offset(r, r)))
        }
        PieceShape.IEUNG -> drawOval(piece.color, Offset(-r, -r), Size(r * 2f, r * 2f), alpha = alpha, style = stroke)
    }
}
