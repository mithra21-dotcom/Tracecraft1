package com.tracecraft.app.feature.messaging.domain.repository

import com.tracecraft.app.feature.messaging.domain.model.Conversation
import com.tracecraft.app.feature.messaging.domain.model.TraceMessage
import kotlinx.coroutines.flow.Flow

interface MessagingRepository {
    fun observeConversations(): Flow<List<Conversation>>

    fun observeConversation(conversationId: String): Flow<Conversation?>

    fun observeMessages(conversationId: String): Flow<List<TraceMessage>>

    suspend fun openConversationForReport(reportId: String): String

    suspend fun sendMessage(conversationId: String, body: String)

    suspend fun markUnreadMessagesRead(conversationId: String)
}
