package com.tracecraft.app.core.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.tracecraft.app.feature.onboarding.presentation.OnboardingScreen
import com.tracecraft.app.feature.splash.presentation.SplashRoute

fun NavGraphBuilder.onboardingNavigation(
    onSplashComplete: () -> Unit,
    onOnboardingComplete: () -> Unit,
) {
    composable(AppDestination.SPLASH) {
        SplashRoute(onComplete = onSplashComplete)
    }
    composable(AppDestination.ONBOARDING) {
        OnboardingScreen(
            onSkip = onOnboardingComplete,
            onGetStarted = onOnboardingComplete,
        )
    }
}
