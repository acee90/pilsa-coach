package com.pilsacoach.app.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.PracticeStyle
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.drawFontGlyph
import com.pilsacoach.app.core.ink.drawWeakOverlay
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.core.scoring.WeakOverlay
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.ScoreGoodText
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.ScoreWarnText
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceWarm
import kotlin.math.roundToInt

class PracticeActions(
    val onExit: () -> Unit,
    val onNext: () -> Unit,
    val onWarmupStep: () -> Unit,
    val onPrevious: () -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onToggleEraser: () -> Unit,
    val onEraseLastChar: () -> Unit,
    val onClearPage: () -> Unit,
    val onStyle: (PracticeStyle) -> Unit,
    val onCellSize: (PracticeCellSize) -> Unit,
    val onFont: (String) -> Unit,
    val onGuideMode: (GuideMode) -> Unit,
    val onGuideOpacity: (Float) -> Unit,
    val onGridType: (GridType) -> Unit,
    val onPenWidth: (Float) -> Unit,
    val onStabilization: (Float) -> Unit,
)

/**
 * 연습 화면 배치. 손바닥이 화면 아래에 닿으므로 모든 버튼은 위쪽이나 왼쪽에만 둔다.
 * 채점 중에 캔버스가 움직이지 않도록 캔버스를 둘러싼 영역의 크기는 내용과 무관하게 고정한다.
 */
@Composable
fun PracticeSessionLayout(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    canvas: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        if (state.preferences.practiceStyle == PracticeStyle.RAIL) {
            Row(Modifier.fillMaxSize()) {
                Rail(state, actions, compact)
                Column(Modifier.weight(1f)) {
                    RailHeader(state, actions, compact)
                    PageArea(state, canvas, Modifier.weight(1f))
                    PalmRest()
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                TopBar(state, actions, compact)
                if (state.preferences.practiceStyle == PracticeStyle.REVIEW_TOP &&
                    state.currentCard !is SessionCard.WarmupCard
                ) {
                    ReviewPanel(state, compact)
                }
                ToolBar(state, actions)
                HorizontalDivider(color = BorderPaper)
                PageArea(state, canvas, Modifier.weight(1f))
                PalmRest()
            }
        }
    }
}

@Composable
private fun PalmRest() = Spacer(Modifier.height(24.dp))

// region 상단·왼쪽 조작부

@Composable
private fun TopBar(state: PracticeSessionUiState, actions: PracticeActions, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .padding(horizontal = if (compact) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToolButton(Icons.Default.Close, "나가기", actions.onExit)
        HeadlineBlock(state, Modifier.weight(1f))
        if (state.currentCard is SessionCard.WarmupCard && !compact) SkipWarmupButton(actions)
        ToolButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            label = "이전",
            onClick = actions.onPrevious,
            enabled = state.cardIndex > 0,
        )
        NextButton(state, actions, Modifier.height(64.dp).widthIn(min = if (compact) 96.dp else 152.dp))
    }
}

@Composable
private fun SkipWarmupButton(actions: PracticeActions) {
    TextButton(onClick = actions.onNext, modifier = Modifier.height(56.dp)) { Text("건너뛰기") }
}

