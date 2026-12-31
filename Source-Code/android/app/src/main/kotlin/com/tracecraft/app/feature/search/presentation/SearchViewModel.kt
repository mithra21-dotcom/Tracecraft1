package com.tracecraft.app.feature.search.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val reportRepository: ReportRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<ReportCategory?>(null)
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(query, category) { searchQuery, selectedCategory ->
                searchQuery to selectedCategory
            }
                .debounce(250)
                .distinctUntilChanged()
                .flatMapLatest { (searchQuery, selectedCategory) ->
                    reportRepository.searchReports(searchQuery)
                        .map { reports ->
                            SearchUiState(
                                query = searchQuery,
                                category = selectedCategory,
                                reports = reports.filter { report ->
                                    selectedCategory == null || report.category == selectedCategory
                                },
                                isLoading = false,
                            )
                        }
                        .onStart {
                            emit(
                                SearchUiState(
                                    query = searchQuery,
                                    category = selectedCategory,
                                    isLoading = true,
                                ),
                            )
                        }
                        .catch { error ->
                            emit(
                                SearchUiState(
                                    query = searchQuery,
                                    category = selectedCategory,
                                    isLoading = false,
                                    error = error.localizedMessage ?: "Search is unavailable.",
                                ),
                            )
                        }
                }
                .collect { state -> _uiState.value = state }
        }
    }

    fun onQueryChanged(value: String) {
        _uiState.update { it.copy(query = value) }
        query.value = value
    }

    fun onCategoryChanged(value: ReportCategory?) {
        _uiState.update { it.copy(category = value) }
        category.value = value
    }
}
