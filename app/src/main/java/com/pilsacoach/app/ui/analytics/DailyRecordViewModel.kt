package com.pilsacoach.app.ui.analytics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class DayAttemptSort(val label: String) {
    CHRONOLOGICAL("시간순"),
    LOWEST_SCORE("점수 낮은 순"),
}

data class DailyRecordUiState(
    val epochDay: Long,
    val date: LocalDate,
    val summary: DailyPracticeSummary? = null,
    val sessions: List<PracticeSessionEntity> = emptyList(),
    val attempts: List<DayAttemptWithFontRow> = emptyList(),
    val fonts: List<FontProfileEntity> = emptyList(),
    val sortOrder: DayAttemptSort = DayAttemptSort.CHRONOLOGICAL,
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

        viewModelScope.launch {
            combine(
                sessionRepository.observeDailySummary(epochDay),
                sessionRepository.observeDaySessions(epochDay),
                sessionRepository.observeDayAttempts(epochDay),
                fontRepository.fonts,
                sortOrder,
            ) { summary, sessions, attempts, fonts, sort ->
                val sortedAttempts = when (sort) {
                    DayAttemptSort.CHRONOLOGICAL -> attempts.sortedBy { it.createdAt }
                    DayAttemptSort.LOWEST_SCORE -> attempts.sortedWith(
                        compareBy<DayAttemptWithFontRow> { it.scoreTotal }.thenBy { it.createdAt },
                    )
                }
                DailyRecordUiState(
                    epochDay = epochDay,
                    date = LocalDate.ofEpochDay(epochDay),
                    summary = summary,
                    sessions = sessions,
                    attempts = sortedAttempts,
                    fonts = fonts,
                    sortOrder = sort,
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
}
