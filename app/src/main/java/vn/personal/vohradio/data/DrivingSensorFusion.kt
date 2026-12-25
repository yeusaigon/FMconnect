package vn.personal.vohradio.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import kotlin.math.sqrt

data class HardwareSensorSnapshot(
    val vehicleMovingByAccel: Boolean = false,
    val harshBrakingRecent: Boolean = false,
    val batteryTempC: Float = 32f,
    val batteryPercent: Int = 80,
    val isCharging: Boolean = false,
    val hasRealBattery: Boolean = true
)

/**
 * Zero-permission hardware sensor fusion (Linear Acceleration / Accelerometer + Gravity + Gyroscope + Battery).
 * Rejects handheld pickups, desk bumps, and screen-rotation tilts by requiring sustained
 * linear deceleration while orientation remains mounted/stable.
 */
class DrivingSensorFusion(
    context: Context,
    private val onSensorAlertTrigger: (HardwareSensorSnapshot) -> Unit
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val linearAccel: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccel: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gravitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private var registered = false
    private val estGravity = FloatArray(3)
    private var hasEstGravity = false
    private val lastStableGravity = FloatArray(3)
    private var hasStableGravity = false

    private var lastOrientationShiftMs = 0L
    private var motionSinceMs = 0L
    private var stillSinceMs = 0L
    private var movingNow = false

    private var brakeStreakCount = 0
    private var brakeStreakStartMs = 0L
    private var lastAccelSampleMs = 0L
    private var harshBrakeAtMs = 0L

    fun start() {
        if (registered || sensorManager == null) return
        val primaryAccel = linearAccel ?: rawAccel ?: return
        var anyOk = sensorManager.registerListener(this, primaryAccel, SensorManager.SENSOR_DELAY_NORMAL)
        if (gravitySensor != null) {
            anyOk = sensorManager.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_NORMAL) || anyOk
        } else if (linearAccel != null && rawAccel != null) {
            // Even when TYPE_LINEAR_ACCELERATION exists without TYPE_GRAVITY, register raw accelerometer
            // solely to track gravity tilt/rotation lockout accurately on budget devices.
            anyOk = sensorManager.registerListener(this, rawAccel, SensorManager.SENSOR_DELAY_NORMAL) || anyOk
        }
        gyroSensor?.let {
            anyOk = sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) || anyOk
        }
        registered = anyOk
    }

    fun stop() {
        if (!registered || sensorManager == null) return
        try {
            sensorManager.unregisterListener(this)
        } catch (_: Throwable) { }
        registered = false
        movingNow = false
        motionSinceMs = 0L
        stillSinceMs = 0L
        brakeStreakCount = 0
        brakeStreakStartMs = 0L
        hasEstGravity = false
        hasStableGravity = false
    }

    fun snapshot(): HardwareSensorSnapshot {
        val intent = try {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Throwable) {
            null
        }
        val present = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: true
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 80
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
        val tempC = tempTenths / 10f
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val realisticLiIonVoltage = voltageMv <= 0 || voltageMv in 2500..4900
        val hasValidVoltage = voltageMv in 2500..4900
        val hasRealBattery = present && level >= 0 && tempTenths in 50..800 && realisticLiIonVoltage &&
            (voltageMv <= 0 || hasValidVoltage)
        val now = System.currentTimeMillis()
        val recentHarsh = harshBrakeAtMs > 0L && (now - harshBrakeAtMs) <= 20_000L

        return HardwareSensorSnapshot(
            vehicleMovingByAccel = movingNow,
            harshBrakingRecent = recentHarsh,
            batteryTempC = tempC,
            batteryPercent = pct,
            isCharging = plugged != 0,
            hasRealBattery = hasRealBattery
        )
    }

    private fun markOrientationShift(now: Long) {
        lastOrientationShiftMs = now
        brakeStreakCount = 0
        brakeStreakStartMs = 0L
        motionSinceMs = 0L
    }

    private fun trackGravityShift(gx: Float, gy: Float, gz: Float, now: Long) {
        val norm = sqrt(gx * gx + gy * gy + gz * gz)
        if (norm < 3f) return
        val nx = gx / norm
        val ny = gy / norm
        val nz = gz / norm
        if (!hasStableGravity) {
            lastStableGravity[0] = nx
            lastStableGravity[1] = ny
            lastStableGravity[2] = nz
            hasStableGravity = true
            return
        }
        val dot = lastStableGravity[0] * nx + lastStableGravity[1] * ny + lastStableGravity[2] * nz
        if (dot < 0.985f) {
            // Device tilted/rotated (> ~10 deg): reset orientation baseline and lock out false brake triggers
            lastStableGravity[0] = nx
            lastStableGravity[1] = ny
            lastStableGravity[2] = nz
            markOrientationShift(now)
        } else {
            // Slowly adapt baseline to genuine road slope changes
            lastStableGravity[0] = 0.92f * lastStableGravity[0] + 0.08f * nx
            lastStableGravity[1] = 0.92f * lastStableGravity[1] + 0.08f * ny
            lastStableGravity[2] = 0.92f * lastStableGravity[2] + 0.08f * nz
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val v = event?.values ?: return
        if (v.size < 3) return
        val now = System.currentTimeMillis()

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val omega = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
                if (omega > 0.70f) {
                    // Rotating/tilting phone (> ~40 deg/s) is not level-chassis vehicle braking
                    markOrientationShift(now)
                }
                return
            }
            Sensor.TYPE_GRAVITY -> {
                trackGravityShift(v[0], v[1], v[2], now)
                return
            }
        }

        val linX: Float
        val linY: Float
        val linZ: Float
        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            linX = v[0]; linY = v[1]; linZ = v[2]
        } else {
            if (!hasEstGravity) {
                estGravity[0] = v[0]; estGravity[1] = v[1]; estGravity[2] = v[2]
                hasEstGravity = true
            } else {
                val alpha = 0.85f
                estGravity[0] = alpha * estGravity[0] + (1f - alpha) * v[0]
                estGravity[1] = alpha * estGravity[1] + (1f - alpha) * v[1]
                estGravity[2] = alpha * estGravity[2] + (1f - alpha) * v[2]
            }
            if (gravitySensor == null) {
                trackGravityShift(estGravity[0], estGravity[1], estGravity[2], now)
            }
            // If TYPE_LINEAR_ACCELERATION is also active, only use rawAccel for gravity tilt tracking
            if (linearAccel != null) return
            linX = v[0] - estGravity[0]
            linY = v[1] - estGravity[1]
            linZ = v[2] - estGravity[2]
        }

        val mag = sqrt(linX * linX + linY * linY + linZ * linZ)
        val orientationQuiet = lastOrientationShiftMs == 0L || (now - lastOrientationShiftMs) >= 4_000L

        if (!orientationQuiet) {
            lastAccelSampleMs = now
            return
        }

        // Sustained harsh braking (~6.8..28 m/s^2 across >= 3 samples spanning >= 350ms)
        if (mag in 6.8f..28.0f) {
            if (brakeStreakCount == 0 || (now - lastAccelSampleMs) > 600L) {
                brakeStreakCount = 1
                brakeStreakStartMs = now
            } else {
                brakeStreakCount += 1
            }
            if (brakeStreakCount >= 3 && (now - brakeStreakStartMs) >= 350L && (now - harshBrakeAtMs) >= 20_000L) {
                harshBrakeAtMs = now
                brakeStreakCount = 0
                brakeStreakStartMs = 0L
                onSensorAlertTrigger(snapshot())
                lastAccelSampleMs = now
                return
            }
        } else {
            brakeStreakCount = 0
            brakeStreakStartMs = 0L
        }
        lastAccelSampleMs = now

        // Sustained gentle vehicle vibration/acceleration (0.45 .. 4.2 m/s^2) for 6s
        if (mag in 0.45f..4.2f) {
            stillSinceMs = 0L
            if (motionSinceMs == 0L) motionSinceMs = now
            if (!movingNow && (now - motionSinceMs) >= 6_000L) {
                movingNow = true
                onSensorAlertTrigger(snapshot())
            }
        } else if (mag < 0.25f) {
            motionSinceMs = 0L
            if (stillSinceMs == 0L) stillSinceMs = now
            if (movingNow && (now - stillSinceMs) >= 25_000L) {
                movingNow = false
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { }
}
