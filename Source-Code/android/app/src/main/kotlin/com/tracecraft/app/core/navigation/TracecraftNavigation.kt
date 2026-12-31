package com.tracecraft.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.NavGraphBuilder
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import com.tracecraft.app.core.di.AppContainer
import com.tracecraft.app.feature.dashboard.presentation.DashboardScreen
import com.tracecraft.app.feature.dashboard.presentation.DashboardViewModel
import com.tracecraft.app.feature.notifications.presentation.NotificationsScreen
import com.tracecraft.app.feature.notifications.presentation.NotificationsViewModel
import com.tracecraft.app.feature.profile.presentation.ProfileScreen
import com.tracecraft.app.feature.profile.presentation.ProfileViewModel
import com.tracecraft.app.feature.reports.presentation.ReportsScreen
import com.tracecraft.app.feature.reports.presentation.ReportsViewModel
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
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
            val viewModel: DashboardViewModel =
                viewModel(factory = appContainer.dashboardViewModelFactory)
            DashboardScreen(
                user = user,
                viewModel = viewModel,
                onOpenReports = { onNavigate(AppDestination.REPORTS) },
                onOpenSearch = { category ->
                    onNavigate(
                        category?.let { AppDestination.searchByCategory(it.name) }
                            ?: AppDestination.SEARCH,
                    )
                },
                onOpenProfile = { onNavigate(AppDestination.PROFILE) },
            )
        }
    }
    composable(AppDestination.REPORTS) {
        val viewModel: ReportsViewModel =
            viewModel(factory = appContainer.reportsViewModelFactory)
        ReportsScreen(viewModel = viewModel)
    }
    composable(
        route = AppDestination.SEARCH_WITH_CATEGORY,
        arguments = listOf(
            navArgument(AppDestination.SEARCH_CATEGORY_ARGUMENT) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) { backStackEntry ->
        val viewModel: SearchViewModel =
            viewModel(factory = appContainer.searchViewModelFactory)
        val initialCategory = backStackEntry.arguments
            ?.getString(AppDestination.SEARCH_CATEGORY_ARGUMENT)
            ?.let { requested -> ReportCategory.entries.firstOrNull { it.name == requested } }
        SearchScreen(
            viewModel = viewModel,
            initialCategory = initialCategory,
        )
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
            val viewModel: ProfileViewModel =
                viewModel(factory = appContainer.profileViewModelFactory)
            ProfileScreen(
                viewModel = viewModel,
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
