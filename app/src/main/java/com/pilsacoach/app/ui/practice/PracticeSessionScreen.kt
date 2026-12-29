package com.pilsacoach.app.ui.practice

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PracticeDrawingSurface
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.core.scoring.WeakOverlay
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreGoodText
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.ScoreWarnText
import com.pilsacoach.app.ui.theme.SurfaceElevated
import kotlin.math.roundToInt

private enum class DockMode {
    GRADING,
    NOTICE,
    EMPTY,
}

private data class DockDisplayKey(
    val mode: DockMode,
    val cardIndex: Int,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    val context = LocalContext.current

    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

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

    var fontMenuExpanded by remember { mutableStateOf(false) }
    var guideMenuExpanded by remember { mutableStateOf(false) }

    val isWarmup = uiState.currentCard is SessionCard.WarmupCard
    val isLastCard = uiState.cardIndex >= uiState.cards.lastIndex && uiState.cards.isNotEmpty()

    fun requestExit() {
        viewModel.persistElapsedTime()
        onExitToHome()
    }

    BackHandler { requestExit() }

    DisposableEffect(Unit) {
        onDispose { viewModel.persistElapsedTime() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                    Text(
                        text = uiState.loadError!!,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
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
            // 상단 바 (단일 행 고정 — 동적 배지는 캔버스 내부 오버레이로 이동해 높이 변동 차단)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                        tooltip = { PlainTooltip { Text("홈으로 나가기") } },
                        state = rememberTooltipState(),
                    ) {
                        IconButton(onClick = ::requestExit) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "홈으로",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Text(
                        text = if (uiState.isLoadingSession || uiState.cards.isEmpty()) {
                            "— / —"
                        } else {
                            "${uiState.cardIndex + 1} / ${uiState.cards.size}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    uiState.currentStructureTag?.let { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Box {
                    OutlinedButton(
                        onClick = { fontMenuExpanded = true },
                        enabled = !uiState.isLoadingSession && uiState.fonts.isNotEmpty(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = uiState.selectedFont?.displayName?.substringBefore(" (") ?: "폰트",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "폰트 전환",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = fontMenuExpanded,
                        onDismissRequest = { fontMenuExpanded = false },
                        containerColor = SurfaceElevated,
                    ) {
                        uiState.fonts.forEach { font ->
                            val isCurrent = font.id == uiState.selectedFont?.id
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = font.displayName,
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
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
            val progress = if (!uiState.isLoadingSession && uiState.cards.isNotEmpty()) {
                (uiState.cardIndex + 1).toFloat() / uiState.cards.size.toFloat()
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = BorderPaper,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 단일 행 보조 툴바 (펜 굵기·획 보정 슬라이더는 팝오버로 접어 캔버스 공간 확보)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isWarmup) {
                            TooltipBox(
                                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                tooltip = { PlainTooltip { Text("실행 취소") } },
                                state = rememberTooltipState(),
                            ) {
                                IconButton(
                                    onClick = viewModel::undo,
                                    enabled = uiState.canUndo && !uiState.isLoadingSession,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "실행 취소",
                                        tint = if (uiState.canUndo && !uiState.isLoadingSession) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            GuideMuted.copy(alpha = 0.5f)
                                        },
                                    )
                                }
                            }
                        }
                        TooltipBox(
                            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                            tooltip = { PlainTooltip { Text("다시 실행") } },
                            state = rememberTooltipState(),
                        ) {
                            IconButton(
                                onClick = viewModel::redo,
                                enabled = uiState.canRedo && !uiState.isLoadingSession,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "다시 실행",
                                    tint = if (uiState.canRedo && !uiState.isLoadingSession) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        GuideMuted.copy(alpha = 0.5f)
                                    },
                                )
                            }
                        }
                        FilterChip(
                            selected = uiState.isManualEraserMode,
                            enabled = !uiState.isLoadingSession,
                            onClick = viewModel::toggleEraserMode,
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Backspace,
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
                    }

                    Box {
                        val brushText = String.format("%.1f", uiState.preferences.brushSizeDp)
                        val stabPct = (uiState.preferences.stabilizationRatio * 100).roundToInt()
                        val popoverChipColors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = InkNavy,
                            selectedLabelColor = SurfaceElevated,
                        )
                        TextButton(
                            onClick = { guideMenuExpanded = true },
                            enabled = !uiState.isLoadingSession,
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "펜 ${brushText}dp · 보정 ${stabPct}%",
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DropdownMenu(
                            expanded = guideMenuExpanded,
                            onDismissRequest = { guideMenuExpanded = false },
                            containerColor = SurfaceElevated,
                            modifier = Modifier.width(280.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "가이드 보기",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = uiState.preferences.guideMode == GuideMode.SKELETON,
                                        onClick = { viewModel.setGuideMode(GuideMode.SKELETON) },
                                        label = { Text("중심선") },
                                        colors = popoverChipColors,
                                    )
                                    FilterChip(
                                        selected = uiState.preferences.guideMode == GuideMode.ORIGINAL_FAINT,
                                        onClick = { viewModel.setGuideMode(GuideMode.ORIGINAL_FAINT) },
                                        label = { Text("원본 옅게") },
                                        colors = popoverChipColors,
                                    )
                                }
                                Text(
                                    text = "가이드 투명도 · ${(uiState.preferences.guideOpacity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Slider(
                                    value = uiState.preferences.guideOpacity,
                                    onValueChange = viewModel::setGuideOpacity,
                                    valueRange = UserPreferences.MIN_GUIDE_OPACITY..UserPreferences.MAX_GUIDE_OPACITY,
                                    colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = uiState.preferences.gridType == GridType.QUAD,
                                        onClick = { viewModel.setGridType(GridType.QUAD) },
                                        label = { Text("4분할") },
                                        colors = popoverChipColors,
                                    )
                                    FilterChip(
                                        selected = uiState.preferences.gridType == GridType.NINE,
                                        onClick = { viewModel.setGridType(GridType.NINE) },
                                        label = { Text("9분할") },
                                        colors = popoverChipColors,
                                    )
                                }
                                HorizontalDivider(color = BorderPaper)
                                Text(
                                    text = "펜 굵기 · ${brushText}dp",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Slider(
                                    value = uiState.preferences.brushSizeDp,
                                    onValueChange = viewModel::setBrushSizeDp,
                                    valueRange = UserPreferences.MIN_BRUSH_SIZE_DP..UserPreferences.MAX_BRUSH_SIZE_DP,
                                    colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                                )
                                Text(
                                    text = "획 보정 · ${stabPct}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Slider(
                                    value = uiState.preferences.stabilizationRatio,
                                    onValueChange = viewModel::setStabilizationRatio,
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(thumbColor = InkNavy, activeTrackColor = InkNavy),
                                )
                                if (!isWarmup) {
                                    HorizontalDivider(color = BorderPaper)
                                    TextButton(
                                        onClick = {
                                            viewModel.clearCanvas()
                                            guideMenuExpanded = false
                                        },
                                        enabled = uiState.strokes.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("이 카드 전체 지우기")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 현재 카드 안내 문구
            if (!uiState.isLoadingSession) {
                when (val card = uiState.currentCard) {
                    is SessionCard.WarmupCard -> {
                        Text(
                            text = "워밍업 (${uiState.warmupPatternIndex + 1}/${card.patterns.size}) · ${uiState.currentWarmupPattern?.displayName.orEmpty()}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    is SessionCard.SingleCharCard -> {
                        Text(
                            text = "연습 글자: ${card.targetChar}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        // 실제 캔버스 CellSlot.rect 좌표에 첫 프레임부터 정확히 정렬되는 ①/②/③ 헤더
                        val stageSlots = uiState.slots.filter {
                            it.cellStage in setOf(CellStage.GUIDE, CellStage.FADE, CellStage.BLANK)
                        }
                        if (stageSlots.size == 3) {
                            Layout(
                                content = {
                                    stageSlots.forEach { slot ->
                                        Text(
                                            text = slot.cellStage.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (slot.cellStage == CellStage.BLANK) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (slot.cellStage == CellStage.BLANK) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Medium
                                            },
                                            maxLines = 1,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 24.dp),
                            ) { measurables, constraints ->
                                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                                val placeables = measurables.map { it.measure(loose) }
                                val heightPx = maxOf(
                                    placeables.maxOfOrNull { it.height } ?: 0,
                                    constraints.minHeight,
                                )
                                layout(constraints.maxWidth, heightPx) {
                                    placeables.forEachIndexed { i, placeable ->
                                        val centerX = stageSlots[i].rect.centerX
                                        val x = (centerX - placeable.width / 2f)
                                            .roundToInt()
                                            .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                                        val y = (heightPx - placeable.height) / 2
                                        placeable.placeRelative(x, y)
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 24.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(CellStage.GUIDE, CellStage.FADE, CellStage.BLANK).forEach { stage ->
                                    Text(
                                        text = stage.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (stage == CellStage.BLANK) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    is SessionCard.WordCard -> {
                        Text(
                            text = "단어 연습: ${card.word}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    is SessionCard.SentenceCard -> {
                        Text(
                            text = card.text,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (card.source.isNotBlank()) {
                            Text(
                                text = "출처 · ${card.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    null -> Unit
                }
            }

            // 고정 높이 8dp 진행 표시 영역 — 채점/로딩 시작 시 캔버스 높이가 1px도 변하지 않음
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (uiState.isLoadingGuide || uiState.isGrading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = BorderPaper,
                    )
                }
            }

            // 중앙 캔버스 (상단/하단 높이 고정으로 채점·배지 변경 시 획·격자 좌표 고정)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            ) {
                if (uiState.isLoadingSession) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "연습 세션을 준비하고 있어요...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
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
                        onFingerRejected = viewModel::onFingerTouchRejected,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (uiState.comboCount >= 2 || uiState.hasFallbackGlyph) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (uiState.comboCount >= 2) {
                                Surface(
                                    color = ScoreGood.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "${uiState.comboCount}연속",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ScoreGoodText,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (uiState.hasFallbackGlyph) {
                                Surface(
                                    color = ScoreWarn.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "일부 글자는 마루 부리로 대체됨",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ScoreWarnText,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isManualEraserMode) {
                        Surface(
                            color = InkNavy.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "지우개 모드 · 획을 문질러 지우세요",
                                style = MaterialTheme.typography.labelSmall,
                                color = SurfaceElevated,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    if (summary != null && uiState.noticeMessage != null && uiState.noticeTone == SessionNoticeTone.INFO) {
                        Surface(
                            color = SurfaceElevated.copy(alpha = 0.95f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = uiState.noticeMessage!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val patternCount = (uiState.currentCard as? SessionCard.WarmupCard)?.patterns?.size ?: 1

            val prevEnabled = !uiState.isLoadingSession && uiState.cardIndex > 0
            val clearEnabled = !uiState.isLoadingSession && uiState.strokes.isNotEmpty()
            val undoEnabled = !uiState.isLoadingSession && uiState.canUndo
            val nextEnabled = !uiState.isLoadingSession && uiState.cards.isNotEmpty()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text("이전 카드") } },
                    state = rememberTooltipState(),
                ) {
                    OutlinedButton(
                        onClick = viewModel::previousCard,
                        enabled = prevEnabled,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = if (prevEnabled) 1f else 0.4f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "이전 카드",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (isWarmup) {
                    OutlinedButton(
                        onClick = viewModel::clearCanvas,
                        enabled = clearEnabled,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = if (clearEnabled) 1f else 0.4f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("다시 그리기", maxLines = 1)
                    }

                    Button(
                        onClick = viewModel::completeWarmupStep,
                        enabled = !uiState.isLoadingSession,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                uiState.warmupCompleted -> "본격 연습 시작"
                                uiState.isLastWarmupPattern -> "워밍업 마치기"
                                else -> "다음 선으로 (${uiState.warmupPatternIndex + 1}/$patternCount)"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = viewModel::nextCardOrFinish,
                        enabled = nextEnabled,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = if (nextEnabled) 1f else 0.4f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("건너뛰기", maxLines = 1)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = viewModel::undo,
                        enabled = undoEnabled,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = if (undoEnabled) 1f else 0.4f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("실행 취소", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = viewModel::eraseLastWrittenSlot,
                        enabled = clearEnabled,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = if (clearEnabled) 1f else 0.4f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Backspace,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("한 글자 지우기", maxLines = 1)
                    }

                    Button(
                        onClick = viewModel::nextCardOrFinish,
                        enabled = nextEnabled,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (isLastCard) "리포트 보기" else "다음",
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 고정 높이 하단 피드백/손목 여백 독 (실시간 채점 시에도 캔버스 높이 고정 및 카드 깜빡임 방지)
            val dockNotice = if (summary != null && uiState.noticeTone == SessionNoticeTone.INFO) {
                null
            } else {
                uiState.noticeMessage
            }
            val dockMode = when {
                summary != null -> DockMode.GRADING
                dockNotice != null -> DockMode.NOTICE
                else -> DockMode.EMPTY
            }
            val dockKey = DockDisplayKey(mode = dockMode, cardIndex = uiState.cardIndex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = dockKey,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        }
                    },
                    label = "sessionBottomDock",
                ) { key ->
                    when (key.mode) {
                        DockMode.GRADING -> {
                            val currentSummary = summary
                            if (currentSummary != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                ) {
                                    dockNotice?.let { msg ->
                                        SessionNoticeBanner(message = msg, tone = uiState.noticeTone)
                                    }
                                    SessionGradingCard(
                                        summary = currentSummary,
                                        isSingleChar = uiState.currentCard is SessionCard.SingleCharCard,
                                        weakOverlays = uiState.weakOverlays,
                                        reduceMotion = reduceMotion,
                                    )
                                }
                            }
                        }
                        DockMode.NOTICE -> {
                            dockNotice?.let { msg ->
                                SessionNoticeBanner(message = msg, tone = uiState.noticeTone)
                            }
                        }
                        DockMode.EMPTY -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (key.cardIndex > 0) {
                                    HorizontalDivider(
                                        color = BorderPaper.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(horizontal = 48.dp),
                                    )
                                }
                                Text(
                                    text = if (isWarmup) {
                                        "손목을 편안히 올려둘 수 있는 여백입니다"
                                    } else {
                                        "글씨를 쓰면 잠시 후 자동으로 실시간 채점돼요"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionNoticeBanner(
    message: String,
    tone: SessionNoticeTone,
) {
    val bgColor = when (tone) {
        SessionNoticeTone.POSITIVE -> ScoreGood.copy(alpha = 0.14f)
        SessionNoticeTone.WARNING -> ScoreWarn.copy(alpha = 0.14f)
        SessionNoticeTone.INFO -> MaterialTheme.colorScheme.surface
    }
    val textColor = when (tone) {
        SessionNoticeTone.POSITIVE -> ScoreGoodText
        SessionNoticeTone.WARNING -> ScoreWarnText
        SessionNoticeTone.INFO -> MaterialTheme.colorScheme.primary
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = if (tone == SessionNoticeTone.INFO) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionGradingCard(
    summary: GradingSummary,
    isSingleChar: Boolean,
    weakOverlays: Map<Int, WeakOverlay>,
    reduceMotion: Boolean,
) {
    val result = summary.primaryResult
    val animatedScore by animateIntAsState(
        targetValue = result.scoreTotal.roundToInt(),
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = if (result.scoreTotal >= 80f) 300 else 220)
        },
        label = "sessionScoreCountUp",
    )
    val barAccentColor = when {
        result.scoreTotal >= 80f -> ScoreGood
        result.shouldSuggestRetry -> ScoreWarn
        else -> InkNavy
    }
    val textAccentColor = when {
        result.scoreTotal >= 80f -> ScoreGoodText
        result.shouldSuggestRetry -> ScoreWarnText
        else -> InkNavy
    }

    val overlayLegend = remember(result.weakOverlay, weakOverlays) {
        fun describe(overlay: WeakOverlay): String = when (overlay) {
            is WeakOverlay.ZoneHighlightRect -> "점선 박스: 불균형 영역"
            is WeakOverlay.CentroidArrow -> "점선 화살표: 중심 이동 방향"
            is WeakOverlay.BoundsComparison -> "사각형 비교: 목표(남색) vs 내 글자(호박색)"
            is WeakOverlay.ShapeMismatchPoints -> "점 표시: 모양 차이가 큰 획"
            is WeakOverlay.TiltAxisLine -> "기울기 선: 목표 수평(남색) vs 내 기울기(호박색)"
        }
        val ordered = buildList {
            result.weakOverlay?.let { add(describe(it)) }
            weakOverlays.values.forEach { overlay ->
                val text = describe(overlay)
                if (text !in this) add(text)
            }
        }
        ordered.take(2).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, barAccentColor.copy(alpha = 0.45f)),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${animatedScore}점",
                        style = MaterialTheme.typography.headlineSmall,
                        color = textAccentColor,
                    )
                    if (summary.isLivePreview) {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, BorderPaper),
                        ) {
                            Text(
                                text = "실시간",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (!isSingleChar && summary.slotResultsCount > 0) {
                        Text(
                            text = "${summary.slotResultsCount}글자 평균",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (result.shouldSuggestRetry) {
                        Text(
                            text = "한 번 더 써볼까요?",
                            style = MaterialTheme.typography.labelSmall,
                            color = ScoreWarnText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.guideScore?.let {
                        Text(
                            text = "① ${it.roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    summary.fadeScore?.let {
                        Text(
                            text = "② ${it.roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    summary.sentenceMetrics?.let {
                        Text(
                            text = "줄맞춤 ${it.lineAlignmentScore.roundToInt()} · 균일 ${it.sizeConsistencyScore.roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            val tipText = if (!isSingleChar && summary.primaryTargetChar != null) {
                "'${summary.primaryTargetChar}' 글자 · ${result.tipMessage}"
            } else {
                result.tipMessage
            }
            Text(
                text = tipText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            overlayLegend?.let { legend ->
                Text(
                    text = "표시 안내 · $legend",
                    style = MaterialTheme.typography.labelSmall,
                    color = ScoreWarnText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val metrics = listOf(
                    ScoringMetric.ALIGNMENT to result.scoreAlignment,
                    ScoringMetric.SIZE to result.scoreSize,
                    ScoringMetric.SHAPE to result.scoreSimilarity,
                    ScoringMetric.ZONE_BALANCE to result.scoreZoneBalance,
                    ScoringMetric.TILT to result.scoreTilt,
                )
                metrics.forEach { (m, v) ->
                    val isWeak = result.weakMetric == m
                    val barColor = if (isWeak) ScoreWarn else InkNavy
                    val labelColor = if (isWeak) ScoreWarnText else MaterialTheme.colorScheme.primary
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${m.shortLabel} ${v.roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor,
                            maxLines = 1,
                        )
                        LinearProgressIndicator(
                            progress = { (v / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = barColor,
                            trackColor = BorderPaper,
                        )
                    }
                }
            }
        }
    }
}
