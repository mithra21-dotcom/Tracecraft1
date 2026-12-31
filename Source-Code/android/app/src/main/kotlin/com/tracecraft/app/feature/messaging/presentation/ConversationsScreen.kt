package com.tracecraft.app.feature.messaging.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import java.text.DateFormat
import java.util.Date

@Composable
fun ConversationsScreen(
    viewModel: ConversationsViewModel,
    initialReportId: String?,
    onOpenConversation: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialReportId) {
        initialReportId?.let(viewModel::openConversationForReport)
    }
    LaunchedEffect(uiState.openedConversationId) {
        uiState.openedConversationId?.let { conversationId ->
            viewModel.clearOpenedConversation()
            onOpenConversation(conversationId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeading(
            title = "Messages",
            subtitle = "Private conversations about Tracecraft reports.",
        )
        if (uiState.isOpeningConversation) {
            CircularProgressIndicator()
        }
        uiState.error?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        when {
            uiState.isLoading -> CircularProgressIndicator()
            uiState.conversations.isEmpty() && !uiState.isOpeningConversation -> Text(
                text = "Your private conversations will appear here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> uiState.conversations.forEach { conversation ->
                TracecraftCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenConversation(conversation.id) },
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = conversation.reportTitle.ifBlank { "Report conversation" },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = conversation.lastMessage.ifBlank {
                                "Start a private conversation"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                        )
                        conversation.lastMessageAtMillis?.let { timestamp ->
                            Text(
                                text = formatMessageTime(timestamp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun formatMessageTime(timestampMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(timestampMillis))
