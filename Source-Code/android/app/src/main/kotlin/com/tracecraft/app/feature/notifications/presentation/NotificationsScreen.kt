package com.tracecraft.app.feature.notifications.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.notifications.domain.model.TraceNotification
import java.text.DateFormat
import java.util.Date

@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) viewModel.registerDevice()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            SectionHeading(
                title = "Notifications",
                subtitle = "Messages, contact requests, report updates, and moderation notices.",
            )
        }
        item {
            TracecraftCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = when (uiState) {
                            NotificationsUiState.Registered -> "This device is registered for updates."
                            else -> "Enable notifications on this device to receive community alerts."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (permissionDenied) {
                        Text(
                            text = "Notification permission is off. Enable it in Android app settings to receive alerts.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (uiState is NotificationsUiState.Error) {
                        Text(
                            text = (uiState as NotificationsUiState.Error).message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Button(
                        onClick = {
                            if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.registerDevice()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = uiState != NotificationsUiState.Loading,
                    ) {
                        if (uiState == NotificationsUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(vertical = 2.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text("Enable notifications")
                        }
                    }
                }
            }
        }

        item {
            SectionHeading(
                title = "Your alerts",
                subtitle = "Latest activity for your account.",
            )
        }
        feedState.error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        when {
            feedState.isLoading -> item { CircularProgressIndicator() }
            feedState.notifications.isEmpty() -> item {
                Text(
                    text = "No notifications yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> items(
                items = feedState.notifications,
                key = { notification -> notification.id },
            ) { notification ->
                NotificationCard(
                    notification = notification,
                    isWorking = feedState.workingNotificationId == notification.id,
                    onMarkRead = { viewModel.markRead(notification.id) },
                )
            }
        }
    }
}

@Composable
private fun NotificationCard(
    notification: TraceNotification,
    isWorking: Boolean,
    onMarkRead: () -> Unit,
) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(notification.title, style = MaterialTheme.typography.titleMedium)
            Text(notification.body, style = MaterialTheme.typography.bodyMedium)
            notification.createdAtMillis?.let { createdAt ->
                Text(
                    text = DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                    ).format(Date(createdAt)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (!notification.isRead) {
                TextButton(onClick = onMarkRead, enabled = !isWorking) {
                    Text(if (isWorking) "Updating…" else "Mark as read")
                }
            } else {
                Text(
                    text = "Read",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
