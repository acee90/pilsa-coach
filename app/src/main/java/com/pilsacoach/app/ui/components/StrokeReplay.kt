package com.pilsacoach.app.ui.components

import android.animation.ValueAnimator
import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.core.graphics.withSave
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.pilsacoach.app.core.ink.StrokeReplayTimeline
import com.pilsacoach.app.core.ink.writtenUpTo
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen

/**
 * 다시 써 보이기의 재생 위치. 재생한 적이 없으면 다 쓴 상태로 보인다.
 * 기기에서 애니메이션을 끄면 [play]는 곧바로 다 쓴 상태로 끝난다.
 */
@Stable
class StrokeReplayState(private val totalMillis: Int, startBlank: Boolean) {
    private val playhead = Animatable(if (startBlank) 0f else totalMillis.toFloat())

    val playMillis: Float get() = playhead.value

    suspend fun play(leadInMillis: Int = 0) {
        playhead.snapTo(0f)
        playhead.animateTo(
            targetValue = totalMillis.toFloat(),
            animationSpec = tween(totalMillis, delayMillis = leadInMillis, easing = LinearEasing),
        )
    }
}

/** [cells]의 획을 재생 위치까지만 그린다. 획 좌표는 이 캔버스 기준이어야 한다. */
@Composable
fun StrokeReplayCanvas(
    cells: List<List<Stroke>>,
    timeline: StrokeReplayTimeline,
    state: StrokeReplayState,
    modifier: Modifier = Modifier,
    drawPaper: DrawScope.() -> Unit,
) {
    val renderer = remember { CanvasStrokeRenderer.create(TextureBitmapStore { null }) }
    val identityMatrix = remember { Matrix() }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) { drawPaper() }
        // 재생 중에는 이 층만 다시 그린다.
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer()) {
            val playMillis = state.playMillis
            val nativeCanvas = drawContext.canvas.nativeCanvas
            cells.fastForEachIndexed { cell, strokes ->
                strokes.fastForEachIndexed { index, stroke ->
                    stroke.writtenUpTo(timeline.progress(cell, index, playMillis))?.let { written ->
                        nativeCanvas.withSave {
                            renderer.draw(canvas = this, stroke = written, strokeToScreenTransform = identityMatrix)
                        }
                    }
                }
            }
        }
    }
}

/** 기기 설정에서 애니메이션을 껐으면 눌러도 달라지는 것이 없으므로 버튼을 두지 않는다. */
@Composable
fun ReplayButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val animationsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    if (!animationsEnabled) return
    TextButton(
        onClick = onClick,
        shape = PilsaShape,
        colors = ButtonDefaults.textButtonColors(contentColor = PrintGreen),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}
