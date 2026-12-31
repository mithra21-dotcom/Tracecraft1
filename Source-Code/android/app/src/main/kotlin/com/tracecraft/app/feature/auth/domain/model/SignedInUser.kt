package com.tracecraft.app.feature.auth.domain.model

data class SignedInUser(
    val id: String,
    val email: String,
    val displayName: String,
)
