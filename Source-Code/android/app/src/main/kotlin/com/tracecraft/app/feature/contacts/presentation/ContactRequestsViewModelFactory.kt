package com.tracecraft.app.feature.contacts.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.contacts.domain.repository.ContactRequestRepository

class ContactRequestsViewModelFactory(
    private val repository: ContactRequestRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(ContactRequestsViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return ContactRequestsViewModel(repository) as T
    }
}
