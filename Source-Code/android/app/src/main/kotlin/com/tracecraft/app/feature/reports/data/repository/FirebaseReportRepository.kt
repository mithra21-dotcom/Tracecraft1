package com.tracecraft.app.feature.reports.data.repository

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.storage.StorageException
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.TraceReport
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseReportRepository(
    private val firebaseServices: FirebaseServices,
) : ReportRepository {
    override fun observeReports(): Flow<List<TraceReport>> =
        observe(firebaseServices.requireFirestore().collection(REPORTS_COLLECTION)
            .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(MAX_REPORTS))

    override fun searchReports(query: String): Flow<List<TraceReport>> {
        val collection = firebaseServices.requireFirestore().collection(REPORTS_COLLECTION)
        val normalized = query.trim().lowercase()
        val firestoreQuery = if (normalized.isEmpty()) {
            collection.orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
        } else {
            collection
                .orderBy(FIELD_TITLE_LOWERCASE)
                .startAt(normalized)
                .endAt("$normalized\uf8ff")
        }
        return observe(firestoreQuery.limit(MAX_REPORTS))
    }

    override suspend fun createReport(
        category: ReportCategory,
        title: String,
        description: String,
        imageUri: Uri?,
    ) {
        val auth = firebaseServices.requireAuth()
        val userId = auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in before creating a report.")
        val firestore = firebaseServices.requireFirestore()
        val reportReference = firestore.collection(REPORTS_COLLECTION).document()
        val imageUrl = imageUri?.let { uri ->
            val imageReference = firebaseServices.requireStorage()
                .reference
                .child("reports/$userId/${reportReference.id}")
            imageReference.putFile(uri).await()
            imageReference.downloadUrl.await().toString()
        }

        reportReference.set(
            mapOf(
                FIELD_OWNER_ID to userId,
                FIELD_CATEGORY to category.name,
                FIELD_TITLE to title.trim(),
                FIELD_TITLE_LOWERCASE to title.trim().lowercase(),
                FIELD_DESCRIPTION to description.trim(),
                FIELD_IMAGE_URL to imageUrl,
                FIELD_CREATED_AT to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observe(query: Query): Flow<List<TraceReport>> = callbackFlow {
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val reportSnapshot = snapshot ?: run {
                close(
                    FirebaseFirestoreException(
                        "Firestore returned an empty snapshot.",
                        FirebaseFirestoreException.Code.UNKNOWN,
                    ),
                )
                return@addSnapshotListener
            }
            trySend(reportSnapshot.documents.mapNotNull { document ->
                    val category = document.getString(FIELD_CATEGORY)
                        ?.let { value -> ReportCategory.entries.firstOrNull { it.name == value } }
                    val title = document.getString(FIELD_TITLE)
                    val ownerId = document.getString(FIELD_OWNER_ID)
                    if (category == null || title == null || ownerId == null) {
                        null
                    } else {
                        TraceReport(
                            id = document.id,
                            ownerId = ownerId,
                            category = category,
                            title = title,
                            description = document.getString(FIELD_DESCRIPTION).orEmpty(),
                            imageUrl = document.getString(FIELD_IMAGE_URL),
                            createdAtMillis = document.getTimestamp(FIELD_CREATED_AT)
                                ?.toDate()
                                ?.time,
                        )
                    }
                })
        }
        awaitClose { listener.remove() }
    }

    private companion object {
        const val REPORTS_COLLECTION = "reports"
        const val FIELD_OWNER_ID = "ownerId"
        const val FIELD_CATEGORY = "category"
        const val FIELD_TITLE = "title"
        const val FIELD_TITLE_LOWERCASE = "titleLowercase"
        const val FIELD_DESCRIPTION = "description"
        const val FIELD_IMAGE_URL = "imageUrl"
        const val FIELD_CREATED_AT = "createdAt"
        const val MAX_REPORTS = 50L
    }
}
