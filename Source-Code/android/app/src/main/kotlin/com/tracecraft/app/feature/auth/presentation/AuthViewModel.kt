package com.tracecraft.app.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.core.firebase.FirebaseConfigurationException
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
        authenticate { authRepository.signIn(email, password) }
    }

    fun register(displayName: String, email: String, password: String) {
        authenticate { authRepository.register(displayName, email, password) }
    }

    fun resetState() {
        _uiState.value = AuthUiState.Idle
    }

    private fun authenticate(action: suspend () -> com.tracecraft.app.feature.auth.domain.model.SignedInUser) {
        if (_uiState.value == AuthUiState.Loading) return

        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                _uiState.value = AuthUiState.Authenticated(action())
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.value = AuthUiState.Error(error.localizedMessage ?: "Authentication failed.")
            } catch (error: FirebaseConfigurationException) {
                _uiState.value = AuthUiState.Error(error.message ?: "Firebase is not configured.")
            } catch (error: IllegalStateException) {
                _uiState.value = AuthUiState.Error(error.localizedMessage ?: "Authentication failed.")
            }
        }
    }
}
