package com.tracecraft.app.feature.reports.domain.repository

import android.net.Uri
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.TraceReport
import kotlinx.coroutines.flow.Flow

interface ReportRepository {
    fun observeReports(): Flow<List<TraceReport>>

    fun searchReports(query: String): Flow<List<TraceReport>>

    suspend fun createReport(
        category: ReportCategory,
        title: String,
        description: String,
        imageUri: Uri?,
    )
}