@Composable
private fun NextButton(state: PracticeSessionUiState, actions: PracticeActions, modifier: Modifier) {
    val isWarmup = state.currentCard is SessionCard.WarmupCard
    val label = when {
        isWarmup && state.warmupCompleted -> "연습 시작"
        isWarmup && state.isLastWarmupPattern -> "마치기"
        isWarmup -> "다음 선"
        state.isLastPage -> "리포트"
        else -> "다음"
    }
    Button(
        onClick = if (isWarmup) actions.onWarmupStep else actions.onNext,
        enabled = state.cards.isNotEmpty(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HeadlineBlock(state: PracticeSessionUiState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = state.headline,
            style = MaterialTheme.typography.titleMedium,
            color = InkNavy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        StatusLine(state)
        LinearProgressIndicator(
            progress = {
                if (state.cards.isEmpty()) 0f else (state.visibleCards.last + 1f) / state.cards.size
            },
            color = InkNavy,
            trackColor = BorderPaper,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}

/** 안내 → 상태 → 진행 순으로 한 줄만 보여준다. */
@Composable
private fun StatusLine(state: PracticeSessionUiState) {
    val notice = state.noticeMessage
    val (text, color) = when {
        notice != null -> notice to when (state.noticeTone) {
            SessionNoticeTone.POSITIVE -> ScoreGoodText
            SessionNoticeTone.WARNING -> ScoreWarnText
            SessionNoticeTone.INFO -> InkNavy
        }
        state.isManualEraserMode -> "지우개 · 획을 문질러 지우세요" to InkNavy
        state.isLoadingGuide -> "가이드를 준비하고 있어요" to MaterialTheme.colorScheme.onSurfaceVariant
        state.hasFallbackGlyph -> "이 폰트에 없는 글자는 마루 부리로 보여요" to ScoreWarnText
        else -> buildString {
            append(state.progressText)
            if (state.comboCount >= 2) append(" · ${state.comboCount}연속 좋아요")
        } to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { if (notice != null) liveRegion = LiveRegionMode.Polite },
    )
}

private val PracticeSessionUiState.progressText: String
    get() {
        val range = visibleCards
        val shown = if (range.first == range.last) "${range.first + 1}" else "${range.first + 1}–${range.last + 1}"
        return "$shown / ${cards.size}"
    }

@Composable
private fun ToolBar(state: PracticeSessionUiState, actions: PracticeActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .background(SurfaceWarm)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EditTools(state, actions)
        }
        Spacer(Modifier.width(12.dp))
        if (state.currentCard !is SessionCard.WarmupCard) {
            CellSizePicker(
                selected = state.preferences.practiceCellSize,
                onSelect = actions.onCellSize,
                modifier = Modifier.width(216.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        SettingsMenu(state, actions)
    }
}

@Composable
private fun EditTools(state: PracticeSessionUiState, actions: PracticeActions) {
    ToolButton(Icons.AutoMirrored.Filled.Undo, "취소", actions.onUndo, enabled = state.canUndo, description = "실행 취소")
    ToolButton(Icons.AutoMirrored.Filled.Redo, "다시", actions.onRedo, enabled = state.canRedo, description = "다시 실행")
    ToolButton(
        icon = Icons.Outlined.AutoFixNormal,
        label = "지우개",
        onClick = actions.onToggleEraser,
        selected = state.isManualEraserMode,
        description = "지우개 모드",
    )
    if (state.currentCard is SessionCard.WarmupCard) {
        ToolButton(
            Icons.Default.DeleteOutline,
            "모두 지움",
            actions.onClearPage,
            enabled = state.strokes.isNotEmpty(),
            description = "모두 지우기",
        )
    } else {
        ToolButton(
            Icons.AutoMirrored.Outlined.Backspace,
            "한 글자",
            actions.onEraseLastChar,
            enabled = state.strokes.isNotEmpty(),
            description = "마지막 한 글자 지우기",
        )
    }
}

/** 펜을 쥔 채로도 누르기 쉬운 64dp 도구 버튼. */
@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    description: String = label,
) {
    val content = when {
        !enabled -> InkPrimary.copy(alpha = 0.38f)
        selected -> SurfaceElevated
        else -> InkNavy
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (selected) InkNavy else SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selected) InkNavy else BorderPaper),
        modifier = modifier
            .size(64.dp)
            .semantics {
                contentDescription = description
                if (selected) stateDescription = "켜짐"
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
        }
    }
}

@Composable
private fun Rail(state: PracticeSessionUiState, actions: PracticeActions, compact: Boolean) {
    val width = if (compact) 80.dp else 108.dp
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(SurfaceWarm)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToolButton(Icons.Default.Close, "나가기", actions.onExit)
        Spacer(Modifier.height(4.dp))
        RailNextButton(state, actions)
        ToolButton(
            Icons.AutoMirrored.Filled.ArrowBack,
            "이전",
            actions.onPrevious,
            enabled = state.cardIndex > 0,
        )
        if (state.currentCard is SessionCard.WarmupCard) SkipWarmupButton(actions)
        HorizontalDivider(color = BorderPaper, modifier = Modifier.padding(vertical = 4.dp))
        EditTools(state, actions)
        SettingsMenu(state, actions)
        HorizontalDivider(color = BorderPaper, modifier = Modifier.padding(vertical = 4.dp))
        CardStepper(state)
    }
}

@Composable
private fun RailNextButton(state: PracticeSessionUiState, actions: PracticeActions) {
    val isWarmup = state.currentCard is SessionCard.WarmupCard
    Button(
        onClick = if (isWarmup) actions.onWarmupStep else actions.onNext,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(
                text = when {
                    isWarmup && state.warmupCompleted -> "시작"
                    isWarmup && state.isLastWarmupPattern -> "마치기"
                    isWarmup -> "다음 선"
                    state.isLastPage -> "리포트"
                    else -> "다음"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CardStepper(state: PracticeSessionUiState) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "진행 ${state.progressText}" },
    ) {
        state.cards.forEachIndexed { i, card ->
            val current = i in state.visibleCards
            Text(
                text = when (card) {
                    is SessionCard.WarmupCard -> "선"
                    is SessionCard.SentenceCard -> "문장"
                    else -> card.title
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    current -> SurfaceElevated
                    i < state.cardIndex -> InkPrimary.copy(alpha = 0.55f)
                    else -> InkNavy
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (current) InkNavy else SurfaceWarm)
                    .padding(vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun RailHeader(state: PracticeSessionUiState, actions: PracticeActions, compact: Boolean) {
    val isWarmup = state.currentCard is SessionCard.WarmupCard
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!isWarmup && !compact) ComparisonTile(state, Modifier.fillMaxHeight())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HeadlineBlock(state)
            if (!isWarmup) FeedbackText(state, showLegend = !compact)
        }
        if (!isWarmup && !compact) {
            CellSizePicker(state.preferences.practiceCellSize, actions.onCellSize, Modifier.width(204.dp))
        }
    }
}

// endregion

// region 피드백

private fun scoreColor(score: Float) = when {
    score >= 80f -> ScoreGoodText
    score < ScoringEngine.RETRY_THRESHOLD -> ScoreWarnText
    else -> InkNavy
}

/** 본보기 위에 방금 쓴 글자를 겹쳐 크게 보여준다. */
@Composable
private fun ComparisonTile(state: PracticeSessionUiState, modifier: Modifier, showInk: Boolean = true) {
    val focused = state.focused?.takeIf { showInk }
    val char = state.focused?.result?.targetChar ?: state.slots.firstOrNull()?.targetChar
    val typeface = char?.let { state.fallbackTypefaces[it] }
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderPaper, RoundedCornerShape(12.dp))
            .semantics {
                contentDescription = when {
                    focused != null -> "방금 쓴 $char 확대"
                    char != null -> "본보기 $char"
                    else -> "본보기"
                }
            },
    ) {
        val r = CellRect(0f, 0f, size.width, size.height)
        if (char != null && typeface != null) {
            drawFontGlyph(char, typeface, r, InkNavy.copy(alpha = if (focused != null) 0.22f else 0.9f))
        }
        if (focused != null) {
            val path = Path()
            focused.polylines.forEach { line ->
                line.forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(p.x * size.width, p.y * size.height)
                    else path.lineTo(p.x * size.width, p.y * size.height)
                }
            }
            drawPath(
                path,
                InkPrimary,
                style = Stroke(focused.brushRatio * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            focused.result.weakOverlay?.let { drawWeakOverlay(it, r, showLabel = false) }
        }
    }
}

@Composable
private fun FeedbackText(state: PracticeSessionUiState, showLegend: Boolean) {
    val result = state.focused?.result
    if (result == null) {
        Text(
            text = "한 글자를 쓰면 바로 채점해요",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "${result.scoreTotal.roundToInt()}점",
            style = MaterialTheme.typography.headlineSmall,
            color = scoreColor(result.scoreTotal),
        )
        Text(
            text = result.tipMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    result.weakOverlay?.takeIf { showLegend }?.let { overlay ->
        Text(
            text = overlay.legend,
            style = MaterialTheme.typography.labelSmall,
            color = ScoreWarnText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 확대 그림에 겹친 주황색 표시의 뜻. */
private val WeakOverlay.legend: String
    get() = when (this) {
        is WeakOverlay.ZoneHighlightRect -> "주황색 상자 · 크기나 비중을 고칠 부분"
        is WeakOverlay.CentroidArrow -> "주황색 화살표 · 글자를 옮길 방향"
        is WeakOverlay.BoundsComparison -> "주황색 네모 · 내 글자 크기, 남색 점선 · 목표 크기"
        is WeakOverlay.ShapeMismatchPoints -> "주황색 점 · 본보기와 모양이 다른 부분"
        is WeakOverlay.TiltAxisLine -> "주황색 선 · 내 글자의 기울기"
    }

@Composable
private fun ReviewPanel(state: PracticeSessionUiState, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 152.dp else 224.dp)
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!compact) ComparisonTile(state, Modifier.fillMaxHeight(), showInk = false)
        ComparisonTile(state, Modifier.fillMaxHeight())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FeedbackText(state, showLegend = true)
            state.focused?.result?.let { result ->
                MetricBar(ScoringMetric.ALIGNMENT, result.scoreAlignment, result)
                if (!compact) {
                    MetricBar(ScoringMetric.SIZE, result.scoreSize, result)
                    MetricBar(ScoringMetric.SHAPE, result.scoreSimilarity, result)
                    MetricBar(ScoringMetric.ZONE_BALANCE, result.scoreZoneBalance, result)
                    MetricBar(ScoringMetric.TILT, result.scoreTilt, result)
                }
            }
        }
    }
}

@Composable
private fun MetricBar(metric: ScoringMetric, value: Float, result: CharacterScoreResult) {
    val weak = result.weakMetric == metric
    val color = if (weak) ScoreWarnText else InkNavy
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = metric.shortLabel,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.width(48.dp),
        )
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            color = if (weak) ScoreWarn else InkNavy,
            trackColor = BorderPaper,
            drawStopIndicator = {},
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
        Text(
            text = "${value.roundToInt()}",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )
    }
}

// endregion

// region 연습 면

@Composable
private fun PageArea(state: PracticeSessionUiState, canvas: @Composable (Modifier) -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxWidth()) {
        canvas(Modifier.fillMaxSize())
        PageAnnotations(state)
    }
}

/** 캔버스 좌표에 맞춰 얹는 본보기·점수·단계 이름. 필기 입력은 그대로 통과시킨다. */
@Composable
private fun PageAnnotations(state: PracticeSessionUiState) {
    val page = state.page ?: return
    val density = LocalDensity.current
    Canvas(Modifier.fillMaxSize()) {
        page.blocks.forEach { block ->
            val rect = block.modelRect ?: return@forEach
            val char = block.modelChar ?: return@forEach
            state.fallbackTypefaces[char]?.let { drawFontGlyph(char, it, rect, InkNavy.copy(alpha = 0.92f)) }
        }
    }
    page.stageLabels.forEach { label ->
        Text(
            text = label.text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.offset { IntOffset(label.x.roundToInt(), (label.y + 5.dp.toPx()).roundToInt()) },
        )
    }
    val style = state.preferences.practiceStyle
    if (style != PracticeStyle.WORKBOOK && style != PracticeStyle.NOTEBOOK) return
    page.blocks.forEach { block ->
        val card = state.cards.getOrNull(block.cardIndex) ?: return@forEach
        val feedback = state.feedback[block.cardIndex]
        val inNotebook = style == PracticeStyle.NOTEBOOK
        if (inNotebook && feedback == null) return@forEach
        val left = if (inNotebook) block.writingLeft else block.left
        val width = with(density) { (block.right - left).toDp() }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (inNotebook) Alignment.End else Alignment.Start),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), block.top.roundToInt()) }
                .width(width)
                .height(if (inNotebook) 22.dp else 28.dp),
        ) {
            if (!inNotebook) {
                Text(
                    text = listOf(card.title.takeIf { page.blocks.size > 1 && card !is SessionCard.SingleCharCard }.orEmpty(), card.caption)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (feedback != null) FeedbackLine(feedback, card)
        }
    }
}

