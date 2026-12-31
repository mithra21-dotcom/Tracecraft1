package com.tracecraft.app.feature.contacts.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.contacts.domain.model.ContactRequest
import com.tracecraft.app.feature.contacts.domain.model.ContactRequestStatus
import java.text.DateFormat
import java.util.Date

@Composable
fun ContactRequestsScreen(
    viewModel: ContactRequestsViewModel,
    initialReportId: String?,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialReportId) {
        initialReportId?.let(viewModel::requestContact)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeading(
                title = if (initialReportId == null) "Contact requests" else "Request contact",
                subtitle = "Contact requests are private to the sender and report owner.",
            )
        }
        if (uiState.isCreating) item { CircularProgressIndicator() }
        uiState.message?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.primary) }
        }
        uiState.error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        if (initialReportId != null && uiState.error != null && !uiState.isCreating) {
            item {
                Button(
                    onClick = { viewModel.requestContact(initialReportId) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Retry request")
                }
            }
        }
        when {
            uiState.isLoading -> item { CircularProgressIndicator() }
            uiState.requests.isEmpty() -> item {
                Text(
                    text = if (initialReportId == null) {
                        "You have no incoming contact requests."
                    } else {
                        "Incoming requests for your reports will appear here."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> items(
                items = uiState.requests,
                key = { request -> request.id },
            ) { request ->
                ContactRequestCard(
                    request = request,
                    isWorking = uiState.workingRequestId == request.id,
                    onAccept = {
                        viewModel.respond(request.id, ContactRequestStatus.ACCEPTED)
                    },
                    onDecline = {
                        viewModel.respond(request.id, ContactRequestStatus.DECLINED)
                    },
                )
            }
        }
    }
}

@Composable
private fun ContactRequestCard(
    request: ContactRequest,
    isWorking: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(request.reportTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Request from ${request.senderId}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            request.createdAtMillis?.let { createdAt ->
                Text(
                    text = DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                    ).format(Date(createdAt)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = request.status.label,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
            if (request.status == ContactRequestStatus.PENDING) {
                androidx.compose.foundation.layout.Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f),
                        enabled = !isWorking,
                    ) {
                        Text(if (isWorking) "Updating…" else "Accept")
                    }
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier.weight(1f),
                        enabled = !isWorking,
                    ) {
                        Text("Decline")
                    }
                }
            }
        }
    }
}
