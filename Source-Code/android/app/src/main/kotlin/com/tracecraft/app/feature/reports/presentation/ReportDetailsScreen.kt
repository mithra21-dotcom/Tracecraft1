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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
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

                if (report.ownerId == currentUserId) {
                    Button(
                        onClick = {
                            viewModel.updateStatus(
                                report.id,
                                if (report.status == ReportStatus.RESOLVED) {
                                    ReportStatus.ACTIVE
                                } else {
                                    ReportStatus.RESOLVED
                                },
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uiState.isWorking,
                    ) {
                        Text(
                            if (report.status == ReportStatus.RESOLVED) {
                                "Reopen report"
                            } else {
                                "Mark as resolved"
                            },
                        )
                    }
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
