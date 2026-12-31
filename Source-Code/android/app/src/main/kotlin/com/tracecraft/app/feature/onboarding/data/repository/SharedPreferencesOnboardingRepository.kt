package com.tracecraft.app.feature.onboarding.data.repository

import android.content.Context
import androidx.core.content.edit
import com.tracecraft.app.feature.onboarding.domain.repository.OnboardingRepository

class SharedPreferencesOnboardingRepository(context: Context) : OnboardingRepository {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    override fun hasCompletedOnboarding(): Boolean =
        preferences.getBoolean(KEY_ONBOARDING_COMPLETE, false)

    override fun markOnboardingComplete() {
        preferences.edit {
            putBoolean(KEY_ONBOARDING_COMPLETE, true)
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "tracecraft_preferences"
        const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
    }
}
