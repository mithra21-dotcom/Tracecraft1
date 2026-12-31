package com.tracecraft.app.feature.onboarding.domain.repository

interface OnboardingRepository {
    fun hasCompletedOnboarding(): Boolean

    fun markOnboardingComplete()
}
