package com.tracecraft.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.tracecraft.app.core.di.AppContainer

@Composable
fun TracecraftApp(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = AppDestination.HOME,
        modifier = modifier,
    ) {
        tracecraftNavigation(
            appContainer = appContainer,
            onOpenSettings = { navController.navigate(AppDestination.SETTINGS) },
            onBack = { navController.popBackStack() },
        )
    }
}
