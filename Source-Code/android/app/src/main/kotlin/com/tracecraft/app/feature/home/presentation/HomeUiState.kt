package com.tracecraft.app.feature.home.presentation

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Content(
        val title: String,
        val message: String,
    ) : HomeUiState

    data class Error(val message: String) : HomeUiState
}
