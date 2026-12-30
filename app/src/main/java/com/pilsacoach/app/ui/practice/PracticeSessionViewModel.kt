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
import com.pilsacoach.app.core.database.PaperType
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.ToolPosition
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.BundledFonts
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellSlotMapper
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PageMetrics
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.PinnedGlyph
import com.pilsacoach.app.core.ink.PracticeFrame
import com.pilsacoach.app.core.ink.PracticePage
import com.pilsacoach.app.core.ink.PracticePagePlanner
import com.pilsacoach.app.core.ink.StrokeEraser
import com.pilsacoach.app.core.ink.StrokePointExtractor
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.EmaCalculator
import com.pilsacoach.app.core.scoring.InvalidInputFlag
import com.pilsacoach.app.core.scoring.PointResampler
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.scoring.SentenceAggregateMetrics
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

enum class SessionNoticeTone {
    INFO,
    POSITIVE,
    WARNING,
}

/** 한 장에 놓인 카드 하나의 실시간 채점 결과. */
data class CardFeedback(
    /** 혼자 쓴 칸들의 평균 점수. 아직 가이드·페이드 칸만 썼으면 null. */
    val score: Float?,
    val writtenCount: Int,
    val primary: CharacterScoreResult,
    val sentenceMetrics: SentenceAggregateMetrics? = null,
)

/** 가장 최근에 쓴 글자. 확대 비교 영역에서 크게 보여준다. */
data class FocusedAttempt(
    val cardIndex: Int,
    val slotIndex: Int,
    val result: CharacterScoreResult,
    val polylines: List<List<NormalizedPoint>>,
    val brushRatio: Float,
)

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
    val page: PracticePage? = null,
    val glyphGuides: Map<Char, GlyphGuideData> = emptyMap(),
    val fallbackTypefaces: Map<Char, Typeface> = emptyMap(),
    val hasFallbackGlyph: Boolean = false,
    val isLoadingGuide: Boolean = false,
    /** 쓰던 중에 글씨 크기를 바꿔 한 장에 두 가지 크기가 섞여 있다. */
    val isPageResized: Boolean = false,
    val strokes: List<Stroke> = emptyList(),
    val fadedSlotIndices: Set<Int> = emptySet(),
    val isManualEraserMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val feedback: Map<Int, CardFeedback> = emptyMap(),
    val focused: FocusedAttempt? = null,
    /** 방금 완성한 글자에 대한 반응. */
    val reaction: ScoreReaction? = null,
    /** 이미 쓴 칸에 붙잡아 둔 본보기. 글씨체·펜·크기를 바꾼 뒤에만 채워진다. */
    val pinnedGlyphs: Map<Int, PinnedGlyph> = emptyMap(),
    /** 설정창에서 보여줄 글씨체 표본과 미리보기 글자. */
    val fontSamples: Map<String, Typeface> = emptyMap(),
    val previewGuides: Map<Char, PinnedGlyph> = emptyMap(),
    val noticeMessage: String? = null,
    val noticeTone: SessionNoticeTone = SessionNoticeTone.INFO,
    val comboCount: Int = 0,
    val completedReportSessionId: Long? = null,
    val loadError: String? = null,
) {
    val slots: List<CellSlot> get() = page?.slots.orEmpty()

    val isPracticeRecommended: Boolean
        get() = preferences.isPracticeRecommended && (selectedFont == null || selectedFont.id == BundledFonts.DEFAULT_FONT_ID)

    /** 화면에 함께 보이는 카드 범위. */
    val visibleCards: IntRange get() = page?.cardIndices ?: cardIndex..cardIndex

    val isLastPage: Boolean get() = cards.isNotEmpty() && visibleCards.last >= cards.lastIndex

    /** 장의 첫 카드. */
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

    val headline: String
        get() = when (val card = currentCard) {
            null -> ""
            is SessionCard.WarmupCard ->
                "워밍업 ${warmupPatternIndex + 1}/${card.patterns.size} · ${currentWarmupPattern?.displayName.orEmpty()}"
            else -> if (visibleCards.first == visibleCards.last) {
                listOfNotNull(card.title, (card as? SessionCard.SingleCharCard)?.layout?.displayName).joinToString(" · ")
            } else {
                val shown = visibleCards.mapNotNull { cards.getOrNull(it) }
                val counts = listOf(
                    "글자" to shown.count { it is SessionCard.SingleCharCard },
                    "단어" to shown.count { it is SessionCard.WordCard },
                    "문장" to shown.count { it is SessionCard.SentenceCard },
                ).filter { it.second > 0 }
                counts.joinToString(" · ") { "${it.first} ${it.second}개" } + " 이어 쓰기"
            }
        }
}

