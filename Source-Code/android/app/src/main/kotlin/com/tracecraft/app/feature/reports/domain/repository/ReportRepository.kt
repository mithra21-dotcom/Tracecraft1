package com.tracecraft.app.feature.reports.domain.repository

import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
import com.tracecraft.app.feature.reports.domain.model.TraceReport
import kotlinx.coroutines.flow.Flow

interface ReportRepository {
    fun observeReports(): Flow<List<TraceReport>>

    fun searchReports(query: String): Flow<List<TraceReport>>

    suspend fun createReport(
        submission: ReportSubmission,
        onPhotoUploadProgress: (Float) -> Unit,
    )
}
