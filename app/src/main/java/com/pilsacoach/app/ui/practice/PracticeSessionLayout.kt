package com.pilsacoach.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.PaperType
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.ToolPosition
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.PracticeFrame
import com.pilsacoach.app.core.ink.drawFontGlyph
import com.pilsacoach.app.core.ink.drawWeakOverlay
import com.pilsacoach.app.core.ink.usesComparePanel
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.core.scoring.WeakOverlay
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.DeskMat
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintIcon
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.PrintLineFaint
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted
import kotlin.math.roundToInt

class PracticeActions(
    val onFrameSize: (IntSize) -> Unit,
    val onSettingsOpened: () -> Unit,
    val onExit: () -> Unit,
    val onNext: () -> Unit,
    val onWarmupStep: () -> Unit,
    val onPrevious: () -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onToggleEraser: () -> Unit,
    val onEraseLastChar: () -> Unit,
    val onClearPage: () -> Unit,
    val onPaper: (PaperType) -> Unit,
    val onToolPosition: (ToolPosition) -> Unit,
    val onCellSize: (PracticeCellSize) -> Unit,
    val onFont: (String) -> Unit,
    val onGuideMode: (GuideMode) -> Unit,
    val onGuideOpacity: (Float) -> Unit,
    val onGridType: (GridType) -> Unit,
    val onPenWidth: (Float) -> Unit,
    val onStabilization: (Float) -> Unit,
    val onApplySettings: (UserPreferences, String) -> Unit,
)

private val SIDEBAR_WIDTH = 408.dp

/** 이보다 좁으면 옆에 미리보기를 둘 자리가 없어 미리보기를 위에, 설정을 아래에 둔다. */
private val SIDEBAR_MIN_WIDTH = 720.dp
private const val OPEN_MILLIS = 280
private const val CLOSE_MILLIS = 260
private const val METRIC_FILL_MILLIS = 450

/**
 * 연습 화면과, 오른쪽에서 밀고 들어오는 설정창.
 * 설정을 열면 연습 화면은 가려지지 않고 왼쪽 위로 줄어든다. 줄어든 동안에는 필기를 받지 않는다.
 *
 * [canvas]의 두 번째 인자는 필기 입력을 받을지 여부이다.
 */