val SessionCard.title: String
    get() = when (this) {
        is SessionCard.WarmupCard -> "워밍업"
        is SessionCard.SingleCharCard -> targetChar
        is SessionCard.WordCard -> word
        is SessionCard.SentenceCard -> text
    }

val SessionCard.caption: String
    get() = when (this) {
        is SessionCard.WarmupCard -> ""
        is SessionCard.SingleCharCard ->
            targetChar.firstOrNull()?.let { HangulDecomposer.decompose(it) }?.structureType?.displayName.orEmpty()
        is SessionCard.WordCard -> "단어"
        is SessionCard.SentenceCard -> source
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
    private val eraser = StrokeEraser(eraserPaddingPx = 12f)
    private val sessionStartMillis = System.currentTimeMillis()
    private var baseElapsedMillis = 0L
    private var frameSize: IntSize = IntSize.Zero
    /** 지금 [PracticeSessionUiState.page]를 만들 때 쓴 크기. 같으면 다시 배치하지 않는다. */
    private var laidOutMetrics: PageMetrics? = null
    private var laidOutCard = -1
    private var previewJob: Job? = null
    private var density: Float = 2f
    private var pxPerMm: Float = density * 160f / 25.4f
    private var currentBrushSizePx: Float = UserPreferences.DEFAULT_PEN_WIDTH_MM * pxPerMm
    private var liveScoreJob: Job? = null
    private var guideJob: Job? = null
    private var strokeVersion = 0L
    /** 새로 쓴 획이 채점을 기다리는 중. 지우거나 되돌려서 다시 채점할 때는 반응하지 않는다. */
    private var reactToNextScore = false
    private var reactionCount = 0L
    private var activeSlotIndex: Int? = null
    private var hasWrittenWithPen = false
    /** 칸별 최근 채점 결과. 획이 그대로면 다시 채점하지 않는다. */
    private var slotCache: Map<Int, CachedGrade> = emptyMap()
    /** 이미 저장한 칸의 획. 같은 필기가 두 번 저장되지 않게 한다. */
    private val persistedSlotStrokes = HashMap<Int, List<Stroke>>()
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
                if (prefs.penWidthMm != _uiState.value.preferences.penWidthMm) pinWrittenGlyphs()
                _uiState.update { it.copy(preferences = prefs) }
                rebuildBrush(prefs)
                relayout()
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
            relayout()
        }
    }

    fun onDisplayMetricsChanged(newDensity: Float, newPxPerMm: Float) {
        if (newDensity <= 0f || newPxPerMm <= 0f || (newDensity == density && newPxPerMm == pxPerMm)) return
        density = newDensity
        pxPerMm = newPxPerMm
        rebuildBrush(_uiState.value.preferences)
        relayout()
    }

    /** 조작부를 포함한 연습 화면 전체 크기. 연습 면의 크기는 [PracticeFrame]이 정한다. */
    fun onFrameSizeChanged(size: IntSize) {
        if (size == frameSize || size.width <= 0 || size.height <= 0) return
        frameSize = size
        relayout()
    }

    /** 설정창을 열 때 글씨체 표본과 미리보기 글자를 준비한다. */
    fun onSettingsOpened() = loadSettingsPreview()

    private fun loadSettingsPreview() {
        val font = _uiState.value.selectedFont ?: return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            val fonts = _uiState.value.fonts
            val samples = withContext(Dispatchers.IO) { fonts.associate { it.id to typefaceResolver.resolveForFont(it) } }
            _uiState.update { it.copy(fontSamples = samples) }
            val glyphs = SETTINGS_PREVIEW_CHARS.associateWith { ch ->
                PinnedGlyph(font, guideRepository.getGuide(font, ch).guide, typefaceResolver.resolveForGlyph(font, ch).typeface, 0f)
            }
            _uiState.update { it.copy(previewGuides = glyphs) }
        }
    }

    fun selectFont(fontId: String) {
        if (fontId == _uiState.value.selectedFont?.id) return
        pinWrittenGlyphs()
        activeFontId = fontId
        sessionFontInitialized = true
        val matched = _uiState.value.fonts.firstOrNull { it.id == fontId }
        if (matched != null) {
            _uiState.update { it.copy(selectedFont = matched) }
            if (_uiState.value.cards.isNotEmpty()) {
                loadGuidesAndPrefetch(matched)
            }
            loadSettingsPreview()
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

    fun setPenWidthMm(value: Float) {
        viewModelScope.launch { preferencesRepository.setPenWidthMm(value) }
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

    fun setPaperType(paper: PaperType) {
        viewModelScope.launch { preferencesRepository.setPaperType(paper) }
    }

    fun setToolPosition(position: ToolPosition) {
        viewModelScope.launch { preferencesRepository.setToolPosition(position) }
    }

    /** 연습 화면 설정과 글씨체를 한 번에 바꾼다. 추천값으로 맞출 때와 그것을 되돌릴 때 쓴다. */
    fun applyPracticeSettings(target: UserPreferences, fontId: String) {
        selectFont(fontId)
        viewModelScope.launch { preferencesRepository.setPracticeSettings(target) }
    }

    fun setPracticeCellSize(size: PracticeCellSize) {
        viewModelScope.launch { preferencesRepository.setPracticeCellSize(size) }
    }

    fun toggleEraserMode() {
        _uiState.update { it.copy(isManualEraserMode = !it.isManualEraserMode) }
    }

    fun onCellStrokeStarted(slotIndex: Int) {
        liveScoreJob?.cancel()
        // 다음 칸으로 넘어가면 앞 글자가 끝난 것이므로 바로 채점한다. 같은 칸에서는 쓰는 중으로 보고 기다린다.
        val previousSlot = activeSlotIndex
        activeSlotIndex = slotIndex
        if (previousSlot != null && previousSlot != slotIndex) scheduleLiveScoring(0L)
        val slot = _uiState.value.slots.firstOrNull { it.index == slotIndex } ?: return
        if (slot.cellStage == CellStage.FADE && slotIndex !in _uiState.value.fadedSlotIndices) {
            _uiState.update { it.copy(fadedSlotIndices = it.fadedSlotIndices + slotIndex) }
        }
    }

    fun onStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        hasWrittenWithPen = true
        val current = history.getOrElse(historyIndex) { emptyList() }
        clearNoticeOnly()
        onStrokesMutated(current + finished, commitToHistory = true, debounceMs = LIVE_PREVIEW_DEBOUNCE_MS)
        reactToNextScore = true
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
        strokeVersion++
        val current = history.getOrElse(historyIndex) { emptyList() }
        _uiState.update {
            it.copy(
                fadedSlotIndices = emptySet(),
                feedback = emptyMap(),
                focused = null,
                reaction = null,
                pinnedGlyphs = emptyMap(),
                noticeMessage = null,
                warmupCompleted = false,
            )
        }
        if (_uiState.value.isPageResized) {
            // 비운 장은 새 크기로만 다시 채운다. 칸이 달라지므로 취소 기록도 함께 비운다.
            resetStrokes()
            laidOutMetrics = null
            relayout()
        } else if (current.isNotEmpty()) {
            commitStrokes(emptyList())
        }
    }

    fun completeWarmupStep() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty()) return
        if (state.currentCard !is SessionCard.WarmupCard) return
        if (state.warmupCompleted) {
            nextPageOrFinish()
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
        // 펜으로 쓰는 사람의 손바닥이 닿은 것이므로 안내를 띄우지 않는다.
        if (hasWrittenWithPen) return
        _uiState.update {
            it.copy(
                noticeMessage = "S펜으로 필기해 주세요 · 손가락 테스트는 설정에서 켤 수 있어요",
                noticeTone = SessionNoticeTone.INFO,
            )
        }
    }

    /**
     * 아직 저장하지 않은 필기를 채점·저장하고 이어서 시작할 위치와 진행 시간을 남긴다.
     * 화면 이탈 시 호출되므로 ViewModel 종료 후에도 살아남는 Repository scope를 사용한다.
     */
    fun persistElapsedTime() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty() || sessionId <= 0L) return
        sessionRepository.persistProgressAsync(sessionId, resumeIndex(state), elapsedMillis())
        savePageAsync(state)
    }

    private fun elapsedMillis() = baseElapsedMillis + (System.currentTimeMillis() - sessionStartMillis)

    /** 이어서 열 카드. 한 장에서 앞의 글자를 이미 썼다면 아직 쓰지 않은 첫 글자부터 시작한다. */
    private fun resumeIndex(state: PracticeSessionUiState): Int =
        firstUnwrittenCard(state) ?: state.visibleCards.last

    private fun firstUnwrittenCard(state: PracticeSessionUiState): Int? {
        if (state.strokes.isEmpty() || state.slots.isEmpty()) return state.cardIndex
        val slotCards = state.slots.associate { it.index to it.cardIndex }
        val written = groupStrokesBySlot(state.strokes, state.slots).keys.mapNotNull { slotCards[it] }.toSet()
        return state.visibleCards.firstOrNull { it !in written }
    }

    fun previousPage() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty() || state.cardIndex <= 0 || isTransitioning) return
        val metrics = pageMetrics(state) ?: return
        val target = PracticePagePlanner.previousPageStart(state.cards, state.cardIndex, metrics) ?: return
        isTransitioning = true
        liveScoreJob?.cancel()
        viewModelScope.launch {
            try {
                savePage(state, updateCombo = false)
                sessionRepository.advanceCardIndex(sessionId, target, elapsedMillis())
                switchToCard(target)
            } finally {
                isTransitioning = false
            }
        }
    }

    fun nextPageOrFinish() {
        val state = _uiState.value
        if (state.isLoadingSession || state.cards.isEmpty() || isTransitioning) return
        isTransitioning = true
        liveScoreJob?.cancel()
        viewModelScope.launch {
            try {
                savePage(state, updateCombo = true)
                if (!state.isLastPage) {
                    val target = state.visibleCards.last + 1
                    sessionRepository.advanceCardIndex(sessionId, target, elapsedMillis())
                    switchToCard(target)
                } else {
                    sessionRepository.completeSession(sessionId, elapsedMillis())
                    _uiState.update { it.copy(completedReportSessionId = sessionId) }
                }
            } finally {
                isTransitioning = false
            }
        }
    }

    private fun switchToCard(targetIndex: Int) {
        _uiState.update {
            it.copy(
                cardIndex = targetIndex,
                warmupPatternIndex = 0,
                warmupCompleted = false,
                noticeMessage = null,
            )
        }
        resetPageInk()
        relayout()
    }

    /** 필기·채점 상태를 모두 비운다. 저장은 호출하는 쪽에서 먼저 처리한다. */
    private fun resetPageInk() {
        strokeVersion++
        slotCache = emptyMap()
        persistedSlotStrokes.clear()
        activeSlotIndex = null
        _uiState.update {
            it.copy(
                fadedSlotIndices = emptySet(),
                feedback = emptyMap(),
                focused = null,
                pinnedGlyphs = emptyMap(),
            )
        }
        resetStrokes()
    }

    /** 저장이 필요한 칸만 골라 저장 대상으로 표시한다. 메인 스레드에서만 호출한다. */
    private fun claimUnsavedSlots(state: PracticeSessionUiState): Map<Int, List<Stroke>> {
        if (state.strokes.isEmpty() || state.slots.isEmpty()) return emptyMap()
        val unsaved = groupStrokesBySlot(state.strokes, state.slots)
            .filter { (slot, strokes) -> persistedSlotStrokes[slot] != strokes }
        persistedSlotStrokes.putAll(unsaved)
        return unsaved
    }

    private fun savePageAsync(state: PracticeSessionUiState) {
        val font = state.selectedFont ?: return
        val unsaved = claimUnsavedSlots(state)
        if (unsaved.isEmpty()) return
        val cache = slotCache
        val brushPx = currentBrushSizePx
        sessionRepository.launchPersist {
            gradeSlots(state, font, unsaved, cache, brushPx)
                .map { it.record }
                .groupBy { it.slot.cardIndex }
                .forEach { (card, records) -> sessionRepository.saveCardAttemptsAndEma(sessionId, card, records) }
        }
    }

    private suspend fun savePage(state: PracticeSessionUiState, updateCombo: Boolean) {
        val font = state.selectedFont ?: return
        val unsaved = claimUnsavedSlots(state)
        if (unsaved.isEmpty()) return
        val records = gradeSlots(state, font, unsaved, slotCache, currentBrushSizePx).map { it.record }
        var combo = state.comboCount
        for ((card, cardRecords) in records.groupBy { it.slot.cardIndex }.toSortedMap()) {
            sessionRepository.saveCardAttemptsAndEma(sessionId, card, cardRecords)
            val feedback = buildFeedback(cardRecords, state.cards.getOrNull(card))
            val score = feedback.score ?: feedback.primary.scoreTotal
            combo = if (score >= 75f && !feedback.primary.shouldSuggestRetry) combo + 1 else 0
        }
        if (updateCombo) _uiState.update { it.copy(comboCount = combo) }
    }

    private fun onStrokesMutated(
        newStrokes: List<Stroke>,
        commitToHistory: Boolean,
        debounceMs: Long,
    ) {
        strokeVersion++
        reactToNextScore = false
        liveScoreJob?.cancel()
        if (commitToHistory) {
            commitStrokes(newStrokes)
        } else {
            applyStrokesSnapshot(newStrokes)
        }
        if (newStrokes.isEmpty()) {
            _uiState.update {
                it.copy(
                    feedback = emptyMap(),
                    focused = null,
                    noticeMessage = null,
                )
            }
        } else if (_uiState.value.currentCard !is SessionCard.WarmupCard) {
            scheduleLiveScoring(debounceMs)
        }
    }

    private fun scheduleLiveScoring(debounceMs: Long) {
        liveScoreJob?.cancel()
        val targetVersion = strokeVersion
        liveScoreJob = viewModelScope.launch {
            delay(debounceMs)
            val state = _uiState.value
            if (state.isLoadingSession || state.slots.isEmpty() || state.strokes.isEmpty()) return@launch
            val font = state.selectedFont ?: return@launch
            val bySlot = groupStrokesBySlot(state.strokes, state.slots)
            val graded = gradeSlots(state, font, bySlot, slotCache, currentBrushSizePx)
            if (targetVersion != strokeVersion) return@launch
            slotCache = graded.associateBy { it.record.slot.index }
            val lastSlot = state.strokes.asReversed()
                .firstNotNullOfOrNull { stroke -> bySlot.entries.firstOrNull { stroke in it.value }?.key }
            val focused = lastSlot?.let { slotCache[it] }
            val reaction = focused?.record
                ?.takeIf { reactToNextScore && it.result.invalidFlag == InvalidInputFlag.NONE }
                ?.let {
                    val card = _uiState.value.cards.getOrNull(it.slot.cardIndex)
                    ScoreReaction.of(++reactionCount, it.slot.index, card, it.slot.cellStage, it.result.scoreTotal)
                }
            reactToNextScore = false
            _uiState.update {
                it.copy(
                    feedback = graded.map { g -> g.record }
                        .groupBy { r -> r.slot.cardIndex }
                        .mapValues { (card, records) -> buildFeedback(records, state.cards.getOrNull(card)) },
                    reaction = reaction ?: it.reaction,
                    focused = focused?.let { g ->
                        FocusedAttempt(
                            cardIndex = g.record.slot.cardIndex,
                            slotIndex = g.record.slot.index,
                            result = g.record.result,
                            polylines = g.polylines,
                            brushRatio = g.record.brushSizePx / g.record.slot.rect.width.coerceAtLeast(1f),
                        )
                    },
                )
            }
        }
    }

    private suspend fun gradeSlots(
        state: PracticeSessionUiState,
        font: FontProfileEntity,
        strokesBySlot: Map<Int, List<Stroke>>,
        cache: Map<Int, CachedGrade>,
        brushPx: Float,
    ): List<CachedGrade> {
        val slots = state.slots.filter { it.isWritable && !strokesBySlot[it.index].isNullOrEmpty() }
        val guides = HashMap<Char, GlyphGuideData>()
        val pinned = state.pinnedGlyphs
        for (ch in slots.filter { pinned[it.index]?.guide == null }.map { it.targetChar }.distinct()) {
            guides[ch] = guideRepository.getGuide(font, ch).guide
        }
        return withContext(Dispatchers.Default) {
            slots.map { slot ->
                val strokes = strokesBySlot.getValue(slot.index)
                val guide = pinned[slot.index]?.guide ?: guides.getValue(slot.targetChar)
                cache[slot.index]
                    ?.takeIf { it.guide === guide && it.record.slot == slot && it.record.strokes == strokes }
                    ?: run {
                        val polylines = StrokePointExtractor.extractNormalizedPolylines(strokes, slot.rect)
                        val inSentence = state.cards.getOrNull(slot.cardIndex) is SessionCard.SentenceCard
                        val result = ScoringEngine.scoreCharacter(
                            targetChar = slot.targetChar,
                            guide = guide,
                            userPolylines = polylines,
                            expectedBaselineY = if (inSentence) 0.86f else null,
                        )
                        CachedGrade(guide, polylines, GradedSlotRecord(slot, strokes, pinned[slot.index]?.brushSizePx ?: brushPx, result))
                    }
            }
        }
    }

    private fun buildFeedback(records: List<GradedSlotRecord>, card: SessionCard?): CardFeedback {
        val independent = records.filter { EmaCalculator.shouldUpdateEma(it.slot.cellStage) }
        val basis = independent.ifEmpty { records }
        val rowBounds = if (card is SessionCard.SentenceCard) {
            basis.filter { it.result.invalidFlag == InvalidInputFlag.NONE }
                .groupBy({ it.slot.row }) { record ->
                    PointResampler.computeBounds(
                        PointResampler.resamplePolylines(
                            StrokePointExtractor.extractNormalizedPolylines(record.strokes, record.slot.rect),
                        ),
                    )
                }
        } else {
            emptyMap()
        }
        return CardFeedback(
            score = independent.takeIf { it.isNotEmpty() }?.map { it.result.scoreTotal }?.average()?.toFloat(),
            writtenCount = records.size,
            primary = basis.minBy { it.result.scoreTotal }.result,
            sentenceMetrics = rowBounds.takeIf { it.isNotEmpty() }?.let { ScoringEngine.scoreSentenceAggregate(it) },
        )
    }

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

    private fun pageMetrics(state: PracticeSessionUiState): PageMetrics? {
        if (frameSize.width <= 0 || frameSize.height <= 0) return null
        return PracticeFrame(frameSize.width, frameSize.height, density)
            .metrics(state.preferences.practiceCellSize, pxPerMm)
    }

    /**
     * 현재 카드부터 한 장을 배치한다. 노트 종류나 도구 위치는 배치에 영향을 주지 않는다.
     * 쓰던 중에 글씨 크기만 바뀌면 쓴 줄은 그대로 두고 남은 줄만 새 크기로 채운다.
     * 화면 크기가 바뀌면 획의 좌표가 맞지 않으므로 쓰던 글자를 저장하고 쓰지 않은 글자부터 새로 시작한다.
     */
    private fun relayout() {
        val state = _uiState.value
        val metrics = pageMetrics(state) ?: return
        if (state.cards.isEmpty()) return
        if (metrics == laidOutMetrics && state.cardIndex == laidOutCard && state.page != null) return

        val previous = laidOutMetrics
        val page = state.page
        val hasInk = state.strokes.isNotEmpty()
        val onlyCellSizeChanged = previous != null && previous.copy(cellSize = metrics.cellSize) == metrics
        val isWarmup = state.currentCard is SessionCard.WarmupCard

        if (hasInk && onlyCellSizeChanged) {
            // 워밍업 선은 글씨 크기와 상관없으므로 쓰던 획을 그대로 둔다.
            if (page != null && !isWarmup) resizeUnwrittenRows(state, page, metrics)
            laidOutMetrics = metrics
            return
        }

        var startIndex = state.cardIndex
        if (hasInk) {
            liveScoreJob?.cancel()
            savePageAsync(state)
            startIndex = firstUnwrittenCard(state) ?: state.cardIndex
            resetPageInk()
            if (!isWarmup) {
                _uiState.update {
                    it.copy(
                        noticeMessage = "쓰던 글자는 저장했어요. 바뀐 화면에서 이어 쓰세요.",
                        noticeTone = SessionNoticeTone.INFO,
                    )
                }
            }
        }
        if (!hasInk) resetStrokes()
        slotCache = emptyMap()
        persistedSlotStrokes.clear()
        val newPage = PracticePagePlanner.pageFrom(state.cards, startIndex, metrics)
        laidOutMetrics = metrics
        laidOutCard = startIndex
        _uiState.update { it.copy(cardIndex = startIndex, page = newPage, isPageResized = false) }
        if (newPage.cardIndices != page?.cardIndices || state.glyphGuides.isEmpty()) {
            state.selectedFont?.let { loadGuidesAndPrefetch(it) }
        }
    }

    private fun resizeUnwrittenRows(state: PracticeSessionUiState, page: PracticePage, metrics: PageMetrics) {
        val written = groupStrokesBySlot(state.strokes, page.slots).keys
        val resized = PracticePagePlanner.resizeUnwritten(state.cards, page, written, metrics)
        // 배치가 바뀌면 사라진 칸에 썼던 획을 되살릴 자리가 없다. 지금 보이는 획에 이르기까지의 취소 기록만 남긴다.
        val reachable = history.take(historyIndex + 1)
            .takeLastWhile { snapshot -> snapshot.all { old -> state.strokes.any { it === old } } }
        history.clear()
        history.addAll(reachable.ifEmpty { listOf(state.strokes) })
        historyIndex = history.lastIndex
        _uiState.update { it.copy(page = resized, isPageResized = true, canUndo = historyIndex > 0, canRedo = false) }
    }

    /** 지금까지 쓴 칸에 현재 글씨체와 펜 굵기를 붙잡아 둔다. 글씨체나 펜을 바꾸기 직전에 부른다. */
    private fun pinWrittenGlyphs() {
        val state = _uiState.value
        val font = state.selectedFont ?: return
        if (state.strokes.isEmpty() || state.slots.isEmpty()) return
        val written = groupStrokesBySlot(state.strokes, state.slots).keys
        val added = state.slots.filter { it.index in written && it.index !in state.pinnedGlyphs }.associate { slot ->
            slot.index to PinnedGlyph(
                font = font,
                guide = state.glyphGuides[slot.targetChar],
                typeface = state.fallbackTypefaces[slot.targetChar],
                brushSizePx = currentBrushSizePx,
            )
        }
        if (added.isNotEmpty()) _uiState.update { it.copy(pinnedGlyphs = it.pinnedGlyphs + added) }
    }

    private fun loadGuidesAndPrefetch(font: FontProfileEntity) {
        val state = _uiState.value
        val currentChars = state.visibleCards.flatMap { charsOfCard(state.cards.getOrNull(it)) }.distinct()
        val nextStart = state.visibleCards.last + 1
        val nextChars = (nextStart until nextStart + PREFETCH_CARDS)
            .flatMap { charsOfCard(state.cards.getOrNull(it)) }
            .distinct()

        guideJob?.cancel()
        guideJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGuide = currentChars.isNotEmpty(), hasFallbackGlyph = false) }
            for (ch in currentChars) {
                val tf = typefaceResolver.resolveForGlyph(font, ch)
                val guide = guideRepository.getGuide(font, ch)
                _uiState.update {
                    it.copy(
                        glyphGuides = it.glyphGuides + (ch to guide.guide),
                        fallbackTypefaces = it.fallbackTypefaces + (ch to tf.typeface),
                        hasFallbackGlyph = it.hasFallbackGlyph || guide.isFallbackFont || tf.isFallback,
                    )
                }
            }
            _uiState.update { it.copy(isLoadingGuide = false) }
            if (_uiState.value.strokes.isNotEmpty()) {
                strokeVersion++
                scheduleLiveScoring(QUICK_PREVIEW_DEBOUNCE_MS)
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
        currentBrushSizePx = prefs.penWidthMm * pxPerMm
        _currentBrush.value = PilsaBrushFactory.createBrush(
            brushSizePx = currentBrushSizePx,
            stabilizationRatio = prefs.stabilizationRatio,
            color = InkPrimary,
        )
    }

    private data class CachedGrade(
        val guide: GlyphGuideData,
        val polylines: List<List<NormalizedPoint>>,
        val record: GradedSlotRecord,
    )

    companion object {
        private const val PREFETCH_CARDS = 4
        private val SETTINGS_PREVIEW_CHARS = "별몸달빛꽃".toList()
        private const val LIVE_PREVIEW_DEBOUNCE_MS = 900L
        private const val QUICK_PREVIEW_DEBOUNCE_MS = 180L
    }
}
