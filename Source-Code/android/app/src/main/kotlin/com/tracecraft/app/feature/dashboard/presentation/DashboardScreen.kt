package com.tracecraft.app.feature.dashboard.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftHeader
import com.tracecraft.app.core.ui.components.WelcomeCard
import com.tracecraft.app.feature.auth.domain.model.SignedInUser

@Composable
fun DashboardScreen(
    user: SignedInUser,
    onOpenReports: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        TracecraftHeader(
            subtitle = "Community dashboard",
            actionLabel = "Profile",
            onAction = onOpenProfile,
        )
        WelcomeCard(
            title = "Tracecraft",
            message = "Together, we can reconnect people with the things and pets they love.",
            actionLabel = "Create a report",
            onAction = onOpenReports,
        )
        SectionHeading(
            title = "Welcome, ${user.displayName.ifBlank { user.email }}",
            subtitle = "How would you like to help today?",
        )
        Text(
            text = "Browse community reports to look for an item or pet, or share a report to help someone nearby.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(
            onClick = onOpenSearch,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Search community reports")
        }
    }
}
