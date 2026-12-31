package com.tracecraft.app.feature.messaging.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.messaging.domain.repository.MessagingRepository

class ConversationsViewModelFactory(
    private val messagingRepository: MessagingRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(ConversationsViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return ConversationsViewModel(messagingRepository) as T
    }
}
