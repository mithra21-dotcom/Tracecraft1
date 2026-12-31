package com.tracecraft.app.feature.reports.domain.model

enum class ReportCategory(val label: String) {
    LOST_ITEM("Lost item"),
    FOUND_ITEM("Found item"),
    MISSING_PET("Missing pet"),
    FOUND_PET("Found pet"),
}

data class TraceReport(
    val id: String,
    val ownerId: String,
    val category: ReportCategory,
    val title: String,
    val description: String,
    val imageUrl: String?,
    val createdAtMillis: Long?,
    val status: ReportStatus = ReportStatus.ACTIVE,
    val itemCategory: String? = null,
    val locality: String? = null,
    val location: String? = null,
    val reportDateMillis: Long? = null,
    val additionalInformation: String? = null,
    val animalType: String? = null,
    val breed: String? = null,
    val color: String? = null,
    val contactPreference: ContactPreference? = null,
)
