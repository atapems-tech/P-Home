package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DeviceGeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val provider: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isLiveFix: Boolean = false
)

sealed interface LocationFetchResult {
    data class Success(val point: DeviceGeoPoint, val isFreshFix: Boolean) : LocationFetchResult
    data object PermissionDenied : LocationFetchResult
    data object LocationServicesDisabled : LocationFetchResult
    data class Unavailable(val lastKnown: DeviceGeoPoint?) : LocationFetchResult
}

object DeviceLocationTracker {

    private const val FRESH_REQUEST_TIMEOUT_MS = 8500L
    private const val MIN_VALID_AGE_FOR_PREFERENCE_MS = 60_000L

    val FOREGROUND_PERMISSIONS = arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    fun isLocationEnabled(context: Context): Boolean {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return false
            LocationManagerCompat.isLocationEnabled(lm)
        } catch (_: Throwable) {
            false
        }
    }

    fun openLocationSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    @SuppressLint("MissingPermission")
    fun readLastKnownLocation(context: Context): DeviceGeoPoint? {
        if (!hasLocationPermission(context)) return null
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return null
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }
            var best: Location? = null
            for (provider in providers) {
                val loc = try {
                    lm.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                } catch (_: Throwable) {
                    null
                }
                if (loc != null && isValidCoordinate(loc.latitude, loc.longitude) && isBetterLocation(loc, best)) {
                    best = loc
                }
            }
            best?.toDeviceGeoPoint(fallbackProvider = best.provider ?: "", isLive = false)
        } catch (_: Throwable) {
            null
        }
    }

    fun requestSingleFreshLocation(
        context: Context,
        onResult: (DeviceGeoPoint?) -> Unit
    ) {
        requestCurrentLocation(context) { result ->
            when (result) {
                is LocationFetchResult.Success -> onResult(result.point)
                is LocationFetchResult.Unavailable -> onResult(result.lastKnown)
                LocationFetchResult.PermissionDenied,
                LocationFetchResult.LocationServicesDisabled -> onResult(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun requestCurrentLocation(
        context: Context,
        onResult: (LocationFetchResult) -> Unit
    ) {
        if (!hasLocationPermission(context)) {
            onResult(LocationFetchResult.PermissionDenied)
            return
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null || !isLocationEnabled(context)) {
            onResult(LocationFetchResult.LocationServicesDisabled)
            return
        }

        val cached = readLastKnownLocation(context)
        val completed = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        val gmsCancelSource = CancellationTokenSource()
        val activeSignals = mutableListOf<CancellationSignal>()
        val activeListeners = mutableListOf<LocationListener>()

        fun finishWith(result: LocationFetchResult) {
            if (!completed.compareAndSet(false, true)) return
            gmsCancelSource.cancel()
            activeSignals.forEach { runCatching { it.cancel() } }
            activeListeners.forEach { listener -> runCatching { lm.removeUpdates(listener) } }
            mainHandler.removeCallbacksAndMessages(null)
            onResult(result)
        }

        mainHandler.postDelayed({
            finishWith(
                if (cached != null) LocationFetchResult.Unavailable(cached)
                else LocationFetchResult.Unavailable(null)
            )
        }, FRESH_REQUEST_TIMEOUT_MS)

        if (isPlayServicesAvailable(context)) {
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val request = CurrentLocationRequest.Builder()
                    .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                    .setDurationMillis(FRESH_REQUEST_TIMEOUT_MS - 1000L)
                    .setMaxUpdateAgeMillis(15_000L)
                    .build()
                fusedClient.getCurrentLocation(request, gmsCancelSource.token)
                    .addOnSuccessListener { location ->
                        if (location != null && isValidCoordinate(location.latitude, location.longitude)) {
                            finishWith(
                                LocationFetchResult.Success(
                                    point = location.toDeviceGeoPoint(
                                        fallbackProvider = location.provider ?: "fused",
                                        isLive = true
                                    ),
                                    isFreshFix = true
                                )
                            )
                        }
                    }
            } catch (_: Throwable) {
            }
        }

        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                safeIsProviderEnabled(lm, LocationManager.FUSED_PROVIDER)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (safeIsProviderEnabled(lm, LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (safeIsProviderEnabled(lm, LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        if (candidateProviders.isEmpty() && !isPlayServicesAvailable(context)) {
            finishWith(LocationFetchResult.LocationServicesDisabled)
            return
        }

        candidateProviders.forEach { provider ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    activeSignals.add(signal)
                    lm.getCurrentLocation(
                        provider,
                        signal,
                        ContextCompat.getMainExecutor(context)
                    ) { location ->
                        if (location != null && isValidCoordinate(location.latitude, location.longitude)) {
                            finishWith(
                                LocationFetchResult.Success(
                                    point = location.toDeviceGeoPoint(
                                        fallbackProvider = location.provider ?: provider,
                                        isLive = true
                                    ),
                                    isFreshFix = true
                                )
                            )
                        }
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if (isValidCoordinate(location.latitude, location.longitude)) {
                                finishWith(
                                    LocationFetchResult.Success(
                                        point = location.toDeviceGeoPoint(
                                            fallbackProvider = location.provider ?: provider,
                                            isLive = true
                                        ),
                                        isFreshFix = true
                                    )
                                )
                            }
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    activeListeners.add(listener)
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * شروع دریافت پیوسته موقعیت واقعی دستگاه تا زمان بستن نقشه؛ خروجی تابع توقف است.
     */
    @SuppressLint("MissingPermission")
    fun startLocationUpdates(
        context: Context,
        onPoint: (DeviceGeoPoint) -> Unit
    ): () -> Unit {
        if (!hasLocationPermission(context)) return {}
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null || !isLocationEnabled(context)) return {}

        val stopActions = mutableListOf<() -> Unit>()
        var bestEmitted: DeviceGeoPoint? = readLastKnownLocation(context)
        bestEmitted?.let(onPoint)

        fun dispatchIfBetter(location: Location, fallbackProvider: String) {
            if (!isValidCoordinate(location.latitude, location.longitude)) return
            val candidate = location.toDeviceGeoPoint(fallbackProvider, isLive = true)
            val prev = bestEmitted
            val shouldReplace = prev == null ||
                candidate.timestamp > prev.timestamp ||
                (candidate.accuracyMeters > 0f && (prev.accuracyMeters <= 0f || candidate.accuracyMeters < prev.accuracyMeters))
            if (shouldReplace) {
                bestEmitted = candidate
                onPoint(candidate)
            }
        }

        if (isPlayServicesAvailable(context)) {
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4_000L)
                    .setMinUpdateIntervalMillis(2_000L)
                    .setWaitForAccurateLocation(false)
                    .build()
                val callback = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        result.locations.forEach { loc -> dispatchIfBetter(loc, "fused") }
                    }
                }
                fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) dispatchIfBetter(loc, loc.provider ?: "fused")
                }
                stopActions.add { runCatching { fusedClient.removeLocationUpdates(callback) } }
            } catch (_: Throwable) {
            }
        }

        val lmListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                dispatchIfBetter(location, location.provider ?: "gps")
            }

            @Deprecated("Deprecated in Android API")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        val lmProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { safeIsProviderEnabled(lm, it) }

        lmProviders.forEach { provider ->
            runCatching {
                lm.requestLocationUpdates(provider, 4_000L, 2f, lmListener, Looper.getMainLooper())
            }
        }
        if (lmProviders.isNotEmpty()) {
            stopActions.add { runCatching { lm.removeUpdates(lmListener) } }
        }

        return {
            stopActions.forEach { it.invoke() }
        }
    }

    internal fun isBetterLocation(candidate: Location, currentBest: Location?): Boolean {
        if (currentBest == null) return true
        val timeDelta = candidate.time - currentBest.time
        val isSignificantlyNewer = timeDelta > MIN_VALID_AGE_FOR_PREFERENCE_MS
        val isSignificantlyOlder = timeDelta < -MIN_VALID_AGE_FOR_PREFERENCE_MS
        if (isSignificantlyNewer) return true
        if (isSignificantlyOlder) return false

        val isNewer = timeDelta >= 0L
        val accDelta = (candidate.accuracy - currentBest.accuracy).toInt()
        val isMoreAccurate = accDelta < 0
        val isSignificantlyLessAccurate = accDelta > 200
        return when {
            isMoreAccurate -> true
            isNewer && !isSignificantlyLessAccurate -> true
            else -> false
        }
    }

    private fun isValidCoordinate(lat: Double, lng: Double): Boolean {
        if (lat.isNaN() || lng.isNaN()) return false
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return false
        return !(lat == 0.0 && lng == 0.0)
    }

    private fun Location.toDeviceGeoPoint(fallbackProvider: String, isLive: Boolean): DeviceGeoPoint {
        val resolvedTime = if (time > 0L) time else System.currentTimeMillis()
        return DeviceGeoPoint(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else 0f,
            provider = (provider ?: fallbackProvider).lowercase(Locale.US),
            timestamp = resolvedTime,
            isLiveFix = isLive
        )
    }

    private fun isPlayServicesAvailable(context: Context): Boolean {
        return try {
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeIsProviderEnabled(lm: LocationManager, provider: String): Boolean {
        return try {
            lm.isProviderEnabled(provider)
        } catch (_: Throwable) {
            false
        }
    }

    fun providerLabelPersian(provider: String): String = when (provider.lowercase(Locale.US)) {
        "gps" -> "GPS ماهواره‌ای"
        "fused" -> "GPS ترکیبی (Fused)"
        "network" -> "شبکه و Wi-Fi"
        "passive" -> "حسگر پس‌زمینه"
        else -> if (provider.isBlank()) "نامشخص" else provider
    }

    fun formatFixTimePersian(timestamp: Long): String {
        if (timestamp <= 0L) return "نامشخص"
        return try {
            PersianDateUtil.toPersianDigits(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp)))
        } catch (_: Throwable) {
            "ثبت‌شده"
        }
    }

    fun haversineDistanceMeters(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val earthRadiusMeters = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusMeters * c
    }

    fun formatDistancePersian(meters: Double): String {
        val rounded = meters.roundToInt().coerceAtLeast(0)
        return if (rounded < 1000) {
            if (rounded <= 25) "داخل محوطه ساختمان"
            else "${PersianDateUtil.toPersianDigits(rounded.toString())} متر"
        } else {
            val km = meters / 1000.0
            "${PersianDateUtil.toPersianDigits("%.1f".format(Locale.US, km))} کیلومتر"
        }
    }

    fun estimateEtaMinutes(meters: Double): Int {
        if (meters <= 40.0) return 0
        return ((meters / 250.0).roundToInt()).coerceAtLeast(1)
    }
}
