package com.tracecraft.app.feature.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DashboardViewModel(
    reportRepository: ReportRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            reportRepository.observeReports()
                .map { reports ->
                    DashboardUiState(
                        recentReports = reports.take(5),
                        isLoading = false,
                    )
                }
                .catch { error ->
                    emit(
                        DashboardUiState(
                            isLoading = false,
                            error = error.localizedMessage ?: "Recent reports are unavailable.",
                        ),
                    )
                }
                .collect { state -> _uiState.value = state }
        }
    }
}
