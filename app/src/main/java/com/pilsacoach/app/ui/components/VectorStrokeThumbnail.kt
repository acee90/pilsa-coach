package com.pilsacoach.app.ui.components

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.core.graphics.withSave
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeCodec
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.TextMuted

/**
 * 목록(LazyColumn 등) 안에서 다수의 벡터 썸네일이 단일 렌더러를 재사용하도록 공유 인스턴스를 만든다.
 */
@Composable
fun rememberSharedStrokeRenderer(): CanvasStrokeRenderer {
    val textureStore = remember { TextureBitmapStore { null } }
    return remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
}

@Composable
fun VectorStrokeThumbnail(
    strokesBlob: ByteArray,
    brushSizeRatio: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    renderer: CanvasStrokeRenderer = rememberSharedStrokeRenderer(),
    showGrid: Boolean = true,
    borderColor: Color = PrintLine,
    borderWidth: Dp = 1.dp,
    fallbackChar: String? = null,
) {
    val localDensity = LocalDensity.current
    val sizePx = with(localDensity) { size.toPx() }
    val brushSizePx = remember(brushSizeRatio, sizePx, localDensity.density) {
        val ratio = if (brushSizeRatio > 0f) brushSizeRatio else 0.04f
        (ratio * sizePx).coerceIn(1.5f * localDensity.density, 5.5f * localDensity.density)
    }
    val identityMatrix = remember { Matrix() }

    val decodedStrokes = remember(strokesBlob, sizePx, brushSizePx) {
        if (strokesBlob.isEmpty() || sizePx <= 0f) {
            emptyList()
        } else {
            val rect = CellRect(0f, 0f, sizePx, sizePx)
            val brush = PilsaBrushFactory.createBrush(
                brushSizePx = brushSizePx,
                stabilizationRatio = 0f,
                color = InkPrimary,
            )
            StrokeCodec.decodeStrokes(strokesBlob, rect, brush)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(PilsaShape)
            .background(CanvasPaper)
            .border(borderWidth, borderColor, PilsaShape),
        contentAlignment = Alignment.Center,
    ) {
        if (decodedStrokes.isEmpty() && !fallbackChar.isNullOrBlank()) {
            Text(
                text = fallbackChar,
                fontSize = (size.value * 0.42f).coerceIn(14f, 36f).sp,
                fontWeight = FontWeight.Medium,
                color = TextMuted.copy(alpha = 0.45f),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (showGrid) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f * density, 5f * density), 0f)
                    val gridColor = TextMuted.copy(alpha = 0.22f)
                    drawLine(
                        color = gridColor,
                        start = Offset(this.size.width * 0.5f, 0f),
                        end = Offset(this.size.width * 0.5f, this.size.height),
                        strokeWidth = 1f,
                        pathEffect = dash,
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, this.size.height * 0.5f),
                        end = Offset(this.size.width, this.size.height * 0.5f),
                        strokeWidth = 1f,
                        pathEffect = dash,
                    )
                }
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
    }
}
