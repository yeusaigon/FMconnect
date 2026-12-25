package vn.personal.vohradio.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import java.util.Locale

/**
 * Distinguishes the 3 real-world operating modes of FM Connect so smart scenarios
 * never fire cross-device false alarms:
 * 1. [STANDALONE_PHONE] — Smartphone / Foldable / Tablet used standalone (handheld, desk, or phone mount + BT)
 * 2. [ANDROID_AUTO_PROJECTION] — Phone actively projecting to car screen via Wireless Auto Wi-Fi or USB cable
 * 3. [DIRECT_HEAD_UNIT] — APK installed & opened directly on an Android Car Head-Unit (Zestech, Gotech, Teyes, AAOS...)
 */
enum class DeviceRunMode {
    STANDALONE_PHONE,
    ANDROID_AUTO_PROJECTION,
    DIRECT_HEAD_UNIT
}

data class RawEnvironmentSignals(
    val hasAutomotiveFeature: Boolean = false,
    val carConnectionState: Int = 0,
    val isAndroidAutoSessionConnected: Boolean = false,
    val isCarUiModeType: Boolean = false,
    val hasRealBattery: Boolean = true,
    val isKnownHeadUnitHardware: Boolean = false,
    val hasProximitySensor: Boolean = true,
    val hasVibrator: Boolean = true,
    val supportsPortraitScreen: Boolean = true,
    val isLandscape: Boolean = false,
    val screenWidthDp: Int = 390,
    val screenHeightDp: Int = 844,
    val smallestScreenWidthDp: Int = 390
)

data class DeviceEnvironmentSnapshot(
    val mode: DeviceRunMode,
    val isAutoWifiLink: Boolean,
    val isNativeCarUiMode: Boolean,
    val isKnownHeadUnitHardware: Boolean,
    val hasValidatedInternet: Boolean,
    val hasRawNetworkTransport: Boolean,
    val isPhantomNetwork: Boolean,
    val isTrueUnmeteredWifi: Boolean
)

object DeviceEnvironmentDetector {

    const val CAR_CONNECTION_DISCONNECTED = 0
    const val CAR_CONNECTION_NATIVE = 1
    const val CAR_CONNECTION_PROJECTION = 2

    private val ANDROID_AUTO_HOST_PACKAGES = setOf(
        "com.google.android.projection.gearhead",
        "com.google.android.apps.automotive.templates.host",
        "com.google.android.carassistant"
    )

    private val HEAD_UNIT_HARDWARE_TOKENS = listOf(
        "zestech", "gotech", "teyes", "oledpro", "bravigo", "elliview",
        "kovar", "ownice", "winca", "flyaudio", "joying", "dasaita",
        "navipro", "safeview", "vietmap", "uis7862", "uis8581", "uis7870",
        "ums512", "sp9853", "8227l", "ac8227", "ac8257", "ts10", "ts18",
        "ts7", "ts9", "yt9216", "autochips", "fyt", "jacinto6",
        "mt8666", "mt8675", "topway", "xyauto", "duduos", "mekede",
        "navifly", "szchoiceway", "microntek", "ossuret", "atoto", "eonon", "xtrons"
    )

    private val HEAD_UNIT_LAUNCHER_KEYWORDS = listOf(
        "zlink", "tlink", "carlink", "carletter", "autokit", "carbit", "easyconn",
        "com.syu.", "com.fyt.", "com.xyauto.", "com.topway.", "com.tw.", "com.ts.",
        "com.hct.", "com.microntek.", "gooddriver", "canbus", "duduos", "com.nwd.",
        "com.jancar.", "com.szchoiceway."
    )

    private val HEAD_UNIT_MCU_PACKAGES = listOf(
        "com.syu.ms",
        "com.ts.main",
        "com.autochips.bluetooth",
        "cn.icar.launcher",
        "com.myway.car"
    )

    @Volatile
    private var cachedHeadUnitHwCheck: Boolean? = null

    fun isAndroidAutoHostPackage(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val normalized = pkg.lowercase(Locale.ROOT)
        return normalized in ANDROID_AUTO_HOST_PACKAGES ||
            normalized.startsWith("com.google.android.projection.")
    }