@Composable
fun PracticeSessionLayout(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    pxPerMm: Float,
    canvas: @Composable (Modifier, Boolean) -> Unit,
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingClear by remember { mutableStateOf(false) }
    val closeFocus = remember { FocusRequester() }
    val openFocus = remember { FocusRequester() }
    var wasOpen by remember { mutableStateOf(false) }

    // 애니메이션을 끈 기기에서는 시스템 배율에 따라 바로 열리고 닫힌다.
    val progress by animateFloatAsState(
        targetValue = if (settingsOpen) 1f else 0f,
        animationSpec = tween(if (settingsOpen) OPEN_MILLIS else CLOSE_MILLIS),
        label = "settings",
    )
    val showsSettings = settingsOpen || progress > 0f

    // 화면 쪽 뒤로 가기(연습 나가기)보다 나중에 등록되어 먼저 받는다.
    BackHandler(enabled = settingsOpen) {
        if (confirmingClear) confirmingClear = false else settingsOpen = false
    }
    LaunchedEffect(settingsOpen) {
        if (settingsOpen) {
            actions.onSettingsOpened()
            runCatching { closeFocus.requestFocus() }
        } else {
            confirmingClear = false
        }
    }
    // 줄어든 화면은 초점을 받지 않으므로 다 커진 뒤에 '화면' 버튼으로 돌려준다.
    LaunchedEffect(showsSettings) {
        if (!showsSettings && wasOpen) runCatching { openFocus.requestFocus() }
        wasOpen = showsSettings
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged(actions.onFrameSize),
    ) {
        val density = LocalDensity.current
        val frame = PracticeFrame(constraints.maxWidth, constraints.maxHeight, density.density)
        val wide = maxWidth >= SIDEBAR_MIN_WIDTH
        val fullWidth = maxWidth
        val spot = shrunkenSpot(maxWidth, maxHeight, wide)

        if (showsSettings) DeskMatBackground()
        if (showsSettings && !wide) {
            // 좁은 화면은 설정이 전체를 덮고, 미리보기 띠 위에 줄어든 연습 화면이 올라온다.
            PracticeSettingsPanel(
                state = state,
                actions = actions,
                pxPerMm = pxPerMm,
                confirmingClear = confirmingClear,
                onConfirmingClearChange = { confirmingClear = it },
                onClose = { settingsOpen = false },
                closeFocus = closeFocus,
                headerHeight = NARROW_HEADER,
                horizontalPadding = 16.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress },
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(spot.bandHeight)
                        .background(DeskMat),
                ) {
                    WritingPreview(
                        state,
                        pxPerMm,
                        Modifier
                            .fillMaxSize()
                            .padding(start = spot.left + fullWidth * spot.scale + 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
                            .background(SurfaceElevated)
                            .padding(horizontal = 6.dp),
                    )
                }
            }
        }

        PracticePageScreen(
            state = state,
            actions = actions,
            frame = frame,
            canvas = { canvas(it, !showsSettings) },
            onOpenSettings = { settingsOpen = true },
            openFocus = openFocus,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f + (spot.scale - 1f) * progress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = spot.left.toPx() * progress
                    translationY = spot.top.toPx() * progress
                    shadowElevation = 14.dp.toPx() * progress
                }
                .then(if (showsSettings) Modifier.asPicture("지금 설정이 적용된 연습 화면 전체") else Modifier)
                .background(CanvasPaper),
        )

        if (showsSettings && wide) {
            WritingPreviewSheet(
                state,
                pxPerMm,
                Modifier
                    .offset(y = spot.top + maxHeight * spot.scale + 32.dp)
                    .width(maxWidth - SIDEBAR_WIDTH)
                    .height((maxHeight * (1f - spot.scale) - spot.top - 52.dp).coerceAtLeast(0.dp))
                    .graphicsLayer {
                        alpha = progress
                        translationY = (1f - progress) * 40.dp.toPx()
                    },
            )
            PracticeSettingsPanel(
                state = state,
                actions = actions,
                pxPerMm = pxPerMm,
                confirmingClear = confirmingClear,
                onConfirmingClearChange = { confirmingClear = it },
                onClose = { settingsOpen = false },
                closeFocus = closeFocus,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(SIDEBAR_WIDTH)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = (1f - progress) * size.width
                        shadowElevation = 12.dp.toPx()
                    },
            )
        }
    }
}

private val NARROW_HEADER = 72.dp

/** 줄어든 연습 화면이 놓이는 자리. */
private class ShrunkenSpot(val left: Dp, val top: Dp, val scale: Float, val bandHeight: Dp = 0.dp)

private fun shrunkenSpot(width: Dp, height: Dp, wide: Boolean): ShrunkenSpot {
    if (!wide) {
        val band = (height * 0.28f).coerceAtMost(272.dp)
        val scale = minOf((band - 16.dp) / height, 0.3f)
        return ShrunkenSpot(16.dp, NARROW_HEADER + 1.dp + 8.dp, scale, band)
    }
    // 아래쪽 글씨 미리보기에 화면 높이의 45% 가까이를 남긴다.
    val scale = minOf((width - SIDEBAR_WIDTH - 40.dp) / width, 0.5f)
    return ShrunkenSpot(20.dp, (height * 0.075f).coerceAtMost(96.dp), scale)
}

/** 눌리거나 초점을 받지 않는 그림으로 만든다. 화면 읽기에는 [description] 하나로 읽힌다. */
private fun Modifier.asPicture(description: String): Modifier = this
    .focusProperties { onEnter = { cancelFocusChange() } }
    .focusGroup()
    .clearAndSetSemantics { contentDescription = description }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

@Composable
private fun DeskMatBackground() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(DeskMat)
        val step = 54.dp.toPx()
        val line = Color.White.copy(alpha = 0.13f)
        var x = 20.dp.toPx()
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            x += step
        }
        var y = 42.dp.toPx()
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            y += step
        }
    }
}

