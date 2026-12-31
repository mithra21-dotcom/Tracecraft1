package com.tracecraft.app.feature.profile.presentation

import com.tracecraft.app.feature.profile.domain.model.SubmittedReportStats
import com.tracecraft.app.feature.profile.domain.model.UserProfile

data class ProfileUiState(
    val profile: UserProfile? = null,
    val statistics: SubmittedReportStats? = null,
    val isAdmin: Boolean = false,
    val isLoadingAdminAccess: Boolean = true,
    val isLoadingProfile: Boolean = true,
    val isLoadingStatistics: Boolean = true,
    val isSaving: Boolean = false,
    val profileError: String? = null,
    val statisticsError: String? = null,
    val adminAccessError: String? = null,
    val saveMessage: String? = null,
)
