package com.tracecraft.app.feature.home.domain.repository

import com.tracecraft.app.feature.home.domain.model.WelcomeContent
import kotlinx.coroutines.flow.Flow

interface WelcomeRepository {
    fun observeWelcomeContent(): Flow<WelcomeContent>
}
