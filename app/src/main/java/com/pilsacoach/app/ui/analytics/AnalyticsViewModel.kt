package com.pilsacoach.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.curriculum.HeatmapGridModel
import com.pilsacoach.app.core.curriculum.HeatmapMonthModel
import com.pilsacoach.app.core.curriculum.PracticeHeatmapBuilder
import com.pilsacoach.app.core.curriculum.StreakCalculator
import com.pilsacoach.app.core.database.DailyPracticeSummary
import com.pilsacoach.app.core.database.ScoringPersistenceRepository
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.dao.RecentAttemptWithFontRow
import com.pilsacoach.app.core.database.dao.StructureAvgRow
import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.hangul.HangulSyllable
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

enum class JamoCategory(val label: String, val prefix: String) {
    CHO("초성", HangulSyllable.KEY_PREFIX_CHO),
    JUNG("중성", HangulSyllable.KEY_PREFIX_JUNG),
    JONG("받침", HangulSyllable.KEY_PREFIX_JONG),
}

enum class HeatmapViewMode(val label: String) {
    FULL_PERIOD("전체 잔디"),
    MONTHLY("월별 달력"),
}

data class StructureScoreItem(
    val structure: HangulStructureType,
    val score: Float?,
    val attemptCount: Int,
    val isWeakTop2: Boolean,
)

data class JamoRankItem(
    val jamo: String,
    val emaScore: Float,
    val attemptCount: Int,
)

