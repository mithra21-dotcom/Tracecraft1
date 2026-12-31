package com.tracecraft.app.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
            _uiState.update { it.copy(isSubmitting = true, submissionMessage = null) }
            try {
                reportRepository.createReport(submission)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submissionMessage = "Report published.",
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submissionMessage = error.localizedMessage ?: "Unable to publish this report.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submissionMessage = error.message ?: "Check the report details.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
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
