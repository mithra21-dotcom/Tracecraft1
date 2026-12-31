package com.tracecraft.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.NavGraphBuilder
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import com.tracecraft.app.core.di.AppContainer
import com.tracecraft.app.feature.admin.presentation.AdminScreen
import com.tracecraft.app.feature.admin.presentation.AdminViewModel
import com.tracecraft.app.feature.dashboard.presentation.DashboardScreen
import com.tracecraft.app.feature.dashboard.presentation.DashboardViewModel
import com.tracecraft.app.feature.notifications.presentation.NotificationsScreen
import com.tracecraft.app.feature.notifications.presentation.NotificationsViewModel
import com.tracecraft.app.feature.profile.presentation.ProfileScreen
import com.tracecraft.app.feature.profile.presentation.ProfileViewModel
import com.tracecraft.app.feature.contacts.presentation.ContactRequestsScreen
import com.tracecraft.app.feature.contacts.presentation.ContactRequestsViewModel
import com.tracecraft.app.feature.messaging.presentation.ConversationsScreen
import com.tracecraft.app.feature.messaging.presentation.ConversationsViewModel
import com.tracecraft.app.feature.messaging.presentation.MessageThreadScreen
import com.tracecraft.app.feature.messaging.presentation.MessageThreadViewModel
import com.tracecraft.app.feature.reports.presentation.MyReportsScreen
import com.tracecraft.app.feature.reports.presentation.MyReportsViewModel
import com.tracecraft.app.feature.reports.presentation.ReportDetailsScreen
import com.tracecraft.app.feature.reports.presentation.ReportDetailsViewModel
import com.tracecraft.app.feature.reports.presentation.ReportsScreen
import com.tracecraft.app.feature.reports.presentation.ReportsViewModel
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.search.presentation.SearchScreen
import com.tracecraft.app.feature.search.presentation.SearchViewModel

fun NavGraphBuilder.tracecraftNavigation(
    appContainer: AppContainer,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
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
                onOpenReport = { reportId ->
                    onNavigate(AppDestination.reportDetails(reportId))
                },
            )
        }
    }
    composable(AppDestination.REPORTS) {
        val viewModel: ReportsViewModel =
            viewModel(factory = appContainer.reportsViewModelFactory)
        ReportsScreen(
            viewModel = viewModel,
            onOpenReport = { reportId ->
                onNavigate(AppDestination.reportDetails(reportId))
            },
        )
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
            onOpenReport = { reportId ->
                onNavigate(AppDestination.reportDetails(reportId))
            },
        )
    }
    composable(AppDestination.MY_REPORTS) {
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val viewModel: MyReportsViewModel =
                viewModel(factory = appContainer.myReportsViewModelFactory)
            MyReportsScreen(
                viewModel = viewModel,
                onOpenReport = { reportId ->
                    onNavigate(AppDestination.reportDetails(reportId))
                },
            )
        }
    }
    composable(
        route = AppDestination.REPORT_DETAILS,
        arguments = listOf(
            navArgument(AppDestination.REPORT_ID_ARGUMENT) {
                type = NavType.StringType
            },
        ),
    ) { backStackEntry ->
        val reportId = backStackEntry.arguments
            ?.getString(AppDestination.REPORT_ID_ARGUMENT)
            .orEmpty()
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val viewModel: ReportDetailsViewModel =
                viewModel(factory = appContainer.reportDetailsViewModelFactory)
            ReportDetailsScreen(
                reportId = reportId,
                currentUserId = user.id,
                viewModel = viewModel,
                onMessageOwner = { id ->
                    onNavigate(AppDestination.messagesForReport(id))
                },
                onRequestContact = { id ->
                    onNavigate(AppDestination.contactRequestsForReport(id))
                },
                onBack = onBack,
            )
        }
    }
    composable(
        route = AppDestination.CONTACT_REQUESTS_WITH_REPORT,
        arguments = listOf(
            navArgument("reportId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) { backStackEntry ->
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val viewModel: ContactRequestsViewModel =
                viewModel(factory = appContainer.contactRequestsViewModelFactory)
            ContactRequestsScreen(
                viewModel = viewModel,
                initialReportId = backStackEntry.arguments?.getString("reportId"),
            )
        }
    }
    composable(
        route = AppDestination.MESSAGES_WITH_REPORT,
        arguments = listOf(
            navArgument("reportId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) { backStackEntry ->
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val viewModel: ConversationsViewModel =
                viewModel(factory = appContainer.conversationsViewModelFactory)
            ConversationsScreen(
                viewModel = viewModel,
                initialReportId = backStackEntry.arguments?.getString("reportId"),
                onOpenConversation = { conversationId ->
                    onNavigate(AppDestination.messageThread(conversationId))
                },
            )
        }
    }
    composable(
        route = AppDestination.MESSAGE_THREAD,
        arguments = listOf(
            navArgument(AppDestination.CONVERSATION_ID_ARGUMENT) {
                type = NavType.StringType
            },
        ),
    ) { backStackEntry ->
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val conversationId = backStackEntry.arguments
                ?.getString(AppDestination.CONVERSATION_ID_ARGUMENT)
                .orEmpty()
            val viewModel: MessageThreadViewModel = viewModel(
                key = "message-thread-$conversationId",
                factory = appContainer.messageThreadViewModelFactory(conversationId),
            )
            MessageThreadScreen(viewModel = viewModel, currentUserId = user.id)
        }
    }
    composable(AppDestination.NOTIFICATIONS) {
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val viewModel: NotificationsViewModel =
                viewModel(factory = appContainer.notificationsViewModelFactory)
            NotificationsScreen(viewModel = viewModel)
        }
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
                onOpenMyReports = { onNavigate(AppDestination.MY_REPORTS) },
                onOpenMessages = { onNavigate(AppDestination.MESSAGES) },
                onOpenContactRequests = { onNavigate(AppDestination.CONTACT_REQUESTS) },
                onOpenAdminDashboard = { onNavigate(AppDestination.ADMIN_DASHBOARD) },
            )
        }
    }
    composable(AppDestination.ADMIN_DASHBOARD) {
        val user = appContainer.authRepository.currentUser
        if (user == null) {
            RedirectToLogin(onSignOut)
        } else {
            val viewModel: AdminViewModel =
                viewModel(factory = appContainer.adminViewModelFactory)
            AdminScreen(
                viewModel = viewModel,
                onBack = onBack,
                onOpenReport = { reportId ->
                    onNavigate(AppDestination.reportDetails(reportId))
                },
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
