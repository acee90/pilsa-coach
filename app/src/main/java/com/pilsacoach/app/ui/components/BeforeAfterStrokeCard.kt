package com.pilsacoach.app.ui.components

import android.graphics.Matrix
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.core.graphics.withSave
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.pilsacoach.app.core.database.BeforeAfterPair
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeCodec
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import kotlin.math.roundToInt

/**
 * Day 1 초기 진단 원본(`isBaseline = true`)과 오늘의 `strokesBlob`을
 * `androidx.ink.storage` + `CanvasStrokeRenderer`로 나란히 무손실 벡터 리플레이한다.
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
        else -> GuideMuted
    }
    val deltaText = when {
        delta > 0.5f -> "+${delta.roundToInt()}점"
        delta < -0.5f -> "${delta.roundToInt()}점"
        else -> "유지"
    }

    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderPaper),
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
                        color = InkNavy,
                    )
                    pair.structureType?.let {
                        Text(
                            text = it.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = GuideMuted,
                        )
                    }
                }
                Surface(
                    color = deltaColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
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
                    blob = pair.baselineBlob,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = GuideMuted,
                    modifier = Modifier.size(20.dp),
                )
                StrokeThumbnail(
                    label = "오늘 · ${pair.todayScore.roundToInt()}점",
                    blob = pair.todayBlob,
                )
            }
        }
    }
}

@Composable
private fun StrokeThumbnail(
    label: String,
    blob: ByteArray,
) {
    val thumbDp = 112.dp
    val thumbPx = with(LocalDensity.current) { thumbDp.toPx() }
    val brushSizePx = with(LocalDensity.current) { 3.5.dp.toPx() }
    val textureStore = remember { TextureBitmapStore { null } }
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val identityMatrix = remember { Matrix() }

    val decodedStrokes = remember(blob, thumbPx, brushSizePx) {
        val rect = CellRect(0f, 0f, thumbPx, thumbPx)
        val brush = PilsaBrushFactory.createBrush(
            brushSizePx = brushSizePx,
            stabilizationRatio = 0f,
            color = InkPrimary,
        )
        StrokeCodec.decodeStrokes(blob, rect, brush)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(thumbDp)
                .clip(RoundedCornerShape(10.dp))
                .background(CanvasPaper)
                .border(1.dp, BorderPaper, RoundedCornerShape(10.dp)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                val gridColor = GuideMuted.copy(alpha = 0.25f)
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
                val nativeCanvas = drawContext.canvas.nativeCanvas
                decodedStrokes.fastForEach { stroke ->
                    nativeCanvas.withSave {
                        renderer.draw(
                            canvas = this,
                            stroke = stroke,
                            strokeToScreenTransform = identityMatrix,
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GuideMuted,
        )
    }
}
