package com.tracecraft.app.feature.messaging.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.messaging.domain.model.Conversation
import com.tracecraft.app.feature.messaging.domain.model.TraceMessage
import com.tracecraft.app.feature.messaging.domain.repository.MessagingRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class FirebaseMessagingRepository(
    private val firebaseServices: FirebaseServices,
) : MessagingRepository {
    override fun observeConversations(): Flow<List<Conversation>> {
        val userId = requireVerifiedUserId()
        val query = firebaseServices.requireFirestore()
            .collection(CONVERSATIONS_COLLECTION)
            .whereArrayContains(FIELD_PARTICIPANTS, userId)
            .orderBy(FIELD_LAST_MESSAGE_AT, Query.Direction.DESCENDING)

        return callbackFlow {
            val registration = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    close(
                        FirebaseFirestoreException(
                            "Firestore returned an empty conversation snapshot.",
                            FirebaseFirestoreException.Code.UNKNOWN,
                        ),
                    )
                    return@addSnapshotListener
                }
                trySend(snapshot.documents.mapNotNull { it.toConversation() })
            }
            awaitClose { registration.remove() }
        }
    }

    override fun observeConversation(conversationId: String): Flow<Conversation?> {
        requireVerifiedUserId()
        val reference = conversationReference(conversationId)
        return callbackFlow {
            val registration = reference.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    close(
                        FirebaseFirestoreException(
                            "Firestore returned an empty conversation snapshot.",
                            FirebaseFirestoreException.Code.UNKNOWN,
                        ),
                    )
                    return@addSnapshotListener
                }
                trySend(if (snapshot.exists()) snapshot.toConversation() else null)
            }
            awaitClose { registration.remove() }
        }
    }

    override fun observeMessages(conversationId: String): Flow<List<TraceMessage>> {
        requireVerifiedUserId()
        val query = conversationReference(conversationId)
            .collection(MESSAGES_COLLECTION)
            .orderBy(FIELD_SENT_AT, Query.Direction.DESCENDING)

        return callbackFlow {
            val registration = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    close(
                        FirebaseFirestoreException(
                            "Firestore returned an empty message snapshot.",
                            FirebaseFirestoreException.Code.UNKNOWN,
                        ),
                    )
                    return@addSnapshotListener
                }
                trySend(snapshot.documents.mapNotNull { it.toTraceMessage() }.reversed())
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun openConversationForReport(reportId: String): String {
        val currentUserId = requireVerifiedUserId()
        val firestore = firebaseServices.requireFirestore()
        val report = firestore.collection(REPORTS_COLLECTION)
            .document(reportId)
            .get(Source.SERVER)
            .await()
        val ownerId = report.getString(FIELD_OWNER_ID)
            ?: throw IllegalStateException("This report is unavailable.")
        if (ownerId == currentUserId) {
            throw IllegalArgumentException("You cannot message yourself about your own report.")
        }

        val participants = listOf(currentUserId, ownerId).sorted()
        val conversationId = conversationId(reportId, participants)
        val reference = firestore.collection(CONVERSATIONS_COLLECTION).document(conversationId)
        val reportTitle = report.getString(FIELD_TITLE).orEmpty()
        firestore.runTransaction { transaction ->
            val existing = transaction.get(reference)
            if (existing.exists()) {
                if (existing.get(FIELD_PARTICIPANTS) != participants) {
                    throw IllegalStateException("This conversation is unavailable.")
                }
            } else {
                val now = FieldValue.serverTimestamp()
                transaction.set(
                    reference,
                    mapOf(
                        FIELD_PARTICIPANTS to participants,
                        FIELD_REPORT_ID to reportId,
                        FIELD_REPORT_TITLE to reportTitle,
                        FIELD_LAST_MESSAGE to "",
                        FIELD_LAST_MESSAGE_SENDER_ID to "",
                        FIELD_CREATED_AT to now,
                        FIELD_LAST_MESSAGE_AT to now,
                    ),
                )
            }
            null
        }.await()
        return conversationId
    }

    override suspend fun sendMessage(conversationId: String, body: String) {
        val normalizedBody = body.trim()
        require(normalizedBody.isNotEmpty()) { "Enter a message before sending." }
        require(normalizedBody.length <= MAX_MESSAGE_LENGTH) {
            "Messages must be $MAX_MESSAGE_LENGTH characters or fewer."
        }
        val senderId = requireVerifiedUserId()
        val conversation = conversationReference(conversationId)
        val message = conversation.collection(MESSAGES_COLLECTION).document()
        firebaseServices.requireFirestore().runTransaction { transaction ->
            val snapshot = transaction.get(conversation)
            val participants = snapshot.get(FIELD_PARTICIPANTS) as? List<*>
                ?: throw IllegalStateException("This conversation is unavailable.")
            if (!snapshot.exists() || senderId !in participants) {
                throw IllegalStateException("You are not a participant in this conversation.")
            }
            val recipientId = participants.filterIsInstance<String>()
                .firstOrNull { it != senderId }
                ?: throw IllegalStateException("This conversation has no other participant.")
            transaction.set(
                message,
                mapOf(
                    FIELD_SENDER_ID to senderId,
                    FIELD_RECIPIENT_ID to recipientId,
                    FIELD_BODY to normalizedBody,
                    FIELD_SENT_AT to FieldValue.serverTimestamp(),
                    FIELD_READ to false,
                    FIELD_READ_AT to null,
                ),
            )
            transaction.update(
                conversation,
                mapOf(
                    FIELD_LAST_MESSAGE to normalizedBody,
                    FIELD_LAST_MESSAGE_SENDER_ID to senderId,
                    FIELD_LAST_MESSAGE_AT to FieldValue.serverTimestamp(),
                ),
            )
            null
        }.await()
    }

    override suspend fun markUnreadMessagesRead(conversationId: String) {
        val userId = requireVerifiedUserId()
        val query = conversationReference(conversationId)
            .collection(MESSAGES_COLLECTION)
            .whereEqualTo(FIELD_RECIPIENT_ID, userId)
            .whereEqualTo(FIELD_READ, false)
        val documents = query.get(Source.SERVER).await().documents
        documents.chunked(MAX_BATCH_WRITES).forEach { page ->
            val batch = firebaseServices.requireFirestore().batch()
            page.forEach { document ->
                batch.update(
                    document.reference,
                    mapOf(
                        FIELD_READ to true,
                        FIELD_READ_AT to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
        }
    }

    private fun conversationReference(conversationId: String) =
        firebaseServices.requireFirestore()
            .collection(CONVERSATIONS_COLLECTION)
            .document(conversationId)

    private fun DocumentSnapshot.toConversation(): Conversation? {
        val participants = (get(FIELD_PARTICIPANTS) as? List<*>)
            ?.filterIsInstance<String>()
            ?: return null
        val reportId = getString(FIELD_REPORT_ID) ?: return null
        return Conversation(
            id = id,
            participants = participants,
            reportId = reportId,
            reportTitle = getString(FIELD_REPORT_TITLE).orEmpty(),
            lastMessage = getString(FIELD_LAST_MESSAGE).orEmpty(),
            lastMessageAtMillis = getTimestamp(FIELD_LAST_MESSAGE_AT)?.toDate()?.time,
            lastMessageSenderId = getString(FIELD_LAST_MESSAGE_SENDER_ID),
        )
    }

    private fun DocumentSnapshot.toTraceMessage(): TraceMessage? {
        val senderId = getString(FIELD_SENDER_ID) ?: return null
        val recipientId = getString(FIELD_RECIPIENT_ID) ?: return null
        val body = getString(FIELD_BODY) ?: return null
        return TraceMessage(
            id = id,
            senderId = senderId,
            recipientId = recipientId,
            body = body,
            sentAtMillis = getTimestamp(FIELD_SENT_AT)?.toDate()?.time,
            isRead = getBoolean(FIELD_READ) ?: false,
            readAtMillis = getTimestamp(FIELD_READ_AT)?.toDate()?.time,
        )
    }

    private fun requireVerifiedUserId(): String =
        firebaseServices.requireAuth().currentUser
            ?.takeIf { it.isEmailVerified }
            ?.uid
            ?: throw IllegalStateException("Sign in with a verified email to use messages.")

    private fun conversationId(reportId: String, participants: List<String>): String {
        val input = (listOf(reportId) + participants).joinToString(separator = "\u0000")
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private companion object {
        const val CONVERSATIONS_COLLECTION = "conversations"
        const val MESSAGES_COLLECTION = "messages"
        const val REPORTS_COLLECTION = "reports"
        const val FIELD_OWNER_ID = "ownerId"
        const val FIELD_TITLE = "title"
        const val FIELD_PARTICIPANTS = "participants"
        const val FIELD_REPORT_ID = "reportId"
        const val FIELD_REPORT_TITLE = "reportTitle"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_LAST_MESSAGE = "lastMessage"
        const val FIELD_LAST_MESSAGE_SENDER_ID = "lastMessageSenderId"
        const val FIELD_LAST_MESSAGE_AT = "lastMessageAt"
        const val FIELD_SENDER_ID = "senderId"
        const val FIELD_RECIPIENT_ID = "recipientId"
        const val FIELD_BODY = "body"
        const val FIELD_SENT_AT = "sentAt"
        const val FIELD_READ = "read"
        const val FIELD_READ_AT = "readAt"
        const val MAX_MESSAGE_LENGTH = 4_000
        const val MAX_BATCH_WRITES = 450
    }
}