data class AnalyticsUiState(
    val fonts: List<FontProfileEntity> = emptyList(),
    val selectedFontId: String? = null, // null = 전체
    val selectedJamoCategory: JamoCategory = JamoCategory.CHO,
    val structureItems: List<StructureScoreItem> = HangulStructureType.entries.map {
        StructureScoreItem(it, null, 0, false)
    },
    val jamoRankings: Map<JamoCategory, List<JamoRankItem>> = emptyMap(),
    val recentAttempts: List<RecentAttemptWithFontRow> = emptyList(),
    val heatmapViewMode: HeatmapViewMode = HeatmapViewMode.FULL_PERIOD,
    val displayedMonth: YearMonth = YearMonth.now(),
    val canGoNextMonth: Boolean = false,
    val isCurrentMonth: Boolean = true,
    val fullPeriodHeatmap: HeatmapGridModel = PracticeHeatmapBuilder.buildFullPeriodGrid(
        today = LocalDate.now(),
        earliestDate = null,
        streaksByDay = emptyMap(),
    ),
    val monthlyHeatmap: HeatmapMonthModel = PracticeHeatmapBuilder.buildMonthGrid(
        yearMonth = YearMonth.now(),
        today = LocalDate.now(),
        streaksByDay = emptyMap(),
    ),
    val selectedEpochDay: Long = LocalDate.now().toEpochDay(),
    val selectedDaySummary: DailyPracticeSummary? = null,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalGoalMetDays: Int = 0,
    val totalCompletedChars: Int = 0,
    val isStartingSession: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val fontRepository: FontRepository,
    private val persistenceRepository: ScoringPersistenceRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val selectedFontFilter = MutableStateFlow<String?>(null)
    private val selectedJamoCategory = MutableStateFlow(JamoCategory.CHO)
    private val isStartingSession = MutableStateFlow(false)

    private val heatmapViewMode = MutableStateFlow(HeatmapViewMode.FULL_PERIOD)
    private val displayedMonth = MutableStateFlow(YearMonth.now())
    private val selectedEpochDay = MutableStateFlow(LocalDate.now().toEpochDay())

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            fontRepository.ensureSeeded()
        }

        val fontScopedData = selectedFontFilter.flatMapLatest { fontId ->
            combine(
                persistenceRepository.observeStructureAverages(fontId),
                persistenceRepository.observeRecentAttempts(fontId, limit = 25),
            ) { structAvgs, recents ->
                Triple(fontId, structAvgs, recents)
            }
        }

        val analyticsBundleFlow = combine(
            fontRepository.fonts,
            persistenceRepository.observeAllStats(),
            selectedJamoCategory,
            fontScopedData,
            isStartingSession,
        ) { fonts, allStats, category, (fontId, structAvgs, recents), starting ->
            AnalyticsBundle(
                fonts = fonts,
                fontId = fontId,
                category = category,
                allStats = allStats,
                structAvgs = structAvgs,
                recents = recents,
                isStartingSession = starting,
            )
        }

        val monthStreaksFlow = displayedMonth.flatMapLatest { ym ->
            val rangeStart = PracticeHeatmapBuilder.startOfSundayWeek(ym.atDay(1)).toEpochDay()
            val rangeEnd = ym.atEndOfMonth().toEpochDay()
            sessionRepository.observeDailyStreaksInRange(rangeStart, rangeEnd)
                .map { streaks -> ym to streaks }
        }

        val selectedSummaryFlow = selectedEpochDay.flatMapLatest { epochDay ->
            sessionRepository.observeDailySummary(epochDay)
        }

        val heatmapBundleFlow = combine(
            sessionRepository.observeAllDailyStreaks(),
            monthStreaksFlow,
            heatmapViewMode,
            selectedSummaryFlow,
        ) { allStreaks, (ym, monthStreaks), viewMode, selectedSummary ->
            buildHeatmapBundle(
                allStreaks = allStreaks,
                yearMonth = ym,
                monthStreaks = monthStreaks,
                viewMode = viewMode,
                selectedSummary = selectedSummary,
            )
        }

        viewModelScope.launch {
            combine(analyticsBundleFlow, heatmapBundleFlow) { analytics, heatmap ->
                buildUiState(analytics, heatmap)
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    fun selectFontFilter(fontId: String?) {
        selectedFontFilter.value = fontId
    }

    fun selectJamoCategory(category: JamoCategory) {
        selectedJamoCategory.value = category
    }

    fun selectHeatmapViewMode(mode: HeatmapViewMode) {
        heatmapViewMode.value = mode
    }

    fun previousMonth() {
        displayedMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        val currentMonth = YearMonth.now()
        displayedMonth.update { displayed ->
            if (displayed.isBefore(currentMonth)) displayed.plusMonths(1) else displayed
        }
    }

    fun jumpToCurrentMonth() {
        displayedMonth.value = YearMonth.now()
    }

    fun selectHeatmapDay(epochDay: Long) {
        selectedEpochDay.value = epochDay
    }

    fun startWeakFocusSession(
        structure: HangulStructureType,
        onSessionReady: (Long) -> Unit,
    ) {
        if (isStartingSession.value) return
        viewModelScope.launch {
            isStartingSession.value = true
            try {
                val fontId = selectedFontFilter.value ?: fontRepository.getSelectedFont().id
                val sessionId = sessionRepository.createWeakFocusSession(
                    fontId = fontId,
                    structure = structure,
                )
                onSessionReady(sessionId)
            } finally {
                isStartingSession.value = false
            }
        }
    }

    private fun buildHeatmapBundle(
        allStreaks: List<DailyStreakEntity>,
        yearMonth: YearMonth,
        monthStreaks: List<DailyStreakEntity>,
        viewMode: HeatmapViewMode,
        selectedSummary: DailyPracticeSummary,
    ): HeatmapBundle {
        val today = LocalDate.now()
        val currentMonth = YearMonth.from(today)
        val allByDay = allStreaks.associateBy { it.dateEpochDay }
        val monthByDay = monthStreaks.associateBy { it.dateEpochDay }
        val earliestDate = allStreaks.minOfOrNull { it.dateEpochDay }?.let { LocalDate.ofEpochDay(it) }
        val goalMetDays = allStreaks.filter { it.goalMet }.map { it.dateEpochDay }

        return HeatmapBundle(
            viewMode = viewMode,
            displayedMonth = yearMonth,
            canGoNextMonth = yearMonth.isBefore(currentMonth),
            isCurrentMonth = yearMonth == currentMonth,
            fullPeriodHeatmap = PracticeHeatmapBuilder.buildFullPeriodGrid(
                today = today,
                earliestDate = earliestDate,
                streaksByDay = allByDay,
            ),
            monthlyHeatmap = PracticeHeatmapBuilder.buildMonthGrid(
                yearMonth = yearMonth,
                today = today,
                streaksByDay = monthByDay,
            ),
            selectedEpochDay = selectedSummary.epochDay,
            selectedDaySummary = selectedSummary,
            currentStreak = StreakCalculator.computeCurrentStreak(goalMetDays, today.toEpochDay()),
            longestStreak = StreakCalculator.computeLongestStreak(goalMetDays),
            totalGoalMetDays = goalMetDays.size,
            totalCompletedChars = allStreaks.sumOf { it.completedChars },
        )
    }

    private fun buildUiState(
        analytics: AnalyticsBundle,
        heatmap: HeatmapBundle,
    ): AnalyticsUiState {
        val emaByStruct = analytics.allStats
            .filter { it.key.startsWith(HangulSyllable.KEY_PREFIX_STRUCT) }
            .associateBy { it.key.removePrefix(HangulSyllable.KEY_PREFIX_STRUCT) }

        val avgByStruct = analytics.structAvgs.associateBy { it.structureType }

        // '전체' 필터일 때는 EMA 점수 기준, 특정 폰트 필터일 때는 해당 폰트의 시도 평균 기준
        val rawItems = HangulStructureType.entries.map { structure ->
            if (analytics.fontId == null) {
                val stat = emaByStruct[structure.name]
                val avgRow = avgByStruct[structure.name]
                Triple(
                    structure,
                    stat?.emaScore ?: avgRow?.avgScore,
                    stat?.attemptCount ?: avgRow?.attemptCount ?: 0,
                )
            } else {
                val avgRow = avgByStruct[structure.name]
                Triple(structure, avgRow?.avgScore, avgRow?.attemptCount ?: 0)
            }
        }

        val weakTop2Set = rawItems
            .filter { it.second != null && it.third > 0 }
            .sortedBy { it.second }
            .take(2)
            .map { it.first }
            .toSet()

        val structureItems = rawItems.map { (structure, score, count) ->
            StructureScoreItem(
                structure = structure,
                score = score,
                attemptCount = count,
                isWeakTop2 = structure in weakTop2Set,
            )
        }

        val jamoRankings = JamoCategory.entries.associateWith { cat ->
            analytics.allStats
                .filter { it.key.startsWith(cat.prefix) }
                .map {
                    JamoRankItem(
                        jamo = it.key.removePrefix(cat.prefix),
                        emaScore = it.emaScore,
                        attemptCount = it.attemptCount,
                    )
                }
                .sortedBy { it.emaScore }
        }

        return AnalyticsUiState(
            fonts = analytics.fonts,
            selectedFontId = analytics.fontId,
            selectedJamoCategory = analytics.category,
            structureItems = structureItems,
            jamoRankings = jamoRankings,
            recentAttempts = analytics.recents,
            heatmapViewMode = heatmap.viewMode,
            displayedMonth = heatmap.displayedMonth,
            canGoNextMonth = heatmap.canGoNextMonth,
            isCurrentMonth = heatmap.isCurrentMonth,
            fullPeriodHeatmap = heatmap.fullPeriodHeatmap,
            monthlyHeatmap = heatmap.monthlyHeatmap,
            selectedEpochDay = heatmap.selectedEpochDay,
            selectedDaySummary = heatmap.selectedDaySummary,
            currentStreak = heatmap.currentStreak,
            longestStreak = heatmap.longestStreak,
            totalGoalMetDays = heatmap.totalGoalMetDays,
            totalCompletedChars = heatmap.totalCompletedChars,
            isStartingSession = analytics.isStartingSession,
        )
    }

    private data class AnalyticsBundle(
        val fonts: List<FontProfileEntity>,
        val fontId: String?,
        val category: JamoCategory,
        val allStats: List<HangulStatEntity>,
        val structAvgs: List<StructureAvgRow>,
        val recents: List<RecentAttemptWithFontRow>,
        val isStartingSession: Boolean,
    )

    private data class HeatmapBundle(
        val viewMode: HeatmapViewMode,
        val displayedMonth: YearMonth,
        val canGoNextMonth: Boolean,
        val isCurrentMonth: Boolean,
        val fullPeriodHeatmap: HeatmapGridModel,
        val monthlyHeatmap: HeatmapMonthModel,
        val selectedEpochDay: Long,
        val selectedDaySummary: DailyPracticeSummary,
        val currentStreak: Int,
        val longestStreak: Int,
        val totalGoalMetDays: Int,
        val totalCompletedChars: Int,
    )
}
