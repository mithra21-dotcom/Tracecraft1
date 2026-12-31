package com.tracecraft.app.feature.admin.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.admin.domain.model.AdminDashboardData
import com.tracecraft.app.feature.admin.domain.repository.AdminRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepository: AdminRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if ((_uiState.value.isLoading && _uiState.value.dashboard != null) ||
            _uiState.value.isWorking
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, message = null) }
            try {
                val dashboard = adminRepository.loadDashboard()
                _uiState.update {
                    it.copy(dashboard = dashboard, isLoading = false, error = null)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error.localizedMessage ?: "Unable to load administrator data.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error.localizedMessage ?: "Unable to load administrator data.",
                    )
                }
            }
        }
    }

    fun loadMoreUsers() {
        val current = _uiState.value.dashboard ?: return
        val pageToken = current.nextUserPageToken ?: return
        if (_uiState.value.isLoadingMoreUsers || _uiState.value.isWorking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreUsers = true, error = null) }
            try {
                val nextPage = adminRepository.loadDashboard(pageToken)
                val updated = current.copy(
                    users = current.users + nextPage.users,
                    nextUserPageToken = nextPage.nextUserPageToken,
                )
                _uiState.update {
                    it.copy(dashboard = updated, isLoadingMoreUsers = false)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoadingMoreUsers = false,
                        error = error.localizedMessage ?: "Unable to load more users.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoadingMoreUsers = false,
                        error = error.localizedMessage ?: "Unable to load more users.",
                    )
                }
            }
        }
    }

    fun reviewReport(reportId: String, decision: String, reason: String) {
        performAction("Report review saved.") {
            adminRepository.reviewReport(reportId, decision, reason)
        }
    }

    fun setUserDisabled(uid: String, disabled: Boolean, reason: String) {
        performAction(if (disabled) "User account disabled." else "User account enabled.") {
            adminRepository.setUserDisabled(uid, disabled, reason)
        }
    }

    private fun performAction(successMessage: String, action: suspend () -> Unit) {
        if (_uiState.value.isWorking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, error = null, message = null) }
            try {
                action()
                val dashboard = adminRepository.loadDashboard()
                _uiState.update {
                    it.copy(
                        dashboard = dashboard,
                        isWorking = false,
                        isLoading = false,
                        message = successMessage,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        error = error.localizedMessage ?: "The administrator action failed.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isWorking = false, error = error.message ?: "Check the submitted data.")
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        error = error.localizedMessage ?: "The administrator action failed.",
                    )
                }
            }
        }
    }
}
