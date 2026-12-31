package com.tracecraft.app.core.navigation

object AppDestination {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val DASHBOARD = "dashboard"
    const val REPORTS = "reports"
    const val SEARCH = "search"
    const val SEARCH_WITH_CATEGORY = "search?category={category}"
    const val SEARCH_CATEGORY_ARGUMENT = "category"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"

    fun searchByCategory(category: String): String = "$SEARCH?category=$category"

    val mainDestinations = setOf(
        DASHBOARD,
        REPORTS,
        SEARCH,
        NOTIFICATIONS,
        PROFILE,
    )

    fun isMainDestination(route: String?): Boolean =
        route in mainDestinations || route?.startsWith("$SEARCH?") == true
}
