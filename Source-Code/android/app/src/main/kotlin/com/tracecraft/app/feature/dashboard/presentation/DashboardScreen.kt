package com.tracecraft.app.feature.dashboard.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.core.ui.components.TracecraftHeader
import com.tracecraft.app.core.ui.components.WelcomeCard
import com.tracecraft.app.feature.auth.domain.model.SignedInUser
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.presentation.ReportCard

@Composable
fun DashboardScreen(
    user: SignedInUser,
    viewModel: DashboardViewModel,
    onOpenReports: () -> Unit,
    onOpenSearch: (ReportCategory?) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenReport: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        TracecraftHeader(
            subtitle = "Community dashboard",
            actionLabel = "Profile",
            onAction = onOpenProfile,
        )
        SectionHeading(
            title = "Welcome, ${user.displayName.ifBlank { user.email }}",
            subtitle = "Together, we can reconnect people with what matters.",
        )
        DashboardSearch(onOpenSearch = { onOpenSearch(null) })
        SectionHeading(
            title = "Browse reports",
            subtitle = "Choose a report type to explore.",
        )
        val categories = ReportCategory.entries
        categories.chunked(2).forEach { rowCategories ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowCategories.forEach { category ->
                    CategoryCard(
                        category = category,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSearch(category) },
                    )
                }
                if (rowCategories.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        WelcomeCard(
            title = "Tracecraft",
            message = "Have an update to share? Create a report to help your community.",
            actionLabel = "Create a report",
            onAction = onOpenReports,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionHeading(
                    title = "Recent reports",
                    subtitle = "The latest updates from your community.",
                )
            }
            TextButton(onClick = onOpenReports) {
                Text("View all")
            }
        }
        when {
            uiState.isLoading -> CircularProgressIndicator()
            uiState.error != null -> Text(
                text = uiState.error ?: "Recent reports are unavailable.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            uiState.recentReports.isEmpty() -> Text(
                text = "No reports yet. Share the first update with your community.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            else -> uiState.recentReports.forEach { report ->
                ReportCard(
                    report = report,
                    onOpenReport = { onOpenReport(report.id) },
                )
            }
        }
    }
}

@Composable
private fun DashboardSearch(onOpenSearch: () -> Unit) {
    TracecraftCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSearch),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Search lost items, found items, and pets",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun CategoryCard(
    category: ReportCategory,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TracecraftCard(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = when (category) {
                    ReportCategory.LOST_ITEM -> "Look for a missing belonging"
                    ReportCategory.FOUND_ITEM -> "Help return an item"
                    ReportCategory.MISSING_PET -> "Help find a missing pet"
                    ReportCategory.FOUND_PET -> "Help a found pet get home"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
