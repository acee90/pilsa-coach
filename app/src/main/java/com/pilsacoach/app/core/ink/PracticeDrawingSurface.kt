package com.pilsacoach.app.core.ink

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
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
import com.pilsacoach.app.core.curriculum.WarmupPattern
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.PaperType
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.scoring.WeakOverlay
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.PrintDot
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.PrintLineFaint
import com.pilsacoach.app.ui.theme.PrintRule
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 이미 글씨를 쓴 칸의 본보기. 글씨체나 펜을 바꿔도 쓴 글씨 밑의 가이드와 채점 기준은 쓸 때 그대로 둔다.
 */
data class PinnedGlyph(
    val font: FontProfileEntity,
    val guide: GlyphGuideData?,
    val typeface: Typeface?,
    val brushSizePx: Float,
)

/**
 * 5계층 S펜 필기 캔버스:
 * - Layer 0: 종이 배경 + 노트 무늬(칸·줄·점, 또는 문장 줄/워밍업 선) + 펜 두께 1:1 동기화 스켈레톤/원본 가이드 + ②번 칸 페이드
 * - Layer 1: Dry Ink (CanvasStrokeRenderer + nativeCanvas.withSave + pendingStrokes 동기 버퍼)
 * - Layer 1.5: 최약 지표 시각적 하이라이트 오버레이 (WeakOverlay)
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
    weakOverlays: Map<Int, WeakOverlay> = emptyMap(),
    warmupPattern: WarmupPattern? = null,
    onFingerRejected: () -> Unit = {},
    /** 비어 있지 않으면 칸마다 테두리를 그리는 대신 이 영역에 [paper] 무늬를 그린다. */
    grids: List<CellGrid> = emptyList(),
    paper: PaperType = PaperType.GRID,
    pinnedGlyphs: Map<Int, PinnedGlyph> = emptyMap(),
    /** false면 필기 입력을 받지 않는 그림으로만 그린다. 화면을 줄여 보여줄 때 쓴다. */
    interactive: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val textureStore = remember { TextureBitmapStore { null } }
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val identityMatrix = remember { Matrix() }

    // 펜을 뗀 획이 확정 획(strokes)에 반영될 때까지 들고 있는 버퍼.
    // InProgressStrokes는 콜백을 부른 바로 그 프레임에 쓰던 획을 숨기는데, 재구성은 다음 프레임에 일어난다.
    // 그래서 이 값은 재구성을 거치지 않도록 Layer 1의 draw 단계에서 읽는다.
    var pendingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
    SideEffect {
        if (pendingStrokes.isNotEmpty()) {
            // strokes가 아직 비어 있어도 버리지 않는다. 첫 획이 상태에 반영되기 전 한 프레임 사라지는 것을 막는다.
            val remaining = pendingStrokes.filter { pending -> strokes.none { it === pending } }
            if (remaining.size != pendingStrokes.size) pendingStrokes = remaining
        }
    }
    LaunchedEffect(pendingStrokes) {
        // 반영 직후 지워져 strokes에 나타나지 않은 획이 화면에 남지 않도록 정리한다.
        if (pendingStrokes.isNotEmpty()) {
            delay(PENDING_STROKE_TIMEOUT_MS)
            pendingStrokes = emptyList()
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
    val currentOnFingerRejected by rememberUpdatedState(onFingerRejected)
    val currentSlots by rememberUpdatedState(slots)
    val currentAllowFinger by rememberUpdatedState(allowFingerForTesting)

    Box(
        modifier = modifier
            .background(CanvasPaper)
            .onSizeChanged(onCanvasSizeChanged),
    ) {
        // Layer 0: 격자/줄노트/워밍업 + 펜 두께 1:1 동기화 스켈레톤/원본 가이드
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            val lineColor = TextMuted.copy(alpha = 0.28f)
            val outerBorderColor = PrintLine
            val guideColor = PrintGreen

            if (warmupPattern != null) {
                // 긴 캔버스에서는 같은 연습을 여러 단으로 반복해 한 획이 지나치게 길어지지 않게 한다.
                val bands = (size.height / (WARMUP_BAND_HEIGHT_DP * density)).toInt().coerceAtLeast(1)
                val bandHeight = size.height / bands
                val padX = size.width * 0.12f
                val padY = bandHeight * 0.18f
                val w = size.width - padX * 2f
                val h = bandHeight - padY * 2f
                val strokeColor = guideColor.copy(alpha = guideOpacity.coerceIn(0.25f, 0.65f))
                val dotColor = PrintGreen.copy(alpha = 0.72f)
                val wDash = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f)

                repeat(bands) { band ->
                    translate(top = band * bandHeight) {
                        when (warmupPattern) {
                            WarmupPattern.HORIZONTAL_LINES -> {
                                for (i in 0..2) {
                                    val y = padY + h * (i / 2f)
                                    drawCircle(dotColor, radius = brushSizePx * 0.8f, center = Offset(padX, y))
                                    drawLine(
                                        color = strokeColor,
                                        start = Offset(padX, y),
                                        end = Offset(padX + w, y),
                                        strokeWidth = brushSizePx,
                                        cap = StrokeCap.Round,
                                        pathEffect = wDash,
                                    )
                                }
                            }
                            WarmupPattern.VERTICAL_LINES -> {
                                for (i in 0..3) {
                                    val x = padX + w * (i / 3f)
                                    drawCircle(dotColor, radius = brushSizePx * 0.8f, center = Offset(x, padY))
                                    drawLine(
                                        color = strokeColor,
                                        start = Offset(x, padY),
                                        end = Offset(x, padY + h),
                                        strokeWidth = brushSizePx,
                                        cap = StrokeCap.Round,
                                        pathEffect = wDash,
                                    )
                                }
                            }
                            WarmupPattern.DIAGONAL_LINES -> {
                                for (i in 0..2) {
                                    val xStart = padX + w * (i / 3f)
                                    val xEnd = xStart + w * 0.30f
                                    drawCircle(dotColor, radius = brushSizePx * 0.8f, center = Offset(xStart, padY))
                                    drawLine(
                                        color = strokeColor,
                                        start = Offset(xStart, padY),
                                        end = Offset(xEnd, padY + h),
                                        strokeWidth = brushSizePx,
                                        cap = StrokeCap.Round,
                                        pathEffect = wDash,
                                    )
                                }
                            }
                            WarmupPattern.CIRCLES -> {
                                val radius = min(w / 7.5f, h * 0.44f)
                                val cy = padY + h * 0.5f
                                for (i in 0..2) {
                                    val cx = padX + w * ((i + 0.5f) / 3f)
                                    drawCircle(
                                        color = strokeColor,
                                        radius = radius,
                                        center = Offset(cx, cy),
                                        style = ComposeStroke(
                                            width = brushSizePx,
                                            cap = StrokeCap.Round,
                                            pathEffect = wDash,
                                        ),
                                    )
                                    drawCircle(
                                        color = dotColor,
                                        radius = brushSizePx * 0.7f,
                                        center = Offset(cx, cy - radius),
                                    )
                                }
                            }
                        }
                    }
                }
                return@Canvas
            }

            grids.forEach { drawPaper(it, paper, gridType) }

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
                        color = TextMuted.copy(alpha = 0.45f),
                        start = Offset(minLeft, baseLineY),
                        end = Offset(maxRight, baseLineY),
                        strokeWidth = 1.6f,
                    )
                    // 세로 구분선을 숨긴 대신 베이스라인 위 미세 간격 눈금만 표시
                    rowSlots.forEach { slot ->
                        drawLine(
                            color = TextMuted.copy(alpha = 0.26f),
                            start = Offset(slot.rect.left, baseLineY - 6f),
                            end = Offset(slot.rect.left, baseLineY + 6f),
                            strokeWidth = 1f,
                        )
                    }
                    val lastRight = rowSlots.maxOf { it.rect.right }
                    drawLine(
                        color = TextMuted.copy(alpha = 0.26f),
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

                if (!isSentenceMode && grids.isEmpty()) {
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
                if (!slot.isWritable || slot.guideAlpha <= 0f) return@forEach

                val slotOpacity = guideOpacity * slot.guideAlpha
                val effectiveAlpha = if (slot.cellStage == CellStage.FADE && slot.index in fadedSlotIndices) {
                    (slotOpacity * fadeFactor.value).coerceIn(0f, 1f)
                } else {
                    slotOpacity
                }
                if (effectiveAlpha <= 0.005f) return@forEach

                val pinned = pinnedGlyphs[slot.index]
                when (guideMode) {
                    GuideMode.SKELETON -> {
                        val guide = if (pinned != null) pinned.guide else glyphGuides[slot.targetChar]
                        if (guide != null) {
                            drawGuideStrokes(
                                guide = guide,
                                r = r,
                                color = guideColor.copy(alpha = effectiveAlpha),
                                strokeWidth = pinned?.brushSizePx ?: brushSizePx, // 사용자 펜 두께와 1:1 동기화
                            )
                        }
                    }
                    GuideMode.ORIGINAL_FAINT -> {
                        val tf = if (pinned != null) pinned.typeface else fallbackTypefaces[slot.targetChar]
                        if (tf != null) {
                            drawFontGlyph(slot.targetChar, tf, r, guideColor.copy(alpha = effectiveAlpha))
                        }
                    }
                }
            }
        }

        // Layer 1: Dry Ink (확정 획 + 동일 프레임 pending 버퍼)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val drawStroke = { stroke: Stroke ->
                nativeCanvas.withSave {
                    renderer.draw(
                        canvas = this,
                        stroke = stroke,
                        strokeToScreenTransform = identityMatrix,
                    )
                }
            }
            strokes.fastForEach(drawStroke)
            pendingStrokes.fastForEach { pending ->
                if (strokes.none { it === pending }) drawStroke(pending)
            }
        }

        // Layer 1.5: 최약 지표 시각적 하이라이트 오버레이 (ScoreWarn 앰버 톤)
        if (weakOverlays.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                weakOverlays.forEach { (slotIndex, overlay) ->
                    val slot = slots.firstOrNull { it.index == slotIndex } ?: return@forEach
                    drawWeakOverlay(overlay, slot.rect, showLabel = true)
                }
            }
        }

        // Layer 2: 수동 지우개 모드 OR Wet Ink (InProgressStrokes)
        if (!interactive) return@Box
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
                    // 상태 변경 알림은 보통 다음 프레임에 전달된다. 지금 전달해 이번 프레임에 Layer 1을 다시 그리게 한다.
                    Snapshot.sendApplyNotifications()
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
                                    // 팜 리젝션: 스타일러스 외 터치는 Wet Ink로 흘리지 않고 소비 + 최초 1회 안내 콜백
                                    allowNextStroke = false
                                    if (primaryChange.pressed && !primaryChange.previousPressed) {
                                        currentOnFingerRejected()
                                    }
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

