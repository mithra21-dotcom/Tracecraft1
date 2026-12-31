package com.tracecraft.app.feature.notifications.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.notifications.domain.model.TraceNotification
import com.tracecraft.app.feature.notifications.domain.repository.NotificationRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseNotificationRepository(
    private val firebaseServices: FirebaseServices,
) : NotificationRepository {
    override suspend fun registerCurrentDevice(): String {
        val userId = requireVerifiedUserId()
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

    override fun observeNotifications(): Flow<List<TraceNotification>> {
        val userId = requireVerifiedUserId()
        val query = firebaseServices.requireFirestore()
            .collection(NOTIFICATIONS_COLLECTION)
            .whereEqualTo(FIELD_USER_ID, userId)
            .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(MAX_NOTIFICATIONS)
        return callbackFlow {
            val registration = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    close(
                        FirebaseFirestoreException(
                            "Firestore returned an empty notifications snapshot.",
                            FirebaseFirestoreException.Code.UNKNOWN,
                        ),
                    )
                    return@addSnapshotListener
                }
                trySend(snapshot.documents.mapNotNull { it.toTraceNotification() })
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun markNotificationRead(notificationId: String) {
        val userId = requireVerifiedUserId()
        val reference = firebaseServices.requireFirestore()
            .collection(NOTIFICATIONS_COLLECTION)
            .document(notificationId)
        val notification = reference.get().await()
        if (notification.getString(FIELD_USER_ID) != userId) {
            throw IllegalStateException("You can only update your own notifications.")
        }
        if (notification.getBoolean(FIELD_READ) == true) return
        reference.update(
            mapOf(
                FIELD_READ to true,
                FIELD_READ_AT to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    private fun DocumentSnapshot.toTraceNotification(): TraceNotification? {
        val type = getString(FIELD_TYPE) ?: return null
        val title = getString(FIELD_TITLE) ?: return null
        return TraceNotification(
            id = id,
            type = type,
            title = title,
            body = getString(FIELD_BODY).orEmpty(),
            createdAtMillis = getTimestamp(FIELD_CREATED_AT)?.toDate()?.time,
            isRead = getBoolean(FIELD_READ) ?: false,
            reportId = getString(FIELD_REPORT_ID),
            conversationId = getString(FIELD_CONVERSATION_ID),
            contactRequestId = getString(FIELD_CONTACT_REQUEST_ID),
        )
    }

    private fun requireVerifiedUserId(): String =
        firebaseServices.requireAuth().currentUser
            ?.takeIf { it.isEmailVerified }
            ?.uid
            ?: throw IllegalStateException("Sign in with a verified email to view notifications.")

    private companion object {
        const val USERS_COLLECTION = "users"
        const val DEVICES_COLLECTION = "devices"
        const val NOTIFICATIONS_COLLECTION = "notifications"
        const val FIELD_USER_ID = "userId"
        const val FIELD_TYPE = "type"
        const val FIELD_TITLE = "title"
        const val FIELD_BODY = "body"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_READ = "read"
        const val FIELD_READ_AT = "readAt"
        const val FIELD_REPORT_ID = "reportId"
        const val FIELD_CONVERSATION_ID = "conversationId"
        const val FIELD_CONTACT_REQUEST_ID = "contactRequestId"
        const val MAX_NOTIFICATIONS = 100L
    }
}