@Composable
private fun FeedbackLine(feedback: CardFeedback, card: SessionCard) {
    val lines = feedback.sentenceMetrics
    val score = feedback.score
    Text(
        text = if (score != null) "${score.roundToInt()}점" else "따라 쓰는 중",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (score == null) MaterialTheme.colorScheme.onSurfaceVariant else scoreColor(score),
        maxLines = 1,
    )
    Text(
        text = buildString {
            if (lines != null) append("줄맞춤 ${lines.lineAlignmentScore.roundToInt()} · ")
            if (card !is SessionCard.SingleCharCard) append("'${feedback.primary.targetChar}' ")
            append(feedback.primary.tipMessage)
        },
        style = MaterialTheme.typography.labelMedium,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// endregion

// region 화면 설정 팝오버

@Composable
private fun SettingsMenu(state: PracticeSessionUiState, actions: PracticeActions) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ToolButton(Icons.Default.Tune, "화면", { expanded = true }, description = "화면과 펜 설정")
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SurfaceElevated,
            modifier = Modifier.width(420.dp),
        ) {
            PracticeSettingsContent(state, actions, onDone = { expanded = false })
        }
    }
}

@Composable
internal fun PracticeSettingsContent(state: PracticeSessionUiState, actions: PracticeActions, onDone: () -> Unit) {
    val prefs = state.preferences
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MenuTitle("화면 스타일")
        PracticeStylePicker(prefs.practiceStyle, actions.onStyle)
        MenuTitle("칸 크기")
        CellSizePicker(prefs.practiceCellSize, actions.onCellSize, Modifier.fillMaxWidth(), showMillimeters = true)
        MenuTitle("펜 굵기 (mm)")
        PenWidthPicker(prefs.penWidthMm, actions.onPenWidth, Modifier.fillMaxWidth())
        HorizontalDivider(color = BorderPaper)
        MenuTitle("글씨체")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.fonts.forEach { font ->
                MenuChip(font.displayName.substringBefore(" ("), font.id == state.selectedFont?.id) {
                    actions.onFont(font.id)
                }
            }
        }
        MenuTitle("가이드")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MenuChip("중심선", prefs.guideMode == GuideMode.SKELETON) { actions.onGuideMode(GuideMode.SKELETON) }
            MenuChip("원본 옅게", prefs.guideMode == GuideMode.ORIGINAL_FAINT) {
                actions.onGuideMode(GuideMode.ORIGINAL_FAINT)
            }
            MenuChip("4분할", prefs.gridType == GridType.QUAD) { actions.onGridType(GridType.QUAD) }
            MenuChip("9분할", prefs.gridType == GridType.NINE) { actions.onGridType(GridType.NINE) }
        }
        MenuSlider(
            "가이드 진하기 · ${(prefs.guideOpacity * 100).roundToInt()}%",
            prefs.guideOpacity,
            UserPreferences.MIN_GUIDE_OPACITY..UserPreferences.MAX_GUIDE_OPACITY,
            actions.onGuideOpacity,
        )
        MenuSlider(
            "획 보정 · ${(prefs.stabilizationRatio * 100).roundToInt()}%",
            prefs.stabilizationRatio,
            0f..1f,
            actions.onStabilization,
        )
        OutlinedButton(
            onClick = {
                actions.onClearPage()
                onDone()
            },
            enabled = state.strokes.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
        ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("이 장 모두 지우기")
        }
    }
}

@Composable
private fun MenuTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = InkNavy)
}

@Composable
private fun MenuChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = InkNavy,
            selectedLabelColor = SurfaceElevated,
        ),
    )
}

@Composable
private fun MenuSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = InkNavy,
                activeTrackColor = InkNavy,
                inactiveTrackColor = BorderPaper,
            ),
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

// endregion
