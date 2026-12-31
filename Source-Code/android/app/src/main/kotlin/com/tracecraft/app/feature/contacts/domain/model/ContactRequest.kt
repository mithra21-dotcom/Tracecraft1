package com.tracecraft.app.feature.contacts.domain.model

enum class ContactRequestStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
}

data class ContactRequest(
    val id: String,
    val reportId: String,
    val reportTitle: String,
    val senderId: String,
    val recipientId: String,
    val status: ContactRequestStatus,
    val createdAtMillis: Long?,
)
