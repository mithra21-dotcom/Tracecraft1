package com.tracecraft.app.feature.reports.domain.repository

import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
import com.tracecraft.app.feature.reports.domain.model.ReportSearchFilters
import com.tracecraft.app.feature.reports.domain.model.ReportSearchPage
import com.tracecraft.app.feature.reports.domain.model.ReportStatus
import com.tracecraft.app.feature.reports.domain.model.ReportStatusHistoryEntry
import com.tracecraft.app.feature.reports.domain.model.TraceReport
import kotlinx.coroutines.flow.Flow

interface ReportRepository {
    fun observeReports(): Flow<List<TraceReport>>
    fun observeMyReports(): Flow<List<TraceReport>>

    suspend fun getReport(reportId: String): TraceReport

    suspend fun updateReportStatus(reportId: String, status: ReportStatus, reason: String? = null)

    suspend fun submitContentReport(reportId: String, reasonCode: String, details: String)

    fun observeStatusHistory(reportId: String): Flow<List<ReportStatusHistoryEntry>>

    suspend fun isCurrentUserAdmin(): Boolean

    suspend fun updateReportDetails(
        reportId: String,
        title: String,
        description: String,
        locality: String,
        location: String?,
        itemCategory: String?,
    )

    suspend fun deleteReport(reportId: String)

    suspend fun searchReports(
        filters: ReportSearchFilters,
        pageToken: String? = null,
    ): ReportSearchPage

    suspend fun createReport(
        submission: ReportSubmission,
        onPhotoUploadProgress: (Float) -> Unit,
    )
}
