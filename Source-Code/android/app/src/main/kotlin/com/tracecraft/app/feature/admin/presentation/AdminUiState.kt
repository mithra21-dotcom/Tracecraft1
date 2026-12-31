package com.tracecraft.app.feature.admin.presentation

import com.tracecraft.app.feature.admin.domain.model.AdminDashboardData

data class AdminUiState(
    val dashboard: AdminDashboardData? = null,
    val isLoading: Boolean = true,
    val isLoadingMoreUsers: Boolean = false,
    val isWorking: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)
