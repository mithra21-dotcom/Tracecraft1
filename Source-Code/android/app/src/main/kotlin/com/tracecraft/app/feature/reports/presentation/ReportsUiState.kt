package com.tracecraft.app.feature.reports.presentation

import com.tracecraft.app.feature.reports.domain.model.TraceReport

data class ReportsUiState(
    val reports: List<TraceReport> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val isCompressingPhoto: Boolean = false,
    val photoUploadProgress: Float? = null,
    val isFindingLocation: Boolean = false,
    val locationError: String? = null,
    val error: String? = null,
    val submissionMessage: String? = null,
)
