package com.tracecraft.app.core.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.admin.data.repository.FirebaseAdminRepository
import com.tracecraft.app.feature.admin.domain.repository.AdminRepository
import com.tracecraft.app.feature.admin.presentation.AdminViewModelFactory
import com.tracecraft.app.feature.auth.data.repository.FirebaseAuthRepository
import com.tracecraft.app.feature.auth.domain.repository.AuthRepository
import com.tracecraft.app.feature.auth.presentation.AuthViewModelFactory
import com.tracecraft.app.feature.dashboard.presentation.DashboardViewModelFactory
import com.tracecraft.app.feature.onboarding.data.repository.SharedPreferencesOnboardingRepository
import com.tracecraft.app.feature.onboarding.domain.repository.OnboardingRepository
import com.tracecraft.app.feature.notifications.data.repository.FirebaseNotificationRepository
import com.tracecraft.app.feature.notifications.domain.repository.NotificationRepository
import com.tracecraft.app.feature.notifications.presentation.NotificationsViewModelFactory
import com.tracecraft.app.feature.profile.data.repository.FirebaseProfileRepository
import com.tracecraft.app.feature.profile.domain.repository.ProfileRepository
import com.tracecraft.app.feature.profile.presentation.ProfileViewModelFactory
import com.tracecraft.app.feature.contacts.data.repository.FirebaseContactRequestRepository
import com.tracecraft.app.feature.contacts.domain.repository.ContactRequestRepository
import com.tracecraft.app.feature.contacts.presentation.ContactRequestsViewModelFactory
import com.tracecraft.app.feature.messaging.data.repository.FirebaseMessagingRepository
import com.tracecraft.app.feature.messaging.domain.repository.MessagingRepository
import com.tracecraft.app.feature.messaging.presentation.ConversationsViewModelFactory
import com.tracecraft.app.feature.messaging.presentation.MessageThreadViewModelFactory
import com.tracecraft.app.feature.reports.data.repository.FirebaseReportRepository
import com.tracecraft.app.feature.reports.data.repository.FusedApproximateLocationRepository
import com.tracecraft.app.feature.reports.domain.repository.ApproximateLocationRepository
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import com.tracecraft.app.feature.reports.presentation.ReportsViewModelFactory
import com.tracecraft.app.feature.reports.presentation.MyReportsViewModelFactory
import com.tracecraft.app.feature.reports.presentation.ReportDetailsViewModelFactory
import com.tracecraft.app.feature.search.presentation.SearchViewModelFactory

class AppContainer(context: Context) {
    val firebaseServices = FirebaseServices(context)
    val authRepository: AuthRepository = FirebaseAuthRepository(firebaseServices)
    val reportRepository: ReportRepository =
        FirebaseReportRepository(firebaseServices, context.applicationContext)
    val approximateLocationRepository: ApproximateLocationRepository =
        FusedApproximateLocationRepository(context.applicationContext)
    val notificationRepository: NotificationRepository =
        FirebaseNotificationRepository(firebaseServices)
    val profileRepository: ProfileRepository = FirebaseProfileRepository(firebaseServices)
    val messagingRepository: MessagingRepository = FirebaseMessagingRepository(firebaseServices)
    val contactRequestRepository: ContactRequestRepository =
        FirebaseContactRequestRepository(firebaseServices)
    val adminRepository: AdminRepository = FirebaseAdminRepository(firebaseServices)

    val onboardingRepository: OnboardingRepository =
        SharedPreferencesOnboardingRepository(context)
    val dashboardViewModelFactory: ViewModelProvider.Factory =
        DashboardViewModelFactory(reportRepository)
    val authViewModelFactory: ViewModelProvider.Factory =
        AuthViewModelFactory(authRepository)
    val profileViewModelFactory: ViewModelProvider.Factory =
        ProfileViewModelFactory(profileRepository)
    val reportsViewModelFactory: ViewModelProvider.Factory =
        ReportsViewModelFactory(reportRepository, approximateLocationRepository)
    val myReportsViewModelFactory: ViewModelProvider.Factory =
        MyReportsViewModelFactory(reportRepository)
    val reportDetailsViewModelFactory: ViewModelProvider.Factory =
        ReportDetailsViewModelFactory(reportRepository)
    val searchViewModelFactory: ViewModelProvider.Factory =
        SearchViewModelFactory(reportRepository)
    val notificationsViewModelFactory: ViewModelProvider.Factory =
        NotificationsViewModelFactory(notificationRepository)
    val conversationsViewModelFactory: ViewModelProvider.Factory =
        ConversationsViewModelFactory(messagingRepository)
    val contactRequestsViewModelFactory: ViewModelProvider.Factory =
        ContactRequestsViewModelFactory(contactRequestRepository)
    val adminViewModelFactory: ViewModelProvider.Factory =
        AdminViewModelFactory(adminRepository)

    fun messageThreadViewModelFactory(conversationId: String): ViewModelProvider.Factory =
        MessageThreadViewModelFactory(messagingRepository, conversationId)
}
