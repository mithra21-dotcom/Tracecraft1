package com.tracecraft.app.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.storage.StorageException
import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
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
                        submissionMessage = "Report published.",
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
