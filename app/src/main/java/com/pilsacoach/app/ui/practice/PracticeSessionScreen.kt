package com.pilsacoach.app.ui.practice

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PracticeDrawingSurface
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceWarm
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeSessionScreen(
    onExitToHome: () -> Unit,
    onSessionCompleted: (Long) -> Unit,
    viewModel: PracticeSessionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(density.density) {
        viewModel.onDensityChanged(density.density)
    }
    LaunchedEffect(uiState.completedReportSessionId) {
        uiState.completedReportSessionId?.let { sid ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onSessionCompleted(sid)
        }
    }
    val summary = uiState.gradingSummary
    LaunchedEffect(summary?.eventId) {
        if (summary != null) {
            if (summary.primaryResult.scoreTotal >= 80f) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    var fontMenuExpanded by remember { mutableStateOf(false) }
    var guideMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = CanvasPaper,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) { innerPadding ->
        if (uiState.loadError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(uiState.loadError!!, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onExitToHome) { Text("홈으로 돌아가기") }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
        ) {
            // 상단 바
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onExitToHome) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "홈으로",
                            tint = InkNavy,
                        )
                    }
                    Text(
                        text = "${uiState.cardIndex + 1} / ${uiState.cards.size.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkNavy,
                    )
                    uiState.currentStructureTag?.let { tag ->
                        Surface(
                            color = SurfaceWarm,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderPaper),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkNavy,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (uiState.comboCount >= 2) {
                        Surface(
                            color = ScoreGood.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "${uiState.comboCount}연속",
                                style = MaterialTheme.typography.labelSmall,
                                color = ScoreGood,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Box {
                    OutlinedButton(
                        onClick = { fontMenuExpanded = true },
                        border = BorderStroke(1.dp, BorderPaper),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = uiState.selectedFont?.displayName?.substringBefore(" (") ?: "폰트",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = InkPrimary,
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "폰트 전환", tint = InkPrimary)
                    }
                    DropdownMenu(
                        expanded = fontMenuExpanded,
                        onDismissRequest = { fontMenuExpanded = false },
                        containerColor = SurfaceElevated,
                    ) {
                        uiState.fonts.forEach { font ->
                            DropdownMenuItem(
                                text = { Text(font.displayName, color = if (font.isSelected) InkNavy else InkPrimary) },
                                onClick = {
                                    viewModel.selectFont(font.id)
                                    fontMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            // 세션 진행 바
            val progress = if (uiState.cards.isNotEmpty()) {
                (uiState.cardIndex + 1).toFloat() / uiState.cards.size.toFloat()
            } else 0f
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = InkNavy,
                trackColor = BorderPaper,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 보조 툴바
            Surface(
                color = SurfaceWarm,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderPaper),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = viewModel::undo, enabled = uiState.canUndo) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "실행 취소",
                                    tint = if (uiState.canUndo) InkPrimary else GuideMuted.copy(alpha = 0.45f),
                                )
                            }
                            IconButton(onClick = viewModel::redo, enabled = uiState.canRedo) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "다시 실행",
                                    tint = if (uiState.canRedo) InkPrimary else GuideMuted.copy(alpha = 0.45f),
                                )
                            }
                            FilterChip(
                                selected = uiState.isManualEraserMode,
                                onClick = viewModel::toggleEraserMode,
                                leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("지우개") },
                            )
                            IconButton(onClick = viewModel::clearCanvas) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "비우기", tint = InkPrimary)
                            }
                        }

                        Box {
                            TextButton(onClick = { guideMenuExpanded = true }) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = InkNavy, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("가이드", color = InkNavy)
                            }
                            DropdownMenu(
                                expanded = guideMenuExpanded,
                                onDismissRequest = { guideMenuExpanded = false },
                                containerColor = SurfaceElevated,
                                modifier = Modifier.width(250.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = uiState.preferences.guideMode == GuideMode.SKELETON,
                                            onClick = { viewModel.setGuideMode(GuideMode.SKELETON) },
                                            label = { Text("중심선") },
                                        )
                                        FilterChip(
                                            selected = uiState.preferences.guideMode == GuideMode.ORIGINAL_FAINT,
                                            onClick = { viewModel.setGuideMode(GuideMode.ORIGINAL_FAINT) },
                                            label = { Text("원본 옅게") },
                                        )
                                    }
                                    Text("투명도 ${(uiState.preferences.guideOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = uiState.preferences.guideOpacity,
                                        onValueChange = viewModel::setGuideOpacity,
                                        valueRange = UserPreferences.MIN_GUIDE_OPACITY..UserPreferences.MAX_GUIDE_OPACITY,
                                        colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                                    )
                                    HorizontalDivider(color = BorderPaper)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = uiState.preferences.gridType == GridType.QUAD,
                                            onClick = { viewModel.setGridType(GridType.QUAD) },
                                            label = { Text("4분할") },
                                        )
                                        FilterChip(
                                            selected = uiState.preferences.gridType == GridType.NINE,
                                            onClick = { viewModel.setGridType(GridType.NINE) },
                                            label = { Text("9분할") },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "펜 굵기 · ${String.format("%.1f", uiState.preferences.brushSizeDp)}dp",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(
                                value = uiState.preferences.brushSizeDp,
                                onValueChange = viewModel::setBrushSizeDp,
                                valueRange = UserPreferences.MIN_BRUSH_SIZE_DP..UserPreferences.MAX_BRUSH_SIZE_DP,
                                colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "획 보정 · ${(uiState.preferences.stabilizationRatio * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(
                                value = uiState.preferences.stabilizationRatio,
                                onValueChange = viewModel::setStabilizationRatio,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 현재 카드 안내 문구
            when (val card = uiState.currentCard) {
                is SessionCard.WarmupCard -> {
                    Text(
                        text = "워밍업 (${uiState.warmupPatternIndex + 1}/${card.patterns.size}) · ${uiState.currentWarmupPattern?.displayName.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                }
                is SessionCard.SingleCharCard -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("연습 글자: ${card.targetChar}", style = MaterialTheme.typography.titleMedium)
                        Text("① 가이드 → ② 페이드 → ③ 빈 칸", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        listOf(CellStage.GUIDE, CellStage.FADE, CellStage.BLANK).forEach { stage ->
                            Text(
                                text = stage.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (stage == CellStage.BLANK) InkNavy else GuideMuted,
                            )
                        }
                    }
                }
                is SessionCard.WordCard -> Text("단어 연습: ${card.word}", style = MaterialTheme.typography.titleMedium)
                is SessionCard.SentenceCard -> Text("문장 필사: ${card.text}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                null -> Unit
            }

            if (uiState.isLoadingGuide || uiState.isGrading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = InkNavy,
                    trackColor = BorderPaper,
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
            }

            // 중앙 캔버스
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, BorderPaper, RoundedCornerShape(16.dp)),
            ) {
                val brushSizePx = with(density) { uiState.preferences.brushSizeDp.dp.toPx() }
                PracticeDrawingSurface(
                    slots = uiState.slots,
                    glyphGuides = uiState.glyphGuides,
                    fallbackTypefaces = uiState.fallbackTypefaces,
                    strokes = uiState.strokes,
                    currentBrush = currentBrush,
                    brushSizePx = brushSizePx,
                    guideMode = uiState.preferences.guideMode,
                    guideOpacity = uiState.preferences.guideOpacity,
                    gridType = uiState.preferences.gridType,
                    isSentenceMode = uiState.currentCard is SessionCard.SentenceCard,
                    fadedSlotIndices = uiState.fadedSlotIndices,
                    isManualEraserMode = uiState.isManualEraserMode,
                    allowFingerForTesting = uiState.preferences.allowFingerTesting,
                    onCanvasSizeChanged = viewModel::onCanvasSizeChanged,
                    onGetNextBrush = viewModel::getCurrentBrush,
                    onStrokesFinished = viewModel::onStrokesFinished,
                    onCellStrokeStarted = viewModel::onCellStrokeStarted,
                    onEraseStart = viewModel::startErase,
                    onEraseAt = viewModel::eraseAt,
                    onEraseEnd = viewModel::endErase,
                    weakOverlays = uiState.weakOverlays,
                    warmupPattern = uiState.currentWarmupPattern,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val isLastCard = uiState.cardIndex >= uiState.cards.lastIndex && uiState.cards.isNotEmpty()
            val isWarmup = uiState.currentCard is SessionCard.WarmupCard

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = viewModel::clearCanvas,
                    border = BorderStroke(1.dp, BorderPaper),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("다시 쓰기", color = InkPrimary)
                }

                Button(
                    onClick = { if (isWarmup) viewModel.completeWarmupStep() else viewModel.gradeCurrentCard() },
                    enabled = !uiState.isGrading,
                    colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            isWarmup && uiState.warmupCompleted -> "워밍업 완료됨"
                            isWarmup -> "워밍업 완료"
                            uiState.isGrading -> "채점 중..."
                            else -> "채점하기"
                        },
                    )
                }

                OutlinedButton(
                    onClick = viewModel::nextCardOrFinish,
                    border = BorderStroke(1.dp, BorderPaper),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (isLastCard) "리포트 보기" else "다음", color = InkNavy)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = InkNavy, modifier = Modifier.size(18.dp))
                }
            }

            uiState.noticeMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = if (uiState.warmupCompleted) ScoreGood.copy(alpha = 0.14f) else ScoreWarn.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (uiState.warmupCompleted) ScoreGood else ScoreWarn,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            AnimatedVisibility(visible = summary != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(150))) {
                summary?.let { current ->
                    Spacer(modifier = Modifier.height(8.dp))
                    SessionGradingCard(summary = current)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (summary != null) 120.dp else 160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "손목을 편안히 올려둘 수 있는 여백입니다",
                    fontSize = 12.sp,
                    color = GuideMuted.copy(alpha = 0.55f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionGradingCard(summary: GradingSummary) {
    val result = summary.primaryResult
    val animatedScore by animateIntAsState(
        targetValue = result.scoreTotal.roundToInt(),
        animationSpec = tween(durationMillis = if (result.scoreTotal >= 80f) 340 else 260),
        label = "sessionScoreCountUp",
    )
    val accentColor = when {
        result.scoreTotal >= 80f -> ScoreGood
        result.shouldSuggestRetry -> ScoreWarn
        else -> InkNavy
    }

    Surface(
        color = SurfaceWarm,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${animatedScore}점", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    if (result.shouldSuggestRetry) {
                        Text("한 번 더 써볼까요?", style = MaterialTheme.typography.labelSmall, color = ScoreWarn, fontWeight = FontWeight.SemiBold)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.guideScore?.let { Text("① ${it.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = GuideMuted) }
                    summary.fadeScore?.let { Text("② ${it.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = GuideMuted) }
                    summary.sentenceMetrics?.let {
                        Text("줄맞춤 ${it.lineAlignmentScore.roundToInt()} · 균일 ${it.sizeConsistencyScore.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = InkNavy)
                    }
                }
            }
            Text(result.tipMessage, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val metrics = listOf(
                    ScoringMetric.ALIGNMENT to result.scoreAlignment,
                    ScoringMetric.SIZE to result.scoreSize,
                    ScoringMetric.SHAPE to result.scoreSimilarity,
                    ScoringMetric.ZONE_BALANCE to result.scoreZoneBalance,
                    ScoringMetric.TILT to result.scoreTilt,
                )
                metrics.forEach { (m, v) ->
                    val color = if (result.weakMetric == m) ScoreWarn else InkNavy
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${m.displayName.take(3)} ${v.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
                        LinearProgressIndicator(
                            progress = { (v / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = color,
                            trackColor = BorderPaper,
                        )
                    }
                }
            }
        }
    }
}
