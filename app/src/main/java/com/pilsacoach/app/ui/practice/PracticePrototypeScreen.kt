package com.pilsacoach.app.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.platform.LocalDensity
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
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceWarm
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticePrototypeScreen(
    onOpenSettings: () -> Unit,
    viewModel: PracticePrototypeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
    val density = LocalDensity.current

    LaunchedEffect(density.density) {
        viewModel.onDensityChanged(density.density)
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
            // 상단 바 (~64dp)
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
                    Surface(
                        color = SurfaceWarm,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderPaper),
                    ) {
                        Text(
                            text = "Phase 1 캔버스",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (uiState.preferences.allowFingerTesting) {
                        Surface(
                            color = ScoreWarn.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "손가락 테스트 ON",
                                style = MaterialTheme.typography.labelSmall,
                                color = ScoreWarn,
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
                        Spacer(modifier = Modifier.width(6.dp))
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
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "설정",
                            tint = InkNavy,
                        )
                    }
                }
            }

            // 모드 탭 + 샘플 전환 바
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        text = "${uiState.sampleIndex + 1} / ${uiState.mode.samples.size}",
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
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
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
                                text = "펜 굵기 (가이드 1:1 동기화) · ${String.format("%.1f", uiState.preferences.brushSizeDp)}dp",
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
                                text = "획 보정 (SlidingWindow) · ${(uiState.preferences.stabilizationRatio * 100).roundToInt()}%",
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

            Spacer(modifier = Modifier.height(14.dp))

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
                        PracticeMode.SINGLE_CHAR_3CELL -> "① 중심선 → ② 페이드(터치 시 600ms) → ③ 빈 칸"
                        PracticeMode.WORD -> "고정 칸 매핑 (${uiState.currentSample.length}칸)"
                        PracticeMode.SENTENCE -> "줄노트 시각감 (내부 고정 9칸 그리드)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            if (uiState.isLoadingGuide) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    color = InkNavy,
                    trackColor = BorderPaper,
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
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
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 캔버스 바로 아래 안전 영역: 슬롯별 획 매핑 상태 표시
            Surface(
                color = SurfaceWarm,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderPaper),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "총 ${uiState.strokes.size}획 · S펜 사이드 버튼 홀드 = 획 단위 지우개",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = if (uiState.preferences.allowFingerTesting) "S펜 + 손가락" else "S펜 전용",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkNavy,
                        )
                    }
                    if (uiState.slotStrokeCounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.slots.filter { it.isWritable }.forEach { slot ->
                                val count = uiState.slotStrokeCounts[slot.index] ?: 0
                                if (count > 0) {
                                    Surface(
                                        color = SurfaceElevated,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, BorderPaper),
                                    ) {
                                        val label = if (uiState.mode == PracticeMode.SINGLE_CHAR_3CELL) {
                                            "${slot.cellStage.label}: ${count}획"
                                        } else {
                                            "${slot.targetChar}: ${count}획"
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkNavy,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 하단 팜 레스트 여백 (>= 180dp, 클릭 가능한 버튼 없음)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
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
