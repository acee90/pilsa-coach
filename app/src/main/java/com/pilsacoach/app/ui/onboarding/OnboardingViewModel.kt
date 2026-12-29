package com.pilsacoach.app.ui.onboarding

import android.graphics.Typeface
import androidx.compose.ui.unit.IntSize
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.database.GradedSlotRecord
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FallbackTypefaceResolver
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.PilsaBrushFactory
import com.pilsacoach.app.core.ink.StrokeEraser
import com.pilsacoach.app.core.ink.StrokePointExtractor
import com.pilsacoach.app.core.scoring.ScoringEngine
import com.pilsacoach.app.core.skeleton.GlyphGuideRepository
import com.pilsacoach.app.ui.theme.InkPrimary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class OnboardingStep(val number: Int, val title: String) {
    FONT(1, "목표 글씨체 선택"),
    QUOTA(2, "하루 연습 할당량"),
    DIAGNOSTIC(3, "6글자 자력 진단"),
}

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.FONT,
    val fonts: List<FontProfileEntity> = emptyList(),
    val selectedFontId: String? = null,
    val targetMinutes: Int = 10,
    val diagnosticIndex: Int = 0,
    val diagnosticChars: List<Char> = HangulStructureType.entries.map { it.representativeChar },
    val slots: List<CellSlot> = emptyList(),
    val currentStrokes: List<Stroke> = emptyList(),
    val allowFingerTesting: Boolean = false,
    val noticeMessage: String? = null,
    val isSaving: Boolean = false,
    val completed: Boolean = false,
) {
    val currentDiagnosticChar: Char
        get() = diagnosticChars[diagnosticIndex.coerceIn(0, diagnosticChars.lastIndex)]
    val currentStructure: HangulStructureType
        get() = HangulStructureType.entries[diagnosticIndex.coerceIn(0, HangulStructureType.entries.lastIndex)]
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val fontRepository: FontRepository,
    private val typefaceResolver: FallbackTypefaceResolver,
    private val guideRepository: GlyphGuideRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val eraser = StrokeEraser()
    private val capturedRecords = ArrayList<GradedSlotRecord>()
    private var diagnosticStartedAt: Long = 0L
    private var canvasSize: IntSize = IntSize.Zero
    private var density: Float = 2f
    private var brushSizePx: Float = UserPreferences.DEFAULT_BRUSH_SIZE_DP * density

    private val _currentBrush = MutableStateFlow(
        PilsaBrushFactory.createBrush(brushSizePx, UserPreferences.DEFAULT_STABILIZATION_RATIO, InkPrimary),
    )
    val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()
    fun getCurrentBrush(): Brush = _currentBrush.value

    init {
        viewModelScope.launch {
            fontRepository.ensureSeeded()
            fontRepository.fonts.collect { fonts ->
                val selected = fonts.firstOrNull { it.isSelected } ?: fonts.firstOrNull()
                _uiState.update {
                    it.copy(
                        fonts = fonts,
                        selectedFontId = it.selectedFontId ?: selected?.id,
                    )
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(allowFingerTesting = prefs.allowFingerTesting) }
                brushSizePx = prefs.brushSizeDp * density
                _currentBrush.value = PilsaBrushFactory.createBrush(
                    brushSizePx = brushSizePx,
                    stabilizationRatio = prefs.stabilizationRatio,
                    color = InkPrimary,
                )
            }
        }
    }

    fun resolvePreviewTypeface(font: FontProfileEntity): Typeface =
        typefaceResolver.resolveForFont(font)

    fun onDensityChanged(newDensity: Float) {
        if (newDensity <= 0f || newDensity == density) return
        density = newDensity
        brushSizePx = UserPreferences.DEFAULT_BRUSH_SIZE_DP * density
        _currentBrush.value = PilsaBrushFactory.createBrush(
            brushSizePx = brushSizePx,
            stabilizationRatio = UserPreferences.DEFAULT_STABILIZATION_RATIO,
            color = InkPrimary,
        )
        recomputeSlot()
    }

    fun onCanvasSizeChanged(size: IntSize) {
        if (size == canvasSize || size.width <= 0 || size.height <= 0) return
        canvasSize = size
        recomputeSlot()
    }

    fun selectFont(fontId: String) {
        _uiState.update { it.copy(selectedFontId = fontId) }
        viewModelScope.launch { fontRepository.selectFont(fontId) }
    }

    fun selectQuota(minutes: Int) {
        _uiState.update { it.copy(targetMinutes = minutes) }
    }

    fun nextStep() {
        val state = _uiState.value
        when (state.step) {
            OnboardingStep.FONT -> _uiState.update { it.copy(step = OnboardingStep.QUOTA) }
            OnboardingStep.QUOTA -> {
                capturedRecords.clear()
                diagnosticStartedAt = System.currentTimeMillis()
                _uiState.update {
                    it.copy(
                        step = OnboardingStep.DIAGNOSTIC,
                        diagnosticIndex = 0,
                        currentStrokes = emptyList(),
                        noticeMessage = null,
                    )
                }
                recomputeSlot()
                val font = state.fonts.firstOrNull { it.id == state.selectedFontId } ?: state.fonts.firstOrNull()
                if (font != null) {
                    viewModelScope.launch {
                        guideRepository.prefetch(font, state.diagnosticChars)
                    }
                }
            }
            OnboardingStep.DIAGNOSTIC -> Unit
        }
    }

    fun prevStep() {
        val state = _uiState.value
        when (state.step) {
            OnboardingStep.FONT -> Unit
            OnboardingStep.QUOTA -> _uiState.update { it.copy(step = OnboardingStep.FONT) }
            OnboardingStep.DIAGNOSTIC -> _uiState.update {
                it.copy(step = OnboardingStep.QUOTA, currentStrokes = emptyList(), noticeMessage = null)
            }
        }
    }

    fun onStrokesFinished(finished: List<Stroke>) {
        if (finished.isEmpty()) return
        _uiState.update { it.copy(currentStrokes = it.currentStrokes + finished, noticeMessage = null) }
    }

    fun startErase() = eraser.startErase()
    fun endErase() = eraser.endErase()

    fun eraseAt(x: Float, y: Float): Boolean {
        val current = _uiState.value.currentStrokes
        val updated = eraser.eraseAt(x, y, current)
        return if (updated.size != current.size) {
            _uiState.update { it.copy(currentStrokes = updated) }
            true
        } else {
            false
        }
    }

    fun clearCurrentChar() {
        _uiState.update { it.copy(currentStrokes = emptyList(), noticeMessage = null) }
    }

    fun submitCurrentDiagnosticChar() {
        val state = _uiState.value
        if (state.isSaving) return
        if (state.currentStrokes.isEmpty()) {
            _uiState.update { it.copy(noticeMessage = "격자 칸 안에 '${state.currentDiagnosticChar}'를 써주세요.") }
            return
        }
        val slot = state.slots.firstOrNull() ?: return
        val font = state.fonts.firstOrNull { it.id == state.selectedFontId } ?: state.fonts.firstOrNull() ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, noticeMessage = null) }
            val guide = guideRepository.getGuide(font, state.currentDiagnosticChar).guide
            val polylines = StrokePointExtractor.extractNormalizedPolylines(state.currentStrokes, slot.rect)
            val result = ScoringEngine.scoreCharacter(
                targetChar = state.currentDiagnosticChar,
                guide = guide,
                userPolylines = polylines,
            )
            capturedRecords.add(
                GradedSlotRecord(
                    slot = slot,
                    strokes = state.currentStrokes,
                    brushSizePx = brushSizePx,
                    result = result,
                ),
            )

            if (state.diagnosticIndex < state.diagnosticChars.lastIndex) {
                _uiState.update {
                    it.copy(
                        diagnosticIndex = it.diagnosticIndex + 1,
                        currentStrokes = emptyList(),
                        isSaving = false,
                    )
                }
                recomputeSlot()
            } else {
                val elapsed = System.currentTimeMillis() - diagnosticStartedAt
                sessionRepository.saveOnboardingDiagnostic(
                    fontId = font.id,
                    targetMinutes = state.targetMinutes,
                    records = capturedRecords,
                    elapsedMillis = elapsed,
                )
                _uiState.update { it.copy(isSaving = false, completed = true) }
            }
        }
    }

    private fun recomputeSlot() {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val w = canvasSize.width.toFloat()
        val h = canvasSize.height.toFloat()
        val cellSize = minOf(w * 0.72f, h * 0.86f)
        val left = (w - cellSize) * 0.5f
        val top = (h - cellSize) * 0.5f
        val slot = CellSlot(
            index = 0,
            row = 0,
            col = 0,
            targetChar = _uiState.value.currentDiagnosticChar,
            cellStage = CellStage.BLANK,
            rect = CellRect(left, top, left + cellSize, top + cellSize),
        )
        _uiState.update { it.copy(slots = listOf(slot)) }
    }
}
