package com.tracecraft.app.feature.admin.domain.repository

import com.tracecraft.app.feature.admin.domain.model.AdminDashboardData

interface AdminRepository {
    suspend fun loadDashboard(userPageToken: String? = null): AdminDashboardData

    suspend fun reviewReport(reportId: String, decision: String, reason: String)

    suspend fun setUserDisabled(uid: String, disabled: Boolean, reason: String)
}