/**
 * 연습 화면 배치. 손바닥이 화면 아래에 닿으므로 모든 버튼은 위쪽이나 왼쪽에만 둔다.
 * '화면' 버튼은 도구 위치와 상관없이 늘 오른쪽 위에 있다. 연습 면의 크기도 도구 위치와 상관없이 같다.
 */
@Composable
private fun PracticePageScreen(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    frame: PracticeFrame,
    canvas: @Composable (Modifier) -> Unit,
    onOpenSettings: () -> Unit,
    openFocus: FocusRequester,
    modifier: Modifier,
) {
    val compare = state.currentCard?.usesComparePanel == true
    val settingsButton: @Composable () -> Unit = {
        ToolButton(
            Icons.Default.Tune,
            "화면",
            onOpenSettings,
            description = "화면 설정 열기",
            modifier = Modifier.focusRequester(openFocus),
        )
    }
    if (state.preferences.toolPosition == ToolPosition.LEFT) {
        Row(modifier) {
            Rail(state, actions, frame)
            Column(Modifier.weight(1f)) {
                RailHeader(state, actions, frame, settingsButton)
                if (compare) ComparePanel(state, frame)
                PageArea(state, canvas, frame, compare, Modifier.weight(1f))
                PalmRest()
            }
        }
    } else {
        Column(modifier) {
            TopBar(state, actions, frame, settingsButton)
            if (compare) ComparePanel(state, frame)
            ToolBar(state, actions, frame)
            PageArea(state, canvas, frame, compare, Modifier.weight(1f))
            PalmRest()
        }
    }
}

@Composable
private fun PalmRest() = Spacer(Modifier.height(PracticeFrame.PALM_DP.dp))

// region 상단·왼쪽 조작부

@Composable
private fun TopBar(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    frame: PracticeFrame,
    settingsButton: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PracticeFrame.HEADER_DP.dp)
            .padding(horizontal = if (frame.isCompact) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToolButton(Icons.Default.Close, "나가기", actions.onExit)
        HeadlineBlock(state, Modifier.weight(1f))
        if (state.currentCard is SessionCard.WarmupCard && !frame.isCompact) SkipWarmupButton(actions)
        PreviousButton(state, actions)
        NextButton(state, actions, Modifier.height(64.dp).widthIn(min = if (frame.isCompact) 96.dp else 152.dp))
        settingsButton()
    }
}

@Composable
private fun PreviousButton(state: PracticeSessionUiState, actions: PracticeActions) = ToolButton(
    icon = Icons.AutoMirrored.Filled.ArrowBack,
    label = "이전",
    onClick = actions.onPrevious,
    enabled = state.cardIndex > 0,
)

@Composable
private fun SkipWarmupButton(actions: PracticeActions) {
    TextButton(onClick = actions.onNext, shape = PilsaShape, modifier = Modifier.height(56.dp)) { Text("건너뛰기") }
}

/** 상단에서는 '다음' 옆에, 왼쪽 막대에서는 '다음' 위에 화살표를 둔다. */
@Composable
private fun NextButton(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    modifier: Modifier,
    stacked: Boolean = false,
) {
    val isWarmup = state.currentCard is SessionCard.WarmupCard
    val label = when {
        isWarmup && state.warmupCompleted -> if (stacked) "시작" else "연습 시작"
        isWarmup && state.isLastWarmupPattern -> "마치기"
        isWarmup -> "다음 선"
        state.isLastPage -> "리포트"
        else -> "다음"
    }
    Button(
        onClick = if (isWarmup) actions.onWarmupStep else actions.onNext,
        enabled = state.cards.isNotEmpty(),
        shape = PilsaShape,
        contentPadding = PaddingValues(horizontal = if (stacked) 4.dp else 12.dp),
        modifier = modifier,
    ) {
        val text: @Composable () -> Unit = { Text(label, style = MaterialTheme.typography.titleLarge, maxLines = 1) }
        val arrow: @Composable () -> Unit = {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(24.dp))
        }
        if (stacked) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                text()
                arrow()
            }
        } else {
            text()
            Spacer(Modifier.width(8.dp))
            arrow()
        }
    }
}

