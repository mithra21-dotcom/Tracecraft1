package com.tracecraft.app.feature.auth.presentation

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracecraft.app.core.ui.components.TracecraftCard
import com.tracecraft.app.core.ui.components.TracecraftLogo

enum class AuthMode {
    LOGIN,
    REGISTER,
}

@Composable
fun AuthScreen(
    mode: AuthMode,
    viewModel: AuthViewModel,
    firebaseConfigured: Boolean,
    onSwitchMode: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val isRegister = mode == AuthMode.REGISTER

    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.Authenticated -> onAuthenticated()
            is AuthUiState.VerificationEmailSent,
            is AuthUiState.VerificationRequired,
            -> password = ""
            else -> Unit
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TracecraftLogo()
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = if (isRegister) "Create your account" else "Welcome back",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isRegister) {
                    "Join your community and help reunite what matters."
                } else {
                    "Sign in to continue to Tracecraft."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))

            TracecraftCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (isRegister) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = {
                                displayName = it
                                validationMessage = null
                                if (uiState != AuthUiState.Loading) viewModel.resetState()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Name") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = {
                                phoneNumber = it
                                validationMessage = null
                                if (uiState != AuthUiState.Loading) viewModel.resetState()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Phone number (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            validationMessage = null
                            if (uiState != AuthUiState.Loading) viewModel.resetState()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            validationMessage = null
                            if (uiState != AuthUiState.Loading) viewModel.resetState()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                    )

                    if (!firebaseConfigured) {
                        Text(
                            text = "Firebase is not configured. Add google-services.json to enable account access.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    when (val state = uiState) {
                        is AuthUiState.Error -> Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is AuthUiState.VerificationEmailSent -> Text(
                            text = "We sent a verification link to ${state.email}. Verify your email before signing in.",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is AuthUiState.VerificationRequired -> Text(
                            text = "This email is not verified. We sent another verification link to ${state.email}. Verify it, then sign in.",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        is AuthUiState.PasswordResetSent -> Text(
                            text = "If an account exists for ${state.email}, password reset instructions have been sent.",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        else -> Unit
                    }
                    validationMessage?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    Button(
                        onClick = {
                            validationMessage = validateAuthInput(
                                isRegister = isRegister,
                                displayName = displayName,
                                email = email,
                                password = password,
                                phoneNumber = phoneNumber,
                            )
                            if (validationMessage == null) {
                                if (isRegister) {
                                    viewModel.register(
                                        displayName = displayName.trim(),
                                        email = email.trim(),
                                        password = password,
                                        phoneNumber = phoneNumber.trim().takeIf(String::isNotEmpty),
                                    )
                                } else {
                                    viewModel.signIn(email.trim(), password)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        enabled = uiState != AuthUiState.Loading && firebaseConfigured,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        if (uiState == AuthUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(if (isRegister) "Create account" else "Sign in")
                        }
                    }

                    if (!isRegister) {
                        TextButton(
                            onClick = {
                                validationMessage = validateEmail(email)
                                if (validationMessage == null) {
                                    viewModel.sendPasswordReset(email.trim())
                                }
                            },
                            enabled = uiState != AuthUiState.Loading && firebaseConfigured,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Forgot password?")
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    viewModel.resetState()
                    validationMessage = null
                    onSwitchMode()
                },
                enabled = uiState != AuthUiState.Loading,
            ) {
                Text(
                    if (isRegister) "Already have an account? Sign in"
                    else "New to Tracecraft? Create an account",
                )
            }
        }
    }
}

private fun validateAuthInput(
    isRegister: Boolean,
    displayName: String,
    email: String,
    password: String,
    phoneNumber: String,
): String? {
    if (isRegister && displayName.trim().length !in 2..80) {
        return "Name must be between 2 and 80 characters."
    }
    validateEmail(email)?.let { return it }

    if (isRegister) {
        if (password.length < 8 || password.none { it.isLetter() } || password.none { it.isDigit() }) {
            return "Use at least 8 characters, including a letter and a number."
        }
        val phone = phoneNumber.trim()
        if (phone.isNotEmpty()) {
            val digits = phone.count(Char::isDigit)
            if (
                phone.length > 25 ||
                !phone.matches(Regex("""\+?[0-9][0-9\s().-]*""")) ||
                digits !in 7..15
            ) {
                return "Enter a valid phone number or leave it blank."
            }
        }
    } else if (password.isBlank()) {
        return "Enter your password."
    }
    return null
}

private fun validateEmail(email: String): String? {
    val normalizedEmail = email.trim()
    return when {
        normalizedEmail.isEmpty() -> "Enter your email address."
        normalizedEmail.length > 254 ||
            !Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches() ->
            "Enter a valid email address."
        else -> null
    }
}
