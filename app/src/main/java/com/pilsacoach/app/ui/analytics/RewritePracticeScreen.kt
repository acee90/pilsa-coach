package com.pilsacoach.app.ui.analytics

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.PracticeDrawingSurface
import com.pilsacoach.app.core.ink.drawFontGlyph
import com.pilsacoach.app.core.ink.drawGuideStrokes
import com.pilsacoach.app.core.ink.drawWeakOverlay
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import com.pilsacoach.app.ui.components.VectorStrokeThumbnail
import com.pilsacoach.app.ui.practice.pxPerMm
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.HeatmapGoalBorder
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted
import kotlin.math.roundToInt

/**
 * 선택한 과거 글자를 다시 써 보는 미니 연습 화면.
 * S펜 팜 리젝션과 손바닥 여백 원칙에 따라 모든 조작 버튼은 상단에만 둔다.
 */
@Composable
fun RewritePracticeScreen(
    onNavigateBack: () -> Unit,
    viewModel: RewritePracticeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val metrics = LocalContext.current.resources.displayMetrics
    val currentPxPerMm = pxPerMm(metrics)

    LaunchedEffect(density.density, currentPxPerMm) {
        viewModel.onDisplayMetricsChanged(density.density, currentPxPerMm)
    }

    Scaffold(
        containerColor = CanvasPaper,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) { innerPadding ->
        val error = uiState.loadError
        when {
            uiState.isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = PrintGreen)
            }
            error != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(error, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onNavigateBack,
                    shape = PilsaShape,
                    colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
                ) {
                    Text("기록 화면으로 돌아가기")
                }
            }
            uiState.isCompleted -> RewriteCompletionContent(
                outcomes = uiState.savedOutcomes,
                onFinished = onNavigateBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
            else -> {
                val target = uiState.currentTarget ?: return@Scaffold
                val previousBest = target.bestScore
                val liveScore = uiState.liveResult?.scoreTotal
                val liveIsNewBest = liveScore != null && liveScore > previousBest + 0.05f

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    // 상단 헤더 & 모든 도구 모음 (하단에는 손바닥 보호를 위해 버튼을 두지 않는다)
                    Surface(
                        color = CanvasPaper,
                        border = BorderStroke(0.5.dp, PrintLine),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    IconButton(onClick = onNavigateBack) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "돌아가기",
                                            tint = PrintGreen,
                                        )
                                    }
                                    Text(
                                        text = "고쳐 쓰기 · '${target.original.targetChar}'",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PrintGreen,
                                    )
                                    Surface(color = SurfaceTint, shape = PilsaShape) {
                                        Text(
                                            text = "${uiState.currentIndex + 1} / ${uiState.targets.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = InkPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (uiState.hasMultipleTargets) {
                                        TextButton(
                                            onClick = viewModel::skipCurrent,
                                            enabled = !uiState.isSaving,
                                        ) {
                                            Text("건너뛰기", color = TextMuted)
                                        }
                                    }
                                    Button(
                                        onClick = viewModel::saveCurrentAndContinue,
                                        enabled = uiState.strokes.isNotEmpty() && !uiState.isSaving,
                                        shape = PilsaShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
                                    ) {
                                        val ctaLabel = when {
                                            uiState.isSaving -> "저장 중..."
                                            uiState.isLastItem -> "저장하고 완료"
                                            else -> "저장하고 다음"
                                        }
                                        Text(ctaLabel)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = viewModel::undo,
                                        enabled = uiState.canUndo,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "되돌리기",
                                            tint = if (uiState.canUndo) InkPrimary else TextMuted.copy(alpha = 0.35f),
                                        )
                                    }
                                    IconButton(
                                        onClick = viewModel::redo,
                                        enabled = uiState.canRedo,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Redo,
                                            contentDescription = "다시 실행",
                                            tint = if (uiState.canRedo) InkPrimary else TextMuted.copy(alpha = 0.35f),
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = viewModel::toggleEraserMode,
                                        shape = PilsaShape,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (uiState.isManualEraserMode) InkPrimary else PrintLine,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoFixNormal,
                                            contentDescription = null,
                                            tint = if (uiState.isManualEraserMode) InkPrimary else PrintGreen,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (uiState.isManualEraserMode) "지우개 켜짐" else "지우개",
                                            color = if (uiState.isManualEraserMode) InkPrimary else PrintGreen,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                    TextButton(
                                        onClick = viewModel::clearCanvas,
                                        enabled = uiState.strokes.isNotEmpty(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = if (uiState.strokes.isNotEmpty()) TextMuted else TextMuted.copy(alpha = 0.35f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "지우기",
                                            color = if (uiState.strokes.isNotEmpty()) TextMuted else TextMuted.copy(alpha = 0.35f),
                                        )
                                    }
                                }

                                Text(
                                    text = "원본은 보존되고 최고 점수와 약점 통계(EMA)가 갱신돼요",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                    }

                    // 상단 확대 비교 패널 (본보기 · 당시 원본 · 방금 쓴 글씨 + 빨간 WeakOverlay)
                    Surface(
                        color = SurfaceTint,
                        border = BorderStroke(0.5.dp, PrintLine),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                        ) {
                            val tileSize = if (maxWidth >= 560.dp) 128.dp else 96.dp
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    ComparisonReferenceTile(
                                        targetChar = target.original.targetChar.firstOrNull() ?: ' ',
                                        guide = uiState.currentGuide,
                                        typeface = uiState.currentTypeface,
                                        guideMode = uiState.preferences.guideMode,
                                        size = tileSize,
                                    )

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "당시 원본 · ${target.original.scoreTotal.roundToInt()}점",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                        )
                                        VectorStrokeThumbnail(
                                            strokesBlob = target.original.strokesBlob,
                                            brushSizeRatio = target.original.brushSizeRatio,
                                            size = tileSize,
                                            fallbackChar = target.original.targetChar,
                                        )
                                        if (target.bestRewrite != null && target.bestScore > target.original.scoreTotal + 0.05f) {
                                            Text(
                                                text = "기존 최고 ${target.bestScore.roundToInt()}점",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ScoreGood,
                                            )
                                        }
                                    }

                                    LiveAttemptComparisonTile(
                                        result = uiState.liveResult,
                                        polylines = uiState.livePolylines,
                                        brushRatio = uiState.liveBrushRatio,
                                        isNewBest = liveIsNewBest,
                                        size = tileSize,
                                    )
                                }

                                // 실시간 피드백 바
                                val notice = uiState.noticeMessage
                                val liveResult = uiState.liveResult
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    when {
                                        notice != null -> Text(
                                            text = notice,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CoachRed,
                                        )
                                        liveResult != null -> {
                                            val scoreText = "${liveResult.scoreTotal.roundToInt()}점"
                                            val delta = (liveResult.scoreTotal - previousBest).roundToInt()
                                            Text(
                                                text = scoreText,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (liveIsNewBest) ScoreGood else InkPrimary,
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            if (liveIsNewBest) {
                                                Surface(color = ScoreGood.copy(alpha = 0.14f), shape = PilsaShape) {
                                                    Text(
                                                        text = "+${delta}점 최고 갱신!",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = ScoreGood,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text(
                                                text = liveResult.tipMessage,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (liveResult.shouldSuggestRetry && !liveIsNewBest) CoachRed else TextMuted,
                                            )
                                        }
                                        else -> Text(
                                            text = "아래 빈 칸에 혼자서 다시 써 보세요. 본보기는 위에서 참고할 수 있어요.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 필기 캔버스 영역 (단일 중앙 빈 칸 — 하단 손바닥 여백 확보, 버튼 없음)
                    val writingSlots = uiState.writingSlot?.let { listOf(it) }.orEmpty()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 24.dp),
                    ) {
                        PracticeDrawingSurface(
                            slots = writingSlots,
                            glyphGuides = emptyMap(),
                            fallbackTypefaces = emptyMap(),
                            strokes = uiState.strokes,
                            currentBrush = currentBrush,
                            brushSizePx = uiState.preferences.penWidthMm * currentPxPerMm,
                            guideMode = uiState.preferences.guideMode,
                            guideOpacity = uiState.preferences.guideOpacity,
                            gridType = uiState.preferences.gridType,
                            isSentenceMode = false,
                            fadedSlotIndices = emptySet(),
                            isManualEraserMode = uiState.isManualEraserMode,
                            allowFingerForTesting = uiState.preferences.allowFingerTesting,
                            onCanvasSizeChanged = viewModel::onCanvasSizeChanged,
                            onGetNextBrush = viewModel::getCurrentBrush,
                            onStrokesFinished = viewModel::onStrokesFinished,
                            onCellStrokeStarted = {},
                            onEraseStart = viewModel::startErase,
                            onEraseAt = viewModel::eraseAt,
                            onEraseEnd = viewModel::endErase,
                            onFingerRejected = viewModel::onFingerTouchRejected,
                            paper = uiState.preferences.paperType,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonReferenceTile(
    targetChar: Char,
    guide: GlyphGuideData?,
    typeface: Typeface?,
    guideMode: GuideMode,
    size: Dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "본보기",
            style = MaterialTheme.typography.labelSmall,
            color = PrintGreen,
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(PilsaShape)
                .background(CanvasPaper)
                .border(1.dp, PrintLine, PilsaShape),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rect = CellRect(0f, 0f, this.size.width, this.size.height)
                drawQuadGridLines(rect)
                when {
                    guideMode == GuideMode.SKELETON && guide != null -> {
                        drawGuideStrokes(
                            guide = guide,
                            r = rect,
                            color = PrintGreen,
                            strokeWidth = (this.size.width * 0.04f).coerceIn(2.5f * density, 6f * density),
                        )
                    }
                    typeface != null -> {
                        drawFontGlyph(targetChar, typeface, rect, PrintGreen.copy(alpha = 0.85f))
                    }
                    guide != null -> {
                        drawGuideStrokes(
                            guide = guide,
                            r = rect,
                            color = PrintGreen,
                            strokeWidth = (this.size.width * 0.04f).coerceIn(2.5f * density, 6f * density),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAttemptComparisonTile(
    result: CharacterScoreResult?,
    polylines: List<List<NormalizedPoint>>,
    brushRatio: Float,
    isNewBest: Boolean,
    size: Dp,
) {
    val label = if (result != null) "방금 쓴 글씨 · ${result.scoreTotal.roundToInt()}점" else "방금 쓴 글씨"
    val borderColor = when {
        isNewBest -> HeatmapGoalBorder
        result != null && result.shouldSuggestRetry -> ScoreWarn
        else -> PrintLine
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isNewBest) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isNewBest) ScoreGood else InkPrimary,
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(PilsaShape)
                .background(CanvasPaper)
                .border(if (isNewBest) 1.75.dp else 1.dp, borderColor, PilsaShape),
            contentAlignment = Alignment.Center,
        ) {
            if (polylines.isEmpty()) {
                Text(
                    text = "아래 칸에\n써 보세요",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted.copy(alpha = 0.7f),
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rect = CellRect(0f, 0f, this.size.width, this.size.height)
                    drawQuadGridLines(rect)
                    val path = Path()
                    polylines.forEach { stroke ->
                        stroke.forEachIndexed { idx, pt ->
                            val x = pt.x * this.size.width
                            val y = pt.y * this.size.height
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                    }
                    val strokeW = (brushRatio * this.size.width).coerceIn(2f * density, 6f * density)
                    drawPath(
                        path = path,
                        color = InkPrimary,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    // 빨간 최약 지표 하이라이트는 확대 비교 칸에만 표시한다.
                    result?.weakOverlay?.let { overlay ->
                        drawWeakOverlay(overlay, rect, showLabel = true)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawQuadGridLines(rect: CellRect) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(5f * density, 5f * density), 0f)
    val gridColor = TextMuted.copy(alpha = 0.24f)
    drawLine(
        color = gridColor,
        start = Offset(rect.centerX, rect.top),
        end = Offset(rect.centerX, rect.bottom),
        strokeWidth = 1f,
        pathEffect = dash,
    )
    drawLine(
        color = gridColor,
        start = Offset(rect.left, rect.centerY),
        end = Offset(rect.right, rect.centerY),
        strokeWidth = 1f,
        pathEffect = dash,
    )
}

@Composable
private fun RewriteCompletionContent(
    outcomes: List<RewriteItemOutcome>,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val renewedCount = outcomes.count { it.isNewBest }

    Column(
        modifier = modifier
            .padding(28.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (outcomes.isEmpty()) "고쳐 쓰기를 마쳤어요" else "고쳐 쓰기 완료!",
            style = MaterialTheme.typography.headlineSmall,
            color = PrintGreen,
        )
        Text(
            text = if (renewedCount > 0) {
                "총 ${outcomes.size}자 중 ${renewedCount}자의 최고 점수를 새로 썼어요."
            } else {
                "원본 획은 그대로 보존되었고, 방금 쓴 결과는 현재 약점 통계(EMA)에 반영되었어요."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )

        if (outcomes.isNotEmpty()) {
            Surface(
                color = SurfaceElevated,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    outcomes.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                        val displayBest = maxOf(item.previousBestScore, item.newScore)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = item.targetChar,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "원본 ${item.originalScore.roundToInt()}점",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextMuted,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "이번 ${item.newScore.roundToInt()}점",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (item.isNewBest) ScoreGood else InkPrimary,
                                    )
                                }
                            }

                            if (item.isNewBest) {
                                Surface(color = ScoreGood.copy(alpha = 0.14f), shape = PilsaShape) {
                                    Text(
                                        text = "최고 갱신 (${displayBest.roundToInt()}점)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ScoreGood,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            } else {
                                Text(
                                    text = "최고 유지 ${displayBest.roundToInt()}점",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "원본 획은 그대로 보존되었고 현재 약점 통계(EMA)에 반영되었어요.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }

        Button(
            onClick = onFinished,
            shape = PilsaShape,
            colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("기록 화면으로 돌아가기", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
