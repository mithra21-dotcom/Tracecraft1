package com.tracecraft.app.feature.reports.domain.model

data class ReportStatusHistoryEntry(
    val id: String,
    val previousStatus: ReportStatus?,
    val newStatus: ReportStatus,
    val changedBy: String,
    val actorRole: String,
    val reason: String?,
    val changedAtMillis: Long?,
)
