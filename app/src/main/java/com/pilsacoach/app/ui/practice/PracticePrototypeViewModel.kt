package com.pilsacoach.app.ui.practice

import android.graphics.Typeface
import androidx.compose.ui.unit.IntSize
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.database.GradedSlotRecord
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.ScoringPersistenceRepository
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.ink.CellLayoutCalculator
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellSlotMapper
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeEraser
import com.pilsacoach.app.core.ink.StrokePointExtractor
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.InvalidInputFlag
import com.pilsacoach.app.core.scoring.PointResampler
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.scoring.SentenceAggregateMetrics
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

enum class PracticeMode(val label: String, val samples: List<String>) {
    SINGLE_CHAR_3CELL(
        label = "한 글자 3칸",
        samples = listOf("가", "고", "과", "달", "능", "관"),
    ),
    WORD(
        label = "단어",
        samples = listOf("능력", "가능성", "구름", "별빛"),
    ),
    SENTENCE(
        label = "문장",
        samples = listOf("별 헤는 밤에 마음을 적다", "천 리 길도 한 걸음부터 시작된다"),
    ),
}

data class GradingSummary(
    val eventId: Long,
    val primaryResult: CharacterScoreResult,
    val guideScore: Float? = null,
    val fadeScore: Float? = null,
    val slotResultsCount: Int = 1,
    val sentenceMetrics: SentenceAggregateMetrics? = null,
    val primaryTargetChar: Char? = null,
    val isLivePreview: Boolean = false,
)

data class PracticePrototypeUiState(
    val mode: PracticeMode = PracticeMode.SINGLE_CHAR_3CELL,
    val focusStructure: HangulStructureType? = null,
    val sampleIndex: Int = 0,
    val fonts: List<FontProfileEntity> = emptyList(),
    val selectedFont: FontProfileEntity? = null,
    val preferences: UserPreferences = UserPreferences(),
    val slots: List<CellSlot> = emptyList(),
    val glyphGuides: Map<Char, GlyphGuideData> = emptyMap(),
    val fallbackTypefaces: Map<Char, Typeface> = emptyMap(),
    val hasFallbackGlyph: Boolean = false,
    val isLoadingGuide: Boolean = false,
    val strokes: List<Stroke> = emptyList(),
    val slotStrokeCounts: Map<Int, Int> = emptyMap(),
    val fadedSlotIndices: Set<Int> = emptySet(),
    val isManualEraserMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isGrading: Boolean = false,
    val gradingSummary: GradingSummary? = null,
    val weakOverlays: Map<Int, WeakOverlay> = emptyMap(),
    val noticeMessage: String? = null,
    val comboCount: Int = 0,
) {
    val activeSamples: List<String>
        get() = if (mode == PracticeMode.SINGLE_CHAR_3CELL && focusStructure != null) {
            focusStructure.sampleChars.map { it.toString() }
        } else {
            mode.samples
        }

    val currentSample: String
        get() = activeSamples[sampleIndex.coerceIn(0, activeSamples.lastIndex)]

    val currentStructureTag: String?
        get() {
            val targetChar = currentSample.firstOrNull { !it.isWhitespace() } ?: return null
            val syllable = HangulDecomposer.decompose(targetChar) ?: return null
            return "${syllable.structureType.name.substringBefore('_')} · ${syllable.structureType.displayName}"
        }
}

