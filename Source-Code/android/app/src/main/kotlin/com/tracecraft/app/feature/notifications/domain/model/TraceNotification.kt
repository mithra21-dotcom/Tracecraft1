package com.tracecraft.app.feature.notifications.domain.model

data class TraceNotification(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val createdAtMillis: Long?,
    val isRead: Boolean,
    val reportId: String?,
    val conversationId: String?,
    val contactRequestId: String?,
)