@Composable
private fun HeadlineBlock(state: PracticeSessionUiState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = state.headline,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        StatusLine(state)
        CardProgress(state)
    }
}

/** 카드 한 장이 한 칸인 진행 막대. */
@Composable
private fun CardProgress(state: PracticeSessionUiState) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clearAndSetSemantics {},
    ) {
        val count = state.cards.size.coerceAtLeast(1)
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (count - 1)) / count
        repeat(count) { i ->
            drawRect(
                color = if (i <= state.visibleCards.last) PrintGreen else PrintLineFaint,
                topLeft = Offset(i * (width + gap), 0f),
                size = Size(width, size.height),
            )
        }
    }
}

/** 안내 → 상태 → 진행 순으로 한 줄만 보여준다. */
@Composable
private fun StatusLine(state: PracticeSessionUiState) {
    val notice = state.noticeMessage
    val (text, color) = when {
        notice != null -> notice to when (state.noticeTone) {
            SessionNoticeTone.POSITIVE -> ScoreGood
            SessionNoticeTone.WARNING -> CoachRed
            SessionNoticeTone.INFO -> PrintGreen
        }
        state.isManualEraserMode -> "지우개 · 획을 문질러 지우세요" to PrintGreen
        state.isLoadingGuide -> "가이드를 준비하고 있어요" to MaterialTheme.colorScheme.onSurfaceVariant
        state.hasFallbackGlyph -> "이 폰트에 없는 글자는 마루 부리로 보여요" to CoachRed
        else -> buildString {
            append(state.progressText)
            (state.currentCard as? SessionCard.SingleCharCard)?.layout?.reason?.let { append(" · $it") }
        } to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val comboScale = remember { Animatable(1f) }
    var seenCombo by remember { mutableIntStateOf(state.comboCount) }
    LaunchedEffect(state.comboCount) {
        val grew = state.comboCount > seenCombo
        seenCombo = state.comboCount
        if (grew) comboScale.pop(1.3f)
    }
    Row {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { if (notice != null) liveRegion = LiveRegionMode.Polite },
        )
        val showsProgress = notice == null && !state.isManualEraserMode && !state.isLoadingGuide && !state.hasFallbackGlyph
        if (showsProgress && state.comboCount >= 2) {
            Text(
                text = "${state.comboCount}연속 좋아요",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = ScoreGood,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 8.dp)
                    .graphicsLayer {
                        scaleX = comboScale.value
                        scaleY = comboScale.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    },
            )
        }
    }
}

private val PracticeSessionUiState.progressText: String
    get() {
        val range = visibleCards
        val shown = if (range.first == range.last) "${range.first + 1}" else "${range.first + 1}–${range.last + 1}"
        return "$shown / ${cards.size}"
    }

/** 연습 중 자주 바꾸는 글씨 크기만 도구 줄에 따로 둔다. */
@Composable
private fun QuickSizeSwitch(state: PracticeSessionUiState, actions: PracticeActions, compact: Boolean = false) {
    Row(
        Modifier
            .width(if (compact) 168.dp else 216.dp)
            .height(52.dp)
            .clip(PilsaShape)
            .border(1.dp, PrintIcon, PilsaShape)
            .selectableGroup()
            .semantics { contentDescription = "글씨 크기" },
    ) {
        PracticeCellSize.entries.forEach { size ->
            val selected = size == state.preferences.practiceCellSize
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (selected) InkPrimary else SurfaceElevated)
                    .selectable(selected, role = Role.RadioButton) { actions.onCellSize(size) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    size.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) SurfaceElevated else InkPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ToolBar(state: PracticeSessionUiState, actions: PracticeActions, frame: PracticeFrame) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(PracticeFrame.TOOLBAR_DP.dp)
            .background(SurfaceTint),
    ) {
        HorizontalDivider(color = PrintLine)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (frame.isCompact) 8.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EditTools(state, actions)
            }
            Spacer(Modifier.width(8.dp))
            if (state.currentCard !is SessionCard.WarmupCard) QuickSizeSwitch(state, actions, frame.isCompact)
        }
        HorizontalDivider(color = PrintLine)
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

