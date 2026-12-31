package com.tracecraft.app.feature.reports.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.reports.domain.model.ReportCategory

@Composable
fun ReportsScreen(viewModel: ReportsViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ReportCategory.LOST_ITEM) }
    var imageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { imageUri = it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SectionHeading(
            title = "Community reports",
            subtitle = "Share a lost item, a found item, or a missing pet.",
        )

        TracecraftCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Create a report",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReportCategory.entries.forEach { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Title") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Description") },
                    minLines = 3,
                )
                TextButton(onClick = { imagePicker.launch("image/*") }) {
                    Text(if (imageUri == null) "Add an optional photo" else "Photo selected")
                }
                validationMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                uiState.submissionMessage?.let { message ->
                    Text(
                        text = message,
                        color = if (message == REPORT_SUCCESS) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
                Button(
                    onClick = {
                        validationMessage = when {
                            title.isBlank() -> "Enter a title for this report."
                            description.isBlank() -> "Add a short description."
                            else -> null
                        }
                        if (validationMessage == null) {
                            viewModel.createReport(category, title, description, imageUri)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isSubmitting,
                ) {
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(20.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Publish report")
                    }
                }
            }
        }

        SectionHeading(
            title = "Recent reports",
            subtitle = "Updates from the Tracecraft community.",
        )

        when {
            uiState.isLoading -> CircularProgressIndicator()
            uiState.error != null -> Text(
                text = uiState.error ?: "",
                color = MaterialTheme.colorScheme.error,
            )
            uiState.reports.isEmpty() -> Text(
                text = "No reports yet. Be the first to share one.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> uiState.reports.forEach { report ->
                ReportCard(report = report)
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

private const val REPORT_SUCCESS = "Report published."
