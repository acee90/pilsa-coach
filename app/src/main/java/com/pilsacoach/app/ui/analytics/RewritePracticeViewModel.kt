package com.pilsacoach.app.ui.analytics

import android.graphics.Typeface
import androidx.compose.ui.unit.IntSize
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.database.RewriteTargetRecord
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeEraser
import com.pilsacoach.app.core.ink.StrokePointExtractor
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.InvalidInputFlag
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.core.skeleton.GlyphGuideRepository
import com.pilsacoach.app.core.skeleton.NormalizedPoint
import com.pilsacoach.app.ui.theme.InkPrimary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.min

data class RewriteItemOutcome(
    val targetChar: String,
    val originalScore: Float,
    val previousBestScore: Float,
    val newScore: Float,
    val isNewBest: Boolean,
)

data class RewritePracticeUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val targets: List<RewriteTargetRecord> = emptyList(),
    val currentIndex: Int = 0,
    val currentFont: FontProfileEntity? = null,
    val currentGuide: GlyphGuideData? = null,
    val currentTypeface: Typeface? = null,
    val preferences: UserPreferences = UserPreferences(),
    val writingSlot: CellSlot? = null,
    val strokes: List<Stroke> = emptyList(),
    val isManualEraserMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val liveResult: CharacterScoreResult? = null,
    val livePolylines: List<List<NormalizedPoint>> = emptyList(),
    val liveBrushRatio: Float = 0.04f,
    val isSaving: Boolean = false,
    val noticeMessage: String? = null,
    val savedOutcomes: List<RewriteItemOutcome> = emptyList(),
    val isCompleted: Boolean = false,
) {
    val currentTarget: RewriteTargetRecord?
        get() = targets.getOrNull(currentIndex)

    val isLastItem: Boolean
        get() = targets.isNotEmpty() && currentIndex >= targets.lastIndex

    val hasMultipleTargets: Boolean
        get() = targets.size > 1
}

