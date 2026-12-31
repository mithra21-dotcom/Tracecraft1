package com.tracecraft.app.feature.dashboard.presentation

import com.tracecraft.app.feature.reports.domain.model.TraceReport

data class DashboardUiState(
    val recentReports: List<TraceReport> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)
