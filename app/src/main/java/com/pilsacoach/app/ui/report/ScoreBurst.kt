package com.pilsacoach.app.ui.report

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PrintDot
import com.pilsacoach.app.ui.theme.PrintGreen
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** 점수에 따라 터지는 크기. 낮은 점수도 끝까지 쓴 것이므로 작게라도 터진다. */
enum class BurstLevel(val pieces: Int, val reach: Float, val punch: Float) {
    SMALL(pieces = 24, reach = 0.7f, punch = 1.15f),
    MEDIUM(pieces = 48, reach = 0.9f, punch = 1.28f),
    LARGE(pieces = 84, reach = 1.15f, punch = 1.5f),
    ;

    companion object {
        fun forScore(score: Float): BurstLevel = when {
            score >= 80f -> LARGE
            score >= 65f -> MEDIUM
            else -> SMALL
        }
    }
}

/** 튀어 나가는 한글 획 조각. */
internal enum class PieceShape { HORIZONTAL, VERTICAL, GIYEOK, SIOT, IEUNG }

internal class BurstPiece(
    val shape: PieceShape,
    val color: Color,
    private val angle: Float,
    private val speed: Float,
    val size: Float,
    private val startRotation: Float,
    private val spin: Float,
) {
    /** 터진 지 [seconds]초 뒤의 위치(dp). 빠르게 튀어 나갔다가 느려지며 떨어진다. */
    fun offset(seconds: Float): Offset {
        val travelled = speed * (1f - exp(-DRAG * seconds)) / DRAG
        return Offset(cos(angle) * travelled, sin(angle) * travelled + GRAVITY * seconds * seconds / 2f)
    }

    fun rotation(seconds: Float): Float = startRotation + spin * seconds

    companion object {
        private const val DRAG = 3.6f
        private const val GRAVITY = 420f
    }
}

internal fun createPieces(level: BurstLevel, random: Random): List<BurstPiece> = List(level.pieces) { i ->
    val shape = PieceShape.entries[i % PieceShape.entries.size]
    BurstPiece(
        shape = shape,
        // 빨강은 선생님이 쳐 주는 동그라미에만 쓴다.
        color = if (shape == PieceShape.IEUNG) CoachRed else PIECE_COLORS[random.nextInt(PIECE_COLORS.size)],
        // 고르게 퍼지도록 방향을 나눠 놓고 조금씩 흔든다.
        angle = ((i + random.nextFloat()) / level.pieces * 2.0 * PI).toFloat(),
        speed = (450f + random.nextFloat() * 1_000f) * level.reach,
        size = 16f + random.nextFloat() * 20f,
        startRotation = random.nextFloat() * 50f - 25f,
        spin = random.nextFloat() * 420f - 210f,
    )
}

private val PIECE_COLORS = listOf(InkPrimary, InkPrimary, PrintGreen, PrintGreen, PrintDot)

private const val COUNT_UP_MILLIS = 850
private const val BURST_MILLIS = 1_300
private const val FADE_FROM = 0.6f

/** 점점 빨라지다가 최종 점수에 부딪히듯 멈춘다. */
private val CountUpEasing = CubicBezierEasing(0.5f, 0f, 0.9f, 0.6f)

@Stable
class ScoreBurstState(private val score: Float, startFinished: Boolean) {
    private val level = BurstLevel.forScore(score)
    private val count = Animatable(if (startFinished) 1f else 0f)
    private val scale = Animatable(1f)
    private val burst = Animatable(1f)

    internal val pieces = createPieces(level, Random(score.toBits()))
    internal var origin by mutableStateOf(Offset.Unspecified)

    val shownScore: Int get() = (score * count.value).roundToInt()
    val scoreScale: Float get() = scale.value

    /** 0에서 터지기 시작해 1에서 사라진다. */
    internal val burstProgress: Float get() = burst.value

    /** 점수가 올라가 터진다. 기기에서 애니메이션을 껐으면 최종 점수만 바로 보인다. */
    suspend fun play(onImpact: () -> Unit) {
        if (score <= 0f || !ValueAnimator.areAnimatorsEnabled()) {
            count.snapTo(1f)
            return
        }
        count.snapTo(0f)
        count.animateTo(1f, tween(COUNT_UP_MILLIS, easing = CountUpEasing))
        onImpact()
        coroutineScope {
            launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(BURST_MILLIS, easing = LinearEasing))
            }
            scale.animateTo(level.punch, tween(durationMillis = 90))
            scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 320f))
        }
    }
}

/** 점수 자리를 폭발의 중심으로 삼는다. */
fun Modifier.burstOrigin(state: ScoreBurstState): Modifier = onGloballyPositioned { coords ->
    state.origin = coords.positionInRoot() + Offset(coords.size.width / 2f, coords.size.height / 2f)
}

/** 화면 전체 위에 겹쳐 조각을 그린다. 터치는 아래로 그대로 지나간다. */
@Composable
fun ScoreBurstOverlay(state: ScoreBurstState, modifier: Modifier = Modifier) {
    var overlayPosition by remember { mutableStateOf(Offset.Zero) }
    Canvas(modifier = modifier.onGloballyPositioned { overlayPosition = it.positionInRoot() }) {
        val progress = state.burstProgress
        if (progress >= 1f || state.origin == Offset.Unspecified) return@Canvas
        val center = state.origin - overlayPosition
        val seconds = progress * BURST_MILLIS / 1_000f
        val alpha = ((1f - progress) / (1f - FADE_FROM)).coerceIn(0f, 1f)
        state.pieces.forEach { piece ->
            val position = center + piece.offset(seconds) * density
            withTransform({
                translate(position.x, position.y)
                rotate(piece.rotation(seconds), pivot = Offset.Zero)
            }) {
                drawPiece(piece, alpha)
            }
        }
    }
}

private fun DrawScope.drawPiece(piece: BurstPiece, alpha: Float) {
    val r = piece.size * density / 2f
    val stroke = Stroke(width = 5.5f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
