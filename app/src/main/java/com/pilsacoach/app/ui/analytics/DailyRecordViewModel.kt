package com.pilsacoach.app.ui.analytics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.curriculum.DailyAttemptRecord
import com.pilsacoach.app.core.curriculum.DailyGroupPreview
import com.pilsacoach.app.core.curriculum.DailyRecordAggregator
import com.pilsacoach.app.core.curriculum.DayAttemptFilter
import com.pilsacoach.app.core.curriculum.DayAttemptSort
import com.pilsacoach.app.core.database.DailyPracticeSummary
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.dao.DayAttemptWithFontRow
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import com.pilsacoach.app.core.font.FontRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DailyRecordUiState(
    val epochDay: Long,
    val date: LocalDate,
    val summary: DailyPracticeSummary? = null,
    val sessions: List<PracticeSessionEntity> = emptyList(),
    val allOriginalRecords: List<DailyAttemptRecord> = emptyList(),
    val visibleRecords: List<DailyAttemptRecord> = emptyList(),
    val wordAndSentenceGroups: List<DailyGroupPreview> = emptyList(),
    val externalRewrites: List<DayAttemptWithFontRow> = emptyList(),
    val renewedCount: Int = 0,
    val lowScoreCandidateIds: List<Long> = emptyList(),
    val selectedAttemptIds: Set<Long> = emptySet(),
    val fonts: List<FontProfileEntity> = emptyList(),
    val sortOrder: DayAttemptSort = DayAttemptSort.CHRONOLOGICAL,
    val scoreFilter: DayAttemptFilter = DayAttemptFilter.ALL,
    val isLoading: Boolean = true,
)

@HiltViewModel
class DailyRecordViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val fontRepository: FontRepository,
) : ViewModel() {

    private val epochDay: Long = savedStateHandle.get<Long>("epochDay") ?: LocalDate.now().toEpochDay()
    private val sortOrder = MutableStateFlow(DayAttemptSort.CHRONOLOGICAL)
    private val scoreFilter = MutableStateFlow(DayAttemptFilter.ALL)
    private val selectedAttemptIds = MutableStateFlow<Set<Long>>(emptySet())

    private val _uiState = MutableStateFlow(
        DailyRecordUiState(
            epochDay = epochDay,
            date = LocalDate.ofEpochDay(epochDay),
        ),
    )
    val uiState: StateFlow<DailyRecordUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            fontRepository.ensureSeeded()
        }

        val dataFlow = combine(
            sessionRepository.observeDailySummary(epochDay),
            sessionRepository.observeDaySessions(epochDay),
            sessionRepository.observeDayAttempts(epochDay),
            sessionRepository.observeDayOriginalRewrites(epochDay),
            fontRepository.fonts,
        ) { summary, sessions, attempts, rewrites, fonts ->
            DayDataBundle(summary, sessions, attempts, rewrites, fonts)
        }

        val controlsFlow = combine(sortOrder, scoreFilter, selectedAttemptIds) { sort, filter, selected ->
            DayControls(sort, filter, selected)
        }

        viewModelScope.launch {
            combine(dataFlow, controlsFlow) { data, controls ->
                val allOriginals = DailyRecordAggregator.buildAttemptRecords(
                    dayOriginals = data.attempts,
                    rewritesForOriginals = data.rewrites,
                )
                val originalIds = allOriginals.mapTo(HashSet()) { it.original.id }
                val visible = DailyRecordAggregator.filterAndSort(
                    records = allOriginals,
                    filter = controls.filter,
                    sort = controls.sort,
                )
                val groups = DailyRecordAggregator.buildWordAndSentenceGroups(allOriginals)
                val externalRewrites = DailyRecordAggregator.extractExternalRewrites(
                    allDayAttempts = data.attempts,
                    originalIds = originalIds,
                )
                val validSelected = controls.selected.filterTo(HashSet()) { it in originalIds }

                DailyRecordUiState(
                    epochDay = epochDay,
                    date = LocalDate.ofEpochDay(epochDay),
                    summary = data.summary,
                    sessions = data.sessions,
                    allOriginalRecords = allOriginals,
                    visibleRecords = visible,
                    wordAndSentenceGroups = groups,
                    externalRewrites = externalRewrites,
                    renewedCount = allOriginals.count { it.isRenewed },
                    lowScoreCandidateIds = DailyRecordAggregator.selectLowScoreRewriteCandidates(allOriginals),
                    selectedAttemptIds = validSelected,
                    fonts = data.fonts,
                    sortOrder = controls.sort,
                    scoreFilter = controls.filter,
                    isLoading = false,
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun selectSortOrder(order: DayAttemptSort) {
        sortOrder.value = order
    }

    fun selectScoreFilter(filter: DayAttemptFilter) {
        scoreFilter.value = filter
    }

    fun toggleAttemptSelection(attemptId: Long) {
        selectedAttemptIds.update { current ->
            if (attemptId in current) current - attemptId else current + attemptId
        }
    }

    fun clearSelection() {
        selectedAttemptIds.value = emptySet()
    }

    fun orderedSelectedIds(): List<Long> {
        val state = _uiState.value
        val selected = state.selectedAttemptIds
        if (selected.isEmpty()) return emptyList()
        val fromVisible = state.visibleRecords.map { it.original.id }.filter { it in selected }
        val remainder = state.allOriginalRecords.map { it.original.id }.filter { it in selected && it !in fromVisible }
        return fromVisible + remainder
    }

    private data class DayDataBundle(
        val summary: DailyPracticeSummary,
        val sessions: List<PracticeSessionEntity>,
        val attempts: List<DayAttemptWithFontRow>,
        val rewrites: List<DayAttemptWithFontRow>,
        val fonts: List<FontProfileEntity>,
    )

    private data class DayControls(
        val sort: DayAttemptSort,
        val filter: DayAttemptFilter,
        val selected: Set<Long>,
    )
}
