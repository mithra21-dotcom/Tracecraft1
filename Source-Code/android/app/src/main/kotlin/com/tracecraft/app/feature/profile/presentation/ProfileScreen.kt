package com.tracecraft.app.feature.profile.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.profile.domain.model.SubmittedReportStats
import com.tracecraft.app.feature.profile.domain.model.UserProfile

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onSignOut: () -> Unit,
    onOpenMyReports: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenContactRequests: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = uiState.profile
    var isEditing by remember { mutableStateOf(false) }
    var displayName by remember(uiState.profile?.displayName) {
        mutableStateOf(uiState.profile?.displayName.orEmpty())
    }
    var phoneNumber by remember(uiState.profile?.phoneNumber) {
        mutableStateOf(uiState.profile?.phoneNumber.orEmpty())
    }
    var photoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { photoUri = it }

    LaunchedEffect(uiState.profile) {
        if (uiState.saveMessage == PROFILE_UPDATED) {
            isEditing = false
            photoUri = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SectionHeading(
            title = "Your profile",
            subtitle = "Personal details and your Tracecraft activity.",
        )

        when {
            uiState.isLoadingProfile -> CircularProgressIndicator()
            uiState.profileError != null -> Text(
                text = uiState.profileError ?: "Unable to load your profile.",
                color = MaterialTheme.colorScheme.error,
            )
            profile != null -> ProfileDetailsCard(
                profile = profile,
                isEditing = isEditing,
                displayName = displayName,
                onDisplayNameChanged = {
                    displayName = it
                    validationMessage = null
                    viewModel.clearSaveMessage()
                },
                phoneNumber = phoneNumber,
                onPhoneNumberChanged = {
                    phoneNumber = it
                    validationMessage = null
                    viewModel.clearSaveMessage()
                },
                photoUri = photoUri,
                isSaving = uiState.isSaving,
                onEdit = { isEditing = true },
                onChangePhoto = { photoPicker.launch("image/*") },
                onSave = {
                    validationMessage = validateProfile(displayName, phoneNumber)
                    if (validationMessage == null) {
                        viewModel.updateProfile(
                            displayName = displayName.trim(),
                            phoneNumber = phoneNumber.trim().takeIf(String::isNotEmpty),
                            photoUri = photoUri,
                        )
                    }
                },
                onCancel = {
                    displayName = profile.displayName
                    phoneNumber = profile.phoneNumber.orEmpty()
                    photoUri = null
                    validationMessage = null
                    viewModel.clearSaveMessage()
                    isEditing = false
                },
                validationMessage = validationMessage,
                saveMessage = uiState.saveMessage,
            )
        }

        SectionHeading(
            title = "Submitted reports",
            subtitle = "Your contributions to the community.",
        )
        when {
            uiState.isLoadingStatistics -> CircularProgressIndicator()
            uiState.statisticsError != null -> Text(
                text = uiState.statisticsError ?: "Unable to load report statistics.",
                color = MaterialTheme.colorScheme.error,
            )
            uiState.statistics != null -> ReportStatisticsCards(uiState.statistics!!)
        }

        OutlinedButton(
            onClick = onOpenMyReports,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Manage my reports")
        }
        OutlinedButton(
            onClick = onOpenMessages,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Private messages")
        }
        OutlinedButton(
            onClick = onOpenContactRequests,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Contact requests")
        }
        if (uiState.isAdmin) {
            OutlinedButton(
                onClick = onOpenAdminDashboard,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Administrator dashboard")
            }
        }
        uiState.adminAccessError?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }

        OutlinedButton(
            onClick = viewModel::refresh,
            modifier = Modifier.fillMaxWidth(),
            enabled = !uiState.isLoadingProfile && !uiState.isLoadingStatistics,
        ) {
            Text("Refresh profile and statistics")
        }
        Button(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Sign out")
        }
    }
}

@Composable
private fun ProfileDetailsCard(
    profile: UserProfile,
    isEditing: Boolean,
    displayName: String,
    onDisplayNameChanged: (String) -> Unit,
    phoneNumber: String,
    onPhoneNumberChanged: (String) -> Unit,
    photoUri: android.net.Uri?,
    isSaving: Boolean,
    onEdit: () -> Unit,
    onChangePhoto: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    validationMessage: String?,
    saveMessage: String?,
) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProfileAvatar(
                profile = profile,
                photoUri = photoUri,
            )
            if (isEditing) {
                TextButton(onClick = onChangePhoto, enabled = !isSaving) {
                    Text(if (photoUri == null) "Change profile picture" else "Choose another picture")
                }
            }
            if (isEditing) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = onDisplayNameChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Name") },
                    singleLine = true,
                    enabled = !isSaving,
                )
                OutlinedTextField(
                    value = profile.email,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email") },
                    readOnly = true,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = onPhoneNumberChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phone number (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    enabled = !isSaving,
                )
            } else {
                Text(
                    text = profile.displayName.ifBlank { "Tracecraft member" },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = profile.email,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = profile.phoneNumber ?: "No phone number added",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            validationMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
            saveMessage?.let { message ->
                Text(
                    text = message,
                    color = if (message == PROFILE_UPDATED) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving,
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving,
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text("Save changes")
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Edit profile")
                }
            }
        }
    }
}

@Composable
private fun ProfileAvatar(
    profile: UserProfile,
    photoUri: android.net.Uri?,
) {
    val image = photoUri ?: profile.photoUrl
    Box(
        modifier = Modifier
            .size(108.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            AsyncImage(
                model = image,
                contentDescription = "Profile picture",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = profile.displayName
                    .trim()
                    .split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                    .joinToString("")
                    .ifBlank { "T" },
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.headlineMedium,
            )
        }
    }
}

@Composable
private fun ReportStatisticsCards(statistics: SubmittedReportStats) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatisticsCard(
            label = "Total reports",
            value = statistics.total,
            modifier = Modifier.fillMaxWidth(),
        )
        listOf(
            "Lost items" to statistics.lostItems,
            "Found items" to statistics.foundItems,
            "Missing pets" to statistics.missingPets,
            "Found pets" to statistics.foundPets,
        ).chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { (label, value) ->
                    StatisticsCard(
                        label = label,
                        value = value,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatisticsCard(
    label: String,
    value: Long,
    modifier: Modifier = Modifier,
) {
    TracecraftCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun validateProfile(displayName: String, phoneNumber: String): String? {
    if (displayName.trim().length !in 2..80) {
        return "Name must be between 2 and 80 characters."
    }
    val phone = phoneNumber.trim()
    if (phone.isNotEmpty()) {
        val digits = phone.count(Char::isDigit)
        if (
            phone.length > 25 ||
            !phone.matches(Regex("""\+?[0-9][0-9\s().-]*""")) ||
            digits !in 7..15
        ) {
            return "Enter a valid phone number or leave it blank."
        }
    }
    return null
}

private const val PROFILE_UPDATED = "Profile updated."
