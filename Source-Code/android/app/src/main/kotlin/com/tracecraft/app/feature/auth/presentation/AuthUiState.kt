package com.tracecraft.app.feature.auth.presentation

import com.tracecraft.app.feature.auth.domain.model.SignedInUser

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data class Authenticated(val user: SignedInUser) : AuthUiState
    data class VerificationEmailSent(val email: String) : AuthUiState
    data class VerificationRequired(val email: String) : AuthUiState
    data class PasswordResetSent(val email: String) : AuthUiState
    data class Error(val message: String) : AuthUiState
}
