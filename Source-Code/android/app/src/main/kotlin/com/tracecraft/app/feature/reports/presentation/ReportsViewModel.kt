package com.tracecraft.app.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.storage.StorageException
import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
import com.tracecraft.app.feature.reports.domain.repository.ApproximateLocationRepository
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class ReportsViewModel(
    private val reportRepository: ReportRepository,
    private val approximateLocationRepository: ApproximateLocationRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            reportRepository.observeReports()
                .catch { error ->
                    _uiState.update { it.copy(isLoading = false, error = error.message) }
                }
                .collect { reports ->
                    _uiState.update { it.copy(reports = reports, isLoading = false, error = null) }
                }
        }
    }

    fun findApproximateLocality(onLocalityFound: (String) -> Unit) {
        if (_uiState.value.isFindingLocation) return

        viewModelScope.launch {
            _uiState.update { it.copy(isFindingLocation = true, locationError = null) }
            try {
                onLocalityFound(approximateLocationRepository.findApproximateLocality())
                _uiState.update { it.copy(isFindingLocation = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                _uiState.update {
                    it.copy(
                        isFindingLocation = false,
                        locationError = error.localizedMessage
                            ?: "Could not resolve a locality. Enter one manually.",
                    )
                }
            } catch (error: SecurityException) {
                _uiState.update {
                    it.copy(
                        isFindingLocation = false,
                        locationError = "Location permission is unavailable. Enter a locality manually.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isFindingLocation = false,
                        locationError = error.localizedMessage
                            ?: "Could not determine location. Enter one manually.",
                    )
                }
            }
        }
    }

    fun setLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                locationError = "Approximate location permission was denied. You can still enter a locality manually.",
            )
        }
    }

    fun clearLocationError() {
        _uiState.update { it.copy(locationError = null) }
    }

    fun createReport(submission: ReportSubmission) {
        if (_uiState.value.isSubmitting) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    isCompressingPhoto = true,
                    photoUploadProgress = null,
                    submissionMessage = null,
                )
            }
            try {
                reportRepository.createReport(submission) { progress ->
                    _uiState.update {
                        it.copy(isCompressingPhoto = false, photoUploadProgress = progress)
                    }
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isCompressingPhoto = false,
                        photoUploadProgress = null,
                        submissionMessage = "Report submitted and awaiting administrator approval.",
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: StorageException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isCompressingPhoto = false,
                        photoUploadProgress = null,
                        submissionMessage = error.localizedMessage
                            ?.let { message -> "Photo upload failed: $message" }
                            ?: "Photo upload failed. Try another image.",
                    )
                }
            } catch (error: IOException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isCompressingPhoto = false,
                        photoUploadProgress = null,
                        submissionMessage = error.localizedMessage
                            ?.let { message -> "Photo could not be prepared: $message" }
                            ?: "Photo could not be prepared. Choose another image.",
                    )
                }
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isCompressingPhoto = false,
                        photoUploadProgress = null,
                        submissionMessage = error.localizedMessage ?: "Unable to publish this report.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isCompressingPhoto = false,
                        photoUploadProgress = null,
                        submissionMessage = error.message ?: "Check the report details.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isCompressingPhoto = false,
                        photoUploadProgress = null,
                        submissionMessage = error.localizedMessage ?: "Unable to publish this report.",
                    )
                }
            }
        }
    }

    fun clearSubmissionMessage() {
        _uiState.update { it.copy(submissionMessage = null) }
    }
}
