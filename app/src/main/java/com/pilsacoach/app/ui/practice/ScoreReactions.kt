package com.pilsacoach.app.ui.practice

import android.animation.ValueAnimator
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.scoring.EmaCalculator
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.ui.theme.PrintGreen
import kotlin.math.roundToInt

private const val REACTION_MILLIS = 900
private const val ROLL_MILLIS = 300

/** 방금 완성한 글자 위에 잠깐 떠오르는 점수. [id]가 바뀔 때마다 한 번 재생한다. */
data class ScoreReaction(val id: Long, val slotIndex: Int, val score: Int) {
    companion object {
        /**
         * 한 글자 연습에서만 띄운다. 단어와 문장은 이어 쓰는 중에 글자마다 뜨면 어수선하다.
         * 따라 쓴 칸은 점수에 넣지 않으므로 띄우지 않는다. 낮은 점수도 띄우지 않는다.
         * 글자를 쓰다 멈춘 것일 수도 있고, 고칠 점은 조언 줄이 알려 준다.
         */
        fun of(id: Long, slotIndex: Int, card: SessionCard?, stage: CellStage, scoreTotal: Float): ScoreReaction? {
            if (card !is SessionCard.SingleCharCard) return null
            if (!EmaCalculator.shouldUpdateEma(stage) || scoreTotal < ScoringEngine.RETRY_THRESHOLD) return null
            return ScoreReaction(id, slotIndex, scoreTotal.roundToInt())
        }
    }
}

/**
 * 글자를 쓴 칸([cell]) 위로 점수가 조용히 떠올랐다가 사라진다.
 * 자주 되풀이되는 반응이라 튀거나 번쩍이지 않고, 필기 입력은 그대로 통과시킨다.
 */
@Composable
fun ScoreReactionOverlay(reaction: ScoreReaction?, cell: CellRect?, modifier: Modifier = Modifier) {
    // 도구 위치를 바꾸는 등으로 화면이 새로 만들어졌을 때 지난 반응을 되풀이하지 않는다.
    val alreadyShown = remember { reaction?.id }
    if (reaction == null || cell == null || reaction.id == alreadyShown) return

    val progress = remember(reaction.id) { Animatable(0f) }
    LaunchedEffect(reaction.id) {
        // 애니메이션을 끈 기기에서는 점수 줄만 바뀐다.
        if (ValueAnimator.areAnimatorsEnabled()) {
            progress.animateTo(1f, tween(REACTION_MILLIS, easing = LinearEasing))
        } else {
            progress.snapTo(1f)
        }
    }
    Text(
        text = "${reaction.score}점",
        style = MaterialTheme.typography.labelLarge,
        color = PrintGreen,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .layout { measurable, constraints ->
                val label = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                // 자리를 차지하지 않고 칸 바로 위 가운데에 얹는다.
                layout(0, 0) {
                    val x = (cell.centerX - label.width / 2f)
                        .coerceIn(0f, (constraints.maxWidth - label.width).coerceAtLeast(0).toFloat())
                    val rise = 6.dp.toPx() * FastOutSlowInEasing.transform(progress.value)
                    label.place(x.roundToInt(), (cell.top - label.height - rise).roundToInt())
                }
            }
            .graphicsLayer {
                val t = progress.value
                alpha = minOf(t / 0.15f, (1f - t) / 0.3f).coerceIn(0f, 1f)
            }
            .clearAndSetSemantics {},
    )
}

/** 처음에는 바로 보이고, 점수가 바뀌면 이전 점수에서 새 점수로 이어진다. */
@Composable
fun RollingScore(
    score: Float,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
) {
    val shown = remember { Animatable(score) }
    LaunchedEffect(score) { shown.animateTo(score, tween(ROLL_MILLIS, easing = FastOutSlowInEasing)) }
    Text(
        text = "${shown.value.roundToInt()}점",
        style = style.copy(fontFeatureSettings = "tnum"),
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.clearAndSetSemantics { contentDescription = "${score.roundToInt()}점" },
    )
}

/** 조언이 바뀌면 자리는 그대로 두고 문장만 부드럽게 바꾼다. */
@Composable
fun TipTransition(text: String, modifier: Modifier = Modifier, content: @Composable (String) -> Unit) {
    Crossfade(targetState = text, animationSpec = tween(200), modifier = modifier, label = "tip") { content(it) }
}
