package com.tracecraft.app.feature.reports.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.reports.domain.model.ReportStatus
import com.tracecraft.app.feature.reports.domain.model.TraceReport

@Composable
fun ReportDetailsScreen(
    reportId: String,
    currentUserId: String,
    viewModel: ReportDetailsViewModel,
    onMessageOwner: (String) -> Unit,
    onRequestContact: (String) -> Unit,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var statusForReview by remember { mutableStateOf<ReportStatus?>(null) }
    var statusReason by remember { mutableStateOf("") }
    var showContentReportDialog by remember { mutableStateOf(false) }
    var contentReportReason by remember { mutableStateOf("SPAM") }
    var contentReportDetails by remember { mutableStateOf("") }
    val report = uiState.report

    LaunchedEffect(reportId) { viewModel.load(reportId) }
    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionHeading(
            title = "Report details",
            subtitle = "Review the report and its latest status.",
        )
        when {
            uiState.isLoading && report == null -> CircularProgressIndicator()
            report == null -> Text(
                text = uiState.error ?: "This report is unavailable.",
                color = MaterialTheme.colorScheme.error,
            )
            else -> {
                ReportCard(report = report)
                TracecraftCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Report ID: ${report.id}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        report.createdAtMillis?.let { timestamp ->
                            Text(
                                text = "Posted: ${formatReportDate(timestamp)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            text = "Status: ${report.status.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                val isOwner = report.ownerId == currentUserId
                val statuses = if (uiState.isAdmin) {
                    ReportStatus.entries
                } else if (isOwner && report.status in listOf(
                        ReportStatus.ACTIVE,
                        ReportStatus.RESOLVED,
                    )
                ) {
                    listOf(ReportStatus.ACTIVE, ReportStatus.RESOLVED)
                } else {
                    emptyList()
                }
                if (statuses.isNotEmpty()) {
                    Text(
                        text = "Update report status",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        statuses.forEach { status ->
                            FilterChip(
                                selected = report.status == status,
                                onClick = {
                                    if (report.status != status) {
                                        if (
                                            uiState.isAdmin &&
                                            status in listOf(
                                                ReportStatus.UNDER_REVIEW,
                                                ReportStatus.CLOSED,
                                            )
                                        ) {
                                            statusForReview = status
                                        } else {
                                            viewModel.updateStatus(report.id, status)
                                        }
                                    }
                                },
                                enabled = !uiState.isWorking,
                                label = { Text(status.label) },
                            )
                        }
                    }
                }
                if (isOwner) {
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uiState.isWorking,
                    ) {
                        Text("Edit report")
                    }
                    TextButton(
                        onClick = { showDeleteConfirmation = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uiState.isWorking,
                    ) {
                        Text("Delete report", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Button(
                        onClick = { onMessageOwner(report.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Message report owner")
                    }
                    OutlinedButton(
                        onClick = { onRequestContact(report.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Request contact")
                    }
                    if (report.status in listOf(ReportStatus.ACTIVE, ReportStatus.RESOLVED)) {
                        TextButton(
                            onClick = { showContentReportDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !uiState.isWorking,
                        ) {
                            Text("Report this content", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                SectionHeading(
                    title = "Status history",
                    subtitle = "Authorized changes recorded for this report.",
                )
                when {
                    uiState.isLoadingHistory -> CircularProgressIndicator()
                    uiState.historyError != null -> Text(
                        text = uiState.historyError ?: "Unable to load status history.",
                        color = MaterialTheme.colorScheme.error,
                    )
                    uiState.statusHistory.isEmpty() -> Text(
                        text = "No status changes recorded yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> uiState.statusHistory.forEach { entry ->
                        TracecraftCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "${entry.previousStatus?.label ?: "Created"} → ${entry.newStatus.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "${entry.actorRole.lowercase().replaceFirstChar(Char::uppercase)} · ${entry.changedBy}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                entry.changedAtMillis?.let { changedAt ->
                                    Text(
                                        text = formatReportDate(changedAt),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                entry.reason?.takeIf(String::isNotBlank)?.let { reason ->
                                    Text(reason, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (uiState.isWorking) {
            CircularProgressIndicator()
        }
        uiState.error?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        uiState.actionMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showEditDialog && report != null) {
        EditReportDialog(
            report = report,
            isSaving = uiState.isWorking,
            onDismiss = { showEditDialog = false },
            onSave = { title, description, locality, landmark, itemCategory ->
                viewModel.updateDetails(
                    reportId = report.id,
                    title = title,
                    description = description,
                    locality = locality,
                    location = landmark,
                    itemCategory = itemCategory,
                )
                showEditDialog = false
            },
        )
    }

    if (showDeleteConfirmation && report != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete this report?") },
            text = { Text("This removes the report and its uploaded photograph.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        viewModel.deleteReport(report.id)
                    },
                    enabled = !uiState.isWorking,
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showContentReportDialog && report != null) {
        AlertDialog(
            onDismissRequest = {
                showContentReportDialog = false
                contentReportDetails = ""
            },
            title = { Text("Report content") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Choose the closest reason.")
                    listOf(
                        "SPAM" to "Spam or duplicate",
                        "FRAUD" to "Fraud or misleading",
                        "INAPPROPRIATE" to "Inappropriate content",
                        "OTHER" to "Other concern",
                    ).forEach { (code, label) ->
                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = contentReportReason == code,
                                onClick = { contentReportReason = code },
                            )
                            Text(label)
                        }
                    }
                    OutlinedTextField(
                        value = contentReportDetails,
                        onValueChange = { contentReportDetails = it.take(500) },
                        label = { Text("Details (optional)") },
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.submitContentReport(
                            report.id,
                            contentReportReason,
                            contentReportDetails,
                        )
                        showContentReportDialog = false
                        contentReportDetails = ""
                    },
                    enabled = !uiState.isWorking,
                ) {
                    Text("Submit report")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showContentReportDialog = false
                        contentReportDetails = ""
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    statusForReview?.let { requestedStatus ->
        AlertDialog(
            onDismissRequest = {
                statusForReview = null
                statusReason = ""
            },
            title = { Text("Moderation reason") },
            text = {
                OutlinedTextField(
                    value = statusReason,
                    onValueChange = { statusReason = it.take(500) },
                    label = { Text("Reason (required)") },
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val currentReport = report ?: return@TextButton
                        viewModel.updateStatus(
                            currentReport.id,
                            requestedStatus,
                            statusReason.trim(),
                        )
                        statusForReview = null
                        statusReason = ""
                    },
                    enabled = statusReason.isNotBlank() && !uiState.isWorking,
                ) {
                    Text("Apply status")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        statusForReview = null
                        statusReason = ""
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun EditReportDialog(
    report: TraceReport,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String?) -> Unit,
) {
    var title by remember(report.id, report.title) { mutableStateOf(report.title) }
    var description by remember(report.id, report.description) {
        mutableStateOf(report.description)
    }
    var locality by remember(report.id, report.locality) {
        mutableStateOf(report.locality.orEmpty())
    }
    var landmark by remember(report.id, report.location) {
        mutableStateOf(report.location.orEmpty())
    }
    var itemCategory by remember(report.id, report.itemCategory) {
        mutableStateOf(report.itemCategory.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit report") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Title") },
                    singleLine = true,
                )
                if (report.itemCategory != null) {
                    OutlinedTextField(
                        value = itemCategory,
                        onValueChange = { itemCategory = it },
                        label = { Text("Item category") },
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; validationError = null },
                    label = { Text("Description") },
                    minLines = 3,
                )
                OutlinedTextField(
                    value = locality,
                    onValueChange = { locality = it; validationError = null },
                    label = { Text("Approximate locality") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = landmark,
                    onValueChange = { landmark = it },
                    label = { Text("Nearby landmark (optional)") },
                    singleLine = true,
                )
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    validationError = when {
                        title.isBlank() -> "Enter a report title."
                        description.isBlank() -> "Add a description."
                        locality.isBlank() -> "Enter an approximate locality."
                        else -> null
                    }
                    if (validationError == null) {
                        onSave(
                            title.trim(),
                            description.trim(),
                            locality.trim(),
                            landmark.trim(),
                            itemCategory.trim().takeIf(String::isNotEmpty),
                        )
                    }
                },
                enabled = !isSaving,
            ) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        },
    )
}
