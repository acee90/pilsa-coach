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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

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

    val currentStructureTag: String?
        get() = when (val card = currentCard) {
            is SessionCard.WarmupCard -> "워밍업"
            is SessionCard.SingleCharCard -> {
                val syl = HangulDecomposer.decompose(card.targetChar.first())
                syl?.let { "${it.structureType.name.substringBefore('_')} · ${it.structureType.displayName}" }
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

    private val _currentBrush = MutableStateFlow(
        PilsaBrushFactory.createBrush(currentBrushSizePx, UserPreferences.DEFAULT_STABILIZATION_RATIO, InkPrimary),
    )
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()
    fun getCurrentBrush(): Brush = _currentBrush.value

    init {
        viewModelScope.launch {
            fontRepository.ensureSeeded()
            fontRepository.fonts.collect { fonts ->
                val selected = fonts.firstOrNull { it.isSelected } ?: fonts.firstOrNull()
                val fontChanged = selected?.id != _uiState.value.selectedFont?.id
                _uiState.update { it.copy(fonts = fonts, selectedFont = selected) }
                if (selected != null && fontChanged && _uiState.value.cards.isNotEmpty()) {
                    loadGuidesAndPrefetch(selected)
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
            _uiState.update {
                it.copy(
                    isLoadingSession = false,
                    sessionType = loaded.entity.sessionType,
                    cards = loaded.cards,
                    cardIndex = startIndex,
                )
            }
            recomputeSlots()
            val font = fontRepository.getById(loaded.entity.fontId) ?: fontRepository.getSelectedFont()
            _uiState.update { it.copy(selectedFont = font) }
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
        viewModelScope.launch { fontRepository.selectFont(fontId) }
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
        val slot = _uiState.value.slots.firstOrNull { it.index == slotIndex } ?: return
        if (slot.cellStage == CellStage.FADE && slotIndex !in _uiState.value.fadedSlotIndices) {
            _uiState.update { it.copy(fadedSlotIndices = it.fadedSlotIndices + slotIndex) }
        }
    }

    fun onStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        val current = history.getOrElse(historyIndex) { emptyList() }
        clearFeedback()
        commitStrokes(current + finished)
    }

    fun startErase() = eraser.startErase()
    fun endErase() = eraser.endErase()

    fun eraseAt(x: Float, y: Float): Boolean {
        val current = history.getOrElse(historyIndex) { emptyList() }
        val updated = eraser.eraseAt(x, y, current)
        return if (updated.size != current.size) {
            clearFeedback()
            commitStrokes(updated)
            true
        } else {
            false
        }
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        clearFeedback()
        applyStrokesSnapshot(history[historyIndex])
    }

    fun redo() {
        if (historyIndex >= history.lastIndex) return
        historyIndex++
        clearFeedback()
        applyStrokesSnapshot(history[historyIndex])
    }

    fun clearCanvas() {
        _uiState.update {
            it.copy(
                fadedSlotIndices = emptySet(),
                gradingSummary = null,
                weakOverlays = emptyMap(),
                noticeMessage = null,
                warmupCompleted = false,
            )
        }
        commitStrokes(emptyList())
    }

    fun completeWarmupStep() {
        val state = _uiState.value
        val warmup = state.currentCard as? SessionCard.WarmupCard ?: return
        if (state.strokes.isEmpty()) {
            _uiState.update { it.copy(noticeMessage = "가이드 선을 따라 한 번 이상 그어보세요.") }
            return
        }
        if (state.warmupPatternIndex < warmup.patterns.lastIndex) {
            _uiState.update {
                it.copy(
                    warmupPatternIndex = it.warmupPatternIndex + 1,
                    warmupCompleted = false,
                    noticeMessage = "좋아요! 다음 워밍업 선도 가볍게 그어보세요.",
                )
            }
            resetStrokes()
        } else {
            _uiState.update {
                it.copy(
                    warmupCompleted = true,
                    noticeMessage = "워밍업 완료! 손이 부드럽게 풀렸어요.",
                )
            }
        }
    }

    fun gradeCurrentCard() {
        val state = _uiState.value
        val card = state.currentCard ?: return
        if (card is SessionCard.WarmupCard) {
            completeWarmupStep()
            return
        }
        val font = state.selectedFont ?: return
        if (state.isGrading) return
        if (state.strokes.isEmpty()) {
            _uiState.update { it.copy(noticeMessage = "글자를 먼저 써주세요.") }
            return
        }

        val writableSlots = state.slots.filter { it.isWritable }
        val strokesBySlot = groupStrokesBySlot(state.strokes, state.slots)
        if (card is SessionCard.SingleCharCard) {
            val blankSlot = writableSlots.firstOrNull { it.cellStage == CellStage.BLANK }
            if (blankSlot != null && strokesBySlot[blankSlot.index].isNullOrEmpty()) {
                _uiState.update { it.copy(noticeMessage = "③번 빈 칸에 직접 한 번 써본 뒤 채점해 보세요.") }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isGrading = true, noticeMessage = null) }
            val gradedRecords = ArrayList<GradedSlotRecord>()
            val overlays = HashMap<Int, WeakOverlay>()
            val rowBounds = HashMap<Int, MutableList<CellRect>>()
            var guideScore: Float? = null
            var fadeScore: Float? = null

            for (slot in writableSlots) {
                val slotStrokes = strokesBySlot[slot.index].orEmpty()
                if (slotStrokes.isEmpty()) continue
                val guide = state.glyphGuides[slot.targetChar]
                    ?: guideRepository.getGuide(font, slot.targetChar).guide
                val polylines = StrokePointExtractor.extractNormalizedPolylines(slotStrokes, slot.rect)
                val baselineY = if (card is SessionCard.SentenceCard) 0.86f else null
                val result = ScoringEngine.scoreCharacter(
                    targetChar = slot.targetChar,
                    guide = guide,
                    userPolylines = polylines,
                    expectedBaselineY = baselineY,
                )
                gradedRecords.add(GradedSlotRecord(slot, slotStrokes, currentBrushSizePx, result))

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

            if (gradedRecords.isEmpty()) {
                _uiState.update { it.copy(isGrading = false, noticeMessage = "칸 안에 획이 인식되지 않았어요.") }
                return@launch
            }

            sessionRepository.saveCardAttemptsAndEma(
                sessionId = sessionId,
                cardIndex = state.cardIndex,
                records = gradedRecords,
            )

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

            val nextCombo = if (!displayResult.shouldSuggestRetry && displayResult.scoreTotal >= 75f) {
                state.comboCount + 1
            } else {
                0
            }

            gradingEventSeq++
            _uiState.update {
                it.copy(
                    isGrading = false,
                    gradingSummary = GradingSummary(
                        eventId = gradingEventSeq,
                        primaryResult = displayResult,
                        guideScore = guideScore,
                        fadeScore = fadeScore,
                        slotResultsCount = gradedRecords.size,
                        sentenceMetrics = sentenceMetrics,
                    ),
                    weakOverlays = overlays,
                    comboCount = nextCombo,
                )
            }
        }
    }

    fun nextCardOrFinish() {
        val state = _uiState.value
        val elapsed = baseElapsedMillis + (System.currentTimeMillis() - sessionStartMillis)
        if (state.cardIndex < state.cards.lastIndex) {
            val nextIdx = state.cardIndex + 1
            viewModelScope.launch {
                sessionRepository.advanceCardIndex(sessionId, nextIdx, elapsed)
            }
            _uiState.update {
                it.copy(
                    cardIndex = nextIdx,
                    warmupPatternIndex = 0,
                    warmupCompleted = false,
                    fadedSlotIndices = emptySet(),
                    gradingSummary = null,
                    weakOverlays = emptyMap(),
                    noticeMessage = null,
                )
            }
            resetStrokes()
            recomputeSlots()
            state.selectedFont?.let { loadGuidesAndPrefetch(it) }
        } else {
            viewModelScope.launch {
                sessionRepository.completeSession(sessionId, elapsed)
                _uiState.update { it.copy(completedReportSessionId = sessionId) }
            }
        }
    }

    private fun clearFeedback() {
        if (_uiState.value.gradingSummary != null ||
            _uiState.value.weakOverlays.isNotEmpty() ||
            _uiState.value.noticeMessage != null
        ) {
            _uiState.update { it.copy(gradingSummary = null, weakOverlays = emptyMap(), noticeMessage = null) }
        }
    }

    private fun resetStrokes() {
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
}
