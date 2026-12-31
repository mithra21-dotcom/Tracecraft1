package com.tracecraft.app.feature.search.presentation

import com.tracecraft.app.feature.reports.domain.model.TraceReport

data class SearchUiState(
    val query: String = "",
    val reports: List<TraceReport> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)
