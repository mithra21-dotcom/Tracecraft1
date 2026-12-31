package com.tracecraft.app.feature.notifications.domain.repository

interface NotificationRepository {
    suspend fun registerCurrentDevice(): String
}
