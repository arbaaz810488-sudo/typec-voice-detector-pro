package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.data.prefs.AppSettings

enum class LocationVoiceStatus {
    DISABLED,
    PERMISSION_MISSING,
    HOME_NOT_SET,
    AT_HOME,
    OUTSIDE_HOME
}

// 27. Jagah Ke Hisab Se Voice: Ghar par voice ON, bahar voice band sirf vibration
class LocationAwarenessHelper(private val context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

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

    fun getBestLastKnownLocation(): Location? {
        if (!hasLocationPermission() || locationManager == null) return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    val loc = locationManager.getLastKnownLocation(provider)
                    if (loc != null && (best == null || loc.accuracy < best.accuracy)) {
                        best = loc
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        return best
    }

    fun evaluateVoiceLocationStatus(settings: AppSettings): LocationVoiceStatus {
        if (!settings.locationAwareVoiceEnabled) return LocationVoiceStatus.DISABLED
        if (!hasLocationPermission()) return LocationVoiceStatus.PERMISSION_MISSING
        val homeLat = settings.homeLatitude
        val homeLng = settings.homeLongitude
        if (homeLat == null || homeLng == null) return LocationVoiceStatus.HOME_NOT_SET

        val current = getBestLastKnownLocation() ?: return LocationVoiceStatus.AT_HOME
        val results = FloatArray(1)
        Location.distanceBetween(
            current.latitude,
            current.longitude,
            homeLat,
            homeLng,
            results
        )
        return if (results[0] <= settings.homeRadiusMeters) {
            LocationVoiceStatus.AT_HOME
        } else {
            LocationVoiceStatus.OUTSIDE_HOME
        }
    }
}