/** 펜을 쥔 채로도 누르기 쉬운 64dp 도구 버튼. 테두리를 두지 않아 '다음'만 도드라진다. */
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
        !enabled -> InkPrimary.copy(alpha = 0.45f)
        selected -> SurfaceElevated
        else -> InkPrimary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (selected) InkPrimary else Color.Transparent,
        shape = PilsaShape,
        modifier = modifier
            .size(64.dp)
            .semantics {
                contentDescription = description
                if (selected) stateDescription = "켜짐"
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
        }
    }
}

@Composable
private fun Rail(state: PracticeSessionUiState, actions: PracticeActions, frame: PracticeFrame) {
    Row(
        Modifier
            .width(frame.railDp.dp)
            .fillMaxHeight()
            .background(SurfaceTint),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp, horizontal = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToolButton(Icons.Default.Close, "나가기", actions.onExit)
            NextButton(state, actions, Modifier.fillMaxWidth().height(88.dp), stacked = true)
            PreviousButton(state, actions)
            if (state.currentCard is SessionCard.WarmupCard) SkipWarmupButton(actions)
            HorizontalDivider(color = PrintLine)
            EditTools(state, actions)
            HorizontalDivider(color = PrintLine)
            CardStepper(state)
        }
        VerticalDivider(color = PrintLine)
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
                    else -> TextMuted
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (current) InkPrimary else SurfaceTint)
                    .padding(vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun RailHeader(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    frame: PracticeFrame,
    settingsButton: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PracticeFrame.HEADER_DP.dp)
            .padding(start = 16.dp, end = if (frame.isCompact) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeadlineBlock(state, Modifier.weight(1f))
        if (state.currentCard !is SessionCard.WarmupCard && !frame.isCompact) QuickSizeSwitch(state, actions)
        settingsButton()
    }
}

// endregion

// region 피드백

private fun scoreColor(score: Float) = when {
    score >= 80f -> ScoreGood
    score < ScoringEngine.RETRY_THRESHOLD -> CoachRed
    else -> PrintGreen
}

