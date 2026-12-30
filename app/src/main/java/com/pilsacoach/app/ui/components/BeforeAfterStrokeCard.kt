package com.pilsacoach.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.ink.strokes.Stroke
import com.pilsacoach.app.core.database.BeforeAfterPair
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeCodec
import com.pilsacoach.app.core.ink.StrokeReplayTimeline
import com.pilsacoach.app.core.ink.durationMillis
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.TextMuted
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val MAX_REPLAY_MILLIS = 4_000

/**
 * Day 1 초기 진단 원본(`isBaseline = true`)과 오늘의 `strokesBlob`을
 * `androidx.ink.storage` + `CanvasStrokeRenderer`로 나란히 무손실 벡터 리플레이한다.
 * `쓰는 모습 보기`를 누르면 두 글자를 같은 배속으로 동시에 다시 써서 손놀림의 차이까지 보여 준다.
 */
@Composable
fun BeforeAfterStrokeCard(
    pair: BeforeAfterPair,
    modifier: Modifier = Modifier,
) {
    val delta = pair.todayScore - pair.baselineScore
    val deltaColor = when {
        delta > 0.5f -> ScoreGood
        delta < -0.5f -> ScoreWarn
        else -> TextMuted
    }
    val deltaText = when {
        delta > 0.5f -> "+${delta.roundToInt()}점"
        delta < -0.5f -> "${delta.roundToInt()}점"
        else -> "유지"
    }

    val baseline = rememberThumbnailStrokes(pair.baselineBlob)
    val today = rememberThumbnailStrokes(pair.todayBlob)
    val (baselineTimeline, todayTimeline) = remember(baseline, today) {
        val durations = listOf(baseline, today).map { strokes -> listOf(strokes.map { it.durationMillis() }) }
        val speed = durations.maxOf { StrokeReplayTimeline.speedToFit(it, MAX_REPLAY_MILLIS) }
        durations.map { StrokeReplayTimeline(it, speed) }
    }
    val replay = remember(baselineTimeline, todayTimeline) {
        StrokeReplayState(maxOf(baselineTimeline.totalMillis, todayTimeline.totalMillis), startBlank = false)
    }
    val scope = rememberCoroutineScope()

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, PrintLine),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = pair.targetChar,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrintGreen,
                    )
                    pair.structureType?.let {
                        Text(
                            text = it.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                }
                Surface(
                    color = deltaColor.copy(alpha = 0.14f),
                    shape = PilsaShape,
                ) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = deltaColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StrokeThumbnail(
                    label = "Day 1 · ${pair.baselineScore.roundToInt()}점",
                    strokes = baseline,
                    timeline = baselineTimeline,
                    replay = replay,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp),
                )
                StrokeThumbnail(
                    label = "오늘 · ${pair.todayScore.roundToInt()}점",
                    strokes = today,
                    timeline = todayTimeline,
                    replay = replay,
                )
            }

            ReplayButton(
                label = "쓰는 모습 보기",
                onClick = { scope.launch { replay.play() } },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

private val ThumbnailSize = 112.dp

@Composable
private fun rememberThumbnailStrokes(blob: ByteArray): List<Stroke> {
    val thumbPx = with(LocalDensity.current) { ThumbnailSize.toPx() }
    val brushSizePx = with(LocalDensity.current) { 3.5.dp.toPx() }
    return remember(blob, thumbPx, brushSizePx) {
        val rect = CellRect(0f, 0f, thumbPx, thumbPx)
        val brush = PilsaBrushFactory.createBrush(
            brushSizePx = brushSizePx,
            stabilizationRatio = 0f,
            color = InkPrimary,
        )
        StrokeCodec.decodeStrokes(blob, rect, brush)
    }
}

@Composable
private fun StrokeThumbnail(
    label: String,
    strokes: List<Stroke>,
    timeline: StrokeReplayTimeline,
    replay: StrokeReplayState,
) {
    val cells = remember(strokes) { listOf(strokes) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(ThumbnailSize)
                .clip(PilsaShape)
                .background(CanvasPaper)
                .border(1.dp, PrintLine, PilsaShape),
        ) {
            StrokeReplayCanvas(cells, timeline, replay, Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                val gridColor = TextMuted.copy(alpha = 0.25f)
                drawLine(
                    color = gridColor,
                    start = Offset(size.width * 0.5f, 0f),
                    end = Offset(size.width * 0.5f, size.height),
                    strokeWidth = 1f,
                    pathEffect = dash,
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, size.height * 0.5f),
                    end = Offset(size.width, size.height * 0.5f),
                    strokeWidth = 1f,
                    pathEffect = dash,
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}