@HiltViewModel
class PracticePrototypeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val fontRepository: FontRepository,
    private val typefaceResolver: FallbackTypefaceResolver,
    private val guideRepository: GlyphGuideRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val scoringPersistenceRepository: ScoringPersistenceRepository,
) : ViewModel() {

    private val initialFocusStructure: HangulStructureType? = savedStateHandle
        .get<String>("focusStructure")
        ?.let { raw -> runCatching { HangulStructureType.valueOf(raw) }.getOrNull() }

    private val _uiState = MutableStateFlow(
        PracticePrototypeUiState(
            mode = PracticeMode.SINGLE_CHAR_3CELL,
            focusStructure = initialFocusStructure,
        ),
    )
    val uiState: StateFlow<PracticePrototypeUiState> = _uiState.asStateFlow()

    private val history = mutableListOf<List<Stroke>>(emptyList())
    private var historyIndex = 0
    private val eraser = StrokeEraser()

    private var canvasSize: IntSize = IntSize.Zero
    private var density: Float = 2f
    private var currentBrushSizePx: Float = UserPreferences.DEFAULT_BRUSH_SIZE_DP * density
    private var gradingEventSeq = 0L

    private val _currentBrush = MutableStateFlow(
        PilsaBrushFactory.createBrush(
            brushSizePx = currentBrushSizePx,
            stabilizationRatio = UserPreferences.DEFAULT_STABILIZATION_RATIO,
            color = InkPrimary,
        ),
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
                if (selected != null && (fontChanged || _uiState.value.glyphGuides.isEmpty())) {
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

    fun selectMode(mode: PracticeMode) {
        if (_uiState.value.mode == mode && _uiState.value.focusStructure == null) return
        _uiState.update {
            it.copy(
                mode = mode,
                focusStructure = if (mode == PracticeMode.SINGLE_CHAR_3CELL) it.focusStructure else null,
                sampleIndex = 0,
                fadedSlotIndices = emptySet(),
                gradingSummary = null,
                weakOverlays = emptyMap(),
                noticeMessage = null,
            )
        }
        resetStrokes()
        recomputeSlots()
        _uiState.value.selectedFont?.let { loadGuidesAndPrefetch(it) }
    }

    fun clearFocusStructure() {
        if (_uiState.value.focusStructure == null) return
        _uiState.update {
            it.copy(
                focusStructure = null,
                sampleIndex = 0,
                fadedSlotIndices = emptySet(),
                gradingSummary = null,
                weakOverlays = emptyMap(),
                noticeMessage = null,
            )
        }
        resetStrokes()
        recomputeSlots()
        _uiState.value.selectedFont?.let { loadGuidesAndPrefetch(it) }
    }

    fun prevSample() {
        val samples = _uiState.value.activeSamples
        val nextIndex = if (_uiState.value.sampleIndex <= 0) samples.lastIndex else _uiState.value.sampleIndex - 1
        selectSampleIndex(nextIndex)
    }

    fun nextSample() {
        val samples = _uiState.value.activeSamples
        val nextIndex = (_uiState.value.sampleIndex + 1) % samples.size
        selectSampleIndex(nextIndex)
    }

    private fun selectSampleIndex(index: Int) {
        _uiState.update {
            it.copy(
                sampleIndex = index,
                fadedSlotIndices = emptySet(),
                gradingSummary = null,
                weakOverlays = emptyMap(),
                noticeMessage = null,
            )
        }
        resetStrokes()
        recomputeSlots()
        _uiState.value.selectedFont?.let { loadGuidesAndPrefetch(it) }
    }

    fun selectFont(fontId: String) {
        viewModelScope.launch {
            fontRepository.selectFont(fontId)
        }
    }

    fun setBrushSizeDp(value: Float) {
        viewModelScope.launch {
            preferencesRepository.setBrushSizeDp(value)
        }
    }

    fun setStabilizationRatio(value: Float) {
        viewModelScope.launch {
            preferencesRepository.setStabilizationRatio(value)
        }
    }

    fun setGuideMode(mode: GuideMode) {
        viewModelScope.launch {
            preferencesRepository.setGuideMode(mode)
        }
    }

    fun setGuideOpacity(opacity: Float) {
        viewModelScope.launch {
            preferencesRepository.setGuideOpacity(opacity)
        }
    }

    fun setGridType(gridType: GridType) {
        viewModelScope.launch {
            preferencesRepository.setGridType(gridType)
        }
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
        clearGradingFeedback()
        commitStrokes(current + finished)
    }

    fun startErase() {
        eraser.startErase()
    }

    fun eraseAt(x: Float, y: Float): Boolean {
        val current = history.getOrElse(historyIndex) { emptyList() }
        val updated = eraser.eraseAt(x, y, current)
        return if (updated.size != current.size) {
            clearGradingFeedback()
            commitStrokes(updated)
            true
        } else {
            false
        }
    }

    fun endErase() {
        eraser.endErase()
    }

    fun undo() {
        if (historyIndex <= 0) return
        historyIndex--
        clearGradingFeedback()
        applyStrokesSnapshot(history[historyIndex])
    }

    fun redo() {
        if (historyIndex >= history.lastIndex) return
        historyIndex++
        clearGradingFeedback()
        applyStrokesSnapshot(history[historyIndex])
    }

    fun clearCanvas() {
        if (_uiState.value.strokes.isNotEmpty() ||
            _uiState.value.fadedSlotIndices.isNotEmpty() ||
            _uiState.value.gradingSummary != null
        ) {
            _uiState.update {
                it.copy(
                    fadedSlotIndices = emptySet(),
                    gradingSummary = null,
                    weakOverlays = emptyMap(),
                    noticeMessage = null,
                )
            }
            commitStrokes(emptyList())
        }
    }

    fun gradeCurrentCard() {
        val state = _uiState.value
        val font = state.selectedFont ?: return
        if (state.isGrading) return
        if (state.strokes.isEmpty()) {
            _uiState.update { it.copy(noticeMessage = "글자를 먼저 써주세요.") }
            return
        }

        val writableSlots = state.slots.filter { it.isWritable }
        if (writableSlots.isEmpty()) return

        val strokesBySlot = groupStrokesBySlot(state.strokes, state.slots)
        if (state.mode == PracticeMode.SINGLE_CHAR_3CELL) {
            val blankSlot = writableSlots.firstOrNull { it.cellStage == CellStage.BLANK }
            if (blankSlot != null && strokesBySlot[blankSlot.index].isNullOrEmpty()) {
                _uiState.update {
                    it.copy(noticeMessage = "③번 빈 칸에 직접 한 번 써본 뒤 채점해 보세요.")
                }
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
                val baselineY = if (state.mode == PracticeMode.SENTENCE) 0.86f else null
                val result = ScoringEngine.scoreCharacter(
                    targetChar = slot.targetChar,
                    guide = guide,
                    userPolylines = polylines,
                    expectedBaselineY = baselineY,
                )

                gradedRecords.add(
                    GradedSlotRecord(
                        slot = slot,
                        strokes = slotStrokes,
                        brushSizePx = currentBrushSizePx,
                        result = result,
                    ),
                )

                if (state.mode == PracticeMode.SENTENCE && result.invalidFlag == InvalidInputFlag.NONE) {
                    val pts = PointResampler.resamplePolylines(polylines)
                    if (pts.isNotEmpty()) {
                        rowBounds.getOrPut(slot.row) { ArrayList() }
                            .add(PointResampler.computeBounds(pts))
                    }
                }

                when (slot.cellStage) {
                    CellStage.GUIDE -> guideScore = result.scoreTotal
                    CellStage.FADE -> fadeScore = result.scoreTotal
                    else -> {
                        result.weakOverlay?.let { overlays[slot.index] = it }
                    }
                }
            }

            if (gradedRecords.isEmpty()) {
                _uiState.update {
                    it.copy(isGrading = false, noticeMessage = "칸 안에 획이 인식되지 않았어요. 다시 써주세요.")
                }
                return@launch
            }

            val sessionType = if (state.focusStructure != null) "WEAK_FOCUS" else "FREE_PRACTICE"
            scoringPersistenceRepository.recordGradedCard(
                fontId = font.id,
                cardIndex = state.sampleIndex,
                sessionType = sessionType,
                records = gradedRecords,
            )

            val primaryRecord = if (state.mode == PracticeMode.SINGLE_CHAR_3CELL) {
                gradedRecords.firstOrNull { it.slot.cellStage == CellStage.BLANK } ?: gradedRecords.last()
            } else {
                gradedRecords.minByOrNull { it.result.scoreTotal } ?: gradedRecords.first()
            }

            val displayResult = if (state.mode == PracticeMode.SINGLE_CHAR_3CELL) {
                primaryRecord.result
            } else {
                val avgTotal = gradedRecords.map { it.result.scoreTotal }.average().toFloat()
                val avgAlign = gradedRecords.map { it.result.scoreAlignment }.average().toFloat()
                val avgSize = gradedRecords.map { it.result.scoreSize }.average().toFloat()
                val avgShape = gradedRecords.map { it.result.scoreSimilarity }.average().toFloat()
                val avgZone = gradedRecords.map { it.result.scoreZoneBalance }.average().toFloat()
                val avgTilt = gradedRecords.map { it.result.scoreTilt }.average().toFloat()
                primaryRecord.result.copy(
                    scoreTotal = avgTotal,
                    scoreAlignment = avgAlign,
                    scoreSize = avgSize,
                    scoreSimilarity = avgShape,
                    scoreZoneBalance = avgZone,
                    scoreTilt = avgTilt,
                    shouldSuggestRetry = avgTotal < ScoringEngine.RETRY_THRESHOLD ||
                        gradedRecords.any { it.result.invalidFlag != InvalidInputFlag.NONE },
                )
            }

            val sentenceMetrics = if (state.mode == PracticeMode.SENTENCE && rowBounds.isNotEmpty()) {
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

    private fun clearGradingFeedback() {
        if (_uiState.value.gradingSummary != null ||
            _uiState.value.weakOverlays.isNotEmpty() ||
            _uiState.value.noticeMessage != null
        ) {
            _uiState.update {
                it.copy(
                    gradingSummary = null,
                    weakOverlays = emptyMap(),
                    noticeMessage = null,
                )
            }
        }
    }

    private fun resetStrokes() {
        history.clear()
        history.add(emptyList())
        historyIndex = 0
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                slotStrokeCounts = emptyMap(),
                canUndo = false,
                canRedo = false,
            )
        }
    }

    private fun commitStrokes(newStrokes: List<Stroke>) {
        if (historyIndex < history.lastIndex) {
            history.subList(historyIndex + 1, history.size).clear()
        }
        history.add(newStrokes)
        historyIndex++
        while (history.size > MAX_HISTORY_SIZE) {
            history.removeAt(0)
            historyIndex--
        }
        applyStrokesSnapshot(newStrokes)
    }

    private fun applyStrokesSnapshot(strokes: List<Stroke>) {
        val counts = computeSlotCounts(strokes, _uiState.value.slots)
        _uiState.update {
            it.copy(
                strokes = strokes,
                slotStrokeCounts = counts,
                canUndo = historyIndex > 0,
                canRedo = historyIndex < history.lastIndex,
            )
        }
    }

    private fun groupStrokesBySlot(
        strokes: List<Stroke>,
        slots: List<CellSlot>,
    ): Map<Int, MutableList<Stroke>> {
        val grouped = HashMap<Int, MutableList<Stroke>>()
        for (stroke in strokes) {
            val box = stroke.shape.computeBoundingBox() ?: continue
            val rect = CellRect(box.xMin, box.yMin, box.xMax, box.yMax)
            val slot = CellSlotMapper.mapStrokeToSlot(rect, slots) ?: continue
            grouped.getOrPut(slot.index) { ArrayList() }.add(stroke)
        }
        return grouped
    }

    private fun computeSlotCounts(strokes: List<Stroke>, slots: List<CellSlot>): Map<Int, Int> {
        if (strokes.isEmpty() || slots.isEmpty()) return emptyMap()
        return groupStrokesBySlot(strokes, slots).mapValues { it.value.size }
    }

    private fun recomputeSlots() {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val gapPx = 16f * density
        val rowGapPx = 22f * density
        val sidePad = 24f * density
        val state = _uiState.value

        val newSlots = when (state.mode) {
            PracticeMode.SINGLE_CHAR_3CELL -> CellLayoutCalculator.computeSingleChar3Cell(
                targetChar = state.currentSample.firstOrNull() ?: '가',
                canvasWidth = w,
                canvasHeight = h,
                gapPx = gapPx,
                horizontalPaddingPx = sidePad,
            )
            PracticeMode.WORD -> CellLayoutCalculator.computeWordLayout(
                word = state.currentSample,
                canvasWidth = w,
                canvasHeight = h,
                gapPx = gapPx * 0.75f,
                horizontalPaddingPx = sidePad,
            )
            PracticeMode.SENTENCE -> CellLayoutCalculator.computeSentenceLayout(
                sentence = state.currentSample,
                canvasWidth = w,
                canvasHeight = h,
                maxCols = 9,
                rowGapPx = rowGapPx,
                horizontalPaddingPx = sidePad,
            )
        }

        val counts = computeSlotCounts(state.strokes, newSlots)
        _uiState.update { it.copy(slots = newSlots, slotStrokeCounts = counts) }
    }

    private fun loadGuidesAndPrefetch(font: FontProfileEntity) {
        val state = _uiState.value
        val samples = state.activeSamples
        val chars = state.currentSample.filterNot { it.isWhitespace() }.toList().distinct()
        val nextSampleIndex = (state.sampleIndex + 1) % samples.size
        val nextChars = samples[nextSampleIndex].filterNot { it.isWhitespace() }.toList().distinct()

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGuide = true) }
            val guides = HashMap<Char, GlyphGuideData>()
            val typefaces = HashMap<Char, Typeface>()
            var anyFallback = false

            for (ch in chars) {
                val resolvedTf = typefaceResolver.resolveForGlyph(font, ch)
                typefaces[ch] = resolvedTf.typeface
                val resolvedGuide = guideRepository.getGuide(font, ch)
                guides[ch] = resolvedGuide.guide
                if (resolvedGuide.isFallbackFont || resolvedTf.isFallback) {
                    anyFallback = true
                }
            }

            _uiState.update {
                it.copy(
                    glyphGuides = guides,
                    fallbackTypefaces = typefaces,
                    hasFallbackGlyph = anyFallback,
                    isLoadingGuide = false,
                )
            }

            guideRepository.prefetch(font, nextChars)
        }
    }

    private fun rebuildBrush(prefs: UserPreferences) {
        currentBrushSizePx = prefs.brushSizeDp * density
        _currentBrush.value = PilsaBrushFactory.createBrush(
            brushSizePx = currentBrushSizePx,
            stabilizationRatio = prefs.stabilizationRatio,
            color = InkPrimary,
        )
    }

    companion object {
        private const val MAX_HISTORY_SIZE = 50
    }
}
