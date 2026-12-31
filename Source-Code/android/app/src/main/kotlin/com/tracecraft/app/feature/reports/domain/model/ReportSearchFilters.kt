package com.tracecraft.app.feature.reports.domain.model

data class ReportSearchFilters(
    val textQuery: String = "",
    val itemCategory: String = "",
    val reportType: ReportCategory? = null,
    val locality: String = "",
    val sortOrder: ReportSortOrder = ReportSortOrder.NEWEST_FIRST,
)

enum class ReportSortOrder(val label: String) {
    NEWEST_FIRST("Newest first"),
    OLDEST_FIRST("Oldest first"),
}

data class ReportSearchPage(
    val reports: List<TraceReport>,
    val nextPageToken: String?,
)
