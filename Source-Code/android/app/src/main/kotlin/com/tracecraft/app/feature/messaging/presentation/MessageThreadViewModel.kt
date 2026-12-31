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

class MessageThreadViewModel(
    private val messagingRepository: MessagingRepository,
    private val conversationId: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MessageThreadUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            messagingRepository.observeConversation(conversationId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.localizedMessage ?: "Unable to load this conversation.",
                        )
                    }
                }
                .collect { conversation ->
                    _uiState.update { it.copy(conversation = conversation) }
                }
        }
        viewModelScope.launch {
            messagingRepository.observeMessages(conversationId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.localizedMessage ?: "Unable to load messages.",
                        )
                    }
                }
                .collect { messages ->
                    _uiState.update { it.copy(messages = messages, isLoading = false) }
                    try {
                        messagingRepository.markUnreadMessagesRead(conversationId)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: FirebaseException) {
                        _uiState.update {
                            it.copy(error = error.localizedMessage ?: "Unable to update read status.")
                        }
                    }
                }
        }
    }

    fun sendMessage(body: String) {
        if (_uiState.value.isSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, error = null) }
            try {
                messagingRepository.sendMessage(conversationId, body)
                _uiState.update {
                    it.copy(isSending = false, sentMessageCount = it.sentMessageCount + 1)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isSending = false,
                        error = error.localizedMessage ?: "Unable to send this message.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isSending = false, error = error.message ?: "Check your message.")
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(isSending = false, error = error.localizedMessage ?: "Unable to send this message.")
                }
            }
        }
    }
}
