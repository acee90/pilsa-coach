package com.pilsacoach.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.curriculum.QuotaSpec
import com.pilsacoach.app.core.curriculum.SessionPlanner
import com.pilsacoach.app.core.curriculum.SkillTier
import com.pilsacoach.app.core.curriculum.SkillTierEvaluator
import com.pilsacoach.app.core.curriculum.StreakCalculator
import com.pilsacoach.app.core.database.ScoringPersistenceRepository
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.hangul.HangulSyllable
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class WeakSummaryItem(
    val structure: HangulStructureType,
    val emaScore: Float?,
    val attemptCount: Int,
)

data class HomeUiState(
    val selectedFont: FontProfileEntity? = null,
    val targetMinutes: Int = 10,
    val skillTier: SkillTier = SkillTier.BEGINNER,
    val streakDays: Int = 0,
    val todayGoalMet: Boolean = false,
    val resumableSession: PracticeSessionEntity? = null,
    val weakTop2: List<WeakSummaryItem> = emptyList(),
    val quotaSpec: QuotaSpec = QuotaSpec.forQuotaAndTier(10, SkillTier.BEGINNER),
    val isStartingSession: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val fontRepository: FontRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionRepository: SessionRepository,
    private val persistenceRepository: ScoringPersistenceRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            fontRepository.ensureSeeded()
        }

        val metaFlow = combine(
            fontRepository.fonts,
            preferencesRepository.preferences,
            sessionRepository.observeResumableDailySession(),
        ) { fonts, prefs, resumable ->
            Triple(fonts.firstOrNull { it.isSelected } ?: fonts.firstOrNull(), prefs.dailyTargetMinutes, resumable)
        }

        val progressFlow = combine(
            sessionRepository.observeCompletedDailyCount(),
            sessionRepository.observeRecentIndependentScores(50),
            sessionRepository.observeGoalMetDays(),
            persistenceRepository.observeAllStats(),
        ) { completedCount, recentScores, goalMetDays, allStats ->
            ProgressBundle(completedCount, recentScores, goalMetDays, allStats)
        }

        viewModelScope.launch {
            combine(metaFlow, progressFlow) { (font, minutes, resumable), progress ->
                val recent30 = progress.recentScores.take(30)
                val tier = SkillTierEvaluator.evaluate(
                    completedSessions = progress.completedCount,
                    recent30Avg = recent30.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                    recent50Avg = progress.recentScores.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                )
                val today = LocalDate.now().toEpochDay()
                val streak = StreakCalculator.computeCurrentStreak(progress.goalMetDays, today)
                val todayMet = today in progress.goalMetDays

                val byStruct = progress.allStats
                    .filter { it.key.startsWith(HangulSyllable.KEY_PREFIX_STRUCT) }
                    .associateBy { it.key.removePrefix(HangulSyllable.KEY_PREFIX_STRUCT) }

                val weakTop2 = SessionPlanner.selectWeakTop2(progress.allStats).map { struct ->
                    val stat = byStruct[struct.name]
                    WeakSummaryItem(
                        structure = struct,
                        emaScore = stat?.emaScore,
                        attemptCount = stat?.attemptCount ?: 0,
                    )
                }

                HomeUiState(
                    selectedFont = font,
                    targetMinutes = minutes,
                    skillTier = tier,
                    streakDays = streak,
                    todayGoalMet = todayMet,
                    resumableSession = resumable,
                    weakTop2 = weakTop2,
                    quotaSpec = QuotaSpec.forQuotaAndTier(minutes, tier),
                    isStartingSession = _uiState.value.isStartingSession,
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun selectQuotaMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyTargetMinutes(minutes)
        }
    }

    fun startOrResumeDailySession(onSessionReady: (Long) -> Unit) {
        val state = _uiState.value
        if (state.isStartingSession) return
        val resumable = state.resumableSession
        if (resumable != null) {
            onSessionReady(resumable.id)
            return
        }
        val font = state.selectedFont ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingSession = true) }
            val sid = sessionRepository.createDailyMixSession(font.id, state.targetMinutes)
            _uiState.update { it.copy(isStartingSession = false) }
            onSessionReady(sid)
        }
    }

    fun startWeakFocusSession(structure: HangulStructureType, onSessionReady: (Long) -> Unit) {
        val state = _uiState.value
        if (state.isStartingSession) return
        val font = state.selectedFont ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingSession = true) }
            val sid = sessionRepository.createWeakFocusSession(font.id, structure)
            _uiState.update { it.copy(isStartingSession = false) }
            onSessionReady(sid)
        }
    }

    private data class ProgressBundle(
        val completedCount: Int,
        val recentScores: List<Float>,
        val goalMetDays: List<Long>,
        val allStats: List<HangulStatEntity>,
    )
}
