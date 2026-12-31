package com.tracecraft.app.feature.messaging.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.messaging.domain.repository.MessagingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ConversationsViewModel(
    private val messagingRepository: MessagingRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ConversationsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            messagingRepository.observeConversations()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.localizedMessage ?: "Unable to load conversations.",
                        )
                    }
                }
                .collect { conversations ->
                    _uiState.update {
                        it.copy(conversations = conversations, isLoading = false, error = null)
                    }
                }
        }
    }

    fun openConversationForReport(reportId: String) {
        if (_uiState.value.isOpeningConversation) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isOpeningConversation = true, openedConversationId = null, error = null)
            }
            try {
                val conversationId = messagingRepository.openConversationForReport(reportId)
                _uiState.update {
                    it.copy(
                        isOpeningConversation = false,
                        openedConversationId = conversationId,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isOpeningConversation = false,
                        error = error.localizedMessage ?: "Unable to open this conversation.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isOpeningConversation = false,
                        error = error.message ?: "Unable to open this conversation.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isOpeningConversation = false,
                        error = error.localizedMessage ?: "Unable to open this conversation.",
                    )
                }
            }
        }
    }

    fun clearOpenedConversation() {
        _uiState.update { it.copy(openedConversationId = null) }
    }
}