/** 본보기 위에 방금 쓴 글자를 겹쳐 크게 보여준다. */
@Composable
private fun ComparisonTile(state: PracticeSessionUiState, modifier: Modifier, showInk: Boolean = true) {
    val focused = state.focused?.takeIf { showInk }
    val char = state.focused?.result?.targetChar ?: state.slots.firstOrNull()?.targetChar
    val typeface = state.pinnedGlyphs[state.focused?.slotIndex]?.typeface ?: char?.let { state.fallbackTypefaces[it] }
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(PilsaShape)
            .background(SurfaceElevated)
            .border(1.dp, PrintLine, PilsaShape)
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
            drawFontGlyph(char, typeface, r, PrintGreen.copy(alpha = if (focused != null) 0.22f else 0.9f))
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
        RollingScore(
            score = result.scoreTotal,
            style = MaterialTheme.typography.headlineSmall,
            color = scoreColor(result.scoreTotal),
        )
        TipTransition(result.tipMessage) { tip ->
            Text(
                text = tip,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    result.weakOverlay?.takeIf { showLegend }?.let { overlay ->
        Text(
            text = overlay.legend,
            style = MaterialTheme.typography.labelSmall,
            color = CoachRed,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 확대 그림에 겹친 빨간색 표시의 뜻. */
private val WeakOverlay.legend: String
    get() = when (this) {
        is WeakOverlay.ZoneHighlightRect -> "빨간색 상자 · 크기나 비중을 고칠 부분"
        is WeakOverlay.CentroidArrow -> "빨간색 화살표 · 글자를 옮길 방향"
        is WeakOverlay.BoundsComparison -> "빨간색 네모 · 내 글자 크기, 초록 점선 · 목표 크기"
        is WeakOverlay.ShapeMismatchPoints -> "빨간색 점 · 본보기와 모양이 다른 부분"
        is WeakOverlay.TiltAxisLine -> "빨간색 선 · 내 글자의 기울기"
    }

@Composable
private fun ComparePanel(state: PracticeSessionUiState, frame: PracticeFrame) {
    val compact = frame.isCompact
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(frame.compareDp.dp)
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
    val color = if (weak) CoachRed else PrintGreen
    val filled = remember { Animatable(0f) }
    LaunchedEffect(value) { filled.animateTo(value, tween(METRIC_FILL_MILLIS)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = metric.shortLabel,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.width(48.dp),
        )
        LinearProgressIndicator(
            progress = { (filled.value / 100f).coerceIn(0f, 1f) },
            color = if (weak) ScoreWarn else PrintGreen,
            trackColor = PrintLine,
            drawStopIndicator = {},
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(PilsaShape),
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

/** 연습 면은 도구 위치와 상관없이 같은 크기로 두고 남는 자리의 가운데에 놓는다. */
@Composable
private fun PageArea(
    state: PracticeSessionUiState,
    canvas: @Composable (Modifier) -> Unit,
    frame: PracticeFrame,
    compare: Boolean,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val size = with(density) {
            Modifier.size(frame.pageWidthPx.toDp(), frame.pageHeightPx(compare).coerceAtLeast(0f).toDp())
        }
        if (state.currentCard is SessionCard.WarmupCard) {
            canvas(Modifier.fillMaxSize())
        } else {
            Box(size) {
                canvas(Modifier.fillMaxSize())
                PageAnnotations(state)
                ScoreReactionOverlay(
                    reaction = state.reaction,
                    cell = state.slots.firstOrNull { it.index == state.reaction?.slotIndex }?.rect,
                )
            }
        }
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
            // 이미 쓴 카드의 본보기는 쓸 때 고른 글씨체로 남긴다.
            val pinned = page.slots.firstOrNull { it.cardIndex == block.cardIndex && it.index in state.pinnedGlyphs }
            val typeface = if (pinned != null) state.pinnedGlyphs[pinned.index]?.typeface else state.fallbackTypefaces[char]
            typeface?.let { drawFontGlyph(char, it, rect, PrintGreen.copy(alpha = 0.92f)) }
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
    page.blocks.filter { it.labelHeight > 0f }.forEach { block ->
        val card = state.cards.getOrNull(block.cardIndex) ?: return@forEach
        val title = card.title.takeIf { page.blocks.size > 1 && card !is SessionCard.SingleCharCard }
        val feedback = state.feedback[block.cardIndex]
        // 좁은 화면에서는 구조 이름보다 조언이 온전히 보이는 것이 먼저다.
        val roomy = with(density) { (block.right - block.left).toDp() } >= 480.dp
        val caption = card.caption.takeIf { roomy || feedback == null }.orEmpty()
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .offset { IntOffset(block.left.roundToInt(), block.top.roundToInt()) }
                .width(with(density) { (block.right - block.left).toDp() })
                .height(with(density) { block.labelHeight.toDp() }),
        ) {
            Text(
                text = listOfNotNull(title, caption).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            feedback?.let { FeedbackLine(it, card) }
        }
    }
}

@Composable
private fun FeedbackLine(feedback: CardFeedback, card: SessionCard) {
    val lines = feedback.sentenceMetrics
    val score = feedback.score
    if (score != null) {
        RollingScore(
            score = score,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = scoreColor(score),
        )
    } else {
        Text(
            text = "따라 쓰는 중",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
    val tip = buildString {
        if (lines != null) append("줄맞춤 ${lines.lineAlignmentScore.roundToInt()} · ")
        if (card !is SessionCard.SingleCharCard) append("'${feedback.primary.targetChar}' ")
        append(feedback.primary.tipMessage)
    }
    TipTransition(tip) { text ->
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// endregion
