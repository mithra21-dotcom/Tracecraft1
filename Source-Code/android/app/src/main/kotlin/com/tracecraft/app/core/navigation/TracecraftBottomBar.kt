package com.tracecraft.app.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

private data class NavigationItem(
    val destination: String,
    val label: String,
    val icon: ImageVector,
)

private val navigationItems = listOf(
    NavigationItem(AppDestination.DASHBOARD, "Home", Icons.Filled.Home),
    NavigationItem(AppDestination.REPORTS, "Reports", Icons.AutoMirrored.Filled.List),
    NavigationItem(AppDestination.SEARCH, "Search", Icons.Filled.Search),
    NavigationItem(AppDestination.NOTIFICATIONS, "Alerts", Icons.Filled.Notifications),
    NavigationItem(AppDestination.PROFILE, "Profile", Icons.Filled.Person),
)

@Composable
fun TracecraftBottomBar(
    currentDestination: String?,
    onNavigate: (String) -> Unit,
) {
    NavigationBar {
        navigationItems.forEach { item ->
            NavigationBarItem(
                selected = currentDestination == item.destination ||
                    (item.destination == AppDestination.SEARCH &&
                        currentDestination?.startsWith("${AppDestination.SEARCH}?") == true),
                onClick = { onNavigate(item.destination) },
                icon = { androidx.compose.material3.Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
            )
        }
    }
}
