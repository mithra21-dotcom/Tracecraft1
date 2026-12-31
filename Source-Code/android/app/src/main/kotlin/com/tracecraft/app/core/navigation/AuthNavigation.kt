package com.tracecraft.app.core.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.tracecraft.app.core.di.AppContainer
import com.tracecraft.app.feature.auth.presentation.AuthMode
import com.tracecraft.app.feature.auth.presentation.AuthScreen
import com.tracecraft.app.feature.auth.presentation.AuthViewModel

fun NavGraphBuilder.authNavigation(
    appContainer: AppContainer,
    onOpenRegister: () -> Unit,
    onOpenLogin: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    composable(AppDestination.LOGIN) {
        AuthDestination(
            appContainer = appContainer,
            mode = AuthMode.LOGIN,
            onSwitchMode = onOpenRegister,
            onAuthenticated = onAuthenticated,
        )
    }
    composable(AppDestination.REGISTER) {
        AuthDestination(
            appContainer = appContainer,
            mode = AuthMode.REGISTER,
            onSwitchMode = onOpenLogin,
            onAuthenticated = onAuthenticated,
        )
    }
}

@Composable
private fun AuthDestination(
    appContainer: AppContainer,
    mode: AuthMode,
    onSwitchMode: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    val viewModel: AuthViewModel = viewModel(factory = appContainer.authViewModelFactory)
    AuthScreen(
        mode = mode,
        viewModel = viewModel,
        firebaseConfigured = appContainer.firebaseServices.isConfigured,
        onSwitchMode = onSwitchMode,
        onAuthenticated = onAuthenticated,
    )
}
