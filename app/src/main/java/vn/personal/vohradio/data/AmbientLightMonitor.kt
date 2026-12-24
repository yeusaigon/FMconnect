package vn.personal.vohradio.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import java.util.Calendar
import java.util.TimeZone

/**
 * Hardware Ambient Light Sensor monitor (0 permissions required!).
 * Detects entering dark tunnels / underground garages / night driving (< 18 lux)
 * to engage warm windshield anti-glare automatically, with hysteresis (> 120 lux to disengage).
 * Rejects uncalibrated aftermarket head-unit dummy drivers stuck permanently at 0.0 lux during daytime.
 */
class AmbientLightMonitor(
    context: Context,
    private val onDarkEnvironmentChanged: (isDark: Boolean) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private var registered = false
    private var currentlyDark = false
    private var hasSeenPositiveLux = false
    private var darkSinceMs = 0L
    private var brightSinceMs = 0L

    fun hasSensor(): Boolean = lightSensor != null

    fun start() {
        if (registered || lightSensor == null || sensorManager == null) return
        registered = sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stop() {
        if (!registered || sensorManager == null) return
        try {
            sensorManager.unregisterListener(this)
        } catch (_: Throwable) { }
        registered = false
    }

    private fun isDaytimeHoursNow(): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return mins in (6 * 60 + 30)..(17 * 60 + 45)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val lux = event?.values?.firstOrNull() ?: return
        if (lux > 0.5f) {
            hasSeenPositiveLux = true
        }
        // Ignore dead 0.0 lux kernel stubs on aftermarket head-units during bright daytime until proven alive
        if (lux <= 0f && !hasSeenPositiveLux && isDaytimeHoursNow()) {
            return
        }
        val now = System.currentTimeMillis()
        if (lux < 18f) {
            brightSinceMs = 0L
            if (darkSinceMs == 0L) darkSinceMs = now
            if (!currentlyDark && now - darkSinceMs >= 2_500L) {
                currentlyDark = true
                onDarkEnvironmentChanged(true)
            }
        } else if (lux > 120f) {
            darkSinceMs = 0L
            if (brightSinceMs == 0L) brightSinceMs = now
            if (currentlyDark && now - brightSinceMs >= 3_500L) {
                currentlyDark = false
                onDarkEnvironmentChanged(false)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { }
}
