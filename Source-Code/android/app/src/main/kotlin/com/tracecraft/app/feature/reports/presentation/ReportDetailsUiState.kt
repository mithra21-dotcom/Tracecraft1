package com.tracecraft.app.feature.reports.presentation

import com.tracecraft.app.feature.reports.domain.model.TraceReport

data class ReportDetailsUiState(
    val report: TraceReport? = null,
    val isLoading: Boolean = true,
    val isWorking: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null,
    val actionMessage: String? = null,
)
