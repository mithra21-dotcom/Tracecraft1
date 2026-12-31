package com.tracecraft.app.core.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.home.data.repository.DefaultWelcomeRepository
import com.tracecraft.app.feature.home.domain.usecase.ObserveWelcomeContent
import com.tracecraft.app.feature.home.presentation.HomeViewModelFactory
import com.tracecraft.app.feature.onboarding.data.repository.SharedPreferencesOnboardingRepository
import com.tracecraft.app.feature.onboarding.domain.repository.OnboardingRepository

class AppContainer(context: Context) {
    private val welcomeRepository = DefaultWelcomeRepository()
    private val observeWelcomeContent = ObserveWelcomeContent(welcomeRepository)

    val onboardingRepository: OnboardingRepository =
        SharedPreferencesOnboardingRepository(context)
    val homeViewModelFactory: ViewModelProvider.Factory =
        HomeViewModelFactory(observeWelcomeContent)
}
