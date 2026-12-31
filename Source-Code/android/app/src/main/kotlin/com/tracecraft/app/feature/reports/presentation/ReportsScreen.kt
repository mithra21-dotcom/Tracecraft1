package com.tracecraft.app.feature.reports.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.reports.domain.model.ContactPreference
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.ReportSubmission

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onOpenReport: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var itemCategory by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var additionalInformation by remember { mutableStateOf("") }
    var animalType by remember { mutableStateOf("") }
    var breed by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var contactPreference by remember { mutableStateOf<ContactPreference?>(null) }
    var locality by remember { mutableStateOf("") }
    var locationDetails by remember { mutableStateOf("") }
    var reportDateMillis by remember { mutableStateOf<Long?>(null) }
    var category by remember { mutableStateOf(ReportCategory.LOST_ITEM) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { imageUri = it }
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.findApproximateLocality { locality = it }
        } else {
            viewModel.setLocationPermissionDenied()
        }
    }
    val isPetReport = category == ReportCategory.MISSING_PET ||
        category == ReportCategory.FOUND_PET
    val needsEventDate = category == ReportCategory.LOST_ITEM ||
        category == ReportCategory.FOUND_ITEM ||
        category == ReportCategory.FOUND_PET
    val isFoundItem = category == ReportCategory.FOUND_ITEM
    val isFoundPet = category == ReportCategory.FOUND_PET

    LaunchedEffect(uiState.submissionMessage) {
        if (uiState.submissionMessage == REPORT_SUCCESS) {
            title = ""
            itemCategory = ""
            description = ""
            additionalInformation = ""
            animalType = ""
            breed = ""
            color = ""
            contactPreference = null
            locality = ""
            locationDetails = ""
            reportDateMillis = null
            imageUri = null
            validationMessage = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SectionHeading(
            title = "Community reports",
            subtitle = "Share a lost item, found item, or pet report.",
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
                            onClick = {
                                category = option
                                validationMessage = null
                                viewModel.clearSubmissionMessage()
                            },
                            label = { Text(option.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (isPetReport) "Pet name" else "Item name") },
                    singleLine = true,
                )
                if (!isPetReport) {
                    OutlinedTextField(
                        value = itemCategory,
                        onValueChange = { itemCategory = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Item category") },
                        placeholder = { Text("For example, electronics or bag") },
                        singleLine = true,
                    )
                } else {
                    OutlinedTextField(
                        value = animalType,
                        onValueChange = { animalType = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Animal type") },
                        placeholder = { Text("For example, dog or cat") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = breed,
                        onValueChange = { breed = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Breed") },
                        placeholder = { Text("Enter Unknown if you are not sure") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = color,
                        onValueChange = { color = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Colour") },
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            when (category) {
                                ReportCategory.FOUND_ITEM -> "Item details"
                                else -> "Description"
                            },
                        )
                    },
                    minLines = 3,
                )
                if (isFoundItem) {
                    OutlinedTextField(
                        value = additionalInformation,
                        onValueChange = { additionalInformation = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Additional information (optional)") },
                        placeholder = { Text("Contact or identifying details") },
                        minLines = 2,
                    )
                }
                if (isFoundPet) {
                    Text(
                        text = "Preferred contact",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ContactPreference.entries.forEach { preference ->
                            FilterChip(
                                selected = contactPreference == preference,
                                onClick = { contactPreference = preference },
                                label = { Text(preference.label) },
                            )
                        }
                    }
                }
                if (needsEventDate) {
                    ReportDateSelector(
                        label = when (category) {
                            ReportCategory.LOST_ITEM -> "Date lost"
                            else -> "Found date"
                        },
                        dateMillis = reportDateMillis,
                        onDateSelected = { reportDateMillis = it },
                    )
                }
                OutlinedTextField(
                    value = locality,
                    onValueChange = {
                        locality = it
                        viewModel.clearLocationError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            when (category) {
                                ReportCategory.LOST_ITEM -> "Approximate locality"
                                ReportCategory.FOUND_ITEM -> "Found locality"
                                ReportCategory.FOUND_PET -> "Approximate found locality"
                                ReportCategory.MISSING_PET -> "Last seen locality"
                            },
                        )
                    },
                    placeholder = { Text("Enter a city or neighborhood manually") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = locationDetails,
                    onValueChange = { locationDetails = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nearby landmark (optional)") },
                    placeholder = { Text("A nearby landmark or cross-street") },
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        if (
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            viewModel.findApproximateLocality { locality = it }
                        } else {
                            locationPermissionLauncher.launch(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isFindingLocation && !uiState.isSubmitting,
                ) {
                    if (uiState.isFindingLocation) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(20.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Use my approximate location")
                    }
                }
                uiState.locationError?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(
                    onClick = { imagePicker.launch("image/*") },
                    enabled = !uiState.isSubmitting,
                ) {
                    Text(if (imageUri == null) "Add a photograph" else "Change photograph")
                }
                imageUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected report photograph",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        contentScale = ContentScale.Crop,
                    )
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
                if (uiState.isCompressingPhoto) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text("Preparing and compressing photo…")
                    }
                } else {
                    uiState.photoUploadProgress?.let { progress ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Uploading photo: ${(progress * 100).toInt()}%")
                        }
                    }
                }
                Button(
                    onClick = {
                        validationMessage = validateReport(
                            category = category,
                            title = title,
                            itemCategory = itemCategory,
                            description = description,
                            reportDateMillis = reportDateMillis,
                            locality = locality,
                            animalType = animalType,
                            breed = breed,
                            color = color,
                            contactPreference = contactPreference,
                            imageUri = imageUri,
                        )
                        if (validationMessage == null) {
                            val photo = imageUri
                            if (photo != null) {
                                viewModel.createReport(
                                    ReportSubmission(
                                        category = category,
                                        title = title.trim(),
                                        description = description.trim(),
                                        imageUri = photo,
                                        locality = locality.trim(),
                                        location = locationDetails.trim()
                                            .takeIf(String::isNotEmpty),
                                        itemCategory = itemCategory.takeIf { !isPetReport },
                                        reportDateMillis = reportDateMillis,
                                        additionalInformation = additionalInformation
                                            .takeIf { isFoundItem },
                                        animalType = animalType.takeIf { isPetReport },
                                        breed = breed.takeIf { isPetReport },
                                        color = color.takeIf { isPetReport },
                                        contactPreference = contactPreference.takeIf { isFoundPet },
                                    ),
                                )
                            }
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
                ReportCard(
                    report = report,
                    onOpenReport = { onOpenReport(report.id) },
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDateSelector(
    label: String,
    dateMillis: Long?,
    onDateSelected: (Long) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { showPicker = true },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, modifier = Modifier.weight(1f))
            Text(
                text = dateMillis?.let(::formatReportDate) ?: "Select date",
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (showPicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let(onDateSelected)
                        showPicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun validateReport(
    category: ReportCategory,
    title: String,
    itemCategory: String,
    description: String,
    reportDateMillis: Long?,
    locality: String,
    animalType: String,
    breed: String,
    color: String,
    contactPreference: ContactPreference?,
    imageUri: Uri?,
): String? {
    val isPetReport = category == ReportCategory.MISSING_PET ||
        category == ReportCategory.FOUND_PET

    if (title.isBlank()) return if (isPetReport) "Enter the pet's name." else "Enter the item name."
    if (!isPetReport && itemCategory.isBlank()) return "Enter the item category."
    if (isPetReport && animalType.isBlank()) return "Enter the animal type."
    if (isPetReport && breed.isBlank()) return "Enter the breed or enter Unknown."
    if (isPetReport && color.isBlank()) return "Enter the pet's colour."
    if (category == ReportCategory.FOUND_PET && contactPreference == null) {
        return "Choose a contact preference."
    }
    if (description.isBlank()) return "Add a description or item details."
    if (
        (category == ReportCategory.LOST_ITEM ||
            category == ReportCategory.FOUND_ITEM ||
            category == ReportCategory.FOUND_PET) &&
        reportDateMillis == null
    ) {
        return "Select the date for this report."
    }
    if (locality.isBlank()) return "Enter an approximate locality."
    if (imageUri == null) return "Add a photograph to this report."
    return null
}

private const val REPORT_SUCCESS = "Report published."
