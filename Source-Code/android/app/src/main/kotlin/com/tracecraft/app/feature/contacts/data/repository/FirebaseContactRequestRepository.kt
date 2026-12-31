package com.tracecraft.app.feature.contacts.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.contacts.domain.model.ContactRequest
import com.tracecraft.app.feature.contacts.domain.model.ContactRequestStatus
import com.tracecraft.app.feature.contacts.domain.repository.ContactRequestRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseContactRequestRepository(
    private val firebaseServices: FirebaseServices,
) : ContactRequestRepository {
    override fun observeIncomingRequests(): Flow<List<ContactRequest>> {
        val userId = requireVerifiedUserId()
        val query = firebaseServices.requireFirestore()
            .collection(CONTACT_REQUESTS_COLLECTION)
            .whereEqualTo(FIELD_RECIPIENT_ID, userId)
            .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)

        return callbackFlow {
            val registration = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    close(
                        FirebaseFirestoreException(
                            "Firestore returned an empty contact request snapshot.",
                            FirebaseFirestoreException.Code.UNKNOWN,
                        ),
                    )
                    return@addSnapshotListener
                }
                trySend(snapshot.documents.mapNotNull { it.toContactRequest() })
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun requestContact(reportId: String) {
        val senderId = requireVerifiedUserId()
        val firestore = firebaseServices.requireFirestore()
        val report = firestore.collection(REPORTS_COLLECTION)
            .document(reportId)
            .get(Source.SERVER)
            .await()
        val recipientId = report.getString(FIELD_OWNER_ID)
            ?: throw IllegalStateException("This report is unavailable.")
        if (recipientId == senderId) {
            throw IllegalArgumentException("You cannot request contact from yourself.")
        }
        if (report.getString(FIELD_STATUS) == "CLOSED") {
            throw IllegalStateException("This report is closed and cannot receive contact requests.")
        }

        val pendingRequest = firestore.collection(CONTACT_REQUESTS_COLLECTION)
            .whereEqualTo(FIELD_SENDER_ID, senderId)
            .whereEqualTo(FIELD_REPORT_ID, reportId)
            .whereEqualTo(FIELD_STATUS, ContactRequestStatus.PENDING.name)
            .limit(1)
            .get(Source.SERVER)
            .await()
        if (!pendingRequest.isEmpty) {
            throw IllegalStateException("You already have a pending request for this report.")
        }

        firestore.collection(CONTACT_REQUESTS_COLLECTION)
            .add(
                mapOf(
                    FIELD_SENDER_ID to senderId,
                    FIELD_RECIPIENT_ID to recipientId,
                    FIELD_REPORT_ID to reportId,
                    FIELD_REPORT_TITLE to report.getString(FIELD_TITLE).orEmpty(),
                    FIELD_STATUS to ContactRequestStatus.PENDING.name,
                    FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                    FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            .await()
    }

    override suspend fun respondToRequest(requestId: String, status: ContactRequestStatus) {
        require(status != ContactRequestStatus.PENDING) {
            "Choose accept or decline for a contact request."
        }
        requireVerifiedUserId()
        firebaseServices.requireFirestore()
            .collection(CONTACT_REQUESTS_COLLECTION)
            .document(requestId)
            .update(
                mapOf(
                    FIELD_STATUS to status.name,
                    FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                    FIELD_RESPONDED_AT to FieldValue.serverTimestamp(),
                ),
            )
            .await()
    }

    private fun DocumentSnapshot.toContactRequest(): ContactRequest? {
        val status = getString(FIELD_STATUS)
            ?.let { value ->
                ContactRequestStatus.entries.firstOrNull { it.name == value }
            }
            ?: return null
        val reportId = getString(FIELD_REPORT_ID) ?: return null
        val senderId = getString(FIELD_SENDER_ID) ?: return null
        val recipientId = getString(FIELD_RECIPIENT_ID) ?: return null
        return ContactRequest(
            id = id,
            reportId = reportId,
            reportTitle = getString(FIELD_REPORT_TITLE).orEmpty(),
            senderId = senderId,
            recipientId = recipientId,
            status = status,
            createdAtMillis = getTimestamp(FIELD_CREATED_AT)?.toDate()?.time,
        )
    }

    private fun requireVerifiedUserId(): String =
        firebaseServices.requireAuth().currentUser
            ?.takeIf { it.isEmailVerified }
            ?.uid
            ?: throw IllegalStateException("Sign in with a verified email to use contact requests.")

    private companion object {
        const val CONTACT_REQUESTS_COLLECTION = "contactRequests"
        const val REPORTS_COLLECTION = "reports"
        const val FIELD_OWNER_ID = "ownerId"
        const val FIELD_TITLE = "title"
        const val FIELD_STATUS = "status"
        const val FIELD_SENDER_ID = "senderId"
        const val FIELD_RECIPIENT_ID = "recipientId"
        const val FIELD_REPORT_ID = "reportId"
        const val FIELD_REPORT_TITLE = "reportTitle"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_RESPONDED_AT = "respondedAt"
    }
}
