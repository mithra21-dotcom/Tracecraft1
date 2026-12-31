package com.tracecraft.app.feature.reports.domain.model

import android.net.Uri

data class ReportSubmission(
    val category: ReportCategory,
    val title: String,
    val description: String,
    val imageUri: Uri,
    val locality: String,
    val location: String? = null,
    val itemCategory: String? = null,
    val reportDateMillis: Long? = null,
    val additionalInformation: String? = null,
    val animalType: String? = null,
    val breed: String? = null,
    val color: String? = null,
    val contactPreference: ContactPreference? = null,
)