private const val PENDING_STROKE_TIMEOUT_MS = 400L
private const val WARMUP_BAND_HEIGHT_DP = 240f

/** 중심선 가이드를 펜 굵기로 그린다. */
internal fun DrawScope.drawGuideStrokes(guide: GlyphGuideData, r: CellRect, color: Color, strokeWidth: Float) {
    val path = Path()
    guide.polylines.forEach { line ->
        line.forEachIndexed { i, pt ->
            val x = r.left + pt.x * r.width
            val y = r.top + pt.y * r.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }
    drawPath(path, color, style = ComposeStroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** 노트 무늬. 어떤 노트든 칸의 자리는 같고 보이는 선만 다르다. */
internal fun DrawScope.drawPaper(grid: CellGrid, paper: PaperType, gridType: GridType) {
    val hair = 1f * density
    val dash = PathEffect.dashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
    val parts = if (gridType == GridType.NINE) listOf(1 / 3f, 2 / 3f) else listOf(0.5f)
    fun horizontal(y: Float, color: Color, effect: PathEffect? = null) =
        drawLine(color, Offset(grid.left, y), Offset(grid.right, y), hair, pathEffect = effect)
    fun vertical(x: Float, color: Color, effect: PathEffect? = null) =
        drawLine(color, Offset(x, grid.top), Offset(x, grid.bottom), hair, pathEffect = effect)

    when (paper) {
        PaperType.GRID -> {
            for (part in parts) {
                for (c in 0 until grid.cols) vertical(grid.left + (c + part) * grid.cell, PrintLineFaint, dash)
                for (row in 0 until grid.rows) horizontal(grid.top + (row + part) * grid.cell, PrintLineFaint, dash)
            }
            for (c in 0..grid.cols) vertical(grid.left + c * grid.cell, PrintLine)
            for (row in 0..grid.rows) horizontal(grid.top + row * grid.cell, PrintLine)
        }
        PaperType.LINED -> {
            for (part in parts) {
                for (row in 0 until grid.rows) horizontal(grid.top + (row + part) * grid.cell, PrintLineFaint, dash)
            }
            for (row in 0..grid.rows) horizontal(grid.top + row * grid.cell, PrintRule)
        }
        PaperType.DOTTED -> {
            val steps = listOf(0f) + parts
            val minor = ArrayList<Offset>()
            val major = ArrayList<Offset>()
            for (row in 0..grid.rows) for (c in 0..grid.cols) for (dy in steps) for (dx in steps) {
                if ((row == grid.rows && dy > 0f) || (c == grid.cols && dx > 0f)) continue
                val point = Offset(grid.left + (c + dx) * grid.cell, grid.top + (row + dy) * grid.cell)
                if (dx == 0f && dy == 0f) major += point else minor += point
            }
            drawPoints(minor, PointMode.Points, PrintRule, 1.6f * density, StrokeCap.Round)
            drawPoints(major, PointMode.Points, PrintDot, 3f * density, StrokeCap.Round)
        }
    }
}

/** 글자 한 개를 [r] 안에 실제 폰트 모양으로 꽉 차게 가운데 그린다. */
internal fun DrawScope.drawFontGlyph(char: Char, tf: Typeface, r: CellRect, color: Color) {
    val text = char.toString()
    val usable = min(r.width, r.height) * 0.76f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = tf
        this.color = color.toArgb()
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
    drawIntoCanvas { it.nativeCanvas.drawText(text, dx, dy, paint) }
}

/** 가장 약한 지표를 [r] 칸 좌표계에 겹쳐 그린다. */
internal fun DrawScope.drawWeakOverlay(overlay: WeakOverlay, r: CellRect, showLabel: Boolean) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
    when (overlay) {
        is WeakOverlay.ZoneHighlightRect -> {
            val zr = overlay.rect
            val left = r.left + zr.left * r.width
            val top = r.top + zr.top * r.height
            val w = zr.width * r.width
            val h = zr.height * r.height
            drawRect(
                color = ScoreWarn.copy(alpha = 0.18f),
                topLeft = Offset(left, top),
                size = Size(w, h),
            )
            drawRect(
                color = ScoreWarn.copy(alpha = 0.72f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = ComposeStroke(width = 3f, pathEffect = dash),
            )
            if (showLabel && overlay.label.isNotBlank()) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val scaledTextSize = (11.5f * fontScale * density).coerceIn(11f * density, 16f * density)
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = CoachRed.toArgb()
                        textSize = scaledTextSize
                        isFakeBoldText = true
                    }
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = SurfaceElevated.copy(alpha = 0.94f).toArgb()
                    }
                    val padH = 6f * density
                    val padV = 3f * density
                    val cornerR = 4f * density
                    val tw = textPaint.measureText(overlay.label)
                    val fm = textPaint.fontMetrics
                    val th = fm.descent - fm.ascent
                    val pillLeft = left.coerceIn(r.left, (r.right - tw - padH * 2f).coerceAtLeast(r.left))
                    val pillTop = (top - th - padV * 2f - 4f * density).coerceAtLeast(r.top + 2f * density)
                    val pillRect = RectF(
                        pillLeft,
                        pillTop,
                        pillLeft + tw + padH * 2f,
                        pillTop + th + padV * 2f,
                    )
                    native.drawRoundRect(pillRect, cornerR, cornerR, bgPaint)
                    native.drawText(
                        overlay.label,
                        pillLeft + padH,
                        pillTop + padV - fm.ascent,
                        textPaint,
                    )
                }
            }
        }
        is WeakOverlay.CentroidArrow -> {
            val from = Offset(
                r.left + overlay.from.x * r.width,
                r.top + overlay.from.y * r.height,
            )
            val to = Offset(
                r.left + overlay.to.x * r.width,
                r.top + overlay.to.y * r.height,
            )
            drawCircle(color = ScoreWarn, radius = 6f, center = from)
            drawCircle(
                color = PrintGreen,
                radius = 7f,
                center = to,
                style = ComposeStroke(width = 2.5f),
            )
            drawLine(
                color = ScoreWarn,
                start = from,
                end = to,
                strokeWidth = 3.5f,
                pathEffect = dash,
                cap = StrokeCap.Round,
            )
        }
        is WeakOverlay.BoundsComparison -> {
            val ref = overlay.refRect
            val usr = overlay.userRect
            drawRect(
                color = PrintGreen.copy(alpha = 0.65f),
                topLeft = Offset(r.left + ref.left * r.width, r.top + ref.top * r.height),
                size = Size(ref.width * r.width, ref.height * r.height),
                style = ComposeStroke(width = 2.5f, pathEffect = dash),
            )
            drawRect(
                color = ScoreWarn.copy(alpha = 0.85f),
                topLeft = Offset(r.left + usr.left * r.width, r.top + usr.top * r.height),
                size = Size(usr.width * r.width, usr.height * r.height),
                style = ComposeStroke(width = 3f),
            )
        }
        is WeakOverlay.ShapeMismatchPoints -> {
            overlay.points.forEach { pt ->
                drawCircle(
                    color = ScoreWarn.copy(alpha = 0.62f),
                    radius = 5.5f,
                    center = Offset(
                        r.left + pt.x * r.width,
                        r.top + pt.y * r.height,
                    ),
                )
            }
        }
        is WeakOverlay.TiltAxisLine -> {
            val center = Offset(
                r.left + overlay.center.x * r.width,
                r.top + overlay.center.y * r.height,
            )
            val halfLen = min(r.width, r.height) * 0.38f
            val rad = Math.toRadians(overlay.angleDegrees.toDouble())
            val dx = (cos(rad) * halfLen).toFloat()
            val dy = (sin(rad) * halfLen).toFloat()
            drawLine(
                color = PrintGreen.copy(alpha = 0.45f),
                start = Offset(center.x - halfLen, center.y),
                end = Offset(center.x + halfLen, center.y),
                strokeWidth = 2f,
                pathEffect = dash,
            )
            drawLine(
                color = ScoreWarn.copy(alpha = 0.85f),
                start = Offset(center.x - dx, center.y - dy),
                end = Offset(center.x + dx, center.y + dy),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round,
            )
        }
    }
}
