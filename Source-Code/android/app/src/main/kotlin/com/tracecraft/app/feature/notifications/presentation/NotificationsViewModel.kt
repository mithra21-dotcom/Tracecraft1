package com.tracecraft.app.feature.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.notifications.domain.model.TraceNotification
import com.tracecraft.app.feature.notifications.domain.repository.NotificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface NotificationsUiState {
    data object Idle : NotificationsUiState
    data object Loading : NotificationsUiState
    data object Registered : NotificationsUiState
    data class Error(val message: String) : NotificationsUiState
}

data class NotificationFeedUiState(
    val notifications: List<TraceNotification> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val workingNotificationId: String? = null,
)

class NotificationsViewModel(
    private val notificationRepository: NotificationRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<NotificationsUiState>(NotificationsUiState.Idle)
    val uiState = _uiState.asStateFlow()
    private val _feedState = MutableStateFlow(NotificationFeedUiState())
    val feedState = _feedState.asStateFlow()

    init {
        viewModelScope.launch {
            notificationRepository.observeNotifications()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _feedState.value = NotificationFeedUiState(
                        isLoading = false,
                        error = error.localizedMessage ?: "Unable to load notifications.",
                    )
                }
                .collect { notifications ->
                    _feedState.value = NotificationFeedUiState(
                        notifications = notifications,
                        isLoading = false,
                    )
                }
        }
    }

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

    fun markRead(notificationId: String) {
        if (_feedState.value.workingNotificationId != null) return
        viewModelScope.launch {
            _feedState.value = _feedState.value.copy(
                workingNotificationId = notificationId,
                error = null,
            )
            try {
                notificationRepository.markNotificationRead(notificationId)
                _feedState.value = _feedState.value.copy(workingNotificationId = null)
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _feedState.value = _feedState.value.copy(
                    workingNotificationId = null,
                    error = error.localizedMessage ?: "Unable to update this notification.",
                )
            } catch (error: IllegalStateException) {
                _feedState.value = _feedState.value.copy(
                    workingNotificationId = null,
                    error = error.localizedMessage ?: "Unable to update this notification.",
                )
            }
        }
    }
}
