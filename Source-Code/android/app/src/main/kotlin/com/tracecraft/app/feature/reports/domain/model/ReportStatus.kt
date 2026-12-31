package com.tracecraft.app.feature.reports.domain.model

enum class ReportStatus(val label: String) {
    ACTIVE("Active"),
    UNDER_REVIEW("Under review"),
    RESOLVED("Resolved"),
    CLOSED("Closed"),
}
