package com.tracecraft.app.feature.search.presentation

import com.tracecraft.app.feature.reports.domain.model.ReportSearchFilters
import com.tracecraft.app.feature.reports.domain.model.TraceReport

data class SearchUiState(
    val filters: ReportSearchFilters = ReportSearchFilters(),
    val reports: List<TraceReport> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
)
