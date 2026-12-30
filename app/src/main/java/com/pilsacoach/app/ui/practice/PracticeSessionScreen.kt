package com.pilsacoach.app.ui.practice

import android.util.DisplayMetrics
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.ink.PracticeDrawingSurface
import com.pilsacoach.app.ui.theme.CanvasPaper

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
    val metrics = LocalContext.current.resources.displayMetrics

    LaunchedEffect(density.density, metrics.xdpi) {
        viewModel.onDisplayMetricsChanged(density.density, pxPerMm(metrics))
    }
    LaunchedEffect(uiState.completedReportSessionId) {
        uiState.completedReportSessionId?.let { sid ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onSessionCompleted(sid)
        }
    }

    fun requestExit() {
        viewModel.persistElapsedTime()
        onExitToHome()
    }

    BackHandler { requestExit() }
    DisposableEffect(Unit) {
        onDispose { viewModel.persistElapsedTime() }
    }

    val actions = remember(viewModel) {
        PracticeActions(
            onFrameSize = viewModel::onFrameSizeChanged,
            onSettingsOpened = viewModel::onSettingsOpened,
            onExit = ::requestExit,
            onNext = viewModel::nextPageOrFinish,
            onWarmupStep = viewModel::completeWarmupStep,
            onPrevious = viewModel::previousPage,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onToggleEraser = viewModel::toggleEraserMode,
            onEraseLastChar = viewModel::eraseLastWrittenSlot,
            onClearPage = viewModel::clearCanvas,
            onPaper = viewModel::setPaperType,
            onToolPosition = viewModel::setToolPosition,
            onCellSize = viewModel::setPracticeCellSize,
            onFont = viewModel::selectFont,
            onGuideMode = viewModel::setGuideMode,
            onGuideOpacity = viewModel::setGuideOpacity,
            onGridType = viewModel::setGridType,
            onPenWidth = viewModel::setPenWidthMm,
            onStabilization = viewModel::setStabilizationRatio,
            onApplySettings = viewModel::applyPracticeSettings,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasPaper)
            .safeDrawingPadding(),
    ) {
        val error = uiState.loadError
        when {
            error != null -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(error, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onExitToHome) { Text("홈으로 돌아가기") }
            }
            uiState.isLoadingSession -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Text(
                    text = "연습 세션을 준비하고 있어요...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            else -> PracticeSessionLayout(uiState, actions, pxPerMm(metrics)) { canvasModifier, interactive ->
                PracticeDrawingSurface(
                    slots = uiState.slots,
                    glyphGuides = uiState.glyphGuides,
                    fallbackTypefaces = uiState.fallbackTypefaces,
                    strokes = uiState.strokes,
                    currentBrush = currentBrush,
                    brushSizePx = uiState.preferences.penWidthMm * pxPerMm(metrics),
                    guideMode = uiState.preferences.guideMode,
                    guideOpacity = uiState.preferences.guideOpacity,
                    gridType = uiState.preferences.gridType,
                    isSentenceMode = false,
                    fadedSlotIndices = uiState.fadedSlotIndices,
                    isManualEraserMode = uiState.isManualEraserMode,
                    allowFingerForTesting = uiState.preferences.allowFingerTesting,
                    onCanvasSizeChanged = {},
                    onGetNextBrush = viewModel::getCurrentBrush,
                    onStrokesFinished = viewModel::onStrokesFinished,
                    onCellStrokeStarted = viewModel::onCellStrokeStarted,
                    onEraseStart = viewModel::startErase,
                    onEraseAt = viewModel::eraseAt,
                    onEraseEnd = viewModel::endErase,
                    warmupPattern = uiState.currentWarmupPattern,
                    onFingerRejected = viewModel::onFingerTouchRejected,
                    grids = uiState.page?.grids.orEmpty(),
                    paper = uiState.preferences.paperType,
                    pinnedGlyphs = uiState.pinnedGlyphs,
                    interactive = interactive,
                    modifier = canvasModifier,
                )
            }
        }
    }
}

/** 실제 칸 크기와 펜 굵기(mm)를 맞추기 위한 환산값. 기기가 보고한 물리 dpi가 비정상적이면 표준 밀도를 쓴다. */
internal fun pxPerMm(metrics: DisplayMetrics): Float {
    val nominal = metrics.density * DisplayMetrics.DENSITY_DEFAULT
    val physical = metrics.xdpi
    val dpi = if (physical in nominal * 0.75f..nominal * 1.33f) physical else nominal
    return dpi / 25.4f
}
