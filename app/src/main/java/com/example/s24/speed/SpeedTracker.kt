package com.example.s24.speed

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val UPDATE_EVERY_MS = 1_000L

/** With no fix for this long, show no speed instead of the last one. */
private const val STALE_AFTER_MS = 3_000L

/** Live speed from GPS. Call [start] while the screen is visible and [stop] when it isn't. */
class SpeedTracker(private val context: Context) {
    /** Current speed, or null when there is no trustworthy reading. */
    var kmh by mutableStateOf<Float?>(null)
        private set

    private val locations = context.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val expire = Runnable { kmh = null }
    private var running = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!location.hasSpeed()) return
            kmh = toKmh(location.speed)
            handler.removeCallbacks(expire)
            handler.postDelayed(expire, STALE_AFTER_MS)
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) {
            kmh = null
        }
    }

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun start() {
        if (running || !hasPermission()) return
        if (LocationManager.GPS_PROVIDER !in locations.allProviders) return
        locations.requestLocationUpdates(
            LocationManager.GPS_PROVIDER, UPDATE_EVERY_MS, 0f, listener, Looper.getMainLooper(),
        )
        running = true
    }

    fun stop() {
        if (!running) return
        locations.removeUpdates(listener)
        handler.removeCallbacks(expire)
        kmh = null
        running = false
    }
}
