package com.tracecraft.app.feature.home.data.repository

import com.tracecraft.app.feature.home.domain.model.WelcomeContent
import com.tracecraft.app.feature.home.domain.repository.WelcomeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class DefaultWelcomeRepository : WelcomeRepository {
    override fun observeWelcomeContent(): Flow<WelcomeContent> = flowOf(
        WelcomeContent(
            title = "Tracecraft",
            message = "Your workspace is ready. This is the starting point for the app.",
        ),
    )
}
