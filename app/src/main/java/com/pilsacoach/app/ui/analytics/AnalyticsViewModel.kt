package com.pilsacoach.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.database.ScoringPersistenceRepository
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.dao.RecentAttemptWithFontRow
import com.pilsacoach.app.core.database.dao.StructureAvgRow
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class JamoCategory(val label: String, val prefix: String) {
    CHO("초성", HangulSyllable.KEY_PREFIX_CHO),
    JUNG("중성", HangulSyllable.KEY_PREFIX_JUNG),
    JONG("받침", HangulSyllable.KEY_PREFIX_JONG),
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

        viewModelScope.launch {
            combine(
                fontRepository.fonts,
                persistenceRepository.observeAllStats(),
                selectedJamoCategory,
                fontScopedData,
                isStartingSession,
            ) { fonts, allStats, category, (fontId, structAvgs, recents), starting ->
                buildUiState(
                    fonts = fonts,
                    fontId = fontId,
                    category = category,
                    allStats = allStats,
                    structAvgs = structAvgs,
                    recents = recents,
                    isStartingSession = starting,
                )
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

    private fun buildUiState(
        fonts: List<FontProfileEntity>,
        fontId: String?,
        category: JamoCategory,
        allStats: List<HangulStatEntity>,
        structAvgs: List<StructureAvgRow>,
        recents: List<RecentAttemptWithFontRow>,
        isStartingSession: Boolean,
    ): AnalyticsUiState {
        val emaByStruct = allStats
            .filter { it.key.startsWith(HangulSyllable.KEY_PREFIX_STRUCT) }
            .associateBy { it.key.removePrefix(HangulSyllable.KEY_PREFIX_STRUCT) }

        val avgByStruct = structAvgs.associateBy { it.structureType }

        // '전체' 필터일 때는 EMA 점수 기준, 특정 폰트 필터일 때는 해당 폰트의 시도 평균 기준
        val rawItems = HangulStructureType.entries.map { structure ->
            if (fontId == null) {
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
            allStats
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
            fonts = fonts,
            selectedFontId = fontId,
            selectedJamoCategory = category,
            structureItems = structureItems,
            jamoRankings = jamoRankings,
            recentAttempts = recents,
            isStartingSession = isStartingSession,
        )
    }
}
