package com.tracecraft.app.feature.reports.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tracecraft.app.feature.reports.domain.repository.ApproximateLocationRepository
import com.tracecraft.app.feature.reports.domain.repository.ReportRepository

class ReportsViewModelFactory(
    private val reportRepository: ReportRepository,
    private val approximateLocationRepository: ApproximateLocationRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(ReportsViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
        }

        @Suppress("UNCHECKED_CAST")
        return ReportsViewModel(reportRepository, approximateLocationRepository) as T
    }
}
