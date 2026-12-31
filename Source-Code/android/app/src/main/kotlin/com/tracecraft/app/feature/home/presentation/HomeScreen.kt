package com.tracecraft.app.feature.home.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tracecraft.app.core.ui.components.FoundationCard
import com.tracecraft.app.core.ui.components.SectionHeading
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.core.ui.components.TracecraftHeader
import com.tracecraft.app.core.ui.components.WelcomeCard

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenSettings: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints {
            val horizontalPadding = when {
                maxWidth >= 900.dp -> 40.dp
                maxWidth >= 600.dp -> 32.dp
                else -> 20.dp
            }
            val expanded = maxWidth >= 840.dp

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 1120.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPadding, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                TracecraftHeader(
                    subtitle = "Workspace overview",
                    actionLabel = "Settings",
                    onAction = onOpenSettings,
                )

                when (uiState) {
                    HomeUiState.Loading -> LoadingContent()
                    is HomeUiState.Content -> HomeContent(
                        message = uiState.message,
                        onOpenSettings = onOpenSettings,
                        expanded = expanded,
                    )
                    is HomeUiState.Error -> ErrorContent(uiState.message)
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    message: String,
    onOpenSettings: () -> Unit,
    expanded: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
        WelcomeCard(
            title = "Tracecraft",
            message = message,
            actionLabel = "View app settings",
            onAction = onOpenSettings,
        )

        SectionHeading(
            title = "Built for clarity",
            subtitle = "A solid foundation that stays easy to extend.",
        )

        if (expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FoundationCard(
                    index = "01",
                    title = "Modular",
                    description = "Feature layers keep presentation, domain, and data concerns separated.",
                    modifier = Modifier.weight(1f),
                )
                FoundationCard(
                    index = "02",
                    title = "Reactive",
                    description = "Lifecycle-aware state keeps the interface in sync with its ViewModel.",
                    modifier = Modifier.weight(1f),
                )
                FoundationCard(
                    index = "03",
                    title = "Connected",
                    description = "A clear navigation graph makes destinations easy to grow.",
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FoundationCard(
                    index = "01",
                    title = "Modular",
                    description = "Feature layers keep presentation, domain, and data concerns separated.",
                    modifier = Modifier.fillMaxWidth(),
                )
                FoundationCard(
                    index = "02",
                    title = "Reactive",
                    description = "Lifecycle-aware state keeps the interface in sync with its ViewModel.",
                    modifier = Modifier.fillMaxWidth(),
                )
                FoundationCard(
                    index = "03",
                    title = "Connected",
                    description = "A clear navigation graph makes destinations easy to grow.",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 96.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorContent(message: String) {
    TracecraftCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            modifier = Modifier.padding(24.dp),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
