package com.tracecraft.app.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.home.domain.usecase.ObserveWelcomeContent

class HomeViewModelFactory(
    private val observeWelcomeContent: ObserveWelcomeContent,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
        }

        @Suppress("UNCHECKED_CAST")
        return HomeViewModel(observeWelcomeContent) as T
    }
}
