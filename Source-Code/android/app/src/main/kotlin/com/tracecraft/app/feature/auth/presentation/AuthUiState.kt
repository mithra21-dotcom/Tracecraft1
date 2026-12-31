package com.tracecraft.app.feature.auth.presentation

import com.tracecraft.app.feature.auth.domain.model.SignedInUser

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data class Authenticated(val user: SignedInUser) : AuthUiState
    data class Error(val message: String) : AuthUiState
}
