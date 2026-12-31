package com.tracecraft.app.feature.messaging.presentation

import com.tracecraft.app.feature.messaging.domain.model.Conversation
import com.tracecraft.app.feature.messaging.domain.model.TraceMessage

data class MessageThreadUiState(
    val conversation: Conversation? = null,
    val messages: List<TraceMessage> = emptyList(),
    val isLoading: Boolean = true,
    val isSending: Boolean = false,
    val sentMessageCount: Int = 0,
    val error: String? = null,
)
