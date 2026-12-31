package com.pilsacoach.app.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.curriculum.DailyAttemptRecord
import com.pilsacoach.app.core.curriculum.DailyGroupPreview
import com.pilsacoach.app.core.curriculum.DayAttemptFilter
import com.pilsacoach.app.core.curriculum.DayAttemptSort
import com.pilsacoach.app.core.curriculum.PracticeHeatmapBuilder
import com.pilsacoach.app.core.database.dao.DayAttemptWithFontRow
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.ui.components.VectorStrokeThumbnail
import com.pilsacoach.app.ui.components.rememberSharedStrokeRenderer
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyRecordScreen(
    onNavigateBack: () -> Unit,
    onOpenReport: (Long) -> Unit,
    onStartRewrite: (List<Long>) -> Unit,
    viewModel: DailyRecordViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fontNamesById = remember(uiState.fonts) {
        uiState.fonts.associate { it.id to it.displayName.substringBefore(" (") }
    }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.KOREA) }
    val strokeRenderer = rememberSharedStrokeRenderer()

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
            uiState.allOriginalRecords.isNotEmpty() ||
            uiState.externalRewrites.isNotEmpty()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 상단 바
            item(key = "top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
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

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (uiState.renewedCount > 0) {
                            Surface(
                                color = ScoreGood.copy(alpha = 0.14f),
                                shape = PilsaShape,
                                border = BorderStroke(1.dp, HeatmapGoalBorder.copy(alpha = 0.5f)),
                            ) {
                                Text(
                                    text = "최고 갱신 ${uiState.renewedCount}자",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ScoreGood,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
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
                }
            }

            // 일자 요약 카드
            item(key = "summary_card") {
                Surface(
                    color = SurfaceElevated,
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

                        if (uiState.lowScoreCandidateIds.isNotEmpty()) {
                            HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "원본은 그대로 보존하고, 아쉬웠던 글자만 다시 써 볼 수 있어요.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                OutlinedButton(
                                    onClick = { onStartRewrite(uiState.lowScoreCandidateIds) },
                                    shape = PilsaShape,
                                    border = BorderStroke(1.dp, PrintGreen),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = PrintGreen,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "75점 미만 ${uiState.lowScoreCandidateIds.size}자 고쳐 쓰기",
                                        color = PrintGreen,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 다중 선택 액션 배너
            if (uiState.selectedAttemptIds.isNotEmpty()) {
                item(key = "selection_banner") {
                    Surface(
                        color = PrintGreen.copy(alpha = 0.1f),
                        shape = PilsaShape,
                        border = BorderStroke(1.dp, PrintGreen),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${uiState.selectedAttemptIds.size}자 선택됨",
                                style = MaterialTheme.typography.titleSmall,
                                color = PrintGreen,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = viewModel::clearSelection) {
                                    Text("선택 해제", color = TextMuted)
                                }
                                Button(
                                    onClick = {
                                        val ids = viewModel.orderedSelectedIds()
                                        viewModel.clearSelection()
                                        onStartRewrite(ids)
                                    },
                                    shape = PilsaShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
                                ) {
                                    Text("고쳐 쓰기 시작")
                                }
                            }
                        }
                    }
                }
            }

            if (!hasAnyRecord) {
                item(key = "empty_state") {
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
                                text = "꾸준히 한 줄씩 이어가면 날짜별 기록과 벡터 다시 보기가 이곳에 차곡차곡 쌓입니다.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                            )
                        }
                    }
                }
            } else {
                // 문장·단어 필사 다시 보기
                if (uiState.wordAndSentenceGroups.isNotEmpty()) {
                    item(key = "groups_header") {
                        Text(
                            text = "문장 · 단어 다시 보기",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(
                        items = uiState.wordAndSentenceGroups,
                        key = { "group_${it.sessionId}_${it.cardIndex}" },
                    ) { group ->
                        DayGroupPreviewCard(
                            group = group,
                            fontName = fontNamesById[group.fontId] ?: group.fontId,
                            renderer = strokeRenderer,
                            onStartRewrite = onStartRewrite,
                        )
                    }
                }

                // 이 날의 연습 세션
                if (uiState.sessions.isNotEmpty()) {
                    item(key = "sessions_card") {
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
                }

                // 쓴 글자 벡터 다시 보기 헤더
                if (uiState.allOriginalRecords.isNotEmpty()) {
                    item(key = "attempts_header") {
                        Surface(
                            color = SurfaceTint,
                            shape = PilsaShape,
                            border = BorderStroke(1.dp, PrintLine),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "쓴 글자 벡터 다시 보기 (${uiState.visibleRecords.size} / ${uiState.allOriginalRecords.size}건)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary,
                                    )
                                    Text(
                                        text = "체크해 여러 글자를 함께 고쳐 쓸 수 있어요",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DayAttemptFilter.entries.forEach { filter ->
                                        FilterChip(
                                            selected = uiState.scoreFilter == filter,
                                            onClick = { viewModel.selectScoreFilter(filter) },
                                            label = { Text(filter.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = InkPrimary,
                                                selectedLabelColor = SurfaceElevated,
                                            ),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    DayAttemptSort.entries.forEach { order ->
                                        FilterChip(
                                            selected = uiState.sortOrder == order,
                                            onClick = { viewModel.selectSortOrder(order) },
                                            label = { Text(order.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PrintGreen,
                                                selectedLabelColor = SurfaceElevated,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.visibleRecords.isEmpty()) {
                        item(key = "attempts_filtered_empty") {
                            Surface(
                                color = SurfaceElevated,
                                shape = PilsaShape,
                                border = BorderStroke(1.dp, PrintLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "70점 미만인 글자가 없어요. 아주 잘 쓰셨어요!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PrintGreen,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    } else {
                        items(
                            items = uiState.visibleRecords,
                            key = { it.original.id },
                        ) { record ->
                            DayAttemptVectorCard(
                                record = record,
                                fontName = fontNamesById[record.original.fontId] ?: record.original.fontId,
                                timeFormatter = timeFormatter,
                                renderer = strokeRenderer,
                                isSelected = record.original.id in uiState.selectedAttemptIds,
                                onToggleSelect = { viewModel.toggleAttemptSelection(record.original.id) },
                                onRewrite = { onStartRewrite(listOf(record.original.id)) },
                            )
                        }
                    }
                }

                // 과거 글씨 고쳐 쓰기 기록 (이 날짜에 수행된 타 일자 원본 재도전)
                if (uiState.externalRewrites.isNotEmpty()) {
                    item(key = "external_rewrites_card") {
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
                                Text(
                                    text = "과거 글씨 고쳐 쓰기 기록 (${uiState.externalRewrites.size}건)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                )
                                uiState.externalRewrites.forEachIndexed { idx, row ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                                    }
                                    ExternalRewriteRow(
                                        row = row,
                                        fontName = fontNamesById[row.fontId] ?: row.fontId,
                                        timeFormatter = timeFormatter,
                                        renderer = strokeRenderer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayGroupPreviewCard(
    group: DailyGroupPreview,
    fontName: String,
    renderer: CanvasStrokeRenderer,
    onStartRewrite: (List<Long>) -> Unit,
) {
    val label = if (group.isSentence) "문장" else "단어"
    val lowIds = group.items.filter { it.bestScore < 75f }.map { it.original.id }
    val rewriteIds = lowIds.ifEmpty { group.items.map { it.original.id } }
    val rewriteLabel = if (lowIds.isNotEmpty()) "낮은 글자 고쳐 쓰기 (${lowIds.size})" else "전체 고쳐 쓰기"

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, if (group.isRenewed) HeatmapGoalBorder.copy(alpha = 0.55f) else PrintLine),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        Surface(color = SurfaceTint, shape = PilsaShape) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PrintGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = group.text,
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "$fontName · 당시 ${group.originalAverageScore.roundToInt()}점",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                        if (group.isRenewed) {
                            Surface(color = ScoreGood.copy(alpha = 0.14f), shape = PilsaShape) {
                                Text(
                                    text = "최고 ${group.bestAverageScore.roundToInt()}점",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ScoreGood,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { onStartRewrite(rewriteIds) },
                    shape = PilsaShape,
                    border = BorderStroke(1.dp, PrintLine),
                ) {
                    Text(rewriteLabel, color = PrintGreen, style = MaterialTheme.typography.labelSmall)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                group.items.forEach { item ->
                    val displayAttempt = item.bestRewrite?.takeIf { item.isRenewed } ?: item.original
                    val scoreColor = when {
                        item.bestScore >= 80f -> ScoreGood
                        item.bestScore < 65f -> ScoreWarn
                        else -> PrintGreen
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.clickable { onStartRewrite(listOf(item.original.id)) },
                    ) {
                        VectorStrokeThumbnail(
                            strokesBlob = displayAttempt.strokesBlob,
                            brushSizeRatio = displayAttempt.brushSizeRatio,
                            size = 52.dp,
                            renderer = renderer,
                            borderColor = if (item.isRenewed) HeatmapGoalBorder else PrintLine,
                            borderWidth = if (item.isRenewed) 1.5.dp else 1.dp,
                            fallbackChar = item.original.targetChar,
                        )
                        Text(
                            text = if (item.isRenewed) {
                                "최고 ${item.bestScore.roundToInt()}점"
                            } else {
                                "${item.original.scoreTotal.roundToInt()}점"
                            },
                            fontSize = 11.sp,
                            fontWeight = if (item.isRenewed) FontWeight.SemiBold else FontWeight.Normal,
                            color = scoreColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayAttemptVectorCard(
    record: DailyAttemptRecord,
    fontName: String,
    timeFormatter: SimpleDateFormat,
    renderer: CanvasStrokeRenderer,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onRewrite: () -> Unit,
) {
    val row = record.original
    val stageLabel = cellStageLabel(row.cellStage)
    val weakMetricLabel = row.weakMetric?.let { name ->
        ScoringMetric.entries.firstOrNull { it.name == name }?.displayName
    }
    val originalScore = row.scoreTotal.roundToInt()
    val bestScore = record.bestScore.roundToInt()
    val gain = (record.bestScore - row.scoreTotal).roundToInt()

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(
            width = if (isSelected) 1.75.dp else 1.dp,
            color = if (isSelected) PrintGreen else PrintLine,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(checkedColor = PrintGreen),
            )

            // 무손실 벡터 썸네일 (원본 보존 + 갱신 시 최고 기록 나란히 비교)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    VectorStrokeThumbnail(
                        strokesBlob = row.strokesBlob,
                        brushSizeRatio = row.brushSizeRatio,
                        size = 76.dp,
                        renderer = renderer,
                        fallbackChar = row.targetChar,
                    )
                    Text(
                        text = "당시 ${originalScore}점",
                        fontSize = 11.sp,
                        color = TextMuted,
                    )
                }

                if (record.isRenewed && record.bestRewrite != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = PrintGreen,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        VectorStrokeThumbnail(
                            strokesBlob = record.bestRewrite.strokesBlob,
                            brushSizeRatio = record.bestRewrite.brushSizeRatio,
                            size = 76.dp,
                            renderer = renderer,
                            borderColor = HeatmapGoalBorder,
                            borderWidth = 1.75.dp,
                            fallbackChar = row.targetChar,
                        )
                        Text(
                            text = "최고 ${bestScore}점",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ScoreGood,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = row.targetChar,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                    )
                    if (record.isRenewed) {
                        Surface(color = ScoreGood.copy(alpha = 0.14f), shape = PilsaShape) {
                            Text(
                                text = "최고 ${bestScore}점 (+$gain)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ScoreGood,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    } else if (record.rewriteCount > 0) {
                        Surface(color = SurfaceTint, shape = PilsaShape) {
                            Text(
                                text = "재도전 ${record.rewriteCount}회",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "$stageLabel · $fontName · ${timeFormatter.format(Date(row.createdAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
                if (weakMetricLabel != null) {
                    Text(
                        text = "개선 포인트: $weakMetricLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (record.bestScore < 70f) ScoreWarn else TextMuted,
                    )
                }
            }

            OutlinedButton(
                onClick = onRewrite,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
            ) {
                Text("고쳐 쓰기", color = PrintGreen)
            }
        }
    }
}

@Composable
private fun ExternalRewriteRow(
    row: DayAttemptWithFontRow,
    fontName: String,
    timeFormatter: SimpleDateFormat,
    renderer: CanvasStrokeRenderer,
) {
    val scoreColor = when {
        row.scoreTotal >= 80f -> ScoreGood
        row.scoreTotal < 65f -> ScoreWarn
        else -> PrintGreen
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        VectorStrokeThumbnail(
            strokesBlob = row.strokesBlob,
            brushSizeRatio = row.brushSizeRatio,
            size = 48.dp,
            renderer = renderer,
            fallbackChar = row.targetChar,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "'${row.targetChar}' 고쳐 쓰기",
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary,
            )
            Text(
                text = "$fontName · ${timeFormatter.format(Date(row.createdAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
        Text(
            text = "${row.scoreTotal.roundToInt()}점",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = scoreColor,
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
        "REWRITE" -> "고쳐 쓰기"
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

private fun cellStageLabel(cellStage: String): String = when (cellStage) {
    "GUIDE" -> "가이드"
    "FADE" -> "페이드"
    "BLANK" -> "혼자 쓰기"
    "WORD_CELL" -> "단어"
    "SENTENCE_CELL" -> "문장"
    "DIAGNOSTIC" -> "진단"
    else -> cellStage
}
