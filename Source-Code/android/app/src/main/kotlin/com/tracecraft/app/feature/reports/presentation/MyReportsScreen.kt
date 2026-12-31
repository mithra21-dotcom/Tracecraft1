package com.tracecraft.app.feature.reports.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.feature.reports.presentation.ReportCard

@Composable
fun MyReportsScreen(
    viewModel: MyReportsViewModel,
    onOpenReport: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeading(
                title = "My reports",
                subtitle = "Review and manage the reports you’ve submitted.",
            )
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MyReportsTab.entries.forEach { tab ->
                    FilterChip(
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        label = { Text(tab.label) },
                    )
                }
            }
        }

        when {
            uiState.isLoading -> item { CircularProgressIndicator() }
            uiState.error != null -> item {
                Text(
                    text = uiState.error ?: "Unable to load your reports.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            uiState.visibleReports.isEmpty() -> item {
                Text(
                    text = "No reports in this view yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> items(
                items = uiState.visibleReports,
                key = { report -> report.id },
            ) { report ->
                ReportCard(
                    report = report,
                    onOpenReport = { onOpenReport(report.id) },
                )
            }
        }
    }
}
