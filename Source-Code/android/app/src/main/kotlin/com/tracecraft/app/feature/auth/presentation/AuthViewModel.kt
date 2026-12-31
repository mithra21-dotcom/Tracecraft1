package com.tracecraft.app.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.tracecraft.app.core.firebase.FirebaseConfigurationException
import com.tracecraft.app.feature.auth.domain.model.EmailVerificationRequiredException
import com.tracecraft.app.feature.auth.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState = _uiState.asStateFlow()

    fun signIn(email: String, password: String) {
        execute(email) { AuthUiState.Authenticated(authRepository.signIn(email, password)) }
    }

    fun register(displayName: String, email: String, password: String, phoneNumber: String?) {
        execute(email) {
            authRepository.register(displayName, email, password, phoneNumber)
            AuthUiState.VerificationEmailSent(email.trim())
        }
    }

    fun sendPasswordReset(email: String) {
        execute(email) {
            authRepository.sendPasswordReset(email)
            AuthUiState.PasswordResetSent(email.trim())
        }
    }

    fun resetState() {
        _uiState.value = AuthUiState.Idle
    }

    private fun execute(
        email: String,
        action: suspend () -> AuthUiState,
    ) {
        if (_uiState.value == AuthUiState.Loading) return

        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                _uiState.value = action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: EmailVerificationRequiredException) {
                _uiState.value = AuthUiState.VerificationRequired(email.trim())
            } catch (error: FirebaseAuthException) {
                _uiState.value = AuthUiState.Error(error.toUserMessage())
            } catch (error: FirebaseException) {
                _uiState.value = AuthUiState.Error(error.localizedMessage ?: "Authentication failed.")
            } catch (error: FirebaseConfigurationException) {
                _uiState.value = AuthUiState.Error(error.message ?: "Firebase is not configured.")
            } catch (error: IllegalStateException) {
                _uiState.value = AuthUiState.Error(error.localizedMessage ?: "Authentication failed.")
            }
        }
    }

    private fun FirebaseAuthException.toUserMessage(): String =
        when (errorCode) {
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_WRONG_PASSWORD",
            "ERROR_USER_NOT_FOUND" -> "The email or password is incorrect."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Check your internet connection and try again."
            else -> localizedMessage ?: "Authentication failed."
        }
}
