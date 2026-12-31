package com.tracecraft.app.core.navigation

object AppDestination {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val DASHBOARD = "dashboard"
    const val REPORTS = "reports"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"

    val mainDestinations = setOf(
        DASHBOARD,
        REPORTS,
        SEARCH,
        NOTIFICATIONS,
        PROFILE,
    )
}
