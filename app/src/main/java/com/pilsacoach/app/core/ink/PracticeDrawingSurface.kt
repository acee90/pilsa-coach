package com.pilsacoach.app.core.ink

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastForEach
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import kotlin.math.min

/**
 * 4계층 S펜 필기 캔버스:
 * - Layer 0: 따뜻한 종이 배경 + 4/9분할 격자(또는 문장 줄노트) + 펜 두께 1:1 동기화 스켈레톤/원본 가이드 + ②번 칸 페이드
 * - Layer 1: Dry Ink (CanvasStrokeRenderer + nativeCanvas.withSave + pendingStrokes 동기 버퍼)
 * - Layer 2: 수동 지우개 핸들러 OR Wet Ink (InProgressStrokes)
 * - Layer 3: pointerInputWithSiblingFallthrough (팜 리젝션 + S펜 BUTTON_STYLUS_PRIMARY 홀드 획 단위 지우개 + 페이드 트리거)
 */
@Composable
fun PracticeDrawingSurface(
    slots: List<CellSlot>,
    glyphGuides: Map<Char, GlyphGuideData>,
    fallbackTypefaces: Map<Char, Typeface>,
    strokes: List<Stroke>,
    currentBrush: Brush,
    brushSizePx: Float,
    guideMode: GuideMode,
    guideOpacity: Float,
    gridType: GridType,
    isSentenceMode: Boolean,
    fadedSlotIndices: Set<Int>,
    isManualEraserMode: Boolean,
    allowFingerForTesting: Boolean,
    onCanvasSizeChanged: (IntSize) -> Unit,
    onGetNextBrush: () -> Brush,
    onStrokesFinished: (List<Stroke>) -> Unit,
    onCellStrokeStarted: (Int) -> Unit,
    onEraseStart: () -> Unit,
    onEraseAt: (Float, Float) -> Boolean,
    onEraseEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val textureStore = remember { TextureBitmapStore { null } }
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val identityMatrix = remember { Matrix() }

    // Wet → Dry 전환 시 1프레임 깜빡임 방지용 동기 Snapshot 버퍼
    var pendingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
    SideEffect {
        if (pendingStrokes.isNotEmpty()) {
            pendingStrokes = if (strokes.isEmpty()) {
                emptyList()
            } else {
                pendingStrokes.filter { pending -> strokes.none { it === pending } }
            }
        }
    }
    val strokesToDraw = remember(strokes, pendingStrokes) {
        if (pendingStrokes.isEmpty()) {
            strokes
        } else {
            strokes + pendingStrokes.filter { pending -> strokes.none { it === pending } }
        }
    }

    // ②번 칸(FADE) 페이드 애니메이션 알파 배수 (1f -> 0.06f / guideOpacity)
    val fadeFactor = remember { Animatable(1f) }
    val isFadeActive = slots.any { it.cellStage == CellStage.FADE && it.index in fadedSlotIndices }
    LaunchedEffect(isFadeActive, guideOpacity) {
        if (isFadeActive) {
            val targetMultiplier = (0.06f / guideOpacity.coerceAtLeast(0.06f)).coerceIn(0f, 1f)
            fadeFactor.animateTo(targetMultiplier, animationSpec = tween(durationMillis = 600))
        } else {
            fadeFactor.animateTo(1f, animationSpec = tween(durationMillis = 180))
        }
    }

    var allowNextStroke by remember { mutableStateOf(true) }
    val currentOnGetNextBrush by rememberUpdatedState(onGetNextBrush)
    val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)
    val currentOnCellStrokeStarted by rememberUpdatedState(onCellStrokeStarted)
    val currentOnEraseStart by rememberUpdatedState(onEraseStart)
    val currentOnEraseAt by rememberUpdatedState(onEraseAt)
    val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
    val currentSlots by rememberUpdatedState(slots)
    val currentAllowFinger by rememberUpdatedState(allowFingerForTesting)

    Box(
        modifier = modifier
            .background(CanvasPaper)
            .onSizeChanged(onCanvasSizeChanged),
    ) {
        // Layer 0: 격자/줄노트 + 펜 두께 1:1 동기화 스켈레톤/원본 가이드
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            val lineColor = GuideMuted.copy(alpha = 0.28f)
            val outerBorderColor = BorderPaper
            val guideColor = InkNavy

            // 문장 모드일 때는 행 단위 베이스라인·중심선·미세 간격 눈금만 표시
            if (isSentenceMode && slots.isNotEmpty()) {
                val rows = slots.groupBy { it.row }
                rows.values.forEach { rowSlots ->
                    val minLeft = rowSlots.minOf { it.rect.left }
                    val maxRight = rowSlots.maxOf { it.rect.right }
                    val top = rowSlots.first().rect.top
                    val bottom = rowSlots.first().rect.bottom
                    val midY = (top + bottom) * 0.5f
                    val baseLineY = bottom - (bottom - top) * 0.14f

                    drawLine(
                        color = outerBorderColor,
                        start = Offset(minLeft, top),
                        end = Offset(maxRight, top),
                        strokeWidth = 1.2f,
                    )
                    drawLine(
                        color = lineColor,
                        start = Offset(minLeft, midY),
                        end = Offset(maxRight, midY),
                        strokeWidth = 1.2f,
                        pathEffect = dash,
                    )
                    drawLine(
                        color = GuideMuted.copy(alpha = 0.45f),
                        start = Offset(minLeft, baseLineY),
                        end = Offset(maxRight, baseLineY),
                        strokeWidth = 1.6f,
                    )
                    // 세로 구분선을 숨긴 대신 베이스라인 위 미세 간격 눈금만 표시
                    rowSlots.forEach { slot ->
                        drawLine(
                            color = GuideMuted.copy(alpha = 0.26f),
                            start = Offset(slot.rect.left, baseLineY - 6f),
                            end = Offset(slot.rect.left, baseLineY + 6f),
                            strokeWidth = 1f,
                        )
                    }
                    val lastRight = rowSlots.maxOf { it.rect.right }
                    drawLine(
                        color = GuideMuted.copy(alpha = 0.26f),
                        start = Offset(lastRight, baseLineY - 6f),
                        end = Offset(lastRight, baseLineY + 6f),
                        strokeWidth = 1f,
                    )
                }
            }

            slots.forEach { slot ->
                val r = slot.rect
                val topLeft = Offset(r.left, r.top)
                val rectSize = Size(r.width, r.height)

                if (!isSentenceMode) {
                    drawRect(
                        color = outerBorderColor,
                        topLeft = topLeft,
                        size = rectSize,
                        style = ComposeStroke(width = 2f),
                    )
                    when (gridType) {
                        GridType.QUAD -> {
                            drawLine(
                                color = lineColor,
                                start = Offset(r.centerX, r.top),
                                end = Offset(r.centerX, r.bottom),
                                strokeWidth = 1.2f,
                                pathEffect = dash,
                            )
                            drawLine(
                                color = lineColor,
                                start = Offset(r.left, r.centerY),
                                end = Offset(r.right, r.centerY),
                                strokeWidth = 1.2f,
                                pathEffect = dash,
                            )
                        }
                        GridType.NINE -> {
                            for (step in 1..2) {
                                val x = r.left + r.width * (step / 3f)
                                val y = r.top + r.height * (step / 3f)
                                drawLine(
                                    color = lineColor,
                                    start = Offset(x, r.top),
                                    end = Offset(x, r.bottom),
                                    strokeWidth = 1f,
                                    pathEffect = dash,
                                )
                                drawLine(
                                    color = lineColor,
                                    start = Offset(r.left, y),
                                    end = Offset(r.right, y),
                                    strokeWidth = 1f,
                                    pathEffect = dash,
                                )
                            }
                        }
                    }
                }

                // ③번 빈 칸(BLANK) 또는 공백 슬롯에는 가이드 글자를 그리지 않는다.
                if (!slot.isWritable || slot.cellStage == CellStage.BLANK) return@forEach

                val effectiveAlpha = if (slot.cellStage == CellStage.FADE) {
                    (guideOpacity * fadeFactor.value).coerceIn(0f, 1f)
                } else {
                    guideOpacity
                }
                if (effectiveAlpha <= 0.005f) return@forEach

                when (guideMode) {
                    GuideMode.SKELETON -> {
                        val guide = glyphGuides[slot.targetChar]
                        if (guide != null) {
                            val path = Path()
                            guide.polylines.forEach { line ->
                                if (line.isEmpty()) return@forEach
                                val first = line.first()
                                path.moveTo(
                                    r.left + first.x * r.width,
                                    r.top + first.y * r.height,
                                )
                                for (i in 1 until line.size) {
                                    val pt = line[i]
                                    path.lineTo(
                                        r.left + pt.x * r.width,
                                        r.top + pt.y * r.height,
                                    )
                                }
                            }
                            drawPath(
                                path = path,
                                color = guideColor.copy(alpha = effectiveAlpha),
                                style = ComposeStroke(
                                    width = brushSizePx, // 사용자 펜 두께와 1:1 동기화
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                    }
                    GuideMode.ORIGINAL_FAINT -> {
                        val tf = fallbackTypefaces[slot.targetChar]
                        if (tf != null) {
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                val text = slot.targetChar.toString()
                                val usable = min(r.width, r.height) * 0.76f
                                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    typeface = tf
                                    color = guideColor.copy(alpha = effectiveAlpha).toArgb()
                                    textAlign = Paint.Align.LEFT
                                }
                                val bounds = android.graphics.Rect()
                                paint.textSize = usable
                                paint.getTextBounds(text, 0, text.length, bounds)
                                val scale = min(
                                    usable / bounds.width().coerceAtLeast(1),
                                    usable / bounds.height().coerceAtLeast(1),
                                )
                                paint.textSize = usable * scale
                                paint.getTextBounds(text, 0, text.length, bounds)
                                val dx = r.left + (r.width - bounds.width()) * 0.5f - bounds.left
                                val dy = r.top + (r.height - bounds.height()) * 0.5f - bounds.top
                                native.drawText(text, dx, dy, paint)
                            }
                        }
                    }
                }
            }
        }

        // Layer 1: Dry Ink (확정 획 + 동일 프레임 pending 버퍼)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val nativeCanvas = drawContext.canvas.nativeCanvas
            strokesToDraw.fastForEach { stroke ->
                nativeCanvas.withSave {
                    renderer.draw(
                        canvas = this,
                        stroke = stroke,
                        strokeToScreenTransform = identityMatrix,
                    )
                }
            }
        }

        // Layer 2: 수동 지우개 모드 OR Wet Ink (InProgressStrokes)
        if (isManualEraserMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentOnEraseStart()
                                if (currentOnEraseAt(offset.x, offset.y)) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragEnd = { currentOnEraseEnd() },
                            onDragCancel = { currentOnEraseEnd() },
                            onDrag = { change, _ ->
                                if (currentOnEraseAt(change.position.x, change.position.y)) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                change.consume()
                            },
                        )
                    },
            )
        } else {
            InProgressStrokes(
                defaultBrush = currentBrush,
                nextBrush = {
                    if (allowNextStroke) currentOnGetNextBrush() else null
                },
                onStrokesFinished = { newStrokes ->
                    pendingStrokes = pendingStrokes + newStrokes
                    currentOnStrokesFinished(newStrokes)
                },
                textureBitmapStore = textureStore,
            )

            // Layer 3: sibling fallthrough 오버레이 (InProgressStrokes 뒤 배치 → 먼저 hit-test됨)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInputWithSiblingFallthrough {
                        awaitEachGesture {
                            var sideButtonErasing = false
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val primaryChange = event.changes.firstOrNull() ?: break
                                val isTouch = primaryChange.type == PointerType.Touch
                                val isStylusEraser = primaryChange.type == PointerType.Eraser ||
                                    event.buttons.isSecondaryPressed

                                if (!currentAllowFinger && isTouch) {
                                    // 팜 리젝션: 스타일러스 외 터치는 Wet Ink로 흘리지 않고 소비
                                    allowNextStroke = false
                                    event.changes.fastForEach { it.consume() }
                                } else if (isStylusEraser) {
                                    allowNextStroke = false
                                    if (!sideButtonErasing) {
                                        sideButtonErasing = true
                                        currentOnEraseStart()
                                    }
                                    if (currentOnEraseAt(primaryChange.position.x, primaryChange.position.y)) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    event.changes.fastForEach { it.consume() }
                                } else {
                                    if (sideButtonErasing) {
                                        sideButtonErasing = false
                                        currentOnEraseEnd()
                                    }
                                    allowNextStroke = true
                                    if (primaryChange.pressed && !primaryChange.previousPressed) {
                                        CellSlotMapper.findSlotAt(
                                            primaryChange.position.x,
                                            primaryChange.position.y,
                                            currentSlots,
                                        )?.let { slot ->
                                            currentOnCellStrokeStarted(slot.index)
                                        }
                                    }
                                }

                                if (event.changes.none { it.pressed }) {
                                    if (sideButtonErasing) {
                                        currentOnEraseEnd()
                                    }
                                    break
                                }
                            }
                        }
                    },
            )
        }
    }
}
