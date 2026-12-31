package com.tracecraft.app.core.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.auth.data.repository.FirebaseAuthRepository
import com.tracecraft.app.feature.auth.domain.repository.AuthRepository
import com.tracecraft.app.feature.auth.presentation.AuthViewModelFactory
import com.tracecraft.app.feature.onboarding.data.repository.SharedPreferencesOnboardingRepository
import com.tracecraft.app.feature.onboarding.domain.repository.OnboardingRepository
import com.tracecraft.app.feature.notifications.data.repository.FirebaseNotificationRepository
import com.tracecraft.app.feature.notifications.domain.repository.NotificationRepository
import com.tracecraft.app.feature.notifications.presentation.NotificationsViewModelFactory
import com.tracecraft.app.feature.reports.data.repository.FirebaseReportRepository
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import com.tracecraft.app.feature.reports.presentation.ReportsViewModelFactory
import com.tracecraft.app.feature.search.presentation.SearchViewModelFactory

class AppContainer(context: Context) {
    val firebaseServices = FirebaseServices(context)
    val authRepository: AuthRepository = FirebaseAuthRepository(firebaseServices)
    val reportRepository: ReportRepository = FirebaseReportRepository(firebaseServices)
    val notificationRepository: NotificationRepository =
        FirebaseNotificationRepository(firebaseServices)

    val onboardingRepository: OnboardingRepository =
        SharedPreferencesOnboardingRepository(context)
    val authViewModelFactory: ViewModelProvider.Factory =
        AuthViewModelFactory(authRepository)
    val reportsViewModelFactory: ViewModelProvider.Factory =
        ReportsViewModelFactory(reportRepository)
    val searchViewModelFactory: ViewModelProvider.Factory =
        SearchViewModelFactory(reportRepository)
    val notificationsViewModelFactory: ViewModelProvider.Factory =
        NotificationsViewModelFactory(notificationRepository)
}
