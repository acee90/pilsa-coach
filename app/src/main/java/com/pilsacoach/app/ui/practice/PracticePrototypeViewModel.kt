package com.pilsacoach.app.ui.practice

import android.graphics.Typeface
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.ink.CellLayoutCalculator
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellSlotMapper
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeEraser
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.core.skeleton.GlyphGuideRepository
import com.pilsacoach.app.ui.theme.InkPrimary
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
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

data class PracticePrototypeUiState(
    val mode: PracticeMode = PracticeMode.SINGLE_CHAR_3CELL,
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
) {
    val currentSample: String
        get() = mode.samples[sampleIndex.coerceIn(0, mode.samples.lastIndex)]
}

@HiltViewModel
class PracticePrototypeViewModel @Inject constructor(
    private val fontRepository: FontRepository,
    private val typefaceResolver: FallbackTypefaceResolver,
    private val guideRepository: GlyphGuideRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticePrototypeUiState())
    val uiState: StateFlow<PracticePrototypeUiState> = _uiState.asStateFlow()

    private val history = mutableListOf<List<Stroke>>(emptyList())
    private var historyIndex = 0
    private val eraser = StrokeEraser()

    private var canvasSize: IntSize = IntSize.Zero
    private var density: Float = 2f
    private var currentBrushSizePx: Float = UserPreferences.DEFAULT_BRUSH_SIZE_DP * density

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
        if (_uiState.value.mode == mode) return
        _uiState.update {
            it.copy(
                mode = mode,
                sampleIndex = 0,
                fadedSlotIndices = emptySet(),
            )
        }
        resetStrokes()
        recomputeSlots()
        _uiState.value.selectedFont?.let { loadGuidesAndPrefetch(it) }
    }

    fun prevSample() {
        val state = _uiState.value
        val nextIndex = if (state.sampleIndex <= 0) state.mode.samples.lastIndex else state.sampleIndex - 1
        selectSampleIndex(nextIndex)
    }

    fun nextSample() {
        val state = _uiState.value
        val nextIndex = (state.sampleIndex + 1) % state.mode.samples.size
        selectSampleIndex(nextIndex)
    }

    private fun selectSampleIndex(index: Int) {
        _uiState.update {
            it.copy(
                sampleIndex = index,
                fadedSlotIndices = emptySet(),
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
        if (slot.cellStage == com.pilsacoach.app.core.ink.CellStage.FADE &&
            slotIndex !in _uiState.value.fadedSlotIndices
        ) {
            _uiState.update { it.copy(fadedSlotIndices = it.fadedSlotIndices + slotIndex) }
        }
    }

    fun onStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        val current = history.getOrElse(historyIndex) { emptyList() }
        commitStrokes(current + finished)
    }

    fun startErase() {
        eraser.startErase()
    }

    fun eraseAt(x: Float, y: Float): Boolean {
        val current = history.getOrElse(historyIndex) { emptyList() }
        val updated = eraser.eraseAt(x, y, current)
        return if (updated.size != current.size) {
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
        applyStrokesSnapshot(history[historyIndex])
    }

    fun redo() {
        if (historyIndex >= history.lastIndex) return
        historyIndex++
        applyStrokesSnapshot(history[historyIndex])
    }

    fun clearCanvas() {
        if (_uiState.value.strokes.isNotEmpty() || _uiState.value.fadedSlotIndices.isNotEmpty()) {
            _uiState.update { it.copy(fadedSlotIndices = emptySet()) }
            commitStrokes(emptyList())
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

    private fun computeSlotCounts(strokes: List<Stroke>, slots: List<CellSlot>): Map<Int, Int> {
        if (strokes.isEmpty() || slots.isEmpty()) return emptyMap()
        val counts = HashMap<Int, Int>()
        for (stroke in strokes) {
            val box = stroke.shape.computeBoundingBox() ?: continue
            val rect = CellRect(box.xMin, box.yMin, box.xMax, box.yMax)
            val slot = CellSlotMapper.mapStrokeToSlot(rect, slots) ?: continue
            counts[slot.index] = (counts[slot.index] ?: 0) + 1
        }
        return counts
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
        val chars = state.currentSample.filterNot { it.isWhitespace() }.toList().distinct()
        val nextSampleIndex = (state.sampleIndex + 1) % state.mode.samples.size
        val nextChars = state.mode.samples[nextSampleIndex].filterNot { it.isWhitespace() }.toList().distinct()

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

            // 다음 샘플 백그라운드 프리페치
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