    /**
     * Pure deterministic mode classification — fully unit-tested across phones, foldables,
     * tablets, Auto Wi-Fi, Auto USB, aftermarket Chinese/VN Android head-units, and AAOS.
     */
    fun classifyMode(sig: RawEnvironmentSignals): DeviceRunMode {
        // 1. Smartphone projecting Android Auto (USB or Auto Wi-Fi) has a real battery and is not an embedded head-unit
        val projectingFromPhone = (sig.isAndroidAutoSessionConnected || sig.carConnectionState == CAR_CONNECTION_PROJECTION) &&
            sig.hasRealBattery &&
            !sig.hasAutomotiveFeature &&
            !sig.isKnownHeadUnitHardware
        if (projectingFromPhone) {
            return DeviceRunMode.ANDROID_AUTO_PROJECTION
        }

        // 2. Installed & running directly on an Android Car Head-Unit / AAOS
        val fixedEmbeddedCarScreen = sig.isLandscape &&
            sig.screenWidthDp >= 520 &&
            !sig.supportsPortraitScreen &&
            !sig.hasProximitySensor

        // Landscape dashboard head-unit (< 600dp height -> not a 10" sw600dp Tablet;
        // no proximity sensor & no vibrator -> not a Smartphone even if AOSP ROM fakes battery/portrait)
        val carHeadUnitSensorlessLandscape = sig.isLandscape &&
            sig.screenWidthDp >= 520 &&
            sig.screenHeightDp < 600 &&
            !sig.hasProximitySensor &&
            !sig.hasVibrator

        if (sig.hasAutomotiveFeature ||
            sig.carConnectionState == CAR_CONNECTION_NATIVE ||
            !sig.hasRealBattery ||
            sig.isKnownHeadUnitHardware ||
            sig.isCarUiModeType ||
            fixedEmbeddedCarScreen ||
            carHeadUnitSensorlessLandscape
        ) {
            return DeviceRunMode.DIRECT_HEAD_UNIT
        }

        // 3. Standalone Smartphone / Foldable / Tablet
        return DeviceRunMode.STANDALONE_PHONE
    }

    fun matchesKnownHeadUnitFingerprint(fingerprintText: String): Boolean {
        val low = fingerprintText.lowercase(Locale.ROOT)
        return HEAD_UNIT_HARDWARE_TOKENS.any { token -> low.contains(token) }
    }

