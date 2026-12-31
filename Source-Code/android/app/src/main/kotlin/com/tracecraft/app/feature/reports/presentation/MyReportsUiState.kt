package com.tracecraft.app.feature.reports.presentation

import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.ReportStatus
import com.tracecraft.app.feature.reports.domain.model.TraceReport

enum class MyReportsTab(val label: String) {
    ALL("All"),
    LOST("Lost"),
    FOUND("Found"),
    MISSING_PETS("Missing pets"),
    FOUND_PETS("Found pets"),
    RESOLVED("Resolved"),
}

data class MyReportsUiState(
    val reports: List<TraceReport> = emptyList(),
    val selectedTab: MyReportsTab = MyReportsTab.ALL,
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    val visibleReports: List<TraceReport>
        get() = when (selectedTab) {
            MyReportsTab.ALL -> reports
            MyReportsTab.LOST -> reports.filter { it.category == ReportCategory.LOST_ITEM }
            MyReportsTab.FOUND -> reports.filter { it.category == ReportCategory.FOUND_ITEM }
            MyReportsTab.MISSING_PETS ->
                reports.filter { it.category == ReportCategory.MISSING_PET }
            MyReportsTab.FOUND_PETS -> reports.filter { it.category == ReportCategory.FOUND_PET }
            MyReportsTab.RESOLVED -> reports.filter { it.status == ReportStatus.RESOLVED }
        }
}
