package com.tracecraft.app.feature.admin.domain.model

data class AdminDashboardData(
    val statistics: Map<String, Long>,
    val moderationQueue: List<ModerationQueueItem>,
    val moderationHistory: List<ModerationAuditEntry>,
    val users: List<ManagedUser>,
    val nextUserPageToken: String?,
)

data class ModerationAuditEntry(
    val id: String,
    val action: String,
    val reportId: String?,
    val targetUid: String?,
    val changedBy: String,
    val reason: String,
    val outcome: String?,
    val createdAtMillis: Long?,
)

data class ModerationQueueItem(
    val reportId: String,
    val title: String,
    val category: String,
    val reportStatus: String,
    val queueType: String,
    val priority: String,
    val contentReportCount: Long,
    val reasonCodes: List<String>,
    val contentReports: List<ContentReportSummary>,
)

data class ContentReportSummary(
    val reasonCode: String,
    val details: String,
)

data class ManagedUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val disabled: Boolean,
    val isAdmin: Boolean,
)
