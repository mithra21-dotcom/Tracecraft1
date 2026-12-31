package com.tracecraft.app.feature.profile.domain.repository

import android.net.Uri
import com.tracecraft.app.feature.profile.domain.model.SubmittedReportStats
import com.tracecraft.app.feature.profile.domain.model.UserProfile

interface ProfileRepository {
    suspend fun isCurrentUserAdmin(): Boolean

    suspend fun loadProfile(): UserProfile

    suspend fun updateProfile(
        displayName: String,
        phoneNumber: String?,
        photoUri: Uri?,
    ): UserProfile

    suspend fun loadSubmittedReportStats(): SubmittedReportStats
}
