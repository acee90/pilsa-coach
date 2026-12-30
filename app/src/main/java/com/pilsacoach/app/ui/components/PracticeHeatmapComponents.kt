package com.pilsacoach.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pilsacoach.app.core.curriculum.HeatmapDayCell
import com.pilsacoach.app.core.curriculum.HeatmapGridModel
import com.pilsacoach.app.core.curriculum.HeatmapLevel
import com.pilsacoach.app.core.curriculum.HeatmapMonthModel
import com.pilsacoach.app.core.curriculum.PracticeHeatmapBuilder
import com.pilsacoach.app.core.database.DailyPracticeSummary
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.HeatmapGoalBorder
import com.pilsacoach.app.ui.theme.HeatmapLevel0
import com.pilsacoach.app.ui.theme.HeatmapLevel1
import com.pilsacoach.app.ui.theme.HeatmapLevel2
import com.pilsacoach.app.ui.theme.HeatmapLevel3
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.PrintLineFaint
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted
import kotlin.math.roundToInt

private val HeatmapCellShape = RoundedCornerShape(3.dp)
private val HeatmapWeekdayLabels = listOf("", "월", "", "수", "", "금", "")
private val CalendarHeaderLabels = listOf("일", "월", "화", "수", "목", "금", "토")

fun heatmapFillColor(level: HeatmapLevel): Color = when (level) {
    HeatmapLevel.NONE -> HeatmapLevel0
    HeatmapLevel.LIGHT -> HeatmapLevel1
    HeatmapLevel.MEDIUM -> HeatmapLevel2
    HeatmapLevel.HIGH -> HeatmapLevel3
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeatmapLegendRow(
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "적음",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
            HeatmapLevel.entries.forEach { level ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(HeatmapCellShape)
                        .background(heatmapFillColor(level))
                        .border(
                            width = if (level == HeatmapLevel.NONE) 0.75.dp else 0.5.dp,
                            color = if (level == HeatmapLevel.NONE) PrintLineFaint else PrintLine.copy(alpha = 0.5f),
                            shape = HeatmapCellShape,
                        ),
                )
            }
            Text(
                text = "많음",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(HeatmapCellShape)
                    .background(HeatmapLevel2)
                    .border(1.75.dp, HeatmapGoalBorder, HeatmapCellShape),
            )
            Text(
                text = "목표 달성",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
fun WeeklyGrassHeatmapGrid(
    grid: HeatmapGridModel,
    selectedEpochDay: Long?,
    onDayClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    cellSize: Dp = 18.dp,
    cellGap: Dp = 4.dp,
    scrollable: Boolean = false,
    autoScrollToEnd: Boolean = false,
) {
    val monthHeaderHeight = 18.dp
    val monthHeaderGap = 4.dp
    val scrollState = rememberScrollState()

    if (scrollable && autoScrollToEnd) {
        LaunchedEffect(grid.weeks.size) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    val colStep = cellSize + cellGap
    val weekCount = grid.weeks.size.coerceAtLeast(1)
    val contentWidth = cellSize * weekCount + cellGap * (weekCount - 1) + 20.dp

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
    ) {
        // 고정 요일 라벨 열 (월, 수, 금)
        Column(
            modifier = Modifier
                .padding(top = monthHeaderHeight + monthHeaderGap + 2.dp, end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(cellGap),
            horizontalAlignment = Alignment.End,
        ) {
            HeatmapWeekdayLabels.forEach { label ->
                Box(
                    modifier = Modifier.height(cellSize),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    if (label.isNotEmpty()) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            color = TextMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        val gridContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .width(contentWidth)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            ) {
                // 월 라벨이 좁은 열 폭에 잘리지 않도록 전체 폭 기준 절대 오프셋으로 배치
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(monthHeaderHeight),
                ) {
                    grid.weeks.forEachIndexed { index, week ->
                        val label = week.monthLabel ?: return@forEachIndexed
                        val xOffset = colStep * index
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier
                                .offset(x = xOffset)
                                .wrapContentWidth(align = Alignment.Start, unbounded = true),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(monthHeaderGap))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(cellGap),
                ) {
                    grid.weeks.forEach { week ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(cellGap),
                        ) {
                            week.days.forEach { cell ->
                                GrassDayCell(
                                    cell = cell,
                                    isSelected = selectedEpochDay == cell.epochDay,
                                    cellSize = cellSize,
                                    onClick = { onDayClick(cell.epochDay) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (scrollable) {
            Box(modifier = Modifier.horizontalScroll(scrollState)) {
                gridContent()
            }
        } else {
            gridContent()
        }
    }
}

@Composable
private fun GrassDayCell(
    cell: HeatmapDayCell,
    isSelected: Boolean,
    cellSize: Dp,
    onClick: () -> Unit,
) {
    if (cell.isFuture) {
        Box(
            modifier = Modifier
                .size(cellSize)
                .clip(HeatmapCellShape)
                .background(CanvasPaper)
                .border(0.75.dp, PrintLineFaint.copy(alpha = 0.45f), HeatmapCellShape),
        )
        return
    }

    val fillColor = heatmapFillColor(cell.level)
    val borderWidth = when {
        cell.goalMet -> 1.75.dp
        cell.isToday && !isSelected -> 1.5.dp
        cell.level == HeatmapLevel.NONE -> 0.75.dp
        else -> 0.5.dp
    }
    val borderColor = when {
        cell.goalMet -> HeatmapGoalBorder
        cell.isToday && !isSelected -> PrintGreen
        cell.level == HeatmapLevel.NONE -> PrintLineFaint
        else -> PrintLine.copy(alpha = 0.4f)
    }
    val description = buildCellContentDescription(cell)

    Box(
        modifier = Modifier
            .size(cellSize)
            .semantics { contentDescription = description }
            .drawWithContent {
                drawContent()
                if (isSelected) {
                    val outset = 1.5.dp.toPx()
                    val strokeWidth = 2.dp.toPx()
                    drawRoundRect(
                        color = InkPrimary,
                        topLeft = Offset(-outset, -outset),
                        size = Size(size.width + outset * 2f, size.height + outset * 2f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = strokeWidth),
                    )
                }
            }
            .clip(HeatmapCellShape)
            .background(fillColor)
            .border(borderWidth, borderColor, HeatmapCellShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (cell.isToday) {
            Box(
                modifier = Modifier
                    .size(3.5.dp)
                    .background(
                        color = if (cell.level == HeatmapLevel.HIGH) CanvasPaper else PrintGreen,
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@Composable
fun MonthlyCalendarHeatmapGrid(
    month: HeatmapMonthModel,
    selectedEpochDay: Long?,
    canGoNextMonth: Boolean,
    isCurrentMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onDayClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 월 탐색 헤더
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "이전 달",
                        tint = PrintGreen,
                    )
                }
                Text(
                    text = PracticeHeatmapBuilder.formatKoreanMonth(month.yearMonth),
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNextMonth,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "다음 달",
                        tint = if (canGoNextMonth) PrintGreen else TextMuted.copy(alpha = 0.35f),
                    )
                }
            }

            if (!isCurrentMonth) {
                OutlinedButton(
                    onClick = onJumpToCurrentMonth,
                    shape = PilsaShape,
                    border = BorderStroke(1.dp, PrintLine),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Text(
                        text = "이번 달",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrintGreen,
                    )
                }
            }
        }

        Text(
            text = "목표 달성 ${month.goalMetDays}일 · 연습 ${month.activeDays}일 · 총 ${month.totalChars}자",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )

        // 요일 헤더
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CalendarHeaderLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 주별 행
        Column(
            modifier = Modifier.padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            month.weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    week.forEach { cell ->
                        MonthlyCalendarDayCell(
                            cell = cell,
                            isSelected = selectedEpochDay == cell.epochDay,
                            onClick = { onDayClick(cell.epochDay) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCalendarDayCell(
    cell: HeatmapDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!cell.isInDisplayMonth) {
        Box(
            modifier = modifier
                .height(52.dp)
                .clip(PilsaShape)
                .background(CanvasPaper.copy(alpha = 0.35f)),
        )
        return
    }

    val isHighLevel = !cell.isFuture && cell.level == HeatmapLevel.HIGH
    val fillColor = if (cell.isFuture) CanvasPaper else heatmapFillColor(cell.level)
    val borderWidth = when {
        cell.isFuture -> 0.75.dp
        cell.goalMet -> 1.75.dp
        cell.isToday && !isSelected -> 1.5.dp
        cell.level == HeatmapLevel.NONE -> 0.75.dp
        else -> 0.5.dp
    }
    val borderColor = when {
        cell.isFuture -> PrintLineFaint.copy(alpha = 0.45f)
        cell.goalMet -> HeatmapGoalBorder
        cell.isToday && !isSelected -> PrintGreen
        cell.level == HeatmapLevel.NONE -> PrintLineFaint
        else -> PrintLine.copy(alpha = 0.4f)
    }
    val dayTextColor = when {
        cell.isFuture -> TextMuted.copy(alpha = 0.5f)
        isHighLevel -> CanvasPaper
        else -> InkPrimary
    }
    val countTextColor = if (isHighLevel) CanvasPaper.copy(alpha = 0.92f) else PrintGreen
    val description = buildCellContentDescription(cell)

    Box(
        modifier = modifier
            .height(52.dp)
            .then(
                if (!cell.isFuture) {
                    Modifier.semantics { contentDescription = description }
                } else {
                    Modifier
                },
            )
            .drawWithContent {
                drawContent()
                if (isSelected && !cell.isFuture) {
                    val outset = 1.5.dp.toPx()
                    val strokeWidth = 2.dp.toPx()
                    drawRoundRect(
                        color = InkPrimary,
                        topLeft = Offset(-outset, -outset),
                        size = Size(size.width + outset * 2f, size.height + outset * 2f),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = strokeWidth),
                    )
                }
            }
            .clip(PilsaShape)
            .background(fillColor)
            .border(borderWidth, borderColor, PilsaShape)
            .then(
                if (!cell.isFuture) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 4.dp, vertical = 5.dp),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "${cell.date.dayOfMonth}",
                fontSize = 13.sp,
                fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Medium,
                color = dayTextColor,
            )
            if (!cell.isFuture && cell.completedChars > 0) {
                Text(
                    text = "${cell.completedChars}자",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = countTextColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SelectedDaySummaryCard(
    summary: DailyPracticeSummary,
    modifier: Modifier = Modifier,
    onOpenDayDetail: ((Long) -> Unit)? = null,
    actionLabel: String = "일자 기록 보기",
) {
    val (statusLabel, statusBg, statusFg) = when {
        summary.goalMet -> Triple("일일 목표 달성", ScoreGood.copy(alpha = 0.14f), ScoreGood)
        summary.hasDetail -> Triple("연습 완료", SurfaceTint, PrintGreen)
        else -> Triple("기록 없음", SurfaceTint, TextMuted)
    }

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, if (summary.goalMet) HeatmapGoalBorder.copy(alpha = 0.45f) else PrintLine),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = PracticeHeatmapBuilder.formatKoreanDate(summary.date),
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                )
                Surface(
                    color = statusBg,
                    shape = PilsaShape,
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryMetricItem(
                    label = "완료 글자",
                    value = if (summary.hasDetail) "${summary.completedChars}자" else "0자",
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricItem(
                    label = "평균 점수",
                    value = summary.averageScore?.let { "${it.roundToInt()}점" } ?: "-",
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricItem(
                    label = "소요 시간",
                    value = PracticeHeatmapBuilder.formatElapsedDuration(
                        actualElapsedMillis = summary.actualElapsedMillis,
                        fallbackMinutes = summary.completedMinutes,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            if (summary.hasDetail && onOpenDayDetail != null) {
                OutlinedButton(
                    onClick = { onOpenDayDetail(summary.epochDay) },
                    shape = PilsaShape,
                    border = BorderStroke(1.dp, PrintLine),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrintGreen),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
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
            color = InkPrimary,
            maxLines = 1,
        )
    }
}

private fun buildCellContentDescription(cell: HeatmapDayCell): String {
    val dateText = PracticeHeatmapBuilder.formatKoreanDate(cell.date)
    val goalText = if (cell.goalMet) ", 일일 목표 달성" else ""
    val charsText = if (cell.completedChars > 0) "완료 ${cell.completedChars}자" else "연습 기록 없음"
    return "$dateText, $charsText$goalText"
}
