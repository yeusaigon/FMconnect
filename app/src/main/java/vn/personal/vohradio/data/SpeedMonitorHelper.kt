package vn.personal.vohradio.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class GpsTelemetrySnapshot(
    val kmh: Int,
    val overLimit: Boolean,
    val headingLabel: String,
    val tripDistanceKm: Float,
    val isHighwayCruise: Boolean,
    val lat: Double?,
    val lng: Double?,
    val recentPeakSpeedKmh: Int = 0,
    val recentSpeedDropKmh: Int = 0,
    val isSlowUrbanTraffic: Boolean = false
)

/**
 * Hardware GPS & Driving Telemetry Super-Helper for Phone / Android Car Head-Unit screens.
 * - Live speed (km/h) with 2-sample confirmation + multipath spike rejection (accuracy <= 25m)
 * - 5-second rolling speed peak & deceleration delta for dual-sensor harsh-braking verification
 * - Sustained slow urban crawl detector (5..22 km/h for >= 45s)
 * - Auto-highway detection (>= 75 km/h for >= 8s) for automatic Voice Boost DSP
 * Never uses ACCESS_BACKGROUND_LOCATION; strictly active only when user opts in!
 */
class SpeedMonitorHelper(
    private val context: Context,
    private val onTelemetry: (GpsTelemetrySnapshot) -> Unit,
    private val onOverLimitAlert: (kmh: Int, limitKmh: Int) -> Unit,
    private val onHighwayModeChanged: (isHighway: Boolean) -> Unit
) {
    private var locationManager: LocationManager? = null
    private var active = false
    private var limitKmh = 80
    private var lastAlertMs = 0L
    private var lastValidLoc: Location? = null
    private var lastValidSpeedKmh = 0
    private var lastValidSpeedAtMs = 0L
    private var overLimitStreak = 0
    private var slowCrawlSinceMs = 0L
    private val speedWindow = ArrayDeque<Pair<Long, Int>>()
    private var totalDistanceMeters = 0f
    private var lastHeading = ""
    private var highwaySinceMs = 0L
    private var citySinceMs = 0L
    private var highwayModeActive = false

    private val listener = LocationListener { loc: Location ->
        val now = System.currentTimeMillis()
        val strictFix = !loc.hasAccuracy() || loc.accuracy <= 25f
        val distanceFix = !loc.hasAccuracy() || loc.accuracy <= 35f
        val rawKmh = if (strictFix && loc.hasSpeed()) msToKmh(loc.speed) else 0

        // Reject physically impossible 1-second GPS multipath jumps (e.g., 0 -> 85 km/h indoors)
        val dtMs = if (lastValidSpeedAtMs > 0L) (now - lastValidSpeedAtMs) else 10_000L
        val impossibleSpike = dtMs <= 2_200L && lastValidSpeedKmh < 12 && abs(rawKmh - lastValidSpeedKmh) > 45
        val kmh = if (impossibleSpike) lastValidSpeedKmh else rawKmh
        if (strictFix && !impossibleSpike) {
            lastValidSpeedKmh = kmh
            lastValidSpeedAtMs = now
            speedWindow.addLast(now to kmh)
        }
        while (speedWindow.isNotEmpty() && now - speedWindow.first().first > 5_500L) {
            speedWindow.removeFirst()
        }
        val peakRecent = speedWindow.maxOfOrNull { it.second } ?: kmh
        val dropRecent = (peakRecent - kmh).coerceAtLeast(0)

        if (kmh >= 8 && strictFix && loc.hasBearing()) {
            lastHeading = bearingToCompassVn(loc.bearing)
        }
        val prev = lastValidLoc
        if (prev != null && distanceFix) {
            val deltaM = prev.distanceTo(loc)
            if (deltaM in 4f..500f) {
                totalDistanceMeters += deltaM
                lastValidLoc = loc
            } else if (deltaM > 500f) {
                lastValidLoc = loc
            }
        } else if (prev == null && (!loc.hasAccuracy() || loc.accuracy <= 45f)) {
            lastValidLoc = loc
        }

        // Sustained slow urban traffic (5..22 km/h continuously for >= 45s)
        val slowTrafficNow = if (kmh in 5..22) {
            if (slowCrawlSinceMs == 0L) slowCrawlSinceMs = now
            (now - slowCrawlSinceMs) >= 45_000L
        } else {
            if (kmh > 28 || (slowCrawlSinceMs > 0L && kmh == 0 && now - slowCrawlSinceMs > 90_000L)) {
                slowCrawlSinceMs = 0L
            }
            false
        }

        // Auto-highway detection with hysteresis (prevents EQ flickering)
        if (kmh >= 75) {
            citySinceMs = 0L
            if (highwaySinceMs == 0L) highwaySinceMs = now
            if (!highwayModeActive && now - highwaySinceMs >= 8_000L) {
                highwayModeActive = true
                onHighwayModeChanged(true)
            }
        } else if (kmh <= 55) {
            highwaySinceMs = 0L
            if (highwayModeActive) {
                if (citySinceMs == 0L) citySinceMs = now
                if (now - citySinceMs >= 15_000L) {
                    highwayModeActive = false
                    onHighwayModeChanged(false)
                }
            }
        }

        val rawOver = limitKmh > 0 && kmh > limitKmh && strictFix && !impossibleSpike
        overLimitStreak = if (rawOver) (overLimitStreak + 1).coerceAtMost(10) else 0
        val confirmedOver = overLimitStreak >= 2

        onTelemetry(
            GpsTelemetrySnapshot(
                kmh = kmh,
                overLimit = confirmedOver,
                headingLabel = lastHeading,
                tripDistanceKm = totalDistanceMeters / 1000f,
                isHighwayCruise = highwayModeActive,
                lat = loc.latitude,
                lng = loc.longitude,
                recentPeakSpeedKmh = peakRecent,
                recentSpeedDropKmh = dropRecent,
                isSlowUrbanTraffic = slowTrafficNow
            )
        )
        if (confirmedOver && now - lastAlertMs >= 30_000L) {
            lastAlertMs = now
            onOverLimitAlert(kmh, limitKmh)
        }
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(alertLimitKmh: Int) {
        limitKmh = alertLimitKmh
        if (active || !hasLocationPermission()) return
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        locationManager = lm
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 1f, listener, Looper.getMainLooper())
                active = true
                val known = try { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (_: Throwable) { null }
                onTelemetry(
                    GpsTelemetrySnapshot(
                        kmh = 0,
                        overLimit = false,
                        headingLabel = lastHeading,
                        tripDistanceKm = totalDistanceMeters / 1000f,
                        isHighwayCruise = highwayModeActive,
                        lat = known?.latitude,
                        lng = known?.longitude
                    )
                )
            }
        } catch (_: Throwable) { }
    }

    @SuppressLint("MissingPermission")
    fun captureCurrentLocationNow(): Pair<Double, Double>? {
        lastValidLoc?.let { return it.latitude to it.longitude }
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return try {
            val gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val best = when {
                gps != null && net != null -> if (gps.time >= net.time) gps else net
                else -> gps ?: net
            }
            best?.let { it.latitude to it.longitude }
        } catch (_: Throwable) {
            null
        }
    }

    fun resetTrip() {
        totalDistanceMeters = 0f
        lastValidLoc = null
        lastValidSpeedKmh = 0
        lastValidSpeedAtMs = 0L
        overLimitStreak = 0
        slowCrawlSinceMs = 0L
        speedWindow.clear()
        highwayModeActive = false
        highwaySinceMs = 0L
        citySinceMs = 0L
    }

    fun updateLimit(alertLimitKmh: Int) {
        limitKmh = alertLimitKmh
        overLimitStreak = 0
    }

    fun stop() {
        if (!active) return
        try {
            locationManager?.removeUpdates(listener)
        } catch (_: Throwable) { }
        active = false
        overLimitStreak = 0
        speedWindow.clear()
    }

    companion object {
        fun msToKmh(speedMs: Float): Int =
            if (speedMs <= 0.35f) 0 else (speedMs * 3.6f).roundToInt().coerceAtLeast(0)

        fun bearingToCompassVn(bearingDeg: Float): String {
            val normalized = ((bearingDeg % 360f) + 360f) % 360f
            return when {
                normalized < 22.5f || normalized >= 337.5f -> "B"
                normalized < 67.5f -> "ĐB"
                normalized < 112.5f -> "Đ"
                normalized < 157.5f -> "ĐN"
                normalized < 202.5f -> "N"
                normalized < 247.5f -> "TN"
                normalized < 292.5f -> "T"
                else -> "TB"
            }
        }

        fun formatTripKm(km: Float): String = String.format(Locale.US, "%.1f km", km.coerceAtLeast(0f))

        fun captureLastKnownLocation(context: Context): Pair<Double, Double>? {
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!hasFine && !hasCoarse) return null
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            return try {
                val gps = if (hasFine) lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null
                val net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                val best = when {
                    gps != null && net != null -> if (gps.time >= net.time) gps else net
                    else -> gps ?: net
                }
                best?.let { it.latitude to it.longitude }
            } catch (_: Throwable) {
                null
            }
        }
    }
}
