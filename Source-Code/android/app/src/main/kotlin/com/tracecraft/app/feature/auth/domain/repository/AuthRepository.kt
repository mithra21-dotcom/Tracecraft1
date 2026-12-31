package com.tracecraft.app.feature.auth.domain.repository

import com.tracecraft.app.feature.auth.domain.model.SignedInUser

interface AuthRepository {
    val currentUser: SignedInUser?

    suspend fun signIn(email: String, password: String): SignedInUser

    suspend fun register(
        displayName: String,
        email: String,
        password: String,
        phoneNumber: String?,
    )

    suspend fun sendPasswordReset(email: String)
    fun signOut()
}
