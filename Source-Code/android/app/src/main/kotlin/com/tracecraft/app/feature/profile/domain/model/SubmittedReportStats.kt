package com.tracecraft.app.feature.profile.domain.model

data class SubmittedReportStats(
    val total: Long,
    val lostItems: Long,
    val foundItems: Long,
    val missingPets: Long,
    val foundPets: Long,
)
