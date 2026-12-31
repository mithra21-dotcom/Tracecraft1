package com.tracecraft.app.feature.profile.data.repository

import android.net.Uri
import androidx.core.net.toUri
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.profile.domain.model.SubmittedReportStats
import com.tracecraft.app.feature.profile.domain.model.UserProfile
import com.tracecraft.app.feature.profile.domain.repository.ProfileRepository
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

class FirebaseProfileRepository(
    private val firebaseServices: FirebaseServices,
) : ProfileRepository {
    override suspend fun isCurrentUserAdmin(): Boolean {
        val user = requireCurrentUser()
        return user.getIdToken(true).await().claims[ADMIN_CLAIM] == true
    }

    override suspend fun loadProfile(): UserProfile {
        val user = requireCurrentUser()
        val snapshot = firebaseServices.requireFirestore()
            .collection(USERS_COLLECTION)
            .document(user.uid)
            .get()
            .await()

        return UserProfile(
            userId = user.uid,
            displayName = snapshot.getString(FIELD_DISPLAY_NAME) ?: user.displayName.orEmpty(),
            email = user.email.orEmpty(),
            phoneNumber = snapshot.getString(FIELD_PHONE_NUMBER),
            photoUrl = snapshot.getString(FIELD_PHOTO_URL) ?: user.photoUrl?.toString(),
        )
    }

    override suspend fun updateProfile(
        displayName: String,
        phoneNumber: String?,
        photoUri: Uri?,
    ): UserProfile {
        val user = requireCurrentUser()
        val normalizedName = displayName.trim()
        if (normalizedName.length !in MIN_NAME_LENGTH..MAX_NAME_LENGTH) {
            throw IllegalArgumentException("Name must be between 2 and 80 characters.")
        }

        val profileReference = firebaseServices.requireFirestore()
            .collection(USERS_COLLECTION)
            .document(user.uid)
        val existing = profileReference.get().await()
        val photoUrl = photoUri?.let { uri ->
            val imageReference = firebaseServices.requireStorage()
                .reference
                .child("profiles/${user.uid}/avatar")
            imageReference.putFile(uri).await()
            imageReference.downloadUrl.await().toString()
        } ?: existing.getString(FIELD_PHOTO_URL) ?: user.photoUrl?.toString()
        val normalizedPhone = phoneNumber?.trim()?.takeIf(String::isNotEmpty)

        val authProfile = UserProfileChangeRequest.Builder()
            .setDisplayName(normalizedName)
            .apply {
                photoUrl?.let { setPhotoUri(it.toUri()) }
            }
            .build()
        user.updateProfile(authProfile).await()

        profileReference.set(
            mapOf(
                FIELD_DISPLAY_NAME to normalizedName,
                FIELD_EMAIL to user.email.orEmpty(),
                FIELD_PHONE_NUMBER to normalizedPhone,
                FIELD_PHOTO_URL to photoUrl,
                FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        ).await()

        return UserProfile(
            userId = user.uid,
            displayName = normalizedName,
            email = user.email.orEmpty(),
            phoneNumber = normalizedPhone,
            photoUrl = photoUrl,
        )
    }

    override suspend fun loadSubmittedReportStats(): SubmittedReportStats {
        val userId = requireCurrentUser().uid
        val baseQuery = firebaseServices.requireFirestore()
            .collection(REPORTS_COLLECTION)
            .whereEqualTo(FIELD_OWNER_ID, userId)

        return coroutineScope {
            val total = async { count(baseQuery) }
            val lostItems = async { count(baseQuery, ReportCategory.LOST_ITEM) }
            val foundItems = async { count(baseQuery, ReportCategory.FOUND_ITEM) }
            val missingPets = async { count(baseQuery, ReportCategory.MISSING_PET) }
            val foundPets = async { count(baseQuery, ReportCategory.FOUND_PET) }
            SubmittedReportStats(
                total = total.await(),
                lostItems = lostItems.await(),
                foundItems = foundItems.await(),
                missingPets = missingPets.await(),
                foundPets = foundPets.await(),
            )
        }
    }

    private suspend fun count(
        baseQuery: Query,
        category: ReportCategory? = null,
    ): Long {
        val query = category?.let {
            baseQuery.whereEqualTo(FIELD_CATEGORY, it.name)
        } ?: baseQuery
        return query.count()
            .get(AggregateSource.SERVER)
            .await()
            .count
    }

    private fun requireCurrentUser(): FirebaseUser =
        firebaseServices.requireAuth().currentUser
            ?.takeIf { it.isEmailVerified }
            ?: throw IllegalStateException("Sign in with a verified email to view your profile.")

    private companion object {
        const val USERS_COLLECTION = "users"
        const val REPORTS_COLLECTION = "reports"
        const val FIELD_OWNER_ID = "ownerId"
        const val FIELD_CATEGORY = "category"
        const val FIELD_DISPLAY_NAME = "displayName"
        const val FIELD_EMAIL = "email"
        const val FIELD_PHONE_NUMBER = "phoneNumber"
        const val FIELD_PHOTO_URL = "photoUrl"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val ADMIN_CLAIM = "admin"
        const val MIN_NAME_LENGTH = 2
        const val MAX_NAME_LENGTH = 80
    }
}
