package com.pilsacoach.app.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.curriculum.PracticeHeatmapBuilder
import com.pilsacoach.app.core.database.dao.DayAttemptWithFontRow
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.ui.theme.CanvasPaper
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DailyRecordScreen(
    onNavigateBack: () -> Unit,
    onOpenReport: (Long) -> Unit,
    viewModel: DailyRecordViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fontNamesById = remember(uiState.fonts) {
        uiState.fonts.associate { it.id to it.displayName.substringBefore(" (") }
    }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.KOREA) }

    Scaffold(
        containerColor = CanvasPaper,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = PrintGreen)
            }
            return@Scaffold
        }

        val summary = uiState.summary
        val hasAnyRecord = (summary?.hasDetail == true) ||
            uiState.sessions.isNotEmpty() ||
            uiState.attempts.isNotEmpty()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 상단 바
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "뒤로가기",
                            tint = PrintGreen,
                        )
                    }
                    Text(
                        text = PracticeHeatmapBuilder.formatKoreanDate(uiState.date),
                        style = MaterialTheme.typography.titleLarge,
                        color = PrintGreen,
                    )
                }

                if (summary?.goalMet == true) {
                    Surface(
                        color = ScoreGood.copy(alpha = 0.14f),
                        shape = PilsaShape,
                        border = BorderStroke(1.dp, HeatmapGoalBorder.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "일일 목표 달성",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ScoreGood,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // 일자 요약 카드
            Surface(
                color = SurfaceElevated,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DayMetricColumn(
                        label = "완료 글자",
                        value = "${summary?.completedChars ?: 0}자",
                        modifier = Modifier.weight(1f),
                    )
                    DayMetricColumn(
                        label = "평균 점수",
                        value = summary?.averageScore?.let { "${it.roundToInt()}점" } ?: "-",
                        modifier = Modifier.weight(1f),
                    )
                    DayMetricColumn(
                        label = "소요 시간",
                        value = PracticeHeatmapBuilder.formatElapsedDuration(
                            actualElapsedMillis = summary?.actualElapsedMillis ?: 0L,
                            fallbackMinutes = summary?.completedMinutes ?: 0,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!hasAnyRecord) {
                Surface(
                    color = SurfaceTint,
                    shape = PilsaShape,
                    border = BorderStroke(1.dp, PrintLine),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "이 날의 연습 기록이 아직 없어요.",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = "꾸준히 한 줄씩 이어가면 날짜별 기록과 리포트가 이곳에 차곡차곡 쌓입니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                    }
                }
            } else {
                // 세션 목록 카드
                if (uiState.sessions.isNotEmpty()) {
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
                            Text(
                                text = "이 날의 연습 세션",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            uiState.sessions.forEachIndexed { idx, session ->
                                if (idx > 0) {
                                    HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                                }
                                DaySessionRow(
                                    session = session,
                                    fontName = fontNamesById[session.fontId] ?: session.fontId,
                                    timeFormatter = timeFormatter,
                                    onOpenReport = { onOpenReport(session.id) },
                                )
                            }
                        }
                    }
                }

                // 쓴 글자 기록 카드
                if (uiState.attempts.isNotEmpty()) {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "쓴 글자 기록 (${uiState.attempts.size}건)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DayAttemptSort.entries.forEach { order ->
                                        FilterChip(
                                            selected = uiState.sortOrder == order,
                                            onClick = { viewModel.selectSortOrder(order) },
                                            label = { Text(order.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = InkPrimary,
                                                selectedLabelColor = SurfaceElevated,
                                            ),
                                        )
                                    }
                                }
                            }

                            uiState.attempts.forEachIndexed { idx, row ->
                                if (idx > 0) {
                                    HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                                }
                                DayAttemptRow(
                                    row = row,
                                    fontName = fontNamesById[row.fontId] ?: row.fontId,
                                    timeFormatter = timeFormatter,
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
private fun DayMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = PrintGreen,
        )
    }
}

@Composable
private fun DaySessionRow(
    session: PracticeSessionEntity,
    fontName: String,
    timeFormatter: SimpleDateFormat,
    onOpenReport: () -> Unit,
) {
    val typeLabel = when (session.sessionType) {
        "DAILY_MIX" -> "오늘의 맞춤 필사"
        "WEAK_FOCUS" -> "약점 집중 연습"
        "FREE_PRACTICE" -> "내 문장·자유 필사"
        "DIAGNOSTIC" -> "초기 진단"
        else -> session.sessionType
    }
    val statusLabel = when (session.status) {
        "COMPLETED" -> "완료"
        "IN_PROGRESS" -> "진행 중"
        "ABANDONED" -> "중단"
        else -> session.status
    }
    val timestamp = session.completedAt ?: session.startedAt
    val durationText = PracticeHeatmapBuilder.formatElapsedDuration(
        actualElapsedMillis = session.elapsedMillis,
        fallbackMinutes = if (session.status == "COMPLETED" && session.sessionType == "DAILY_MIX") {
            session.targetMinutes
        } else {
            0
        },
    )
    val scoreText = session.averageScore?.let { "${it.roundToInt()}점" } ?: "-"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (session.status == "COMPLETED") PrintGreen else TextMuted,
                )
            }
            Text(
                text = "${timeFormatter.format(Date(timestamp))} · $fontName · $durationText · 평균 $scoreText",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }

        if (session.status == "COMPLETED") {
            OutlinedButton(
                onClick = onOpenReport,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
            ) {
                Text("리포트", color = PrintGreen)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = PrintGreen,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun DayAttemptRow(
    row: DayAttemptWithFontRow,
    fontName: String,
    timeFormatter: SimpleDateFormat,
) {
    val stageLabel = when (row.cellStage) {
        "GUIDE" -> "가이드"
        "FADE" -> "페이드"
        "BLANK" -> "혼자 쓰기"
        "WORD_CELL" -> "단어"
        "SENTENCE_CELL" -> "문장"
        "DIAGNOSTIC" -> "진단"
        else -> row.cellStage
    }
    val weakMetricLabel = row.weakMetric?.let { name ->
        ScoringMetric.entries.firstOrNull { it.name == name }?.displayName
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
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = row.targetChar,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$stageLabel · $fontName · ${timeFormatter.format(Date(row.createdAt))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary,
                )
                if (weakMetricLabel != null) {
                    Text(
                        text = "개선 포인트: $weakMetricLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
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
