package com.tracecraft.app.core.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.tracecraft.app.core.di.AppContainer

@Composable
fun TracecraftApp(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination?.route
    val showBottomBar = AppDestination.isMainDestination(currentDestination)

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showBottomBar) {
                TracecraftBottomBar(
                    currentDestination = currentDestination,
                    onNavigate = { destination ->
                        navController.navigate(destination) {
                            popUpTo(AppDestination.DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.SPLASH,
            modifier = Modifier.padding(contentPadding),
            enterTransition = {
                fadeIn(tween(420)) + slideInHorizontally(
                    initialOffsetX = { it / 14 },
                    animationSpec = tween(420),
                )
            },
            exitTransition = {
                fadeOut(tween(280)) + slideOutHorizontally(
                    targetOffsetX = { -it / 18 },
                    animationSpec = tween(280),
                )
            },
        ) {
            onboardingNavigation(
                onSplashComplete = {
                    val destination = when {
                        !appContainer.onboardingRepository.hasCompletedOnboarding() ->
                            AppDestination.ONBOARDING
                        appContainer.authRepository.currentUser != null ->
                            AppDestination.DASHBOARD
                        else -> AppDestination.LOGIN
                    }
                    navController.navigate(destination) {
                        popUpTo(AppDestination.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOnboardingComplete = {
                    appContainer.onboardingRepository.markOnboardingComplete()
                    navController.navigate(AppDestination.LOGIN) {
                        popUpTo(AppDestination.ONBOARDING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
            authNavigation(
                appContainer = appContainer,
                onOpenRegister = { navController.navigate(AppDestination.REGISTER) },
                onOpenLogin = { navController.popBackStack(AppDestination.LOGIN, false) },
                onAuthenticated = {
                    navController.navigate(AppDestination.DASHBOARD) {
                        popUpTo(AppDestination.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
            tracecraftNavigation(
                appContainer = appContainer,
                onNavigate = { destination -> navController.navigate(destination) },
                onBack = { navController.popBackStack() },
                onSignOut = {
                    appContainer.authRepository.signOut()
                    navController.navigate(AppDestination.LOGIN) {
                        popUpTo(AppDestination.DASHBOARD) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
