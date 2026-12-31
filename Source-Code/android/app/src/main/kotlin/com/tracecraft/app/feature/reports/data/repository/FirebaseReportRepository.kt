package com.tracecraft.app.feature.reports.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.OnCanceledListener
import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.OnSuccessListener
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.storage.OnProgressListener
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.reports.domain.model.ContactPreference
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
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
                FIELD_ITEM_CATEGORY to submission.itemCategory?.trim()?.takeIf(String::isNotEmpty),
                FIELD_REPORT_DATE_MILLIS to submission.reportDateMillis,
                FIELD_LOCATION to submission.location.trim(),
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
                            contactPreference = document
                                .getString(FIELD_CONTACT_PREFERENCE)
                                ?.let { value ->
                                    ContactPreference.entries.firstOrNull { it.name == value }
                                },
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
        const val FIELD_CONTACT_PREFERENCE = "contactPreference"
        const val MAX_REPORTS = 50L
        const val MAX_PHOTO_DIMENSION = 1600
        const val JPEG_QUALITY = 82
        const val MAX_PHOTO_SIZE_BYTES = 8 * 1024 * 1024L
        const val TAG = "TracecraftReportPhoto"
    }
}
