package com.tracecraft.app.feature.notifications.domain.repository

import com.tracecraft.app.feature.notifications.domain.model.TraceNotification
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    suspend fun registerCurrentDevice(): String

    fun observeNotifications(): Flow<List<TraceNotification>>

    suspend fun markNotificationRead(notificationId: String)
}
