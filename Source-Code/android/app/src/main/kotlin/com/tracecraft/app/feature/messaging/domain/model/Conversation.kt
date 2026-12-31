package com.tracecraft.app.feature.messaging.domain.model

data class Conversation(
    val id: String,
    val participants: List<String>,
    val reportId: String,
    val reportTitle: String,
    val lastMessage: String,
    val lastMessageAtMillis: Long?,
    val lastMessageSenderId: String?,
)
