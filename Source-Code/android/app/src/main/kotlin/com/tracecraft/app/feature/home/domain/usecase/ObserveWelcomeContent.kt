package com.tracecraft.app.feature.home.domain.usecase

import com.tracecraft.app.feature.home.domain.model.WelcomeContent
import com.tracecraft.app.feature.home.domain.repository.WelcomeRepository
import kotlinx.coroutines.flow.Flow

class ObserveWelcomeContent(
    private val repository: WelcomeRepository,
) {
    operator fun invoke(): Flow<WelcomeContent> = repository.observeWelcomeContent()
}
