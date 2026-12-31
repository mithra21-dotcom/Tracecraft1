package com.tracecraft.app.feature.notifications.data.repository

import com.google.firebase.firestore.FieldValue
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.notifications.domain.repository.NotificationRepository
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseNotificationRepository(
    private val firebaseServices: FirebaseServices,
) : NotificationRepository {
    override suspend fun registerCurrentDevice(): String {
        val userId = firebaseServices.requireAuth().currentUser?.uid
            ?: throw IllegalStateException("Sign in before enabling notifications.")
        val token = firebaseServices.requireMessaging().token.await()
        val documentId = UUID.nameUUIDFromBytes(token.toByteArray()).toString()

        firebaseServices.requireFirestore()
            .collection(USERS_COLLECTION)
            .document(userId)
            .collection(DEVICES_COLLECTION)
            .document(documentId)
            .set(
                mapOf(
                    "token" to token,
                    "platform" to "android",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .await()

        return token
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val DEVICES_COLLECTION = "devices"
    }
}
