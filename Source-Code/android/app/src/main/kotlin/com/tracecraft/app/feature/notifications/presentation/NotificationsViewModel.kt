package com.tracecraft.app.feature.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.notifications.domain.repository.NotificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface NotificationsUiState {
    data object Idle : NotificationsUiState
    data object Loading : NotificationsUiState
    data object Registered : NotificationsUiState
    data class Error(val message: String) : NotificationsUiState
}

class NotificationsViewModel(
    private val notificationRepository: NotificationRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<NotificationsUiState>(NotificationsUiState.Idle)
    val uiState = _uiState.asStateFlow()

    fun registerDevice() {
        if (_uiState.value == NotificationsUiState.Loading) return

        viewModelScope.launch {
            _uiState.value = NotificationsUiState.Loading
            try {
                notificationRepository.registerCurrentDevice()
                _uiState.value = NotificationsUiState.Registered
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.value = NotificationsUiState.Error(
                    error.localizedMessage ?: "Unable to register this device.",
                )
            } catch (error: IllegalStateException) {
                _uiState.value = NotificationsUiState.Error(
                    error.localizedMessage ?: "Unable to register this device.",
                )
            }
        }
    }
}
