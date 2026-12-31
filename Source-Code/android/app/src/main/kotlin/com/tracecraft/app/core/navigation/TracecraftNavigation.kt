package com.tracecraft.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.tracecraft.app.core.di.AppContainer
import com.tracecraft.app.feature.auth.domain.model.SignedInUser
import com.tracecraft.app.feature.dashboard.presentation.DashboardScreen
import com.tracecraft.app.feature.notifications.presentation.NotificationsScreen
import com.tracecraft.app.feature.notifications.presentation.NotificationsViewModel
import com.tracecraft.app.feature.profile.presentation.ProfileScreen
import com.tracecraft.app.feature.reports.presentation.ReportsScreen
import com.tracecraft.app.feature.reports.presentation.ReportsViewModel
import com.tracecraft.app.feature.search.presentation.SearchScreen
import com.tracecraft.app.feature.search.presentation.SearchViewModel

fun NavGraphBuilder.tracecraftNavigation(
    appContainer: AppContainer,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    composable(AppDestination.DASHBOARD) {
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            DashboardScreen(
                user = user,
                onOpenReports = { onNavigate(AppDestination.REPORTS) },
                onOpenSearch = { onNavigate(AppDestination.SEARCH) },
                onOpenProfile = { onNavigate(AppDestination.PROFILE) },
            )
        }
    }
    composable(AppDestination.REPORTS) {
        val viewModel: ReportsViewModel =
            viewModel(factory = appContainer.reportsViewModelFactory)
        ReportsScreen(viewModel = viewModel)
    }
    composable(AppDestination.SEARCH) {
        val viewModel: SearchViewModel =
            viewModel(factory = appContainer.searchViewModelFactory)
        SearchScreen(viewModel = viewModel)
    }
    composable(AppDestination.NOTIFICATIONS) {
        val viewModel: NotificationsViewModel =
            viewModel(factory = appContainer.notificationsViewModelFactory)
        NotificationsScreen(viewModel = viewModel)
    }
    composable(AppDestination.PROFILE) {
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            ProfileScreen(
                user = user,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun RedirectToLogin(onSignOut: () -> Unit) {
    LaunchedEffect(Unit) {
        onSignOut()
    }
}
