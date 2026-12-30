package com.pilsacoach.app.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.ui.components.HeatmapLegendRow
import com.pilsacoach.app.ui.components.MonthlyCalendarHeatmapGrid
import com.pilsacoach.app.ui.components.SelectedDaySummaryCard
import com.pilsacoach.app.ui.components.WeeklyGrassHeatmapGrid
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    onNavigateBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenDayRecord: (Long) -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fontNamesById = uiState.fonts.associate { it.id to it.displayName.substringBefore(" (") }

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
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "뒤로가기",
                        tint = PrintGreen,
                    )
                }
                Text(
                    text = "돌아보기 · 약점 분석",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrintGreen,
                )
            }

            // 일일 연습 잔디 (전체 기간 / 월별 달력)
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "일일 연습 잔디",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = "매일의 필사 밀도와 목표 달성 흐름을 확인하세요.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeatmapViewMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.heatmapViewMode == mode,
                                    onClick = { viewModel.selectHeatmapViewMode(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = InkPrimary,
                                        selectedLabelColor = SurfaceElevated,
                                    ),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeatmapStatTile("현재 연속", "${uiState.currentStreak}일", Modifier.weight(1f))
                        HeatmapStatTile("최장 연속", "${uiState.longestStreak}일", Modifier.weight(1f))
                        HeatmapStatTile("목표 달성", "${uiState.totalGoalMetDays}일", Modifier.weight(1f))
                        HeatmapStatTile("누적 필사", "${uiState.totalCompletedChars}자", Modifier.weight(1f))
                    }

                    when (uiState.heatmapViewMode) {
                        HeatmapViewMode.FULL_PERIOD -> {
                            WeeklyGrassHeatmapGrid(
                                grid = uiState.fullPeriodHeatmap,
                                selectedEpochDay = uiState.selectedEpochDay,
                                onDayClick = viewModel::selectHeatmapDay,
                                cellSize = 16.dp,
                                cellGap = 4.dp,
                                scrollable = true,
                                autoScrollToEnd = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        HeatmapViewMode.MONTHLY -> {
                            MonthlyCalendarHeatmapGrid(
                                month = uiState.monthlyHeatmap,
                                selectedEpochDay = uiState.selectedEpochDay,
                                canGoNextMonth = uiState.canGoNextMonth,
                                isCurrentMonth = uiState.isCurrentMonth,
                                onPreviousMonth = viewModel::previousMonth,
                                onNextMonth = viewModel::nextMonth,
                                onJumpToCurrentMonth = viewModel::jumpToCurrentMonth,
                                onDayClick = viewModel::selectHeatmapDay,
                            )
                        }
                    }

                    HeatmapLegendRow()

                    uiState.selectedDaySummary?.let { summary ->
                        SelectedDaySummaryCard(
                            summary = summary,
                            onOpenDayDetail = onOpenDayRecord,
                            actionLabel = "일자 기록 보기",
                        )
                    }
                }
            }

            // 폰트별 필터 칩
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.selectedFontId == null,
                    onClick = { viewModel.selectFontFilter(null) },
                    label = { Text("전체 폰트 (EMA)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = InkPrimary,
                        selectedLabelColor = SurfaceElevated,
                    ),
                )
                uiState.fonts.forEach { font ->
                    FilterChip(
                        selected = uiState.selectedFontId == font.id,
                        onClick = { viewModel.selectFontFilter(font.id) },
                        label = { Text(font.displayName.substringBefore(" (")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = InkPrimary,
                            selectedLabelColor = SurfaceElevated,
                        ),
                    )
                }
            }

            // 한글 6대 조합 구조 히트맵 / 점수 카드
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("한글 6대 조합 구조 분석", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "가이드 없이 혼자 쓴 글자 · 단어 · 문장 점수가 누적됩니다. 약한 조합을 바로 집중 연습해보세요.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    uiState.structureItems.forEach { item ->
                        StructureScoreCard(
                            item = item,
                            enabled = !uiState.isStartingSession,
                            onPracticeClick = {
                                viewModel.startWeakFocusSession(item.structure, onOpenSession)
                            },
                        )
                    }
                }
            }

            // 초성 · 중성 · 받침 취약 순위
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("자모별 취약 순위 (EMA)", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            JamoCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = uiState.selectedJamoCategory == cat,
                                    onClick = { viewModel.selectJamoCategory(cat) },
                                    label = { Text(cat.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = InkPrimary,
                                        selectedLabelColor = SurfaceElevated,
                                    ),
                                )
                            }
                        }
                    }

                    val list = uiState.jamoRankings[uiState.selectedJamoCategory].orEmpty()
                    if (list.isEmpty()) {
                        Text(
                            text = "아직 누적된 ${uiState.selectedJamoCategory.label} 기록이 없어요. 연습 후 채점하면 자동으로 집계됩니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                    } else {
                        list.take(10).forEachIndexed { index, rank ->
                            val color = when {
                                rank.emaScore >= 80f -> ScoreGood
                                rank.emaScore < 65f -> ScoreWarn
                                else -> PrintGreen
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextMuted,
                                    modifier = Modifier.width(20.dp),
                                )
                                Text(
                                    text = rank.jamo,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkPrimary,
                                    modifier = Modifier.width(28.dp),
                                )
                                LinearProgressIndicator(
                                    progress = { (rank.emaScore / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = color,
                                    trackColor = PrintLine,
                                )
                                Text(
                                    text = "${rank.emaScore.roundToInt()}점 (${rank.attemptCount}회)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = color,
                                    modifier = Modifier.width(84.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 최근 채점 기록
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("최근 채점 기록", style = MaterialTheme.typography.titleMedium)
                    if (uiState.recentAttempts.isEmpty()) {
                        Text(
                            text = "채점 기록이 쌓이면 이곳에 최근 기록이 표시됩니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                    } else {
                        val formatter = SimpleDateFormat("MM/dd HH:mm", Locale.KOREA)
                        uiState.recentAttempts.take(15).forEachIndexed { idx, row ->
                            if (idx > 0) HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                            val stageLabel = when (row.cellStage) {
                                "GUIDE" -> "① 가이드"
                                "FADE" -> "② 페이드"
                                "BLANK" -> "혼자 쓰기"
                                "WORD_CELL" -> "단어"
                                "SENTENCE_CELL" -> "문장"
                                "DIAGNOSTIC" -> "진단"
                                else -> row.cellStage
                            }
                            val scoreColor = when {
                                row.scoreTotal >= 80f -> ScoreGood
                                row.scoreTotal < 65f -> ScoreWarn
                                else -> PrintGreen
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = row.targetChar,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InkPrimary,
                                    )
                                    Column {
                                        Text(
                                            text = "$stageLabel · ${fontNamesById[row.fontId] ?: row.fontId}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = InkPrimary,
                                        )
                                        Text(
                                            text = formatter.format(Date(row.createdAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                        )
                                    }
                                }
                                Text(
                                    text = "${row.scoreTotal.roundToInt()}점",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scoreColor,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StructureScoreCard(
    item: StructureScoreItem,
    enabled: Boolean = true,
    onPracticeClick: () -> Unit,
) {
    val score = item.score
    val barColor = when {
        score == null -> TextMuted.copy(alpha = 0.3f)
        score >= 80f -> ScoreGood
        item.isWeakTop2 || score < 65f -> ScoreWarn
        else -> PrintGreen
    }

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, if (item.isWeakTop2) ScoreWarn.copy(alpha = 0.6f) else PrintLine),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = item.structure.representativeChar.toString(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrintGreen,
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = item.structure.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            if (item.isWeakTop2) {
                                Surface(
                                    color = ScoreWarn.copy(alpha = 0.16f),
                                    shape = PilsaShape,
                                ) {
                                    Text(
                                        text = "약점 Top 2",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ScoreWarn,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.structure.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPracticeClick,
                    enabled = enabled,
                    shape = PilsaShape,
                    border = BorderStroke(1.dp, PrintLine),
                ) {
                    Text("바로 연습", color = PrintGreen)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LinearProgressIndicator(
                    progress = { ((score ?: 0f) / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = barColor,
                    trackColor = PrintLine,
                )
                Text(
                    text = if (score != null) "${score.roundToInt()}점 (${item.attemptCount}회)" else "미측정",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (score != null) barColor else TextMuted,
                    modifier = Modifier.width(84.dp),
                )
            }
        }
    }
}

@Composable
private fun HeatmapStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, PrintLine),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PrintGreen,
            )
        }
    }
}
