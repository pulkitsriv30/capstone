package com.example.ai_assistive_navigation_app.services

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ai_assistive_navigation_app.data.GeoPoint
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** The phone's position from the platform [LocationManager]; no Play Services needed. */
class LocationProvider(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager: LocationManager? = appContext.getSystemService(LocationManager::class.java)

    /** Either precise or approximate location access is granted. */
    fun hasPermission(): Boolean = isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
        isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    /**
     * A fresh fix from whichever enabled provider answers first within [timeoutMs], or else the
     * newest fix the phone got in the last two minutes. Null without permission, with location
     * turned off, or when the phone has no recent position.
     */
    suspend fun currentLocation(timeoutMs: Long = 8000): GeoPoint? {
        val manager = locationManager ?: return null
        if (!hasPermission()) return null
        val providers = enabledProviders(manager)
        if (providers.isEmpty()) return null

        val fresh = withTimeoutOrNull(timeoutMs) {
            channelFlow {
                providers.forEach { provider ->
                    launch { singleFix(manager, provider)?.let { send(it) } }
                }
            }.firstOrNull()
        }
        return (fresh ?: recentLastKnown(manager, providers))?.toGeoPoint()
    }

    // GPS needs precise access; the network provider works with either grant.
    private fun enabledProviders(manager: LocationManager): List<String> = buildList {
        if (isGranted(Manifest.permission.ACCESS_FINE_LOCATION)) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { manager.isProviderEnabled(it) }

    @SuppressLint("MissingPermission") // currentLocation() checks the permission first.
    private suspend fun singleFix(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    continuation.invokeOnCancellation { signal.cancel() }
                    manager.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(appContext)) { location ->
                        continuation.resume(location)
                    }
                } else {
                    val listener = SingleFixListener { location -> continuation.resume(location) }
                    continuation.invokeOnCancellation { manager.removeUpdates(listener) }
                    @Suppress("DEPRECATION")
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            } catch (e: SecurityException) {
                // The other providers may still answer, so this one only drops out.
                Log.w(TAG, "No permission to use the $provider location provider", e)
                continuation.resume(null)
            }
        }

    @SuppressLint("MissingPermission") // currentLocation() checks the permission first.
    private fun recentLastKnown(manager: LocationManager, providers: List<String>): Location? =
        providers
            .mapNotNull { provider ->
                try {
                    manager.getLastKnownLocation(provider)
                } catch (e: SecurityException) {
                    Log.w(TAG, "No permission to read the last $provider location", e)
                    null
                }
            }
            // An old position would send help to where the user was, not where they are.
            .filter { ageMillis(it) <= MAX_LAST_KNOWN_AGE_MS }
            .maxByOrNull { it.elapsedRealtimeNanos }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "LocationProvider"
        const val MAX_LAST_KNOWN_AGE_MS = 2 * 60 * 1000L
        const val NANOS_PER_MILLI = 1_000_000L

        fun ageMillis(location: Location): Long =
            (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / NANOS_PER_MILLI
    }
}

/**
 * Delivers the first fix of a single update. Every callback is implemented because before API 29
 * the platform declares them abstract, and calling a missing one crashes.
 */
private class SingleFixListener(private val onFix: (Location) -> Unit) : LocationListener {
    override fun onLocationChanged(location: Location) = onFix(location)

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    override fun onProviderEnabled(provider: String) = Unit

    override fun onProviderDisabled(provider: String) = Unit
}

private fun Location.toGeoPoint() = GeoPoint(
    latitude = latitude,
    longitude = longitude,
    accuracy = if (hasAccuracy()) accuracy else null,
)
