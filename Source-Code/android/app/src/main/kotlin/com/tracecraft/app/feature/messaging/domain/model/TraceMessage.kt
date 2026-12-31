package com.tracecraft.app.feature.messaging.domain.model

data class TraceMessage(
    val id: String,
    val senderId: String,
    val recipientId: String,
    val body: String,
    val sentAtMillis: Long?,
    val isRead: Boolean,
    val readAtMillis: Long?,
)
