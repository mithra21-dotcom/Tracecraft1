package com.tracecraft.app.feature.search.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.tracecraft.app.feature.reports.domain.model.ReportCategory
import com.tracecraft.app.feature.reports.domain.model.ReportSearchFilters
import com.tracecraft.app.feature.reports.domain.model.ReportSortOrder
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SearchViewModel(
    private val reportRepository: ReportRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState = _uiState.asStateFlow()
    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var nextPageToken: String? = null

    init {
        scheduleSearch(_uiState.value.filters)
    }

    fun onTextQueryChanged(value: String) {
        updateFilters { it.copy(textQuery = value) }
    }

    fun onItemCategoryChanged(value: String) {
        updateFilters { it.copy(itemCategory = value) }
    }

    fun onReportTypeChanged(value: ReportCategory?) {
        updateFilters { it.copy(reportType = value) }
    }

    fun onLocalityChanged(value: String) {
        updateFilters { it.copy(locality = value) }
    }

    fun onSortOrderChanged(value: ReportSortOrder) {
        updateFilters { it.copy(sortOrder = value) }
    }

    fun clearFilters() {
        updateFilters { ReportSearchFilters() }
    }

    fun loadNextPage() {
        val state = _uiState.value
        val pageToken = nextPageToken ?: return
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, error = null) }
            try {
                val page = reportRepository.searchReports(state.filters, pageToken)
                nextPageToken = page.nextPageToken
                _uiState.update {
                    it.copy(
                        reports = it.reports + filterReports(page.reports, state.filters),
                        isLoadingMore = false,
                        hasMore = nextPageToken != null,
                        error = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        error = error.localizedMessage ?: "Unable to load more reports.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isLoadingMore = false, error = error.message ?: "Invalid search cursor.")
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        error = error.localizedMessage ?: "Unable to load more reports.",
                    )
                }
            }
        }
    }

    private fun updateFilters(transform: (ReportSearchFilters) -> ReportSearchFilters) {
        val updated = transform(_uiState.value.filters)
        if (updated == _uiState.value.filters) return
        _uiState.update { it.copy(filters = updated, error = null) }
        scheduleSearch(updated)
    }

    private fun scheduleSearch(filters: ReportSearchFilters) {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        nextPageToken = null
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            _uiState.update {
                it.copy(
                    reports = emptyList(),
                    isLoading = true,
                    isLoadingMore = false,
                    hasMore = false,
                    error = null,
                )
            }
            try {
                val page = reportRepository.searchReports(filters)
                nextPageToken = page.nextPageToken
                _uiState.update {
                    it.copy(
                        reports = filterReports(page.reports, filters),
                        isLoading = false,
                        hasMore = nextPageToken != null,
                        error = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FirebaseException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasMore = false,
                        error = error.localizedMessage ?: "Search is unavailable.",
                    )
                }
            } catch (error: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isLoading = false, hasMore = false, error = error.message ?: "Invalid search.")
                }
            } catch (error: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasMore = false,
                        error = error.localizedMessage ?: "Search is unavailable.",
                    )
                }
            }
        }
    }

    private fun filterReports(
        reports: List<com.tracecraft.app.feature.reports.domain.model.TraceReport>,
        filters: ReportSearchFilters,
    ) = reports.filter { report ->
        val titleMatches = filters.textQuery.isBlank() ||
            report.title.contains(filters.textQuery.trim(), ignoreCase = true)
        val itemCategoryMatches = filters.itemCategory.isBlank() ||
            report.itemCategory?.contains(filters.itemCategory.trim(), ignoreCase = true) == true
        titleMatches && itemCategoryMatches
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 250L
    }
}
