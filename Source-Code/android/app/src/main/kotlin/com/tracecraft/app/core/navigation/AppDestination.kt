package com.tracecraft.app.core.navigation

object AppDestination {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val DASHBOARD = "dashboard"
    const val REPORTS = "reports"
    const val MY_REPORTS = "my-reports"
    const val REPORT_DETAILS = "report-details/{reportId}"
    const val REPORT_ID_ARGUMENT = "reportId"
    const val SEARCH = "search"
    const val SEARCH_WITH_CATEGORY = "search?category={category}"
    const val SEARCH_CATEGORY_ARGUMENT = "category"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val MESSAGES = "messages"
    const val MESSAGES_WITH_REPORT = "messages?reportId={reportId}"
    const val MESSAGE_THREAD = "message-thread/{conversationId}"
    const val CONVERSATION_ID_ARGUMENT = "conversationId"
    const val CONTACT_REQUESTS = "contact-requests"
    const val CONTACT_REQUESTS_WITH_REPORT = "contact-requests?reportId={reportId}"
    const val ADMIN_DASHBOARD = "admin-dashboard"

    fun searchByCategory(category: String): String = "$SEARCH?category=$category"
    fun reportDetails(reportId: String): String = "report-details/$reportId"
    fun messagesForReport(reportId: String): String = "messages?reportId=$reportId"
    fun messageThread(conversationId: String): String = "message-thread/$conversationId"
    fun contactRequestsForReport(reportId: String): String =
        "contact-requests?reportId=$reportId"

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
