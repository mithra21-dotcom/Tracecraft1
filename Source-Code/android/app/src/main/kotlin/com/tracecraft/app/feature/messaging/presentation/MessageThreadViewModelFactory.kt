package com.tracecraft.app.feature.messaging.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.messaging.domain.repository.MessagingRepository

class MessageThreadViewModelFactory(
    private val messagingRepository: MessagingRepository,
    private val conversationId: String,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(MessageThreadViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return MessageThreadViewModel(messagingRepository, conversationId) as T
    }
}