    private fun isHeadUnitHardwareOrRom(context: Context): Boolean {
        cachedHeadUnitHwCheck?.let { return it }
        val fp = listOf(
            Build.MANUFACTURER,
            Build.BRAND,
            Build.MODEL,
            Build.DEVICE,
            Build.BOARD,
            Build.HARDWARE,
            Build.PRODUCT
        ).joinToString(" ")
        if (matchesKnownHeadUnitFingerprint(fp)) {
            cachedHeadUnitHwCheck = true
            return true
        }
        val pm = context.packageManager
        val hasMcuPkg = HEAD_UNIT_MCU_PACKAGES.any { pkg ->
            try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0) != null
            } catch (_: Throwable) {
                false
            }
        }
        if (hasMcuPkg) {
            cachedHeadUnitHwCheck = true
            return true
        }
        // On Android 11+ (targetSdk 35), <queries> MAIN+LAUNCHER lets us detect CarLink/ZLink/MCU apps reliably
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val hasHeadUnitLauncherApp = try {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            resolved.any { ri ->
                val pkg = ri.activityInfo?.packageName?.lowercase(Locale.ROOT).orEmpty()
                HEAD_UNIT_LAUNCHER_KEYWORDS.any { kw -> pkg.contains(kw) }
            }
        } catch (_: Throwable) {
            false
        }
        cachedHeadUnitHwCheck = hasHeadUnitLauncherApp
        return hasHeadUnitLauncherApp
    }

    /**
     * Queries official AndroidX CarConnection ContentProvider without requiring extra dependencies.
     * Returns 0 (disconnected), 1 (native AAOS), or 2 (Android Auto phone projection).
     */
    private fun queryCarConnectionState(context: Context): Int {
        val uri = Uri.parse("content://androidx.car.app.connection")
        return try {
            context.contentResolver.query(
                uri,
                arrayOf("CarConnectionState"),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex("CarConnectionState")
                    if (idx >= 0) cursor.getInt(idx) else CAR_CONNECTION_DISCONNECTED
                } else {
                    CAR_CONNECTION_DISCONNECTED
                }
            } ?: CAR_CONNECTION_DISCONNECTED
        } catch (_: Throwable) {
            CAR_CONNECTION_DISCONNECTED
        }
    }

    fun detect(
        context: Context,
        hasRealBattery: Boolean,
        isAndroidAutoSessionConnected: Boolean
    ): DeviceEnvironmentSnapshot {
        val cfg = context.resources.configuration
        val pm = context.packageManager
        val hasAutoFeature = try {
            pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        } catch (_: Throwable) {
            false
        }
        val supportsPortrait = try {
            pm.hasSystemFeature(PackageManager.FEATURE_SCREEN_PORTRAIT)
        } catch (_: Throwable) {
            true
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasProximity = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
        val hasVibrator = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.hasVibrator() == true
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.hasVibrator() == true
            }
        } catch (_: Throwable) {
            true
        }
        val uiModeCar = (cfg.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_CAR
        val carConnState = queryCarConnectionState(context)
        val knownHeadUnit = isHeadUnitHardwareOrRom(context)

        val mode = classifyMode(
            RawEnvironmentSignals(
                hasAutomotiveFeature = hasAutoFeature,
                carConnectionState = carConnState,
                isAndroidAutoSessionConnected = isAndroidAutoSessionConnected,
                isCarUiModeType = uiModeCar,
                hasRealBattery = hasRealBattery,
                isKnownHeadUnitHardware = knownHeadUnit,
                hasProximitySensor = hasProximity,
                hasVibrator = hasVibrator,
                supportsPortraitScreen = supportsPortrait,
                isLandscape = cfg.screenWidthDp > cfg.screenHeightDp,
                screenWidthDp = cfg.screenWidthDp,
                screenHeightDp = cfg.screenHeightDp,
                smallestScreenWidthDp = cfg.smallestScreenWidthDp
            )
        )

        val battIntent = try {
            context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Throwable) {
            null
        }
        val plugged = battIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isUsbPlugged = (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val activeCaps = activeNet?.let {
            try { cm.getNetworkCapabilities(it) } catch (_: Throwable) { null }
        }
        val hasRawTransport = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val hasValidated = hasRawTransport &&
            activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val activeIsWifi = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val notMetered = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
        val tempNotMetered = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED) == true

        val anyWifiNetworkConnected = try {
            @Suppress("DEPRECATION")
            cm?.allNetworks?.any { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            } == true
        } catch (_: Throwable) {
            activeIsWifi
        }

        val isAutoWifiLink = mode == DeviceRunMode.ANDROID_AUTO_PROJECTION &&
            (!isUsbPlugged || anyWifiNetworkConnected)

        // Do not confuse Wireless Android Auto's local car Wi-Fi link with a captive/phantom Wi-Fi router
        val isPhantomNetwork = hasRawTransport && !hasValidated && !isAutoWifiLink
        val isTrueUnmeteredWifi = hasValidated &&
            activeIsWifi &&
            notMetered &&
            !tempNotMetered &&
            mode == DeviceRunMode.STANDALONE_PHONE

        return DeviceEnvironmentSnapshot(
            mode = mode,
            isAutoWifiLink = isAutoWifiLink,
            isNativeCarUiMode = uiModeCar || hasAutoFeature,
            isKnownHeadUnitHardware = knownHeadUnit,
            hasValidatedInternet = hasValidated,
            hasRawNetworkTransport = hasRawTransport,
            isPhantomNetwork = isPhantomNetwork,
            isTrueUnmeteredWifi = isTrueUnmeteredWifi
        )
    }
}
