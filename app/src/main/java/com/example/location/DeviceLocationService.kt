package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class DeviceCoordinates(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Int? = null
)

class DeviceLocationService(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(): DeviceCoordinates? {
        testCoordinatesOverride?.let { return it }
        if (!hasLocationPermission()) return null

        // 1. Intentar con FusedLocationProviderClient (Play Services)
        val fusedResult = tryFusedLocation()
        if (fusedResult != null) return fusedResult

        // 2. Fallback con LocationManagerCompat (GPS / Red / Pasivo)
        return tryPlatformLocationManager()
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryFusedLocation(): DeviceCoordinates? {
        val fusedClient = runCatching {
            LocationServices.getFusedLocationProviderClient(context)
        }.getOrNull() ?: return null

        val current = withTimeoutOrNull(4_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                runCatching {
                    fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (current != null) {
            return current.toDeviceCoordinates()
        }

        val lastKnown = withTimeoutOrNull(1_500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                runCatching {
                    fusedClient.lastLocation
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        return lastKnown?.toDeviceCoordinates()
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryPlatformLocationManager(): DeviceCoordinates? {
        val locationManager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).filter { provider ->
            runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
        }

        for (provider in providers) {
            val signal = CancellationSignal()
            val location = withTimeoutOrNull(3_500L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        LocationManagerCompat.getCurrentLocation(
                            locationManager,
                            provider,
                            signal,
                            ContextCompat.getMainExecutor(context)
                        ) { resolved ->
                            if (cont.isActive) cont.resume(resolved)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (location != null) return location.toDeviceCoordinates()
        }

        val lastKnown = providers.firstNotNullOfOrNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }
        return lastKnown?.toDeviceCoordinates()
    }

    private fun Location.toDeviceCoordinates(): DeviceCoordinates = DeviceCoordinates(
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = if (hasAltitude() && altitude > 0.0) altitude.toInt() else null
    )

    companion object {
        @Volatile
        private var testCoordinatesOverride: DeviceCoordinates? = null

        @VisibleForTesting
        internal fun setTestCoordinatesOverride(coords: DeviceCoordinates?) {
            testCoordinatesOverride = coords
        }
    }
}
