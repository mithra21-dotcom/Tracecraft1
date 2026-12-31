package com.tracecraft.app.core.di

import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.home.data.repository.DefaultWelcomeRepository
import com.tracecraft.app.feature.home.domain.usecase.ObserveWelcomeContent
import com.tracecraft.app.feature.home.presentation.HomeViewModelFactory

class AppContainer {
    private val welcomeRepository = DefaultWelcomeRepository()
    private val observeWelcomeContent = ObserveWelcomeContent(welcomeRepository)

    val homeViewModelFactory: ViewModelProvider.Factory =
        HomeViewModelFactory(observeWelcomeContent)
}
