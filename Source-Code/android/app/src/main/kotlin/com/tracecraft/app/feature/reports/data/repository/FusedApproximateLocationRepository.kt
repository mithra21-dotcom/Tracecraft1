package com.tracecraft.app.feature.reports.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.tracecraft.app.feature.reports.domain.repository.ApproximateLocationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

class FusedApproximateLocationRepository(
    context: Context,
) : ApproximateLocationRepository {
    private val appContext = context.applicationContext
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext)

    override suspend fun findApproximateLocality(): String {
        if (
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw IllegalStateException("Allow approximate location or enter a locality manually.")
        }

        val location = try {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_LOW_POWER,
                CancellationTokenSource().token,
            ).await()
        } catch (error: SecurityException) {
            throw IllegalStateException(
                "Location permission is not available. Enter a locality manually.",
                error,
            )
        } ?: throw IllegalStateException(
            "Current location is unavailable. Check location services or enter a locality manually.",
        )

        return withContext(Dispatchers.IO) {
            resolveLocality(location.latitude, location.longitude)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveLocality(latitude: Double, longitude: Double): String {
        if (!Geocoder.isPresent()) {
            throw IOException("Locality lookup is unavailable. Enter a locality manually.")
        }
        val address = Geocoder(appContext, Locale.getDefault())
            .getFromLocation(latitude, longitude, 1)
            ?.firstOrNull()
            ?: throw IOException("Could not resolve a locality. Enter one manually.")

        return address.locality
            ?: address.subLocality
            ?: address.subAdminArea
            ?: address.adminArea
            ?: throw IOException("Could not resolve a locality. Enter one manually.")
    }
}
