package com.tracecraft.app.feature.contacts.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.contacts.domain.model.ContactRequestStatus
import com.tracecraft.app.feature.contacts.domain.repository.ContactRequestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ContactRequestsViewModel(
    private val repository: ContactRequestRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ContactRequestsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeIncomingRequests()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.localizedMessage ?: "Unable to load contact requests.",
                        )
                    }
                }
                .collect { requests ->
                    _uiState.update {
                        it.copy(requests = requests, isLoading = false, error = null)
                    }
                }
        }
    }

    fun requestContact(reportId: String) {
        if (_uiState.value.isCreating) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isCreating = true, message = null, error = null)
            }
            try {
                repository.requestContact(reportId)
                _uiState.update {
                    it.copy(
                        isCreating = false,
                        message = "Contact request sent to the report owner.",
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isCreating = false,
                        error = error.localizedMessage ?: "Unable to send the contact request.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isCreating = false, error = error.message ?: "Invalid contact request.")
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(isCreating = false, error = error.localizedMessage ?: "Unable to send the contact request.")
                }
            }
        }
    }

    fun respond(requestId: String, status: ContactRequestStatus) {
        if (_uiState.value.workingRequestId != null) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(workingRequestId = requestId, message = null, error = null)
            }
            try {
                repository.respondToRequest(requestId, status)
                _uiState.update {
                    it.copy(
                        workingRequestId = null,
                        message = "Contact request ${status.label.lowercase()}.",
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        workingRequestId = null,
                        error = error.localizedMessage ?: "Unable to update this contact request.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(workingRequestId = null, error = error.message ?: "Invalid response.")
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        workingRequestId = null,
                        error = error.localizedMessage ?: "Unable to update this contact request.",
                    )
                }
            }
        }
    }
}
