package com.tracecraft.app.feature.admin.data.repository

import com.google.firebase.functions.FirebaseFunctions
import com.tracecraft.app.core.firebase.FirebaseServices
import com.tracecraft.app.feature.admin.domain.model.AdminDashboardData
import com.tracecraft.app.feature.admin.domain.model.ContentReportSummary
import com.tracecraft.app.feature.admin.domain.model.ModerationAuditEntry
import com.tracecraft.app.feature.admin.domain.model.ManagedUser
import com.tracecraft.app.feature.admin.domain.model.ModerationQueueItem
import com.tracecraft.app.feature.admin.domain.repository.AdminRepository
import kotlinx.coroutines.tasks.await

class FirebaseAdminRepository(
    private val firebaseServices: FirebaseServices,
) : AdminRepository {
    override suspend fun loadDashboard(userPageToken: String?): AdminDashboardData {
        val payload = userPageToken?.let { mapOf("userPageToken" to it) } ?: emptyMap()
        val data = call(GET_ADMIN_DASHBOARD_FUNCTION, payload).asMap()
        val statistics = data["statistics"].asMap().mapNotNull { (key, value) ->
            val name = key as? String ?: return@mapNotNull null
            val count = (value as? Number)?.toLong() ?: return@mapNotNull null
            name to count
        }.toMap()
        val queue = data["moderationQueue"].asList().mapNotNull { value ->
            val item = value.asMap()
            val reportId = item["reportId"] as? String ?: return@mapNotNull null
            ModerationQueueItem(
                reportId = reportId,
                title = item["title"] as? String ?: "Untitled report",
                category = item["category"] as? String ?: "UNKNOWN",
                reportStatus = item["reportStatus"] as? String ?: "UNDER_REVIEW",
                queueType = item["queueType"] as? String ?: "SUBMISSION",
                priority = item["priority"] as? String ?: "NORMAL",
                contentReportCount = (item["contentReportCount"] as? Number)?.toLong() ?: 0L,
                reasonCodes = item["reasonCodes"].asList().mapNotNull { it as? String },
                contentReports = item["contentReports"].asList().mapNotNull { flag ->
                    val contentReport = flag.asMap()
                    val reasonCode = contentReport["reasonCode"] as? String
                        ?: return@mapNotNull null
                    ContentReportSummary(
                        reasonCode = reasonCode,
                        details = contentReport["details"] as? String ?: "",
                    )
                },
            )
        }
        val users = data["users"].asList().mapNotNull { value ->
            val item = value.asMap()
            val uid = item["uid"] as? String ?: return@mapNotNull null
            ManagedUser(
                uid = uid,
                email = item["email"] as? String ?: "",
                displayName = item["displayName"] as? String ?: "",
                disabled = item["disabled"] as? Boolean ?: false,
                isAdmin = item["isAdmin"] as? Boolean ?: false,
            )
        }
        val moderationHistory = data["moderationHistory"].asList().mapNotNull { value ->
            val item = value.asMap()
            val id = item["id"] as? String ?: return@mapNotNull null
            ModerationAuditEntry(
                id = id,
                action = item["action"] as? String ?: "MODERATION_ACTION",
                reportId = item["reportId"] as? String,
                targetUid = item["targetUid"] as? String,
                changedBy = item["changedBy"] as? String ?: "SYSTEM",
                reason = item["reason"] as? String ?: "",
                outcome = item["outcome"] as? String,
                createdAtMillis = (item["createdAtMillis"] as? Number)?.toLong(),
            )
        }
        return AdminDashboardData(
            statistics = statistics,
            moderationQueue = queue,
            moderationHistory = moderationHistory,
            users = users,
            nextUserPageToken = data["nextUserPageToken"] as? String,
        )
    }

    override suspend fun reviewReport(reportId: String, decision: String, reason: String) {
        call(
            REVIEW_REPORT_FUNCTION,
            mapOf(
                "reportId" to reportId,
                "decision" to decision,
                "reason" to reason.trim(),
            ),
        )
    }

    override suspend fun setUserDisabled(uid: String, disabled: Boolean, reason: String) {
        call(
            SET_USER_ACCOUNT_STATUS_FUNCTION,
            mapOf(
                "uid" to uid,
                "disabled" to disabled,
                "reason" to reason.trim(),
            ),
        )
    }

    private suspend fun call(
        functionName: String,
        payload: Map<String, Any>,
    ): Any? = firebaseServices.requireFunctions()
        .getHttpsCallable(functionName)
        .call(payload)
        .await()
        .data

    private fun Any?.asMap(): Map<*, *> = this as? Map<*, *> ?: emptyMap<String, Any>()

    private fun Any?.asList(): List<*> = this as? List<*> ?: emptyList<Any>()

    private companion object {
        const val GET_ADMIN_DASHBOARD_FUNCTION = "getAdminDashboard"
        const val REVIEW_REPORT_FUNCTION = "reviewReport"
        const val SET_USER_ACCOUNT_STATUS_FUNCTION = "setUserAccountStatus"
    }
}
