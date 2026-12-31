package com.tracecraft.app.feature.contacts.domain.repository

import com.tracecraft.app.feature.contacts.domain.model.ContactRequest
import com.tracecraft.app.feature.contacts.domain.model.ContactRequestStatus
import kotlinx.coroutines.flow.Flow

interface ContactRequestRepository {
    fun observeIncomingRequests(): Flow<List<ContactRequest>>

    suspend fun requestContact(reportId: String)

    suspend fun respondToRequest(requestId: String, status: ContactRequestStatus)
}
