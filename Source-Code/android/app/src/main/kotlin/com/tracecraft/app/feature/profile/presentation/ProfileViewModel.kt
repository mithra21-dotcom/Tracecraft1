package com.tracecraft.app.feature.profile.presentation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val profileRepository: ProfileRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        loadProfile()
        loadStatistics()
        loadAdminAccess()
    }

    fun updateProfile(displayName: String, phoneNumber: String?, photoUri: Uri?) {
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveMessage = null) }
            try {
                val profile = profileRepository.updateProfile(displayName, phoneNumber, photoUri)
                _uiState.update {
                    it.copy(
                        profile = profile,
                        isSaving = false,
                        saveMessage = "Profile updated.",
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveMessage = error.localizedMessage ?: "Unable to update your profile.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isSaving = false, saveMessage = error.message)
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveMessage = error.localizedMessage ?: "Unable to update your profile.",
                    )
                }
            }
        }
    }

    fun clearSaveMessage() {
        _uiState.update { it.copy(saveMessage = null) }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProfile = true, profileError = null) }
            try {
                val profile = profileRepository.loadProfile()
                _uiState.update {
                    it.copy(profile = profile, isLoadingProfile = false, profileError = null)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        profileError = error.localizedMessage ?: "Unable to load your profile.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        profileError = error.localizedMessage ?: "Unable to load your profile.",
                    )
                }
            }
        }
    }

    private fun loadStatistics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStatistics = true, statisticsError = null) }
            try {
                val statistics = profileRepository.loadSubmittedReportStats()
                _uiState.update {
                    it.copy(
                        statistics = statistics,
                        isLoadingStatistics = false,
                        statisticsError = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoadingStatistics = false,
                        statisticsError = error.localizedMessage
                            ?: "Unable to load report statistics.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoadingStatistics = false,
                        statisticsError = error.localizedMessage
                            ?: "Unable to load report statistics.",
                    )
                }
            }
        }
    }

    private fun loadAdminAccess() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAdminAccess = true, adminAccessError = null) }
            try {
                val isAdmin = profileRepository.isCurrentUserAdmin()
                _uiState.update {
                    it.copy(isAdmin = isAdmin, isLoadingAdminAccess = false)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isAdmin = false,
                        isLoadingAdminAccess = false,
                        adminAccessError = error.localizedMessage
                            ?: "Unable to verify administrator access.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isAdmin = false,
                        isLoadingAdminAccess = false,
                        adminAccessError = error.localizedMessage
                            ?: "Unable to verify administrator access.",
                    )
                }
            }
        }
    }
}
