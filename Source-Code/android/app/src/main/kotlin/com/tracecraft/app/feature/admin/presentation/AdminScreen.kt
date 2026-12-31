package com.tracecraft.app.feature.admin.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import java.text.DateFormat
import java.util.Date
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.admin.domain.model.ManagedUser
import com.tracecraft.app.feature.admin.domain.model.ModerationQueueItem

@Composable
fun AdminScreen(
    viewModel: AdminViewModel,
    onBack: () -> Unit,
    onOpenReport: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingAction by remember { mutableStateOf<AdminAction?>(null) }
    var reason by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeading(
                title = "Administrator dashboard",
                subtitle = "Manage accounts, review reports, and monitor Tracecraft activity.",
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("Back")
                }
                Button(
                    onClick = viewModel::refresh,
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.isLoading && !uiState.isWorking,
                ) {
                    Text("Refresh")
                }
            }
        }

        if (uiState.isLoading && uiState.dashboard == null) {
            item { CircularProgressIndicator() }
        }
        uiState.error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        uiState.message?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.primary) }
        }
        if (uiState.isWorking) item { CircularProgressIndicator() }

        uiState.dashboard?.let { dashboard ->
            item {
                SectionHeading(
                    title = "Report statistics",
                    subtitle = "Current totals across the community.",
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        "Users" to dashboard.statistics["users"],
                        "All reports" to dashboard.statistics["reports"],
                        "Awaiting review" to dashboard.statistics["pendingReports"],
                        "Open content flags" to dashboard.statistics["openContentReports"],
                        "Active" to dashboard.statistics["activeReports"],
                        "Resolved" to dashboard.statistics["resolvedReports"],
                        "Closed" to dashboard.statistics["closedReports"],
                    ).chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            row.forEach { (label, value) ->
                                StatisticCard(
                                    label = label,
                                    value = value ?: 0L,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (row.size == 1) {
                                StatisticCard(
                                    label = "",
                                    value = 0L,
                                    modifier = Modifier.weight(1f),
                                    isSpacer = true,
                                )
                            }
                        }
                    }
                }
            }
            item {
                SectionHeading(
                    title = "Report categories",
                    subtitle = "Submissions by type.",
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Lost items" to "LOST_ITEM",
                        "Found items" to "FOUND_ITEM",
                        "Missing pets" to "MISSING_PET",
                        "Found pets" to "FOUND_PET",
                    ).forEach { (label, key) ->
                        Text(
                            "$label: ${dashboard.statistics[key] ?: 0L}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }

            item {
                SectionHeading(
                    title = "Moderation queue",
                    subtitle = "New submissions and community flags. Approval publishes a report; rejection closes it.",
                )
            }
            if (dashboard.moderationQueue.isEmpty()) {
                item { Text("The moderation queue is clear.") }
            } else {
                items(
                    items = dashboard.moderationQueue,
                    key = { queueItem -> queueItem.reportId },
                ) { queueItem ->
                    ModerationQueueCard(
                        item = queueItem,
                        enabled = !uiState.isWorking,
                        onOpenReport = { onOpenReport(queueItem.reportId) },
                        onApprove = {
                            reason = ""
                            pendingAction = AdminAction.Review(queueItem.reportId, "APPROVE")
                        },
                        onReject = {
                            reason = ""
                            pendingAction = AdminAction.Review(queueItem.reportId, "REJECT")
                        },
                    )
                }
            }

            item {
                SectionHeading(
                    title = "Audit history",
                    subtitle = "Recent administrator and automated moderation actions.",
                )
            }
            if (dashboard.moderationHistory.isEmpty()) {
                item { Text("No moderation actions have been recorded.") }
            } else {
                items(
                    items = dashboard.moderationHistory,
                    key = { entry -> entry.id },
                ) { entry ->
                    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                entry.action.replace('_', ' '),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            entry.reportId?.let { Text("Report: $it") }
                            entry.targetUid?.let { Text("User: $it") }
                            Text(
                                "By ${entry.changedBy}" +
                                    (entry.outcome?.let { " · ${it.lowercase()}" } ?: ""),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (entry.reason.isNotBlank()) {
                                Text(entry.reason, style = MaterialTheme.typography.bodyMedium)
                            }
                            entry.createdAtMillis?.let { timestamp ->
                                Text(
                                    DateFormat.getDateTimeInstance()
                                        .format(Date(timestamp)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeading(
                    title = "User management",
                    subtitle = "Disable accounts that violate community rules. Administrator accounts are protected.",
                )
            }
            items(
                items = dashboard.users,
                key = { user -> user.uid },
            ) { user ->
                ManagedUserCard(
                    user = user,
                    enabled = !uiState.isWorking,
                    onChangeStatus = {
                        reason = ""
                        pendingAction = AdminAction.UserStatus(user, disabled = !user.disabled)
                    },
                )
            }
            if (dashboard.nextUserPageToken != null) {
                item {
                    OutlinedButton(
                        onClick = viewModel::loadMoreUsers,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uiState.isLoadingMoreUsers && !uiState.isWorking,
                    ) {
                        if (uiState.isLoadingMoreUsers) {
                            CircularProgressIndicator()
                        } else {
                            Text("Load more users")
                        }
                    }
                }
            }
        }
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = {
                pendingAction = null
                reason = ""
            },
            title = {
                Text(
                    when (action) {
                        is AdminAction.Review ->
                            if (action.decision == "APPROVE") "Approve report" else "Reject report"
                        is AdminAction.UserStatus ->
                            if (action.disabled) "Disable account" else "Enable account"
                    },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Add a reason to include in the audit history.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(500) },
                        label = { Text("Reason (required)") },
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            is AdminAction.Review ->
                                viewModel.reviewReport(action.reportId, action.decision, reason.trim())
                            is AdminAction.UserStatus ->
                                viewModel.setUserDisabled(
                                    action.user.uid,
                                    action.disabled,
                                    reason.trim(),
                                )
                        }
                        pendingAction = null
                        reason = ""
                    },
                    enabled = reason.trim().length >= 3 && !uiState.isWorking,
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingAction = null
                        reason = ""
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun StatisticCard(
    label: String,
    value: Long,
    modifier: Modifier = Modifier,
    isSpacer: Boolean = false,
) {
    TracecraftCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (!isSpacer) {
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ModerationQueueCard(
    item: ModerationQueueItem,
    enabled: Boolean,
    onOpenReport: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text("${item.category.replace('_', ' ')} · ${item.reportStatus.replace('_', ' ')}")
            Text(
                "${item.queueType.replace('_', ' ')} · ${item.priority} priority · " +
                    "${item.contentReportCount} content flag(s)",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            if (item.reasonCodes.isNotEmpty()) {
                Text(
                    "Flag reasons: ${item.reasonCodes.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            item.contentReports.filter { it.details.isNotBlank() }.forEach { flag ->
                Text(
                    "${flag.reasonCode}: ${flag.details}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenReport,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                ) {
                    Text("View")
                }
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                ) {
                    Text("Reject")
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                ) {
                    Text("Approve")
                }
            }
        }
    }
}

@Composable
private fun ManagedUserCard(
    user: ManagedUser,
    enabled: Boolean,
    onChangeStatus: () -> Unit,
) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                user.displayName.ifBlank { "Tracecraft member" },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(user.email, style = MaterialTheme.typography.bodyMedium)
            Text(
                when {
                    user.isAdmin -> "Administrator account"
                    user.disabled -> "Disabled"
                    else -> "Active"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            if (!user.isAdmin) {
                OutlinedButton(
                    onClick = onChangeStatus,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                ) {
                    Text(if (user.disabled) "Enable account" else "Disable account")
                }
            }
        }
    }
}

private sealed interface AdminAction {
    data class Review(val reportId: String, val decision: String) : AdminAction

    data class UserStatus(val user: ManagedUser, val disabled: Boolean) : AdminAction
}
