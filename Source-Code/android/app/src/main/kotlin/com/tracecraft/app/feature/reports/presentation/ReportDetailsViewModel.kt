package com.tracecraft.app.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.reports.domain.model.ReportStatus
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReportDetailsViewModel(
    private val reportRepository: ReportRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReportDetailsUiState())
    val uiState = _uiState.asStateFlow()
    private var loadedReportId: String? = null
    private var statusHistoryJob: Job? = null

    fun load(reportId: String) {
        if (loadedReportId == reportId && _uiState.value.report != null) return
        loadedReportId = reportId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val report = reportRepository.getReport(reportId)
                val isAdmin = reportRepository.isCurrentUserAdmin()
                _uiState.update {
                    it.copy(
                        report = report,
                        isAdmin = isAdmin,
                        isLoading = false,
                        isLoadingHistory = true,
                        error = null,
                    )
                }
                statusHistoryJob?.cancel()
                statusHistoryJob = viewModelScope.launch {
                    reportRepository.observeStatusHistory(reportId)
                        .catch { error ->
                            if (error is CancellationException) throw error
                            _uiState.update {
                                it.copy(
                                    isLoadingHistory = false,
                                    historyError = error.localizedMessage
                                        ?: "Unable to load status history.",
                                )
                            }
                        }
                        .collect { entries ->
                            _uiState.update {
                                it.copy(
                                    statusHistory = entries,
                                    isLoadingHistory = false,
                                    historyError = null,
                                )
                            }
                        }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error.localizedMessage ?: "Unable to load this report.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error.localizedMessage ?: "This report is unavailable.",
                    )
                }
            }
        }
    }

    fun updateStatus(reportId: String, status: ReportStatus, reason: String? = null) {
        performAction("Report status updated.") {
            reportRepository.updateReportStatus(reportId, status, reason)
        }
    }

    fun submitContentReport(reportId: String, reasonCode: String, details: String) {
        performAction("Thank you. Your content report was submitted for review.") {
            reportRepository.submitContentReport(reportId, reasonCode, details)
        }
    }

    fun updateDetails(
        reportId: String,
        title: String,
        description: String,
        locality: String,
        location: String?,
        itemCategory: String?,
    ) {
        performAction("Report updated.") {
            reportRepository.updateReportDetails(
                reportId = reportId,
                title = title,
                description = description,
                locality = locality,
                location = location,
                itemCategory = itemCategory,
            )
        }
    }

    fun deleteReport(reportId: String) {
        performAction("Report deleted.") {
            reportRepository.deleteReport(reportId)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null, error = null) }
    }

    private fun performAction(successMessage: String, action: suspend () -> Unit) {
        if (_uiState.value.isWorking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, error = null, actionMessage = null) }
            try {
                action()
                val updatedReport = if (_uiState.value.isDeleted) {
                    null
                } else {
                    _uiState.value.report?.id?.let { reportRepository.getReport(it) }
                }
                _uiState.update {
                    it.copy(
                        report = updatedReport ?: it.report,
                        isWorking = false,
                        actionMessage = successMessage,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        error = error.localizedMessage ?: "Unable to update this report.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        error = error.message ?: "Check the report details.",
                    )
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        error = error.localizedMessage ?: "Unable to update this report.",
                    )
                }
            }
        }
    }
}
