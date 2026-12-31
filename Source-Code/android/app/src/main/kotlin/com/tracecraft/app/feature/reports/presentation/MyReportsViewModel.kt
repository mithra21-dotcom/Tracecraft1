package com.tracecraft.app.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MyReportsViewModel(
    reportRepository: ReportRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MyReportsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            reportRepository.observeMyReports()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.localizedMessage ?: "Unable to load your reports.",
                        )
                    }
                }
                .collect { reports ->
                    _uiState.update {
                        it.copy(reports = reports, isLoading = false, error = null)
                    }
                }
        }
    }

    fun selectTab(tab: MyReportsTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
