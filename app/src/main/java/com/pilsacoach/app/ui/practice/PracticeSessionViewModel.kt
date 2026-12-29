package com.pilsacoach.app.ui.practice

import android.graphics.Typeface
import androidx.compose.ui.unit.IntSize
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.curriculum.WarmupPattern
import com.pilsacoach.app.core.database.GradedSlotRecord
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.ink.CellLayoutCalculator
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellSlotMapper
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeEraser
import com.pilsacoach.app.core.ink.StrokePointExtractor
import com.pilsacoach.app.core.scoring.InvalidInputFlag
import com.pilsacoach.app.core.scoring.PointResampler
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.scoring.WeakOverlay
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.core.skeleton.GlyphGuideRepository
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

enum class SessionNoticeTone {
    INFO,
    POSITIVE,
    WARNING,
}

data class PracticeSessionUiState(
    val isLoadingSession: Boolean = true,
    val sessionId: Long = -1L,
    val sessionType: String = "DAILY_MIX",
    val cards: List<SessionCard> = emptyList(),
    val cardIndex: Int = 0,
    val warmupPatternIndex: Int = 0,
    val warmupCompleted: Boolean = false,
    val fonts: List<FontProfileEntity> = emptyList(),
    val selectedFont: FontProfileEntity? = null,
    val preferences: UserPreferences = UserPreferences(),
    val slots: List<CellSlot> = emptyList(),
    val glyphGuides: Map<Char, GlyphGuideData> = emptyMap(),
    val fallbackTypefaces: Map<Char, Typeface> = emptyMap(),
    val hasFallbackGlyph: Boolean = false,
    val isLoadingGuide: Boolean = false,
    val strokes: List<Stroke> = emptyList(),
    val fadedSlotIndices: Set<Int> = emptySet(),
    val isManualEraserMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isGrading: Boolean = false,
    val gradingSummary: GradingSummary? = null,
    val weakOverlays: Map<Int, WeakOverlay> = emptyMap(),
    val noticeMessage: String? = null,
    val noticeTone: SessionNoticeTone = SessionNoticeTone.INFO,
    val comboCount: Int = 0,
    val completedReportSessionId: Long? = null,
    val loadError: String? = null,
) {
    val currentCard: SessionCard?
        get() = cards.getOrNull(cardIndex)

    val currentWarmupPattern: WarmupPattern?
        get() {
            val card = currentCard as? SessionCard.WarmupCard ?: return null
            return card.patterns.getOrNull(warmupPatternIndex) ?: card.patterns.firstOrNull()
        }

    val isLastWarmupPattern: Boolean
        get() {
            val card = currentCard as? SessionCard.WarmupCard ?: return false
            return warmupPatternIndex >= card.patterns.lastIndex
        }

    val currentStructureTag: String?
        get() = when (val card = currentCard) {
            is SessionCard.WarmupCard -> "워밍업"
            is SessionCard.SingleCharCard -> {
                HangulDecomposer.decompose(card.targetChar.first())?.structureType?.displayName
            }
            is SessionCard.WordCard -> "단어 · ${card.word.length}칸"
            is SessionCard.SentenceCard -> if (card.source.isNotBlank()) card.source else "줄노트 문장"
            null -> null
        }
}

