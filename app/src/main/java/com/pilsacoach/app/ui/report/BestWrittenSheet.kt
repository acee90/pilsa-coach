package com.pilsacoach.app.ui.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.curriculum.ReportHighlightPicker
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.PaperType
import com.pilsacoach.app.core.database.WrittenGlyph
import com.pilsacoach.app.core.ink.CellGrid
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeCodec
import com.pilsacoach.app.core.ink.StrokeReplayTimeline
import com.pilsacoach.app.core.ink.drawPaper
import com.pilsacoach.app.core.ink.durationMillis
import com.pilsacoach.app.ui.components.ReplayButton
import com.pilsacoach.app.ui.components.StrokeReplayCanvas
import com.pilsacoach.app.ui.components.StrokeReplayState
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.TextMuted
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val MAX_REPLAY_MILLIS = 6_000
private const val LEAD_IN_MILLIS = 350
private val MAX_CELL = 120.dp

/**
 * 오늘 가장 잘 쓴 글자가 내 획 순서와 필압 그대로 공책에 다시 써진다.
 * 리포트를 처음 열 때 한 번만 저절로 재생하고, 아래 내용은 기다리지 않고 볼 수 있다.
 */
@Composable
fun BestWrittenSheet(
    glyphs: List<WrittenGlyph>,
    modifier: Modifier = Modifier,
) {
    if (glyphs.isEmpty()) return
    val scope = rememberCoroutineScope()

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, PrintLine),
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp)) {
            val cellDp = minOf(MAX_CELL, maxWidth / ReportHighlightPicker.MAX_CHARS)
            val cellPx = with(LocalDensity.current) { cellDp.toPx() }

            val cells = remember(glyphs, cellPx) {
                glyphs.mapIndexed { i, glyph ->
                    StrokeCodec.decodeStrokes(
                        bytes = glyph.strokesBlob,
                        cellRect = CellRect(i * cellPx, 0f, (i + 1) * cellPx, cellPx),
                        brush = PilsaBrushFactory.createBrush(
                            brushSizePx = glyph.brushSizeRatio * cellPx,
                            stabilizationRatio = 0f,
                            color = InkPrimary,
                        ),
                    )
                }
            }
            val timeline = remember(cells) {
                StrokeReplayTimeline.fitting(
                    cells = cells.map { strokes -> strokes.map { it.durationMillis() } },
                    maxMillis = MAX_REPLAY_MILLIS,
                )
            }
            var autoPlayed by rememberSaveable { mutableStateOf(false) }
            val replay = remember(timeline) { StrokeReplayState(timeline.totalMillis, startBlank = !autoPlayed) }
            LaunchedEffect(replay) {
                if (!autoPlayed) {
                    autoPlayed = true
                    replay.play(LEAD_IN_MILLIS)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "오늘 가장 잘 쓴 글자",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    ReplayButton(
                        label = "다시 보기",
                        onClick = { scope.launch { replay.play() } },
                        // 버튼 안쪽 여백만큼 밀어 글자 끝을 칸의 오른쪽 끝에 맞춘다.
                        modifier = Modifier.offset(x = 12.dp),
                    )
                }

                StrokeReplayCanvas(
                    cells = cells,
                    timeline = timeline,
                    state = replay,
                    modifier = Modifier.size(cellDp * glyphs.size, cellDp),
                ) {
                    drawPaper(CellGrid(0f, 0f, glyphs.size, 1, cellPx), PaperType.GRID, GridType.QUAD)
                }

                Row {
                    glyphs.forEach { glyph ->
                        Text(
                            text = "${glyph.score.roundToInt()}점",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(cellDp)
                                .semantics { contentDescription = "${glyph.targetChar} ${glyph.score.roundToInt()}점" },
                        )
                    }
                }
            }
        }
    }
}
