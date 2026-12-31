package com.tracecraft.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.tracecraft.app.core.di.AppContainer
import com.tracecraft.app.feature.home.presentation.HomeRoute
import com.tracecraft.app.feature.home.presentation.HomeViewModel
import com.tracecraft.app.feature.settings.presentation.SettingsScreen

fun NavGraphBuilder.tracecraftNavigation(
    appContainer: AppContainer,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    composable(AppDestination.HOME) {
        HomeDestination(
            appContainer = appContainer,
            onOpenSettings = onOpenSettings,
        )
    }
    composable(AppDestination.SETTINGS) {
        SettingsScreen(onBack = onBack)
    }
}

@Composable
private fun HomeDestination(
    appContainer: AppContainer,
    onOpenSettings: () -> Unit,
) {
    val viewModel: HomeViewModel = viewModel(factory = appContainer.homeViewModelFactory)

    HomeRoute(
        viewModel = viewModel,
        onOpenSettings = onOpenSettings,
    )
}