@HiltViewModel
class RewritePracticeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val fontRepository: FontRepository,
    private val typefaceResolver: FallbackTypefaceResolver,
    private val guideRepository: GlyphGuideRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val requestedAttemptIds: List<Long> = savedStateHandle.get<String>("attemptIds")
        .orEmpty()
        .split(",")
        .mapNotNull { it.trim().toLongOrNull() }
        .filter { it > 0L }
        .distinct()

    private val _uiState = MutableStateFlow(RewritePracticeUiState())
    val uiState: StateFlow<RewritePracticeUiState> = _uiState.asStateFlow()

    private val _currentBrush = MutableStateFlow(
        PilsaBrushFactory.createBrush(brushSizePx = 8f, stabilizationRatio = 0.45f, color = InkPrimary),
    )
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()

    private val history = mutableListOf<List<Stroke>>(emptyList())
    private var historyIndex = 0
    private val eraser = StrokeEraser(eraserPaddingPx = 12f)
    private val flowStartMillis = System.currentTimeMillis()
    private var density = 2f
    private var pxPerMm = 6f
    private var canvasSize = IntSize.Zero
    private var rewriteSessionId: Long? = null
    private var strokeVersion = 0
    private var liveResultVersion = -1
    private var liveScoreJob: Job? = null
    private var hasWrittenWithPen = false

    private val currentBrushSizePx: Float
        get() = _uiState.value.preferences.penWidthMm * pxPerMm

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
                rebuildBrush(prefs)
            }
        }

        viewModelScope.launch {
            fontRepository.ensureSeeded()
            if (requestedAttemptIds.isEmpty()) {
                _uiState.update {
                    it.copy(isLoading = false, loadError = "고쳐 쓸 글자 기록이 선택되지 않았어요.")
                }
                return@launch
            }
            val loaded = sessionRepository.getRewriteTargets(requestedAttemptIds)
            if (loaded.isEmpty()) {
                _uiState.update {
                    it.copy(isLoading = false, loadError = "고쳐 쓸 글자 기록을 찾지 못했어요.")
                }
                return@launch
            }
            _uiState.update {
                it.copy(isLoading = false, targets = loaded, currentIndex = 0)
            }
            loadTargetResources(loaded.first())
            rebuildWritingSlot()
        }
    }

    fun onDisplayMetricsChanged(newDensity: Float, newPxPerMm: Float) {
        if (newDensity <= 0f || newPxPerMm <= 0f || (newDensity == density && newPxPerMm == pxPerMm)) return
        density = newDensity
        pxPerMm = newPxPerMm
        rebuildBrush(_uiState.value.preferences)
        rebuildWritingSlot()
    }

    fun onCanvasSizeChanged(size: IntSize) {
        if (size == canvasSize || size.width <= 0 || size.height <= 0) return
        canvasSize = size
        rebuildWritingSlot()
    }

    fun getCurrentBrush(): Brush = _currentBrush.value

    fun toggleEraserMode() {
        _uiState.update { it.copy(isManualEraserMode = !it.isManualEraserMode) }
    }

    fun onStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        hasWrittenWithPen = true
        val current = history.getOrElse(historyIndex) { emptyList() }
        clearNotice()
        onStrokesMutated(current + finished, commitToHistory = true)
    }

    fun startErase() = eraser.startErase()
    fun endErase() = eraser.endErase()

    fun eraseAt(x: Float, y: Float): Boolean {
        val current = history.getOrElse(historyIndex) { emptyList() }
        val updated = eraser.eraseAt(x, y, current)
        return if (updated.size != current.size) {
            clearNotice()
            onStrokesMutated(updated, commitToHistory = true)
            true
        } else {
            false
        }
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        clearNotice()
        onStrokesMutated(history[historyIndex], commitToHistory = false)
    }

    fun redo() {
        if (historyIndex >= history.lastIndex) return
        historyIndex++
        clearNotice()
        onStrokesMutated(history[historyIndex], commitToHistory = false)
    }

    fun clearCanvas() {
        liveScoreJob?.cancel()
        strokeVersion++
        liveResultVersion = -1
        val current = history.getOrElse(historyIndex) { emptyList() }
        _uiState.update {
            it.copy(
                liveResult = null,
                livePolylines = emptyList(),
                noticeMessage = null,
            )
        }
        if (current.isNotEmpty()) {
            commitStrokes(emptyList())
        }
    }

    fun onFingerTouchRejected() {
        if (hasWrittenWithPen) return
        _uiState.update {
            it.copy(noticeMessage = "S펜으로 필기해 주세요 · 손가락 테스트는 설정에서 켤 수 있어요")
        }
    }

    fun skipCurrent() {
        val state = _uiState.value
        if (state.isSaving || state.isCompleted) return
        advanceOrComplete()
    }

    fun saveCurrentAndContinue() {
        val state = _uiState.value
        if (state.isSaving || state.isCompleted || state.isLoading) return
        val target = state.currentTarget ?: return
        val slot = state.writingSlot ?: return
        val font = state.currentFont ?: return
        val targetChar = target.original.targetChar.firstOrNull() ?: return

        if (state.strokes.isEmpty()) {
            _uiState.update { it.copy(noticeMessage = "글씨를 먼저 써 주세요.") }
            return
        }

        liveScoreJob?.cancel()
        _uiState.update { it.copy(isSaving = true, noticeMessage = null) }
        viewModelScope.launch {
            try {
                val guide = state.currentGuide ?: guideRepository.getGuide(font, targetChar).guide
                val (result, polylines) = if (state.liveResult != null && liveResultVersion == strokeVersion) {
                    state.liveResult to state.livePolylines
                } else {
                    withContext(Dispatchers.Default) {
                        val pts = StrokePointExtractor.extractNormalizedPolylines(state.strokes, slot.rect)
                        val scored = ScoringEngine.scoreCharacter(
                            targetChar = targetChar,
                            guide = guide,
                            userPolylines = pts,
                            expectedBaselineY = null,
                        )
                        scored to pts
                    }
                }

                if (result.invalidFlag == InvalidInputFlag.EMPTY_CELL) {
                    _uiState.update { it.copy(isSaving = false, noticeMessage = "글씨를 먼저 써 주세요.") }
                    return@launch
                }

                val elapsed = (System.currentTimeMillis() - flowStartMillis).coerceAtLeast(0L)
                val outcome = sessionRepository.saveRewriteAttempt(
                    existingSessionId = rewriteSessionId,
                    sourceAttemptId = target.original.id,
                    fontId = font.id,
                    targetChar = target.original.targetChar,
                    strokes = state.strokes,
                    cellRect = slot.rect,
                    brushSizePx = currentBrushSizePx,
                    result = result,
                    elapsedMillis = elapsed,
                )
                rewriteSessionId = outcome.sessionId

                val itemOutcome = RewriteItemOutcome(
                    targetChar = target.original.targetChar,
                    originalScore = target.original.scoreTotal,
                    previousBestScore = outcome.previousBestScore,
                    newScore = outcome.newScore,
                    isNewBest = outcome.isNewBest,
                )
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        liveResult = result,
                        livePolylines = polylines,
                        savedOutcomes = it.savedOutcomes + itemOutcome,
                    )
                }
                advanceOrComplete()
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, noticeMessage = "저장에 실패했어요. 다시 한 번 눌러 주세요.")
                }
            }
        }
    }

    private fun advanceOrComplete() {
        val state = _uiState.value
        val nextIndex = state.currentIndex + 1
        resetInk()
        if (nextIndex >= state.targets.size) {
            _uiState.update { it.copy(isCompleted = true) }
        } else {
            val nextTarget = state.targets[nextIndex]
            _uiState.update {
                it.copy(
                    currentIndex = nextIndex,
                    noticeMessage = null,
                    isManualEraserMode = false,
                )
            }
            rebuildWritingSlot()
            viewModelScope.launch {
                loadTargetResources(nextTarget)
            }
        }
    }

    private suspend fun loadTargetResources(target: RewriteTargetRecord) {
        val font = fontRepository.getById(target.original.fontId) ?: fontRepository.getSelectedFont()
        val ch = target.original.targetChar.firstOrNull()
        val guide = if (ch != null) {
            withContext(Dispatchers.IO) { guideRepository.getGuide(font, ch).guide }
        } else {
            null
        }
        val tf = if (ch != null) {
            withContext(Dispatchers.IO) { typefaceResolver.resolveForGlyph(font, ch).typeface }
        } else {
            null
        }
        _uiState.update {
            it.copy(
                currentFont = font,
                currentGuide = guide,
                currentTypeface = tf,
            )
        }
    }

    private fun rebuildWritingSlot() {
        val target = _uiState.value.currentTarget ?: return
        val ch = target.original.targetChar.firstOrNull() ?: return
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return

        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val maxSide = 260f * density
        val fitLimit = min(w - 24f * density, h - 24f * density).coerceAtLeast(80f * density)
        val cellSide = min(w * 0.62f, h * 0.68f).coerceIn(min(140f * density, fitLimit), min(maxSide, fitLimit))
        val left = (w - cellSide) * 0.5f
        val top = ((h - cellSide) * 0.38f).coerceIn(8f * density, (h - cellSide - 8f * density).coerceAtLeast(8f * density))

        val slot = CellSlot(
            index = 0,
            row = 0,
            col = 0,
            targetChar = ch,
            cellStage = CellStage.BLANK,
            rect = CellRect(left, top, left + cellSide, top + cellSide),
            cardIndex = 0,
            guideAlpha = 0f,
        )
        _uiState.update { it.copy(writingSlot = slot) }
    }

    private fun rebuildBrush(prefs: UserPreferences) {
        _currentBrush.value = PilsaBrushFactory.createBrush(
            brushSizePx = prefs.penWidthMm * pxPerMm,
            stabilizationRatio = prefs.stabilizationRatio,
            color = InkPrimary,
        )
    }

    private fun onStrokesMutated(newStrokes: List<Stroke>, commitToHistory: Boolean) {
        strokeVersion++
        liveScoreJob?.cancel()
        if (commitToHistory) {
            commitStrokes(newStrokes)
        } else {
            applyStrokesSnapshot(newStrokes)
        }
        if (newStrokes.isEmpty()) {
            liveResultVersion = -1
            _uiState.update { it.copy(liveResult = null, livePolylines = emptyList()) }
        } else {
            scheduleLiveScoring()
        }
    }

    private fun scheduleLiveScoring() {
        liveScoreJob?.cancel()
        val targetVersion = strokeVersion
        liveScoreJob = viewModelScope.launch {
            delay(LIVE_SCORE_DEBOUNCE_MS)
            val state = _uiState.value
            val slot = state.writingSlot ?: return@launch
            val target = state.currentTarget ?: return@launch
            val font = state.currentFont ?: return@launch
            val ch = target.original.targetChar.firstOrNull() ?: return@launch
            if (state.strokes.isEmpty()) return@launch

            val guide = state.currentGuide ?: guideRepository.getGuide(font, ch).guide
            val (scored, polylines) = withContext(Dispatchers.Default) {
                val pts = StrokePointExtractor.extractNormalizedPolylines(state.strokes, slot.rect)
                val result = ScoringEngine.scoreCharacter(
                    targetChar = ch,
                    guide = guide,
                    userPolylines = pts,
                    expectedBaselineY = null,
                )
                result to pts
            }
            if (targetVersion != strokeVersion) return@launch
            liveResultVersion = targetVersion
            _uiState.update {
                it.copy(
                    liveResult = scored,
                    livePolylines = polylines,
                    liveBrushRatio = (currentBrushSizePx / slot.rect.width.coerceAtLeast(1f)).coerceIn(0.01f, 0.12f),
                )
            }
        }
    }

    private fun resetInk() {
        liveScoreJob?.cancel()
        strokeVersion++
        liveResultVersion = -1
        history.clear()
        history.add(emptyList())
        historyIndex = 0
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                canUndo = false,
                canRedo = false,
                liveResult = null,
                livePolylines = emptyList(),
            )
        }
    }

    private fun commitStrokes(newStrokes: List<Stroke>) {
        if (historyIndex < history.lastIndex) {
            history.subList(historyIndex + 1, history.size).clear()
        }
        history.add(newStrokes)
        historyIndex++
        while (history.size > 50) {
            history.removeAt(0)
            historyIndex--
        }
        applyStrokesSnapshot(newStrokes)
    }

    private fun applyStrokesSnapshot(strokes: List<Stroke>) {
        _uiState.update {
            it.copy(
                strokes = strokes,
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.lastIndex,
            )
        }
    }

    private fun clearNotice() {
        if (_uiState.value.noticeMessage != null) {
            _uiState.update { it.copy(noticeMessage = null) }
        }
    }

    companion object {
        private const val LIVE_SCORE_DEBOUNCE_MS = 550L
    }
}
