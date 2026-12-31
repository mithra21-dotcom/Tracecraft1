package com.tracecraft.app.feature.reports.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.feature.reports.domain.model.TraceReport

@Composable
fun ReportCard(
    report: TraceReport,
    onOpenReport: (() -> Unit)? = null,
) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            report.imageUrl?.let { imageUrl ->
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Report photograph",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentScale = ContentScale.Crop,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = report.category.label,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = report.status.label,
                    color = if (report.status == com.tracecraft.app.feature.reports.domain.model.ReportStatus.RESOLVED) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
                if (report.imageUrl != null) {
                    Text(
                        text = "Photo",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Text(
                text = report.title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = report.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            report.itemCategory?.let { value ->
                ReportDetail(label = "Item category", value = value)
            }
            report.animalType?.let { value -> ReportDetail(label = "Animal", value = value) }
            report.breed?.let { value -> ReportDetail(label = "Breed", value = value) }
            report.color?.let { value -> ReportDetail(label = "Colour", value = value) }
            report.reportDateMillis?.let { date ->
                ReportDetail(label = "Date", value = formatReportDate(date))
            }
            report.locality?.let { value ->
                ReportDetail(label = "Approximate locality", value = value)
            }
            report.location?.let { value ->
                ReportDetail(label = "Nearby landmark", value = value)
            }
            report.additionalInformation?.let { value ->
                ReportDetail(label = "Additional information", value = value)
            }
            report.contactPreference?.let { preference ->
                ReportDetail(label = "Preferred contact", value = preference.label)
            }
            onOpenReport?.let { openReport ->
                OutlinedButton(
                    onClick = openReport,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("View report details")
                }
            }
        }
    }
}

@Composable
private fun ReportDetail(label: String, value: String) {
    Text(
        text = "$label: $value",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
