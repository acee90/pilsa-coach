package com.pilsacoach.app.ui.practice

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.scoring.EmaCalculator
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.ui.components.createPieces
import com.pilsacoach.app.ui.components.drawPiece
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private const val GREAT_SCORE = 80
private const val REACTION_MILLIS = 950
private const val ROLL_MILLIS = 420

/** 방금 완성한 글자 위에 잠깐 떠오르는 반응. [id]가 바뀔 때마다 한 번 재생한다. */
data class ScoreReaction(
    val id: Long,
    val slotIndex: Int,
    /** 따라 쓴 칸은 점수에 넣지 않으므로 숫자를 보이지 않는다. */
    val score: Int?,
    val great: Boolean,
) {
    companion object {
        /**
         * 낮은 점수는 칸 위에 띄우지 않는다. 글자를 쓰다 멈춘 것일 수도 있고, 고칠 점은 조언 줄이 알려 준다.
         */
        fun of(id: Long, slotIndex: Int, stage: CellStage, scoreTotal: Float): ScoreReaction? {
            val score = scoreTotal.roundToInt()
            val great = score >= GREAT_SCORE
            val counted = EmaCalculator.shouldUpdateEma(stage)
            if (!great && (!counted || scoreTotal < ScoringEngine.RETRY_THRESHOLD)) return null
            return ScoreReaction(id, slotIndex, score.takeIf { counted }, great)
        }
    }
}

/**
 * 글자를 쓴 칸([cell]) 위로 점수가 튀어 오르고, 잘 쓴 글자는 획 조각이 작게 터진다.
 * 다음 글자를 바로 쓸 수 있도록 1초 안에 사라지고 필기 입력은 그대로 통과시킨다.
 */
@Composable
fun ScoreReactionOverlay(reaction: ScoreReaction?, cell: CellRect?, modifier: Modifier = Modifier) {
    // 도구 위치를 바꾸는 등으로 화면이 새로 만들어졌을 때 지난 반응을 되풀이하지 않는다.
    val alreadyShown = remember { reaction?.id }
    if (reaction == null || cell == null || reaction.id == alreadyShown) return

    val progress = remember(reaction.id) { Animatable(0f) }
    val pop = remember(reaction.id) { Animatable(0.4f) }
    val pieces = remember(reaction.id) {
        if (reaction.great) {
            createPieces(16, reach = 0.3f, random = Random(reaction.id), scale = 0.5f, redCircles = false)
        } else {
            emptyList()
        }
    }
    LaunchedEffect(reaction.id) {
        // 애니메이션을 끈 기기에서는 점수 줄만 바뀐다.
        if (!ValueAnimator.areAnimatorsEnabled()) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        coroutineScope {
            launch { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 600f)) }
            progress.animateTo(1f, tween(REACTION_MILLIS, easing = LinearEasing))
        }
    }

    Canvas(modifier.fillMaxSize()) {
        val t = progress.value
        if (t <= 0f || t >= 1f) return@Canvas
        val center = Offset(cell.centerX, cell.centerY)
        val seconds = t * REACTION_MILLIS / 1_000f
        pieces.forEach { piece ->
            // 방금 쓴 글씨를 가리지 않도록 칸 가장자리에서 튀어 나간다.
            val moved = piece.offset(seconds) * density
            val start = piece.offset(0.01f).let { it / it.getDistance().coerceAtLeast(0.001f) } * (cell.width * 0.42f)
            withTransform({
                translate(center.x + start.x + moved.x, center.y + start.y + moved.y)
                rotate(piece.rotation(seconds), pivot = Offset.Zero)
            }) {
                drawPiece(piece, alpha = ((1f - t) / 0.4f).coerceIn(0f, 1f))
            }
        }
    }

    reaction.score?.let { score ->
        Text(
            text = "${score}점",
            style = MaterialTheme.typography.titleLarge,
            color = if (reaction.great) SurfaceElevated else PrintGreen,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val label = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    // 자리를 차지하지 않고 칸 위쪽 가운데에 얹는다.
                    layout(0, 0) {
                        val x = (cell.centerX - label.width / 2f).coerceIn(0f, (constraints.maxWidth - label.width).coerceAtLeast(0).toFloat())
                        // 레이어를 옮기면 옅어질 때 가장자리가 잘리므로 놓는 자리를 옮긴다.
                        val rise = 14.dp.toPx() * FastOutSlowInEasing.transform(progress.value)
                        label.place(x.roundToInt(), (cell.top - label.height * 0.7f - rise).roundToInt())
                    }
                }
                .graphicsLayer {
                    val t = progress.value
                    alpha = if (t >= 1f) 0f else ((1f - t) / 0.25f).coerceIn(0f, 1f)
                    scaleX = pop.value
                    scaleY = pop.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .clip(PilsaShape)
                .background(if (reaction.great) PrintGreen else SurfaceTint)
                .border(1.dp, if (reaction.great) PrintGreen else PrintLine, PilsaShape)
                .padding(horizontal = 10.dp, vertical = 3.dp)
                .clearAndSetSemantics {},
        )
    }
}

/** 이전 점수에서 새 점수로 굴러가고, 다 오르면 한 번 튄다. */
@Composable
fun RollingScore(
    score: Float,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
) {
    val shown = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(score) {
        val rising = score > shown.value
        scale.snapTo(1f)
        shown.animateTo(score, tween(ROLL_MILLIS, easing = FastOutSlowInEasing))
        if (rising && score >= ScoringEngine.RETRY_THRESHOLD) scale.pop(1.22f)
    }
    Text(
        text = "${shown.value.roundToInt()}점",
        style = style.copy(fontFeatureSettings = "tnum"),
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clearAndSetSemantics { contentDescription = "${score.roundToInt()}점" },
    )
}

/** 톡 튀었다가 제자리로 돌아온다. */
internal suspend fun Animatable<Float, *>.pop(peak: Float) {
    animateTo(peak, tween(90))
    animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 420f))
}

/** 조언이 바뀌면 새 문장이 아래에서 살짝 올라온다. */
@Composable
fun TipTransition(text: String, modifier: Modifier = Modifier, content: @Composable (String) -> Unit) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(220, delayMillis = 60)) + slideInVertically(tween(260, delayMillis = 60)) { it / 3 }) togetherWith
                fadeOut(tween(90)) using null
        },
        contentAlignment = Alignment.CenterStart,
        modifier = modifier,
        label = "tip",
    ) { content(it) }
}
