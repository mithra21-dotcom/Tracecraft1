package com.tracecraft.app.feature.contacts.presentation

import com.tracecraft.app.feature.contacts.domain.model.ContactRequest

data class ContactRequestsUiState(
    val requests: List<ContactRequest> = emptyList(),
    val isLoading: Boolean = true,
    val isCreating: Boolean = false,
    val workingRequestId: String? = null,
    val message: String? = null,
    val error: String? = null,
)
