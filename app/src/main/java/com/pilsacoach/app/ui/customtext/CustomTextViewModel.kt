package com.pilsacoach.app.ui.customtext

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pilsacoach.app.core.curriculum.TextLineTokenizer
import com.pilsacoach.app.core.database.SessionRepository
import com.pilsacoach.app.core.database.dao.CustomTextDao
import com.pilsacoach.app.core.database.entities.CustomTextEntity
import com.pilsacoach.app.core.font.FontRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CustomTextUiState(
    val title: String = "",
    val content: String = "",
    val previewLineCount: Int = 0,
    val previewCardCount: Int = 0,
    val savedItems: List<CustomTextEntity> = emptyList(),
    val noticeMessage: String? = null,
    val isStarting: Boolean = false,
)

@HiltViewModel
class CustomTextViewModel @Inject constructor(
    private val customTextDao: CustomTextDao,
    private val fontRepository: FontRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomTextUiState())
    val uiState: StateFlow<CustomTextUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            customTextDao.observeAll().collect { items ->
                _uiState.update { it.copy(savedItems = items) }
            }
        }
    }

    fun onTitleChanged(value: String) {
        _uiState.update { it.copy(title = value.take(40), noticeMessage = null) }
    }

    fun onContentChanged(value: String) {
        val lines = TextLineTokenizer.wrapLines(value)
        val cards = TextLineTokenizer.splitIntoSentenceCards(value)
        _uiState.update {
            it.copy(
                content = value.take(500),
                previewLineCount = lines.size,
                previewCardCount = cards.size,
                noticeMessage = null,
            )
        }
    }

    fun saveAndPractice(onSessionReady: (Long) -> Unit) {
        val state = _uiState.value
        val trimmed = state.content.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(noticeMessage = "필사할 문장을 입력해 주세요.") }
            return
        }
        val title = state.title.trim().ifBlank { trimmed.take(16) }
        viewModelScope.launch {
            _uiState.update { it.copy(isStarting = true, noticeMessage = null) }
            val font = fontRepository.getSelectedFont()
            val id = customTextDao.upsert(
                CustomTextEntity(
                    title = title,
                    content = trimmed,
                    lastPracticedAt = System.currentTimeMillis(),
                    createdAt = System.currentTimeMillis(),
                ),
            )
            val sid = sessionRepository.createCustomTextSession(
                fontId = font.id,
                customTextId = id,
                title = title,
                content = trimmed,
            )
            _uiState.update {
                it.copy(title = "", content = "", previewLineCount = 0, previewCardCount = 0, isStarting = false)
            }
            onSessionReady(sid)
        }
    }

    fun practiceSaved(item: CustomTextEntity, onSessionReady: (Long) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isStarting = true) }
            val font = fontRepository.getSelectedFont()
            val sid = sessionRepository.createCustomTextSession(
                fontId = font.id,
                customTextId = item.id,
                title = item.title,
                content = item.content,
            )
            _uiState.update { it.copy(isStarting = false) }
            onSessionReady(sid)
        }
    }

    fun deleteSaved(id: Long) {
        viewModelScope.launch {
            customTextDao.deleteById(id)
        }
    }
}
