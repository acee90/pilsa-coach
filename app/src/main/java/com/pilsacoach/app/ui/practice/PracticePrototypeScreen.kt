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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
fun PracticePrototypeScreen(
    onOpenAnalytics: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: PracticePrototypeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(density.density) {
        viewModel.onDensityChanged(density.density)
    }

    // 무음 리액션: 채점 직후 미세 햅틱 피드백만 실행
    val summary = uiState.gradingSummary
    LaunchedEffect(summary?.eventId) {
        if (summary != null) {
            val score = summary.primaryResult.scoreTotal
            if (score >= 80f) {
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
                    Text(
                        text = "필사코치",
                        style = MaterialTheme.typography.titleLarge,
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        OutlinedButton(
                            onClick = { fontMenuExpanded = true },
                            border = BorderStroke(1.dp, BorderPaper),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = uiState.selectedFont?.displayName?.substringBefore(" (") ?: "폰트 선택",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = InkPrimary,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "폰트 전환",
                                tint = InkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = fontMenuExpanded,
                            onDismissRequest = { fontMenuExpanded = false },
                            containerColor = SurfaceElevated,
                        ) {
                            uiState.fonts.forEach { font ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = font.displayName,
                                                fontWeight = if (font.isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (font.isSelected) InkNavy else InkPrimary,
                                            )
                                            Text(
                                                text = font.licenseNote,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    },
                                    onClick = {
                                        viewModel.selectFont(font.id)
                                        fontMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    if (uiState.hasFallbackGlyph) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            color = ScoreWarn.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "기본체 대체",
                                style = MaterialTheme.typography.labelSmall,
                                color = ScoreWarn,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }
                    IconButton(onClick = onOpenAnalytics) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "약점 분석",
                            tint = InkNavy,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "설정",
                            tint = InkNavy,
                        )
                    }
                }
            }

            // 모드 탭 + 약점 집중 칩 + 샘플 전환 바
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PracticeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.mode == mode,
                            onClick = { viewModel.selectMode(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = InkNavy,
                                selectedLabelColor = SurfaceElevated,
                                containerColor = SurfaceWarm,
                                labelColor = InkPrimary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.mode == mode,
                                borderColor = BorderPaper,
                            ),
                        )
                    }
                    uiState.focusStructure?.let { focus ->
                        Surface(
                            color = ScoreWarn.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "집중: ${focus.shortLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ScoreWarn,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton(
                                    onClick = viewModel::clearFocusStructure,
                                    modifier = Modifier.size(22.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "집중 모드 해제",
                                        tint = ScoreWarn,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = viewModel::prevSample) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "이전 샘플",
                            tint = InkNavy,
                        )
                    }
                    Text(
                        text = "${uiState.sampleIndex + 1} / ${uiState.activeSamples.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GuideMuted,
                    )
                    IconButton(onClick = viewModel::nextSample) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "다음 샘플",
                            tint = InkNavy,
                        )
                    }
                }
            }

            // 보조 컨트롤 바 (Undo/Redo, 지우개, 비우기, 펜 두께/획 보정, 가이드 팝오버)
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
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "실행 취소",
                                    tint = if (uiState.canUndo) InkPrimary else GuideMuted.copy(alpha = 0.45f),
                                )
                            }
                            IconButton(onClick = viewModel::redo, enabled = uiState.canRedo) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "다시 실행",
                                    tint = if (uiState.canRedo) InkPrimary else GuideMuted.copy(alpha = 0.45f),
                                )
                            }
                            FilterChip(
                                selected = uiState.isManualEraserMode,
                                onClick = viewModel::toggleEraserMode,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("지우개") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = InkNavy,
                                    selectedLabelColor = SurfaceElevated,
                                    selectedLeadingIconColor = SurfaceElevated,
                                ),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(onClick = viewModel::clearCanvas) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "전체 비우기",
                                    tint = InkPrimary,
                                )
                            }
                        }

                        Box {
                            TextButton(onClick = { guideMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = InkNavy,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("가이드 옵션", color = InkNavy)
                            }
                            DropdownMenu(
                                expanded = guideMenuExpanded,
                                onDismissRequest = { guideMenuExpanded = false },
                                containerColor = SurfaceElevated,
                                modifier = Modifier.width(260.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("가이드 보기", style = MaterialTheme.typography.labelMedium)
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
                                    HorizontalDivider(color = BorderPaper)
                                    Text(
                                        text = "투명도 ${(uiState.preferences.guideOpacity * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Slider(
                                        value = uiState.preferences.guideOpacity,
                                        onValueChange = viewModel::setGuideOpacity,
                                        valueRange = UserPreferences.MIN_GUIDE_OPACITY..UserPreferences.MAX_GUIDE_OPACITY,
                                        colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                                    )
                                    HorizontalDivider(color = BorderPaper)
                                    Text("격자 형식", style = MaterialTheme.typography.labelMedium)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "펜 굵기 (가이드 1:1) · ${String.format("%.1f", uiState.preferences.brushSizeDp * density.density / pxPerMm(LocalContext.current.resources.displayMetrics))}mm",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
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
                                color = InkPrimary,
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

            // 현재 샘플 미리보기 라벨
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "연습 대상: ${uiState.currentSample}",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
                Text(
                    text = when (uiState.mode) {
                        PracticeMode.SINGLE_CHAR_3CELL -> "① 중심선 → ② 페이드 → ③ 빈 칸(약점 통계 반영)"
                        PracticeMode.WORD -> "고정 칸 매핑 (${uiState.currentSample.length}칸)"
                        PracticeMode.SENTENCE -> "줄노트 시각감 (내부 고정 9칸)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            if (uiState.isLoadingGuide || uiState.isGrading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    color = InkNavy,
                    trackColor = BorderPaper,
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (uiState.mode == PracticeMode.SINGLE_CHAR_3CELL) {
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

            // 중앙 필기 캔버스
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
                    isSentenceMode = uiState.mode == PracticeMode.SENTENCE,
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
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 액션 바: 이전 / 채점하기(또는 다시 쓰기) / 다음 (하드 블로킹 없음)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = viewModel::clearCanvas,
                    border = BorderStroke(1.dp, BorderPaper),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("다시 쓰기", color = InkPrimary)
                }

                Button(
                    onClick = viewModel::gradeCurrentCard,
                    enabled = !uiState.isGrading,
                    colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (uiState.isGrading) "채점 중..." else "채점하기")
                }

                OutlinedButton(
                    onClick = viewModel::nextSample,
                    border = BorderStroke(1.dp, BorderPaper),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("다음", color = InkNavy)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = InkNavy,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // 안내 메시지 또는 채점 결과 카드 (무음 시각 애니메이션)
            uiState.noticeMessage?.let { notice ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = ScoreWarn.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ScoreWarn,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = summary != null,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(150)),
            ) {
                summary?.let { current ->
                    Spacer(modifier = Modifier.height(10.dp))
                    GradingFeedbackCard(summary = current)
                }
            }

            if (summary == null && uiState.noticeMessage == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "총 ${uiState.strokes.size}획 · S펜 사이드 버튼 홀드 = 획 단위 지우개",
                        style = MaterialTheme.typography.labelSmall,
                        color = GuideMuted,
                    )
                    Text(
                        text = if (uiState.preferences.allowFingerTesting) "S펜 + 손가락 테스트 ON" else "S펜 전용",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.preferences.allowFingerTesting) ScoreWarn else InkNavy,
                    )
                }
            }

            // 하단 팜 레스트 여백 (클릭 가능한 버튼 없음)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (summary != null) 120.dp else 170.dp),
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
private fun GradingFeedbackCard(summary: GradingSummary) {
    val result = summary.primaryResult
    val animatedScore by animateIntAsState(
        targetValue = result.scoreTotal.roundToInt(),
        animationSpec = tween(durationMillis = if (result.scoreTotal >= 80f) 350 else 280),
        label = "scoreCountUp",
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    Text(
                        text = "${animatedScore}점",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                    )
                    if (result.shouldSuggestRetry) {
                        Surface(
                            color = ScoreWarn.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "한 번 더 써볼까요?",
                                style = MaterialTheme.typography.labelSmall,
                                color = ScoreWarn,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.guideScore?.let {
                        MiniScoreChip("① 가이드", it)
                    }
                    summary.fadeScore?.let {
                        MiniScoreChip("② 페이드", it)
                    }
                    summary.sentenceMetrics?.let { sm ->
                        MiniScoreChip("줄맞춤", sm.lineAlignmentScore)
                        MiniScoreChip("크기 균일", sm.sizeConsistencyScore)
                    }
                }
            }

            Text(
                text = result.tipMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
            )

            // 5대 기하 지표 요약 바
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricMiniBar(ScoringMetric.ALIGNMENT, result.scoreAlignment, result.weakMetric, Modifier.weight(1f))
                MetricMiniBar(ScoringMetric.SIZE, result.scoreSize, result.weakMetric, Modifier.weight(1f))
                MetricMiniBar(ScoringMetric.SHAPE, result.scoreSimilarity, result.weakMetric, Modifier.weight(1f))
                MetricMiniBar(ScoringMetric.ZONE_BALANCE, result.scoreZoneBalance, result.weakMetric, Modifier.weight(1f))
                MetricMiniBar(ScoringMetric.TILT, result.scoreTilt, result.weakMetric, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniScoreChip(label: String, score: Float) {
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, BorderPaper),
    ) {
        Text(
            text = "$label ${score.roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = GuideMuted,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MetricMiniBar(
    metric: ScoringMetric,
    score: Float,
    weakMetric: ScoringMetric?,
    modifier: Modifier = Modifier,
) {
    val isWeak = weakMetric == metric
    val barColor = if (isWeak) ScoreWarn else InkNavy
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "${metric.displayName.take(4)} ${score.roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isWeak) ScoreWarn else GuideMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = BorderPaper,
        )
    }
}
