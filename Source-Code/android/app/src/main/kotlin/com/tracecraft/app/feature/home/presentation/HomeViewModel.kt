package com.tracecraft.app.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracecraft.app.feature.home.domain.usecase.ObserveWelcomeContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class HomeViewModel(
    private val observeWelcomeContent: ObserveWelcomeContent,
) : ViewModel() {
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeWelcomeContent()
                .map { content ->
                    val state: HomeUiState =
                        HomeUiState.Content(content.title, content.message)
                    state
                }
                .catch { error ->
                    emit(HomeUiState.Error(error.message ?: "Unable to load the home screen."))
                }
                .collect { state -> _uiState.value = state }
        }
    }
}
