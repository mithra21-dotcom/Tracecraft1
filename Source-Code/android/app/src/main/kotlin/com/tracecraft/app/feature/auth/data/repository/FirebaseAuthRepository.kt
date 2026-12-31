package com.tracecraft.app.feature.auth.data.repository

import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.auth.domain.model.SignedInUser
import com.tracecraft.app.feature.auth.domain.repository.AuthRepository

class FirebaseAuthRepository(
    private val firebaseServices: FirebaseServices,
) : AuthRepository {
    override val currentUser: SignedInUser?
        get() = if (firebaseServices.isConfigured) {
            firebaseServices.requireAuth().currentUser?.toSignedInUser()
        } else {
            null
        }

    override suspend fun signIn(email: String, password: String): SignedInUser {
        val result = firebaseServices.requireAuth()
            .signInWithEmailAndPassword(email.trim(), password)
            .await()
        return result.user?.toSignedInUser()
            ?: throw IllegalStateException("Firebase did not return a signed-in user.")
    }

    override suspend fun register(
        displayName: String,
        email: String,
        password: String,
    ): SignedInUser {
        val user = firebaseServices.requireAuth()
            .createUserWithEmailAndPassword(email.trim(), password)
            .await()
            .user ?: throw IllegalStateException("Firebase did not create a user.")

        user.updateProfile(
            UserProfileChangeRequest.Builder()
                .setDisplayName(displayName.trim())
                .build(),
        ).await()

        return user.toSignedInUser()
    }

    override fun signOut() {
        firebaseServices.requireAuth().signOut()
    }

    private fun FirebaseUser.toSignedInUser() = SignedInUser(
        id = uid,
        email = email.orEmpty(),
        displayName = displayName.orEmpty(),
    )
}
