package com.tracecraft.app.core.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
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
        startDestination = AppDestination.SPLASH,
        modifier = modifier,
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
                val destination = if (appContainer.onboardingRepository.hasCompletedOnboarding()) {
                    AppDestination.HOME
                } else {
                    AppDestination.ONBOARDING
                }
                navController.navigate(destination) {
                    popUpTo(AppDestination.SPLASH) { inclusive = true }
                    launchSingleTop = true
                }
            },
            onOnboardingComplete = {
                appContainer.onboardingRepository.markOnboardingComplete()
                navController.navigate(AppDestination.HOME) {
                    popUpTo(AppDestination.ONBOARDING) { inclusive = true }
                    launchSingleTop = true
                }
            },
        )
        tracecraftNavigation(
            appContainer = appContainer,
            onOpenSettings = { navController.navigate(AppDestination.SETTINGS) },
            onBack = { navController.popBackStack() },
        )
    }
}
