package com.tracecraft.app.feature.messaging.presentation

import com.tracecraft.app.feature.messaging.domain.model.Conversation

data class ConversationsUiState(
    val conversations: List<Conversation> = emptyList(),
    val isLoading: Boolean = true,
    val isOpeningConversation: Boolean = false,
    val openedConversationId: String? = null,
    val error: String? = null,
)
