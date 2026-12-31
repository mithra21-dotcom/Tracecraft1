package com.tracecraft.app.feature.auth.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.auth.FirebaseUser
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.auth.domain.model.EmailVerificationRequiredException
import com.tracecraft.app.feature.auth.domain.model.SignedInUser
import com.tracecraft.app.feature.auth.domain.repository.AuthRepository
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val firebaseServices: FirebaseServices,
) : AuthRepository {
    override val currentUser: SignedInUser?
        get() = if (firebaseServices.isConfigured) {
            firebaseServices.requireAuth().currentUser
                ?.takeIf(FirebaseUser::isEmailVerified)
                ?.toSignedInUser()
        } else {
            null
        }

    override suspend fun signIn(email: String, password: String): SignedInUser {
        val auth = firebaseServices.requireAuth()
        val user = auth
            .signInWithEmailAndPassword(email.trim(), password)
            .await()
            .user ?: throw IllegalStateException("Firebase did not return a signed-in user.")

        user.reload().await()
        if (!user.isEmailVerified) {
            try {
                user.sendEmailVerification().await()
            } finally {
                auth.signOut()
            }
            throw EmailVerificationRequiredException()
        }
        return user.toSignedInUser()
    }

    override suspend fun register(
        displayName: String,
        email: String,
        password: String,
        phoneNumber: String?,
    ) {
        val auth = firebaseServices.requireAuth()
        val user = auth
            .createUserWithEmailAndPassword(email.trim(), password)
            .await()
            .user ?: throw IllegalStateException("Firebase did not create a user.")

        try {
            user.updateProfile(
                UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName.trim())
                    .build(),
            ).await()

            val profile = mutableMapOf<String, Any>(
                "displayName" to displayName.trim(),
                "email" to email.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            phoneNumber?.trim()?.takeIf(String::isNotEmpty)?.let {
                profile["phoneNumber"] = it
            }
            firebaseServices.requireFirestore()
                .collection(USERS_COLLECTION)
                .document(user.uid)
                .set(profile, SetOptions.merge())
                .await()

            user.sendEmailVerification().await()
        } finally {
            auth.signOut()
        }
    }

    override suspend fun sendPasswordReset(email: String) {
        firebaseServices.requireAuth()
            .sendPasswordResetEmail(email.trim())
            .await()
    }

    override fun signOut() {
        firebaseServices.requireAuth().signOut()
    }

    private fun FirebaseUser.toSignedInUser() = SignedInUser(
        id = uid,
        email = email.orEmpty(),
        displayName = displayName.orEmpty(),
    )

    private companion object {
        const val USERS_COLLECTION = "users"
    }
}
