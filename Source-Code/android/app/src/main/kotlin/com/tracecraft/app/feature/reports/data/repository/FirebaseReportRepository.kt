package com.tracecraft.app.feature.reports.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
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

    override suspend fun createReport(submission: ReportSubmission) {
        validateSubmission(submission)
        val auth = firebaseServices.requireAuth()
        val user = auth.currentUser
        val userId = user?.uid
            ?: throw IllegalStateException("Sign in before creating a report.")
        if (!user.isEmailVerified) {
            throw IllegalStateException("Verify your email before creating a report.")
        }
        val firestore = firebaseServices.requireFirestore()
        val reportReference = firestore.collection(REPORTS_COLLECTION).document()
        val imageReference = firebaseServices.requireStorage()
            .reference
            .child("reports/$userId/${reportReference.id}")
        imageReference.putFile(submission.imageUri).await()
        val imageUrl = imageReference.downloadUrl.await().toString()

        reportReference.set(
            mapOf(
                FIELD_OWNER_ID to userId,
                FIELD_CATEGORY to submission.category.name,
                FIELD_TITLE to submission.title.trim(),
                FIELD_TITLE_LOWERCASE to submission.title.trim().lowercase(),
                FIELD_DESCRIPTION to submission.description.trim(),
                FIELD_IMAGE_URL to imageUrl,
                FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                FIELD_ITEM_CATEGORY to submission.itemCategory?.trim()?.takeIf(String::isNotEmpty),
                FIELD_REPORT_DATE_MILLIS to submission.reportDateMillis,
                FIELD_LOCATION to submission.location.trim(),
                FIELD_ADDITIONAL_INFORMATION to submission.additionalInformation
                    ?.trim()
                    ?.takeIf(String::isNotEmpty),
                FIELD_ANIMAL_TYPE to submission.animalType?.trim()?.takeIf(String::isNotEmpty),
                FIELD_BREED to submission.breed?.trim()?.takeIf(String::isNotEmpty),
                FIELD_COLOR to submission.color?.trim()?.takeIf(String::isNotEmpty),
            ),
        ).await()
    }

    private fun validateSubmission(submission: ReportSubmission) {
        val isPetReport = submission.category == ReportCategory.MISSING_PET ||
            submission.category == ReportCategory.FOUND_PET
        require(submission.title.isNotBlank()) {
            if (isPetReport) "Enter the pet's name." else "Enter the item name."
        }
        require(submission.description.isNotBlank()) {
            "Add a description or item details."
        }
        require(submission.location.isNotBlank()) { "Enter an approximate location." }
        if (isPetReport) {
            require(!submission.animalType.isNullOrBlank()) { "Enter the animal type." }
            require(!submission.breed.isNullOrBlank()) {
                "Enter the breed or enter Unknown."
            }
            require(!submission.color.isNullOrBlank()) { "Enter the pet's colour." }
        } else {
            require(!submission.itemCategory.isNullOrBlank()) { "Enter the item category." }
        }
        if (
            (submission.category == ReportCategory.LOST_ITEM ||
                submission.category == ReportCategory.FOUND_ITEM) &&
            submission.reportDateMillis == null
        ) {
            throw IllegalArgumentException("Select the date for this report.")
        }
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
                            itemCategory = document.getString(FIELD_ITEM_CATEGORY),
                            reportDateMillis = document.getLong(FIELD_REPORT_DATE_MILLIS),
                            location = document.getString(FIELD_LOCATION),
                            additionalInformation = document
                                .getString(FIELD_ADDITIONAL_INFORMATION),
                            animalType = document.getString(FIELD_ANIMAL_TYPE),
                            breed = document.getString(FIELD_BREED),
                            color = document.getString(FIELD_COLOR),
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
        const val FIELD_ITEM_CATEGORY = "itemCategory"
        const val FIELD_REPORT_DATE_MILLIS = "reportDateMillis"
        const val FIELD_LOCATION = "location"
        const val FIELD_ADDITIONAL_INFORMATION = "additionalInformation"
        const val FIELD_ANIMAL_TYPE = "animalType"
        const val FIELD_BREED = "breed"
        const val FIELD_COLOR = "color"
        const val MAX_REPORTS = 50L
    }
}
