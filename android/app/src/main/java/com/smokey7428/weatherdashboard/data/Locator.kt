package com.smokey7428.weatherdashboard.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/* One fix, then stop. A recent cached fix is preferred: it is instant, it does
 * not power up the GPS radio, and the weather request is rounded to ~1 km
 * anyway. Permission is requested by the caller, which owns the UI. */
class Locator(private val context: Context) {

    fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    suspend fun current(): LatLon = withContext(Dispatchers.Main.immediate) {
        if (!hasPermission()) throw IllegalStateException("Location permission denied")
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: throw IllegalStateException("Location unavailable")

        val cached = mostRecentCached(manager)
        if (cached != null && System.currentTimeMillis() - cached.time <= CACHED_FIX_MAX_AGE_MS) {
            return@withContext LatLon(cached.latitude, cached.longitude)
        }

        val providers = ArrayList<String>(2)
        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            providers.add(LocationManager.NETWORK_PROVIDER)
        }
        if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            providers.add(LocationManager.GPS_PROVIDER)
        }
        if (providers.isEmpty()) throw IllegalStateException("Location is turned off")

        suspendCancellableCoroutine { cont ->
            val handler = Handler(Looper.getMainLooper())
            var done = false

            lateinit var timeout: Runnable
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (done) return
                    done = true
                    handler.removeCallbacks(timeout)
                    try {
                        manager.removeUpdates(this)
                    } catch (e: Exception) {
                        // already gone
                    }
                    if (cont.isActive) cont.resume(LatLon(location.latitude, location.longitude))
                }

                @Deprecated("Required on API levels below 30.")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onProviderEnabled(provider: String) = Unit

                override fun onProviderDisabled(provider: String) = Unit
            }

            timeout = Runnable {
                if (done) return@Runnable
                done = true
                try {
                    manager.removeUpdates(listener)
                } catch (e: Exception) {
                    // already gone
                }
                if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException("Location timed out")))
            }

            try {
                for (provider in providers) {
                    manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                }
            } catch (e: SecurityException) {
                done = true
                if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException("Location permission denied")))
                return@suspendCancellableCoroutine
            } catch (e: IllegalArgumentException) {
                done = true
                if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException("Location unavailable")))
                return@suspendCancellableCoroutine
            }

            handler.postDelayed(timeout, TIMEOUT_MS)
            cont.invokeOnCancellation {
                handler.removeCallbacks(timeout)
                try {
                    manager.removeUpdates(listener)
                } catch (e: Exception) {
                    // already gone
                }
            }
        }
    }

    private fun mostRecentCached(manager: LocationManager): Location? {
        if (!hasPermission()) return null
        val candidates = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider ->
                try {
                    manager.getLastKnownLocation(provider)
                } catch (e: SecurityException) {
                    null
                } catch (e: IllegalArgumentException) {
                    null
                }
            }
        return candidates.maxByOrNull { it.time }
    }

    companion object {
        private const val CACHED_FIX_MAX_AGE_MS = 15 * 60 * 1000L
        private const val TIMEOUT_MS = 20 * 1000L
    }
}
