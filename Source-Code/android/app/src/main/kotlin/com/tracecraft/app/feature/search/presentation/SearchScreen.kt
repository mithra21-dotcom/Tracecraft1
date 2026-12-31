package com.tracecraft.app.feature.search.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.ReportSortOrder
import com.tracecraft.app.feature.reports.presentation.ReportCard

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    initialCategory: ReportCategory?,
    onOpenReport: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialCategory) {
        viewModel.onReportTypeChanged(initialCategory)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeading(
            title = "Advanced report search",
            subtitle = "Filter by report type, item category, locality, and date.",
        )
        OutlinedTextField(
            value = uiState.filters.textQuery,
            onValueChange = viewModel::onTextQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search report names") },
            singleLine = true,
        )
        OutlinedTextField(
            value = uiState.filters.itemCategory,
            onValueChange = viewModel::onItemCategoryChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Item category (exact match)") },
            placeholder = { Text("For example, electronics or bag") },
            singleLine = true,
        )
        OutlinedTextField(
            value = uiState.filters.locality,
            onValueChange = viewModel::onLocalityChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Locality (exact match)") },
            placeholder = { Text("Enter the locality shown on the report") },
            singleLine = true,
        )
        Text(
            text = "Report type",
            style = MaterialTheme.typography.titleSmall,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = uiState.filters.reportType == null,
                onClick = { viewModel.onReportTypeChanged(null) },
                label = { Text("All types") },
            )
            ReportCategory.entries.forEach { category ->
                FilterChip(
                    selected = uiState.filters.reportType == category,
                    onClick = { viewModel.onReportTypeChanged(category) },
                    label = { Text(category.label) },
                )
            }
        }
        Text(
            text = "Sort by posted date",
            style = MaterialTheme.typography.titleSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportSortOrder.entries.forEach { sortOrder ->
                FilterChip(
                    selected = uiState.filters.sortOrder == sortOrder,
                    onClick = { viewModel.onSortOrderChanged(sortOrder) },
                    label = { Text(sortOrder.label) },
                )
            }
        }
        TextButton(
            onClick = viewModel::clearFilters,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Clear filters")
        }

        when {
            uiState.isLoading -> CircularProgressIndicator()
            uiState.error != null -> Text(
                text = uiState.error ?: "Search is unavailable.",
                color = MaterialTheme.colorScheme.error,
            )
            uiState.reports.isEmpty() && !uiState.hasMore -> Text(
                text = "No reports match these filters.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            uiState.reports.isEmpty() && uiState.hasMore -> Text(
                text = "No matches on this page. Load more to continue searching.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        uiState.reports.forEach { report ->
            ReportCard(
                report = report,
                onOpenReport = { onOpenReport(report.id) },
            )
        }

        if (uiState.hasMore) {
            Button(
                onClick = viewModel::loadNextPage,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoadingMore && !uiState.isLoading,
            ) {
                if (uiState.isLoadingMore) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(vertical = 2.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Load more reports")
                }
            }
        }
    }
}
