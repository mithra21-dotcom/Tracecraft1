package com.tracecraft.app.feature.reports.domain.repository

interface ApproximateLocationRepository {
    suspend fun findApproximateLocality(): String
}
