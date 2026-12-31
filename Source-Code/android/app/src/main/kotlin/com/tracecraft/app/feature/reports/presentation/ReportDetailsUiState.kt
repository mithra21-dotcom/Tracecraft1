package com.tracecraft.app.feature.reports.presentation

import com.tracecraft.app.feature.reports.domain.model.TraceReport
import com.tracecraft.app.feature.reports.domain.model.ReportStatusHistoryEntry

data class ReportDetailsUiState(
    val report: TraceReport? = null,
    val statusHistory: List<ReportStatusHistoryEntry> = emptyList(),
    val isModerator: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingHistory: Boolean = true,
    val isWorking: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null,
    val historyError: String? = null,
    val actionMessage: String? = null,
)
