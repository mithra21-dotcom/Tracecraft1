package com.tracecraft.app.feature.search.presentation

import com.tracecraft.app.feature.reports.domain.model.TraceReport
import com.tracecraft.app.feature.reports.domain.model.ReportCategory

data class SearchUiState(
    val query: String = "",
    val category: ReportCategory? = null,
    val reports: List<TraceReport> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)
