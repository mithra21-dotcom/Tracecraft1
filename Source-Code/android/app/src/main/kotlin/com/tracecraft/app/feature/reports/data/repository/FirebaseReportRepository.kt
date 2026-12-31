package com.tracecraft.app.feature.reports.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.OnCanceledListener
import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.OnSuccessListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.Timestamp
import com.google.firebase.storage.OnProgressListener
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.reports.domain.model.ContactPreference
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.ReportSearchFilters
import com.tracecraft.app.feature.reports.domain.model.ReportSearchPage
import com.tracecraft.app.feature.reports.domain.model.ReportSortOrder
import com.tracecraft.app.feature.reports.domain.model.ReportStatus
import com.tracecraft.app.feature.reports.domain.model.ReportStatusHistoryEntry
import com.tracecraft.app.feature.reports.domain.model.ReportSubmission
import com.tracecraft.app.feature.reports.domain.model.TraceReport
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FirebaseReportRepository(
    private val firebaseServices: FirebaseServices,
    context: Context,
) : ReportRepository {
    private val appContext = context.applicationContext

    override fun observeReports(): Flow<List<TraceReport>> =
        observe(firebaseServices.requireFirestore().collection(REPORTS_COLLECTION)
            .whereIn(FIELD_STATUS, PUBLIC_REPORT_STATUSES)
            .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
            .limit(MAX_REPORTS))

    override fun observeMyReports(): Flow<List<TraceReport>> {
        val userId = requireVerifiedUserId()
        return observe(
            firebaseServices.requireFirestore()
                .collection(REPORTS_COLLECTION)
                .whereEqualTo(FIELD_OWNER_ID, userId)
                .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING),
        )
    }

    override suspend fun getReport(reportId: String): TraceReport {
        requireVerifiedUserId()
        val snapshot = firebaseServices.requireFirestore()
            .collection(REPORTS_COLLECTION)
            .document(reportId)
            .get(Source.SERVER)
            .await()
        return snapshot.toTraceReport()
            ?: throw IllegalStateException("This report is unavailable.")
    }

    override suspend fun updateReportStatus(
        reportId: String,
        status: ReportStatus,
        reason: String?,
    ) {
        firebaseServices.requireFunctions()
            .getHttpsCallable(UPDATE_REPORT_STATUS_FUNCTION)
            .call(
                mapOf(
                    "reportId" to reportId,
                    "status" to status.name,
                    "reason" to reason.orEmpty(),
                ),
            )
            .await()
    }

    override suspend fun submitContentReport(
        reportId: String,
        reasonCode: String,
        details: String,
    ) {
        requireVerifiedUserId()
        firebaseServices.requireFunctions()
            .getHttpsCallable(SUBMIT_CONTENT_REPORT_FUNCTION)
            .call(
                mapOf(
                    "reportId" to reportId,
                    "reasonCode" to reasonCode,
                    "details" to details.trim(),
                ),
            )
            .await()
    }

    override fun observeStatusHistory(reportId: String): Flow<List<ReportStatusHistoryEntry>> =
        observeStatusHistoryQuery(
            firebaseServices.requireFirestore()
                .collection(REPORTS_COLLECTION)
                .document(reportId)
                .collection(STATUS_HISTORY_COLLECTION)
                .orderBy(FIELD_CHANGED_AT, Query.Direction.ASCENDING),
        )

    override suspend fun isCurrentUserAdmin(): Boolean {
        val user = firebaseServices.requireAuth().currentUser
            ?.takeIf { it.isEmailVerified }
            ?: return false
        val token = user.getIdToken(true).await()
        return token.claims[ADMIN_CLAIM] == true
    }

    override suspend fun updateReportDetails(
        reportId: String,
        title: String,
        description: String,
        locality: String,
        location: String?,
        itemCategory: String?,
    ) {
        require(title.trim().isNotEmpty()) { "Enter a report title." }
        require(description.trim().isNotEmpty()) { "Add a description." }
        require(locality.trim().isNotEmpty()) { "Enter an approximate locality." }
        val reference = ownedReportReference(reportId)
        reference.update(
            mapOf(
                FIELD_TITLE to title.trim(),
                FIELD_TITLE_LOWERCASE to title.trim().lowercase(),
                FIELD_DESCRIPTION to description.trim(),
                FIELD_LOCALITY to locality.trim(),
                FIELD_LOCALITY_KEY to normalizeLocality(locality),
                FIELD_LOCATION to location?.trim()?.takeIf(String::isNotEmpty),
                FIELD_ITEM_CATEGORY to itemCategory?.trim()?.takeIf(String::isNotEmpty),
            ),
        ).await()
    }

    override suspend fun deleteReport(reportId: String) {
        val reference = ownedReportReference(reportId)
        val snapshot = reference.get(Source.SERVER).await()
        snapshot.getString(FIELD_IMAGE_URL)
            ?.takeIf(String::isNotBlank)
            ?.let { imageUrl ->
                firebaseServices.requireStorage().getReferenceFromUrl(imageUrl).delete().await()
            }
        reference.delete().await()
    }

    override suspend fun searchReports(
        filters: ReportSearchFilters,
        pageToken: String?,
    ): ReportSearchPage {
        val collection = firebaseServices.requireFirestore().collection(REPORTS_COLLECTION)
        var firestoreQuery: Query = collection.whereIn(
            FIELD_STATUS,
            PUBLIC_REPORT_STATUSES,
        )
        filters.reportType?.let { type ->
            firestoreQuery = firestoreQuery.whereEqualTo(FIELD_CATEGORY, type.name)
        }
        filters.itemCategory.trim().takeIf(String::isNotEmpty)?.let { itemCategory ->
            firestoreQuery = firestoreQuery.whereEqualTo(FIELD_ITEM_CATEGORY, itemCategory)
        }
        filters.locality.trim().takeIf(String::isNotEmpty)?.let { locality ->
            firestoreQuery = firestoreQuery.whereEqualTo(
                FIELD_LOCALITY_KEY,
                normalizeLocality(locality),
            )
        }
        val direction = when (filters.sortOrder) {
            ReportSortOrder.NEWEST_FIRST -> Query.Direction.DESCENDING
            ReportSortOrder.OLDEST_FIRST -> Query.Direction.ASCENDING
        }
        firestoreQuery = firestoreQuery
            .orderBy(FIELD_CREATED_AT, direction)
            .orderBy(FieldPath.documentId(), direction)

        pageToken?.let { token ->
            val cursor = decodePageToken(token)
            firestoreQuery = firestoreQuery.startAfter(
                Timestamp(cursor.seconds, cursor.nanoseconds),
                cursor.documentId,
            )
        }

        val documents = firestoreQuery
            .limit(SEARCH_PAGE_SIZE + 1L)
            .get(Source.SERVER)
            .await()
            .documents
        val hasMore = documents.size > SEARCH_PAGE_SIZE
        val pageDocuments = documents.take(SEARCH_PAGE_SIZE)
        val nextPageToken = if (hasMore) {
            pageDocuments.lastOrNull()?.let(::encodePageToken)
        } else {
            null
        }
        return ReportSearchPage(
            reports = pageDocuments.mapNotNull { it.toTraceReport() },
            nextPageToken = nextPageToken,
        )
    }

    override suspend fun createReport(
        submission: ReportSubmission,
        onPhotoUploadProgress: (Float) -> Unit,
    ) {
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
        val compressedPhoto = withContext(Dispatchers.IO) {
            compressPhoto(submission.imageUri)
        }
        val imageUrl = try {
            val imageReference = firebaseServices.requireStorage()
                .reference
                .child("reports/$userId/${reportReference.id}.jpg")
            onPhotoUploadProgress(0f)
            imageReference.putFile(
                Uri.fromFile(compressedPhoto),
                StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .build(),
            ).awaitWithProgress(onPhotoUploadProgress)
            imageReference.downloadUrl.await().toString()
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                if (compressedPhoto.exists() && !compressedPhoto.delete()) {
                    Log.w(TAG, "Could not delete the temporary compressed report photo.")
                }
            }
        }

        reportReference.set(
            mapOf(
                FIELD_OWNER_ID to userId,
                FIELD_CATEGORY to submission.category.name,
                FIELD_TITLE to submission.title.trim(),
                FIELD_TITLE_LOWERCASE to submission.title.trim().lowercase(),
                FIELD_DESCRIPTION to submission.description.trim(),
                FIELD_IMAGE_URL to imageUrl,
                FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                FIELD_STATUS to ReportStatus.UNDER_REVIEW.name,
                FIELD_ITEM_CATEGORY to submission.itemCategory?.trim()?.takeIf(String::isNotEmpty),
                FIELD_REPORT_DATE_MILLIS to submission.reportDateMillis,
                FIELD_LOCATION to submission.location?.trim()?.takeIf(String::isNotEmpty),
                FIELD_LOCALITY to submission.locality.trim(),
                FIELD_LOCALITY_KEY to normalizeLocality(submission.locality),
                FIELD_ADDITIONAL_INFORMATION to submission.additionalInformation
                    ?.trim()
                    ?.takeIf(String::isNotEmpty),
                FIELD_ANIMAL_TYPE to submission.animalType?.trim()?.takeIf(String::isNotEmpty),
                FIELD_BREED to submission.breed?.trim()?.takeIf(String::isNotEmpty),
                FIELD_COLOR to submission.color?.trim()?.takeIf(String::isNotEmpty),
                FIELD_CONTACT_PREFERENCE to submission.contactPreference?.name,
            ),
        ).await()
    }

    private suspend fun compressPhoto(uri: Uri): File {
        val contentResolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = contentResolver.openInputStream(uri)
            ?: throw IOException("The selected photo could not be opened.")
        boundsStream.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("The selected file is not a supported image.")
        }
        val orientation = contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).rotationDegrees
        } ?: 0
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight)
        val bitmap = contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(
                input,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        } ?: throw IOException("The selected photo could not be decoded.")

        val file = File.createTempFile("tracecraft-report-", ".jpg", appContext.cacheDir)
        var image: Bitmap? = bitmap
        var compressed = false
        try {
            if (orientation != 0) {
                val rotated = Bitmap.createBitmap(
                    bitmap,
                    0,
                    0,
                    bitmap.width,
                    bitmap.height,
                    Matrix().apply { postRotate(orientation.toFloat()) },
                    true,
                )
                if (rotated !== bitmap) {
                    bitmap.recycle()
                    image = rotated
                }
            }
            FileOutputStream(file).use { output ->
                if (image?.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output) != true) {
                    throw IOException("The selected photo could not be compressed.")
                }
            }
            if (file.length() > MAX_PHOTO_SIZE_BYTES) {
                throw IOException("The compressed photo exceeds the 8 MB upload limit.")
            }
            compressed = true
            return file
        } finally {
            image?.recycle()
            if (!compressed) file.delete()
        }
    }

    private suspend fun UploadTask.awaitWithProgress(
        onProgress: (Float) -> Unit,
    ) = suspendCancellableCoroutine { continuation ->
        val isComplete = AtomicBoolean(false)
        val progressListener = OnProgressListener<UploadTask.TaskSnapshot> { snapshot ->
            val fraction = if (snapshot.totalByteCount > 0) {
                snapshot.bytesTransferred.toFloat() / snapshot.totalByteCount
            } else {
                0f
            }
            onProgress(fraction.coerceIn(0f, 1f))
        }
        val successListener = OnSuccessListener<UploadTask.TaskSnapshot> {
            if (isComplete.compareAndSet(false, true) && continuation.isActive) {
                continuation.resume(Unit)
            }
        }
        val failureListener = OnFailureListener { error ->
            if (isComplete.compareAndSet(false, true) && continuation.isActive) {
                continuation.resumeWithException(error)
            }
        }
        val canceledListener = OnCanceledListener {
            if (isComplete.compareAndSet(false, true) && continuation.isActive) {
                continuation.resumeWithException(CancellationException("Photo upload was canceled."))
            }
        }

        addOnProgressListener(progressListener)
        addOnSuccessListener(successListener)
        addOnFailureListener(failureListener)
        addOnCanceledListener(canceledListener)
        continuation.invokeOnCancellation {
            isComplete.set(true)
            removeOnProgressListener(progressListener)
            removeOnSuccessListener(successListener)
            removeOnFailureListener(failureListener)
            removeOnCanceledListener(canceledListener)
            cancel()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int): Int {
        var sampleSize = 1
        while (
            width / sampleSize > MAX_PHOTO_DIMENSION ||
            height / sampleSize > MAX_PHOTO_DIMENSION
        ) {
            sampleSize *= 2
        }
        return sampleSize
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
        require(submission.locality.isNotBlank()) { "Enter an approximate locality." }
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
                submission.category == ReportCategory.FOUND_ITEM ||
                submission.category == ReportCategory.FOUND_PET) &&
            submission.reportDateMillis == null
        ) {
            throw IllegalArgumentException("Select the date for this report.")
        }
        if (
            submission.category == ReportCategory.FOUND_PET &&
            submission.contactPreference == null
        ) {
            throw IllegalArgumentException("Choose a contact preference.")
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
            trySend(reportSnapshot.documents.mapNotNull { it.toTraceReport() })
        }
        awaitClose { listener.remove() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeStatusHistoryQuery(
        query: Query,
    ): Flow<List<ReportStatusHistoryEntry>> = callbackFlow {
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot == null) {
                close(
                    FirebaseFirestoreException(
                        "Firestore returned an empty status history snapshot.",
                        FirebaseFirestoreException.Code.UNKNOWN,
                    ),
                )
                return@addSnapshotListener
            }
            val entries = snapshot.documents.mapNotNull { document ->
                val newStatus = document.getString(FIELD_NEW_STATUS)
                    ?.let { value -> ReportStatus.entries.firstOrNull { it.name == value } }
                    ?: return@mapNotNull null
                ReportStatusHistoryEntry(
                    id = document.id,
                    previousStatus = document.getString(FIELD_PREVIOUS_STATUS)
                        ?.let { value ->
                            ReportStatus.entries.firstOrNull { it.name == value }
                        },
                    newStatus = newStatus,
                    changedBy = document.getString(FIELD_CHANGED_BY).orEmpty(),
                    actorRole = document.getString(FIELD_ACTOR_ROLE).orEmpty(),
                    reason = document.getString(FIELD_REASON),
                    changedAtMillis = document.getTimestamp(FIELD_CHANGED_AT)?.toDate()?.time,
                )
            }
            trySend(entries)
        }
        awaitClose { listener.remove() }
    }

    private fun DocumentSnapshot.toTraceReport(): TraceReport? {
        val category = getString(FIELD_CATEGORY)
            ?.let { value -> ReportCategory.entries.firstOrNull { it.name == value } }
        val title = getString(FIELD_TITLE)
        val ownerId = getString(FIELD_OWNER_ID)
        if (category == null || title == null || ownerId == null) return null
        val locality = getString(FIELD_LOCALITY) ?: getString(FIELD_LOCATION)

        return TraceReport(
            id = id,
            ownerId = ownerId,
            category = category,
            title = title,
            description = getString(FIELD_DESCRIPTION).orEmpty(),
            imageUrl = getString(FIELD_IMAGE_URL),
            createdAtMillis = getTimestamp(FIELD_CREATED_AT)?.toDate()?.time,
            status = getString(FIELD_STATUS)
                ?.let { value -> ReportStatus.entries.firstOrNull { it.name == value } }
                ?: ReportStatus.ACTIVE,
            itemCategory = getString(FIELD_ITEM_CATEGORY),
            locality = locality,
            location = getString(FIELD_LOCATION)?.takeIf { it != locality },
            reportDateMillis = getLong(FIELD_REPORT_DATE_MILLIS),
            additionalInformation = getString(FIELD_ADDITIONAL_INFORMATION),
            animalType = getString(FIELD_ANIMAL_TYPE),
            breed = getString(FIELD_BREED),
            color = getString(FIELD_COLOR),
            contactPreference = getString(FIELD_CONTACT_PREFERENCE)
                ?.let { value -> ContactPreference.entries.firstOrNull { it.name == value } },
        )
    }

    private suspend fun ownedReportReference(reportId: String) =
        firebaseServices.requireFirestore()
            .collection(REPORTS_COLLECTION)
            .document(reportId)
            .also { reference ->
                val ownerId = reference.get(Source.SERVER).await().getString(FIELD_OWNER_ID)
                if (ownerId != requireVerifiedUserId()) {
                    throw IllegalStateException("You can only manage your own reports.")
                }
            }

    private fun requireVerifiedUserId(): String =
        firebaseServices.requireAuth().currentUser
            ?.takeIf { it.isEmailVerified }
            ?.uid
            ?: throw IllegalStateException("Sign in with a verified email to manage reports.")

    private fun encodePageToken(document: DocumentSnapshot): String {
        val timestamp = document.getTimestamp(FIELD_CREATED_AT)
            ?: throw IllegalStateException("A report is missing its creation date.")
        val encodedId = Base64.encodeToString(
            document.id.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        return "${timestamp.seconds}:${timestamp.nanoseconds}:$encodedId"
    }

    private fun decodePageToken(token: String): SearchCursor {
        val values = token.split(':', limit = 3)
        if (values.size != 3) throw IllegalArgumentException("Invalid search page token.")
        val seconds = values[0].toLongOrNull()
            ?: throw IllegalArgumentException("Invalid search page token.")
        val nanoseconds = values[1].toIntOrNull()
            ?: throw IllegalArgumentException("Invalid search page token.")
        val documentId = try {
            String(
                Base64.decode(
                    values[2],
                    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
                ),
                Charsets.UTF_8,
            )
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Invalid search page token.", error)
        }
        return SearchCursor(seconds, nanoseconds, documentId)
    }

    private fun normalizeLocality(value: String): String =
        value.trim().lowercase().replace(LOCALITY_WHITESPACE_REGEX, " ")

    private data class SearchCursor(
        val seconds: Long,
        val nanoseconds: Int,
        val documentId: String,
    )

    private companion object {
        const val REPORTS_COLLECTION = "reports"
        const val FIELD_OWNER_ID = "ownerId"
        const val FIELD_CATEGORY = "category"
        const val FIELD_TITLE = "title"
        const val FIELD_TITLE_LOWERCASE = "titleLowercase"
        const val FIELD_DESCRIPTION = "description"
        const val FIELD_IMAGE_URL = "imageUrl"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_STATUS = "status"
        const val FIELD_PREVIOUS_STATUS = "previousStatus"
        const val FIELD_NEW_STATUS = "newStatus"
        const val FIELD_CHANGED_BY = "changedBy"
        const val FIELD_ACTOR_ROLE = "actorRole"
        const val FIELD_CHANGED_AT = "changedAt"
        const val FIELD_REASON = "reason"
        const val STATUS_HISTORY_COLLECTION = "statusHistory"
        const val UPDATE_REPORT_STATUS_FUNCTION = "updateReportStatus"
        const val SUBMIT_CONTENT_REPORT_FUNCTION = "submitContentReport"
        const val ADMIN_CLAIM = "admin"
        const val FIELD_ITEM_CATEGORY = "itemCategory"
        const val FIELD_REPORT_DATE_MILLIS = "reportDateMillis"
        const val FIELD_LOCATION = "location"
        const val FIELD_LOCALITY = "locality"
        const val FIELD_LOCALITY_KEY = "localityKey"
        const val FIELD_ADDITIONAL_INFORMATION = "additionalInformation"
        const val FIELD_ANIMAL_TYPE = "animalType"
        const val FIELD_BREED = "breed"
        const val FIELD_COLOR = "color"
        const val FIELD_CONTACT_PREFERENCE = "contactPreference"
        const val MAX_REPORTS = 50L
        const val MAX_PHOTO_DIMENSION = 1600
        const val JPEG_QUALITY = 82
        const val MAX_PHOTO_SIZE_BYTES = 8 * 1024 * 1024L
        const val SEARCH_PAGE_SIZE = 20
        val PUBLIC_REPORT_STATUSES = listOf(
            ReportStatus.ACTIVE.name,
            ReportStatus.RESOLVED.name,
        )
        val LOCALITY_WHITESPACE_REGEX = Regex("\\s+")
        const val TAG = "TracecraftReportPhoto"
    }
}