@HiltViewModel
class PracticeSessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val fontRepository: FontRepository,
    private val typefaceResolver: FallbackTypefaceResolver,
    private val guideRepository: GlyphGuideRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val sessionId: Long = savedStateHandle.get<Long>("sessionId") ?: -1L

    private val _uiState = MutableStateFlow(PracticeSessionUiState(sessionId = sessionId))
    val uiState: StateFlow<PracticeSessionUiState> = _uiState.asStateFlow()

    private val history = mutableListOf<List<Stroke>>(emptyList())
    private var historyIndex = 0
    private val eraser = StrokeEraser()
    private val sessionStartMillis = System.currentTimeMillis()
    private var baseElapsedMillis = 0L
    private var canvasSize: IntSize = IntSize.Zero
    private var density: Float = 2f
    private var currentBrushSizePx: Float = UserPreferences.DEFAULT_BRUSH_SIZE_DP * density
    private var gradingEventSeq = 0L
    private var liveScoreJob: Job? = null
    private var cardVersion = 0L
    private var cardPersisted = false
    private var lastEvaluation: CardEvaluation? = null
    private var lastEvaluationVersion = -1L
    private var isTransitioning = false
    private var sessionFontInitialized = false
    private var activeFontId: String? = null

    private val _currentBrush = MutableStateFlow(
        PilsaBrushFactory.createBrush(currentBrushSizePx, UserPreferences.DEFAULT_STABILIZATION_RATIO, InkPrimary),
    )
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()
    fun getCurrentBrush(): Brush = _currentBrush.value

    init {
        viewModelScope.launch {
            fontRepository.ensureSeeded()
            fontRepository.fonts.collect { fonts ->
                _uiState.update { state ->
                    val resolvedSelected = if (sessionFontInitialized && activeFontId != null) {
                        fonts.firstOrNull { it.id == activeFontId } ?: state.selectedFont
                    } else {
                        fonts.firstOrNull { it.isSelected } ?: fonts.firstOrNull()
                    }
                    state.copy(fonts = fonts, selectedFont = resolvedSelected)
                }
            }
        }

        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
                rebuildBrush(prefs)
            }
        }

        viewModelScope.launch {
            val loaded = sessionRepository.getSession(sessionId)
            if (loaded == null || loaded.cards.isEmpty()) {
                _uiState.update {
                    it.copy(isLoadingSession = false, loadError = "세션을 불러오지 못했어요.")
                }
                return@launch
            }
            baseElapsedMillis = loaded.entity.elapsedMillis
            val startIndex = loaded.entity.currentCardIndex.coerceIn(0, loaded.cards.lastIndex)
            val font = fontRepository.getById(loaded.entity.fontId) ?: fontRepository.getSelectedFont()
            activeFontId = font.id
            sessionFontInitialized = true
            _uiState.update {
                it.copy(
                    isLoadingSession = false,
                    sessionType = loaded.entity.sessionType,
                    cards = loaded.cards,
                    cardIndex = startIndex,
                    selectedFont = font,
                )
            }
            recomputeSlots()
            loadGuidesAndPrefetch(font)
        }
    }

    fun onDensityChanged(newDensity: Float) {
        if (newDensity <= 0f || newDensity == density) return
        density = newDensity
        rebuildBrush(_uiState.value.preferences)
        recomputeSlots()
    }

    fun onCanvasSizeChanged(size: IntSize) {
        if (size == canvasSize || size.width <= 0 || size.height <= 0) return
        canvasSize = size
        recomputeSlots()
    }

    fun selectFont(fontId: String) {
        activeFontId = fontId
        sessionFontInitialized = true
        val matched = _uiState.value.fonts.firstOrNull { it.id == fontId }
        if (matched != null) {
            _uiState.update { it.copy(selectedFont = matched) }
            if (_uiState.value.cards.isNotEmpty()) {
                loadGuidesAndPrefetch(matched)
            }
        }
        viewModelScope.launch {
            fontRepository.selectFont(fontId)
            if (matched == null) {
                val resolved = fontRepository.getById(fontId) ?: return@launch
                _uiState.update { it.copy(selectedFont = resolved) }
                if (_uiState.value.cards.isNotEmpty()) {
                    loadGuidesAndPrefetch(resolved)
                }
            }
        }
    }

    fun setBrushSizeDp(value: Float) {
        viewModelScope.launch { preferencesRepository.setBrushSizeDp(value) }
    }

    fun setStabilizationRatio(value: Float) {
        viewModelScope.launch { preferencesRepository.setStabilizationRatio(value) }
    }

    fun setGuideMode(mode: GuideMode) {
        viewModelScope.launch { preferencesRepository.setGuideMode(mode) }
    }

    fun setGuideOpacity(opacity: Float) {
        viewModelScope.launch { preferencesRepository.setGuideOpacity(opacity) }
    }

    fun setGridType(gridType: GridType) {
        viewModelScope.launch { preferencesRepository.setGridType(gridType) }
    }

    fun toggleEraserMode() {
        _uiState.update { it.copy(isManualEraserMode = !it.isManualEraserMode) }
    }

    fun onCellStrokeStarted(slotIndex: Int) {
        liveScoreJob?.cancel()
        val slot = _uiState.value.slots.firstOrNull { it.index == slotIndex } ?: return
        if (slot.cellStage == CellStage.FADE && slotIndex !in _uiState.value.fadedSlotIndices) {
            _uiState.update { it.copy(fadedSlotIndices = it.fadedSlotIndices + slotIndex) }
        }
    }

    fun onStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        val current = history.getOrElse(historyIndex) { emptyList() }
        clearNoticeOnly()
        onStrokesMutated(current + finished, commitToHistory = true, debounceMs = LIVE_PREVIEW_DEBOUNCE_MS)
    }

    fun startErase() = eraser.startErase()
    fun endErase() = eraser.endErase()

    fun eraseAt(x: Float, y: Float): Boolean {
        val current = history.getOrElse(historyIndex) { emptyList() }
        val updated = eraser.eraseAt(x, y, current)
        return if (updated.size != current.size) {
            clearNoticeOnly()
            onStrokesMutated(updated, commitToHistory = true, debounceMs = QUICK_PREVIEW_DEBOUNCE_MS)
            true
        } else {
            false
        }
    }

    /**
     * 가장 최근에 획을 작성한 글자 칸의 획만 한 번에 지운다 (Undo로 복원 가능).
     */
    fun eraseLastWrittenSlot() {
        val state = _uiState.value
        if (state.isLoadingSession || state.strokes.isEmpty()) return
        if (state.currentCard is SessionCard.WarmupCard || state.slots.isEmpty()) {
            clearCanvas()
            return
        }
        val mappedSlotIndices = state.strokes.map { stroke ->
            val box = stroke.shape.computeBoundingBox() ?: return@map null
            CellSlotMapper.mapStrokeToSlot(CellRect(box.xMin, box.yMin, box.xMax, box.yMax), state.slots)?.index
        }
        val lastSlotIndex = mappedSlotIndices.lastOrNull { it != null }
        if (lastSlotIndex == null) {
            clearCanvas()
            return
        }
        val updated = state.strokes.filterIndexed { idx, _ -> mappedSlotIndices[idx] != lastSlotIndex }
        _uiState.update {
            it.copy(
                fadedSlotIndices = it.fadedSlotIndices - lastSlotIndex,
                noticeMessage = null,
            )
        }
        onStrokesMutated(updated, commitToHistory = true, debounceMs = QUICK_PREVIEW_DEBOUNCE_MS)
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        clearNoticeOnly()
        onStrokesMutated(history[historyIndex], commitToHistory = false, debounceMs = QUICK_PREVIEW_DEBOUNCE_MS)
    }

    fun redo() {
        if (historyIndex >= history.lastIndex) return
        historyIndex++
        clearNoticeOnly()
        onStrokesMutated(history[historyIndex], commitToHistory = false, debounceMs = QUICK_PREVIEW_DEBOUNCE_MS)
    }

    fun clearCanvas() {
        liveScoreJob?.cancel()
        cardVersion++
        cardPersisted = false
        val current = history.getOrElse(historyIndex) { emptyList() }
        _uiState.update {
            it.copy(
                fadedSlotIndices = emptySet(),
                isGrading = false,
                gradingSummary = null,
                weakOverlays = emptyMap(),
                noticeMessage = null,
                warmupCompleted = false,
            )
        }
        if (current.isNotEmpty()) {
            commitStrokes(emptyList())
        }
    }

    fun completeWarmupStep() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty()) return
        if (state.currentCard !is SessionCard.WarmupCard) return
        if (state.warmupCompleted) {
            nextCardOrFinish()
            return
        }
        if (state.strokes.isEmpty()) {
            _uiState.update {
                it.copy(
                    noticeMessage = "가이드 선을 따라 한 번 이상 그어보세요.",
                    noticeTone = SessionNoticeTone.WARNING,
                )
            }
            return
        }
        if (!state.isLastWarmupPattern) {
            _uiState.update {
                it.copy(
                    warmupPatternIndex = it.warmupPatternIndex + 1,
                    warmupCompleted = false,
                    noticeMessage = "좋아요! 다음 선도 가볍게 그어보세요.",
                    noticeTone = SessionNoticeTone.POSITIVE,
                )
            }
            resetStrokes()
        } else {
            _uiState.update {
                it.copy(
                    warmupCompleted = true,
                    noticeMessage = "워밍업이 끝났어요! '본격 연습 시작'을 눌러 이어가세요.",
                    noticeTone = SessionNoticeTone.POSITIVE,
                )
            }
        }
    }

    fun onFingerTouchRejected() {
        _uiState.update {
            it.copy(
                noticeMessage = "S펜으로 필기해 주세요 · 손가락 테스트는 설정에서 켤 수 있어요",
                noticeTone = SessionNoticeTone.INFO,
            )
        }
    }

    /**
     * 현재 카드의 미저장 결과를 비동기로 Room/EMA(+디버그 텔레메트리)에 남기고 진행 시간을 저장한다.
     * 화면 이탈 시 호출되므로 ViewModel 종료 후에도 살아남는 Repository backgroundScope를 사용한다.
     */
    fun persistElapsedTime() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty() || sessionId <= 0L) return
        val elapsed = baseElapsedMillis + (System.currentTimeMillis() - sessionStartMillis)
        sessionRepository.persistProgressAsync(sessionId, state.cardIndex, elapsed)
        if (!cardPersisted && state.currentCard !is SessionCard.WarmupCard && state.strokes.isNotEmpty()) {
            val font = state.selectedFont ?: return
            cardPersisted = true
            val snapshotState = state
            val cardIdx = state.cardIndex
            val cachedRecords = lastEvaluationIfCurrent()?.records
            if (cachedRecords != null && cachedRecords.isNotEmpty()) {
                sessionRepository.saveCardAttemptsAndEmaAsync(sessionId, cardIdx, cachedRecords)
            } else {
                val sid = sessionId
                viewModelScope.launch {
                    val eval = evaluateCard(snapshotState, font, isLivePreview = false) ?: return@launch
                    sessionRepository.saveCardAttemptsAndEmaAsync(sid, cardIdx, eval.records)
                }
            }
        }
    }

    fun previousCard() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty() || state.cardIndex <= 0 || isTransitioning) return
        isTransitioning = true
        liveScoreJob?.cancel()
        val prevIdx = state.cardIndex - 1
        val elapsed = baseElapsedMillis + (System.currentTimeMillis() - sessionStartMillis)
        viewModelScope.launch {
            try {
                persistCurrentCardIfNeeded(state, updateCombo = false)
                sessionRepository.advanceCardIndex(sessionId, prevIdx, elapsed)
                switchToCard(prevIdx, state.selectedFont)
            } finally {
                isTransitioning = false
            }
        }
    }

    fun nextCardOrFinish() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty() || isTransitioning) return
        isTransitioning = true
        liveScoreJob?.cancel()
        val elapsed = baseElapsedMillis + (System.currentTimeMillis() - sessionStartMillis)
        viewModelScope.launch {
            try {
                persistCurrentCardIfNeeded(state, updateCombo = true)
                if (state.cardIndex < state.cards.lastIndex) {
                    val nextIdx = state.cardIndex + 1
                    sessionRepository.advanceCardIndex(sessionId, nextIdx, elapsed)
                    switchToCard(nextIdx, state.selectedFont)
                } else {
                    sessionRepository.completeSession(sessionId, elapsed)
                    _uiState.update { it.copy(completedReportSessionId = sessionId) }
                }
            } finally {
                isTransitioning = false
            }
        }
    }

    private fun switchToCard(targetIndex: Int, font: FontProfileEntity?) {
        cardVersion++
        cardPersisted = false
        lastEvaluation = null
        lastEvaluationVersion = -1L
        _uiState.update {
            it.copy(
                cardIndex = targetIndex,
                warmupPatternIndex = 0,
                warmupCompleted = false,
                fadedSlotIndices = emptySet(),
                isGrading = false,
                gradingSummary = null,
                weakOverlays = emptyMap(),
                noticeMessage = null,
            )
        }
        resetStrokes()
        recomputeSlots()
        font?.let { loadGuidesAndPrefetch(it) }
    }

    private suspend fun persistCurrentCardIfNeeded(
        state: PracticeSessionUiState,
        updateCombo: Boolean,
    ) {
        val card = state.currentCard ?: return
        if (card is SessionCard.WarmupCard || state.strokes.isEmpty() || cardPersisted) return
        val font = state.selectedFont ?: return
        val eval = lastEvaluationIfCurrent() ?: evaluateCard(state, font, isLivePreview = false) ?: return
        cardPersisted = true
        sessionRepository.saveCardAttemptsAndEma(
            sessionId = sessionId,
            cardIndex = state.cardIndex,
            records = eval.records,
        )
        if (updateCombo) {
            val result = eval.summary.primaryResult
            val nextCombo = if (!result.shouldSuggestRetry && result.scoreTotal >= 75f) {
                state.comboCount + 1
            } else {
                0
            }
            _uiState.update { it.copy(comboCount = nextCombo) }
        }
    }

    private fun onStrokesMutated(
        newStrokes: List<Stroke>,
        commitToHistory: Boolean,
        debounceMs: Long,
    ) {
        cardVersion++
        cardPersisted = false
        lastEvaluation = null
        lastEvaluationVersion = -1L
        liveScoreJob?.cancel()
        if (commitToHistory) {
            commitStrokes(newStrokes)
        } else {
            applyStrokesSnapshot(newStrokes)
        }
        if (newStrokes.isEmpty()) {
            _uiState.update {
                it.copy(
                    isGrading = false,
                    gradingSummary = null,
                    weakOverlays = emptyMap(),
                    noticeMessage = null,
                )
            }
        } else if (_uiState.value.currentCard !is SessionCard.WarmupCard) {
            scheduleLiveScoring(debounceMs)
        }
    }

    private fun scheduleLiveScoring(debounceMs: Long) {
        liveScoreJob?.cancel()
        val targetVersion = cardVersion
        liveScoreJob = viewModelScope.launch {
            delay(debounceMs)
            val state = _uiState.value
            val card = state.currentCard
            if (state.isLoadingSession || card == null || card is SessionCard.WarmupCard || state.strokes.isEmpty()) {
                return@launch
            }
            val font = state.selectedFont ?: return@launch
            _uiState.update { it.copy(isGrading = true) }
            val eval = evaluateCard(state, font, isLivePreview = true)
            if (targetVersion != cardVersion) return@launch
            if (eval == null) {
                _uiState.update {
                    it.copy(
                        isGrading = false,
                        gradingSummary = null,
                        weakOverlays = emptyMap(),
                    )
                }
                return@launch
            }
            lastEvaluation = eval
            lastEvaluationVersion = targetVersion
            _uiState.update {
                it.copy(
                    isGrading = false,
                    gradingSummary = eval.summary,
                    weakOverlays = eval.overlays,
                )
            }
        }
    }

    private suspend fun evaluateCard(
        state: PracticeSessionUiState,
        font: FontProfileEntity,
        isLivePreview: Boolean,
    ): CardEvaluation? {
        val card = state.currentCard ?: return null
        val writableSlots = state.slots.filter { it.isWritable }
        val strokesBySlot = groupStrokesBySlot(state.strokes, state.slots)
        if (writableSlots.isEmpty() || strokesBySlot.isEmpty()) return null

        val guideMap = HashMap<Char, GlyphGuideData>(state.glyphGuides)
        for (slot in writableSlots) {
            if (strokesBySlot[slot.index].isNullOrEmpty()) continue
            if (slot.targetChar !in guideMap) {
                guideMap[slot.targetChar] = guideRepository.getGuide(font, slot.targetChar).guide
            }
        }

        val brushPx = currentBrushSizePx
        return withContext(Dispatchers.Default) {
            val gradedRecords = ArrayList<GradedSlotRecord>()
            val overlays = HashMap<Int, WeakOverlay>()
            val rowBounds = HashMap<Int, MutableList<CellRect>>()
            var guideScore: Float? = null
            var fadeScore: Float? = null

            for (slot in writableSlots) {
                val slotStrokes = strokesBySlot[slot.index].orEmpty()
                if (slotStrokes.isEmpty()) continue
                val guide = guideMap[slot.targetChar] ?: continue
                val polylines = StrokePointExtractor.extractNormalizedPolylines(slotStrokes, slot.rect)
                val baselineY = if (card is SessionCard.SentenceCard) 0.86f else null
                val result = ScoringEngine.scoreCharacter(
                    targetChar = slot.targetChar,
                    guide = guide,
                    userPolylines = polylines,
                    expectedBaselineY = baselineY,
                )
                gradedRecords.add(GradedSlotRecord(slot, slotStrokes, brushPx, result))

                if (card is SessionCard.SentenceCard && result.invalidFlag == InvalidInputFlag.NONE) {
                    val pts = PointResampler.resamplePolylines(polylines)
                    if (pts.isNotEmpty()) {
                        rowBounds.getOrPut(slot.row) { ArrayList() }.add(PointResampler.computeBounds(pts))
                    }
                }

                when (slot.cellStage) {
                    CellStage.GUIDE -> guideScore = result.scoreTotal
                    CellStage.FADE -> fadeScore = result.scoreTotal
                    else -> result.weakOverlay?.let { overlays[slot.index] = it }
                }
            }

            if (gradedRecords.isEmpty()) return@withContext null

            val primaryRecord = if (card is SessionCard.SingleCharCard) {
                gradedRecords.firstOrNull { it.slot.cellStage == CellStage.BLANK } ?: gradedRecords.last()
            } else {
                gradedRecords.minByOrNull { it.result.scoreTotal } ?: gradedRecords.first()
            }

            val displayResult = if (card is SessionCard.SingleCharCard) {
                primaryRecord.result
            } else {
                val avgTotal = gradedRecords.map { it.result.scoreTotal }.average().toFloat()
                primaryRecord.result.copy(
                    scoreTotal = avgTotal,
                    scoreAlignment = gradedRecords.map { it.result.scoreAlignment }.average().toFloat(),
                    scoreSize = gradedRecords.map { it.result.scoreSize }.average().toFloat(),
                    scoreSimilarity = gradedRecords.map { it.result.scoreSimilarity }.average().toFloat(),
                    scoreZoneBalance = gradedRecords.map { it.result.scoreZoneBalance }.average().toFloat(),
                    scoreTilt = gradedRecords.map { it.result.scoreTilt }.average().toFloat(),
                    shouldSuggestRetry = avgTotal < ScoringEngine.RETRY_THRESHOLD ||
                        gradedRecords.any { it.result.invalidFlag != InvalidInputFlag.NONE },
                )
            }

            val sentenceMetrics = if (card is SessionCard.SentenceCard && rowBounds.isNotEmpty()) {
                ScoringEngine.scoreSentenceAggregate(rowBounds)
            } else {
                null
            }

            gradingEventSeq++
            CardEvaluation(
                records = gradedRecords,
                summary = GradingSummary(
                    eventId = gradingEventSeq,
                    primaryResult = displayResult,
                    guideScore = guideScore,
                    fadeScore = fadeScore,
                    slotResultsCount = gradedRecords.size,
                    sentenceMetrics = sentenceMetrics,
                    primaryTargetChar = primaryRecord.slot.targetChar,
                    isLivePreview = isLivePreview,
                ),
                overlays = overlays,
            )
        }
    }

    private fun lastEvaluationIfCurrent(): CardEvaluation? =
        if (lastEvaluationVersion == cardVersion) lastEvaluation else null

    private fun clearNoticeOnly() {
        if (_uiState.value.noticeMessage != null) {
            _uiState.update { it.copy(noticeMessage = null) }
        }
    }

    private fun resetStrokes() {
        liveScoreJob?.cancel()
        history.clear()
        history.add(emptyList())
        historyIndex = 0
        _uiState.update { it.copy(strokes = emptyList(), canUndo = false, canRedo = false) }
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

    private fun groupStrokesBySlot(strokes: List<Stroke>, slots: List<CellSlot>): Map<Int, MutableList<Stroke>> {
        val grouped = HashMap<Int, MutableList<Stroke>>()
        for (stroke in strokes) {
            val box = stroke.shape.computeBoundingBox() ?: continue
            val rect = CellRect(box.xMin, box.yMin, box.xMax, box.yMax)
            val slot = CellSlotMapper.mapStrokeToSlot(rect, slots) ?: continue
            grouped.getOrPut(slot.index) { ArrayList() }.add(stroke)
        }
        return grouped
    }

    private fun recomputeSlots() {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val gapPx = 16f * density
        val rowGapPx = 22f * density
        val sidePad = 24f * density

        val newSlots = when (val card = _uiState.value.currentCard) {
            is SessionCard.WarmupCard -> emptyList()
            is SessionCard.SingleCharCard -> CellLayoutCalculator.computeSingleChar3Cell(
                targetChar = card.targetChar.firstOrNull() ?: '가',
                canvasWidth = w,
                canvasHeight = h,
                gapPx = gapPx,
                horizontalPaddingPx = sidePad,
            )
            is SessionCard.WordCard -> CellLayoutCalculator.computeWordLayout(
                word = card.word,
                canvasWidth = w,
                canvasHeight = h,
                gapPx = gapPx * 0.75f,
                horizontalPaddingPx = sidePad,
            )
            is SessionCard.SentenceCard -> CellLayoutCalculator.computeSentenceLayout(
                sentence = card.text,
                canvasWidth = w,
                canvasHeight = h,
                maxCols = 9,
                rowGapPx = rowGapPx,
                horizontalPaddingPx = sidePad,
            )
            null -> emptyList()
        }
        _uiState.update { it.copy(slots = newSlots) }
    }

    private fun loadGuidesAndPrefetch(font: FontProfileEntity) {
        val state = _uiState.value
        val currentChars = charsOfCard(state.currentCard)
        val nextChars = charsOfCard(state.cards.getOrNull(state.cardIndex + 1))

        viewModelScope.launch {
            if (currentChars.isEmpty()) {
                _uiState.update { it.copy(glyphGuides = emptyMap(), fallbackTypefaces = emptyMap(), hasFallbackGlyph = false) }
                if (nextChars.isNotEmpty()) guideRepository.prefetch(font, nextChars)
                return@launch
            }
            _uiState.update { it.copy(isLoadingGuide = true) }
            val guides = HashMap<Char, GlyphGuideData>()
            val typefaces = HashMap<Char, Typeface>()
            var anyFallback = false
            for (ch in currentChars) {
                val resolvedTf = typefaceResolver.resolveForGlyph(font, ch)
                typefaces[ch] = resolvedTf.typeface
                val resolvedGuide = guideRepository.getGuide(font, ch)
                guides[ch] = resolvedGuide.guide
                if (resolvedGuide.isFallbackFont || resolvedTf.isFallback) anyFallback = true
            }
            _uiState.update {
                it.copy(
                    glyphGuides = guides,
                    fallbackTypefaces = typefaces,
                    hasFallbackGlyph = anyFallback,
                    isLoadingGuide = false,
                )
            }
            if (nextChars.isNotEmpty()) guideRepository.prefetch(font, nextChars)
            if (_uiState.value.strokes.isNotEmpty() && _uiState.value.currentCard !is SessionCard.WarmupCard) {
                cardVersion++
                cardPersisted = false
                lastEvaluation = null
                lastEvaluationVersion = -1L
                scheduleLiveScoring(QUICK_PREVIEW_DEBOUNCE_MS)
            }
        }
    }

    private fun charsOfCard(card: SessionCard?): List<Char> = when (card) {
        is SessionCard.WarmupCard, null -> emptyList()
        is SessionCard.SingleCharCard -> card.targetChar.filterNot { it.isWhitespace() }.toList().distinct()
        is SessionCard.WordCard -> card.word.filterNot { it.isWhitespace() }.toList().distinct()
        is SessionCard.SentenceCard -> card.text.filterNot { it.isWhitespace() }.toList().distinct()
    }

    private fun rebuildBrush(prefs: UserPreferences) {
        currentBrushSizePx = prefs.brushSizeDp * density
        _currentBrush.value = PilsaBrushFactory.createBrush(
            brushSizePx = currentBrushSizePx,
            stabilizationRatio = prefs.stabilizationRatio,
            color = InkPrimary,
        )
    }

    private data class CardEvaluation(
        val records: List<GradedSlotRecord>,
        val summary: GradingSummary,
        val overlays: Map<Int, WeakOverlay>,
    )

    companion object {
        private const val LIVE_PREVIEW_DEBOUNCE_MS = 350L
        private const val QUICK_PREVIEW_DEBOUNCE_MS = 180L
    }
}
