package com.tracecraft.app.feature.profile.domain.model

data class UserProfile(
    val userId: String,
    val displayName: String,
    val email: String,
    val phoneNumber: String?,
    val photoUrl: String?,
)
