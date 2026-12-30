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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.pilsacoach.app.ui.components.createPieces
import com.pilsacoach.app.ui.components.drawPiece
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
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

    internal val pieces = createPieces(level.pieces, level.reach, Random(score.toBits()))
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
