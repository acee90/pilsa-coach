package com.pilsacoach.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.database.PaperType
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.ToolPosition
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.FontImportResult
import com.pilsacoach.app.core.font.FontRepository
import com.pilsacoach.app.core.font.SafFontImporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val userFonts: List<FontProfileEntity> = emptyList(),
    val dailyTargetMinutes: Int = com.pilsacoach.app.core.database.UserPreferences.DEFAULT_DAILY_MINUTES,
    val allowFingerTesting: Boolean = false,
    val paperType: PaperType = PaperType.GRID,
    val toolPosition: ToolPosition = ToolPosition.TOP,
    val practiceCellSize: PracticeCellSize = PracticeCellSize.MEDIUM,
    val penWidthMm: Float = com.pilsacoach.app.core.database.UserPreferences.DEFAULT_PEN_WIDTH_MM,
    val statusMessage: String? = null,
    val isImporting: Boolean = false,
    val licenseText: String = "",
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fontRepository: FontRepository,
    private val safFontImporter: SafFontImporter,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            fontRepository.fonts.collect { all ->
                _uiState.update { it.copy(userFonts = all.filter { f -> f.isUserImported }) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update {
                    it.copy(
                        dailyTargetMinutes = prefs.dailyTargetMinutes,
                        allowFingerTesting = prefs.allowFingerTesting,
                        paperType = prefs.paperType,
                        toolPosition = prefs.toolPosition,
                        practiceCellSize = prefs.practiceCellSize,
                        penWidthMm = prefs.penWidthMm,
                    )
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val text = runCatching {
                context.assets.open("fonts/OFL-LICENSES.txt").bufferedReader().use { it.readText() }
            }.getOrDefault("라이선스 문서를 불러오지 못했습니다.")
            _uiState.update { it.copy(licenseText = text) }
        }
    }

    fun importFont(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, statusMessage = null) }
            val result = safFontImporter.importFont(uri)
            val msg = when (result) {
                is FontImportResult.Success -> "'${result.profile.displayName}' 폰트를 불러와 적용했어요."
                is FontImportResult.Failure -> result.message
            }
            _uiState.update { it.copy(isImporting = false, statusMessage = msg) }
        }
    }

    fun deleteUserFont(fontId: String) {
        viewModelScope.launch {
            val ok = fontRepository.deleteUserFont(fontId)
            _uiState.update {
                it.copy(statusMessage = if (ok) "사용자 폰트를 삭제했어요." else "폰트를 삭제하지 못했어요.")
            }
        }
    }

    fun setDailyTargetMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyTargetMinutes(minutes)
        }
    }

    fun setPaperType(paper: PaperType) {
        viewModelScope.launch { preferencesRepository.setPaperType(paper) }
    }

    fun setToolPosition(position: ToolPosition) {
        viewModelScope.launch { preferencesRepository.setToolPosition(position) }
    }

    fun setPracticeCellSize(size: PracticeCellSize) {
        viewModelScope.launch { preferencesRepository.setPracticeCellSize(size) }
    }

    fun setPenWidthMm(value: Float) {
        viewModelScope.launch { preferencesRepository.setPenWidthMm(value) }
    }

    fun setAllowFingerTesting(allow: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAllowFingerTesting(allow)
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
