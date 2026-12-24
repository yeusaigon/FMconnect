package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartScenarioEngineTest {

    @Test
    fun containsExactly100UniqueCompleteBilingualScenariosWithValidContracts() {
        val all = SmartScenarioEngine.allScenarios
        assertEquals(100, all.size)
        assertEquals(100, all.map { it.id }.toSet().size)
        for (i in 1..100) {
            val expectedId = String.format("S%03d", i)
            val sc = all.firstOrNull { it.id == expectedId }
            assertNotNull("Missing scenario $expectedId", sc)
            assertTrue(sc!!.titleVi.isNotBlank())
            assertTrue(sc.titleEn.isNotBlank())
            assertTrue(sc.messageVi.isNotBlank())
            assertTrue(sc.messageEn.isNotBlank())
            assertTrue("Empty allowedModes on $expectedId", sc.allowedModes.isNotEmpty())
            assertTrue("Invalid cooldown on $expectedId", sc.cooldownMs > 0L)
            if (sc.action != ScenarioAction.NONE) {
                assertTrue("Missing Vi action label on $expectedId", !sc.actionLabelVi.isNullOrBlank())
                assertTrue("Missing En action label on $expectedId", !sc.actionLabelEn.isNullOrBlank())
            }
        }
        assertEquals(10, ScenarioCategory.entries.size)
        ScenarioCategory.entries.forEach { cat ->
            assertEquals(10, all.count { it.category == cat })
        }
    }

    @Test
    fun firstLaunchDefaultRadioListeningIsCompletelySilentAcrossAllThreeModes() {
        for (mode in DeviceRunMode.entries) {
            val defaultFirstUse = LiveScenarioContext(
                deviceMode = mode,
                isOnline = true,
                isUnmeteredWifi = mode == DeviceRunMode.STANDALONE_PHONE,
                offlineFallbackEnabled = true,
                hasMusicPermission = false, // New user has not visited Music tab yet
                isPlayingRadio = true,
                currentStationId = "fm999mhz",
                appUptimeSeconds = 60L
            )
            assertNull(
                "Unexpected nag on fresh install for mode=$mode",
                SmartScenarioEngine.evaluateLiveContext(defaultFirstUse) { true }
            )
        }
    }

    @Test
    fun enforcesDualSensorPhysicsForHarshBrakingAndBlocksIndoorOrPotholeFalseAlarms() {
        // 1. Stationary phone rotation / desk bump -> NULL
        val stationaryPhoneTilt = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            sensorVehicleMoving = true,
            harshBrakingRecent = true,
            speedKmh = 0
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(stationaryPhoneTilt) { true })

        // 2. Rotated foldable / tablet in landscape -> NULL
        val foldableLandscapeShake = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            isCarLandscape = true,
            isWideScreen = true,
            sensorVehicleMoving = true,
            harshBrakingRecent = true,
            speedKmh = 0
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(foldableLandscapeShake) { true })

        // 3. Driving at 55 km/h over a sharp pothole without actual speed drop -> NULL
        val potholeAtSpeed = LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
            speedHudEnabled = true,
            hasLocationPermission = true,
            speedKmh = 53,
            recentPeakSpeedKmh = 55,
            recentSpeedDropKmh = 2,
            sensorVehicleMoving = true,
            harshBrakingRecent = true
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(potholeAtSpeed) { true })

        // 4. Genuine hard braking: IMU deceleration + GPS velocity drop 54 -> 30 km/h (-24 km/h) -> S017
        val verifiedHardBrake = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            speedHudEnabled = true,
            hasLocationPermission = true,
            speedKmh = 30,
            recentPeakSpeedKmh = 54,
            recentSpeedDropKmh = 24,
            sensorVehicleMoving = true,
            harshBrakingRecent = true
        )
        assertEquals("S017", SmartScenarioEngine.evaluateLiveContext(verifiedHardBrake) { true }?.id)
    }

    @Test
    fun isolatesStandalonePhoneFromCarOnlyAlertsAndValidatesNetworkThresholds() {
        // Listening on phone at home for 3 hours at 2 AM in a dark room during rush hour -> ZERO driving alerts!
        val phoneAtHomeNight = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            speedKmh = 0,
            continuousDriveMinutes = 180,
            restLimitMinutes = 120,
            hourOfDay = 2,
            isDarkAmbient = true,
            isNightDimEnabled = false,
            isRushHourNow = true,
            isPlayingRadio = true,
            currentStationId = "fm999mhz"
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(phoneAtHomeNight) { true })

        // Brief 4s cellular tower switch -> debounced (NULL); sustained 7s tunnel loss -> S001
        val briefBlip = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            isOnline = false,
            offlineSeconds = 4,
            isPlayingRadio = true
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(briefBlip) { true })

        val realOutage = briefBlip.copy(offlineSeconds = 7)
        assertEquals("S001", SmartScenarioEngine.evaluateLiveContext(realOutage) { true }?.id)

        // Dashcam Wi-Fi without real internet for >= 8s -> S002
        val dashcamWifi = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            isOnline = false,
            isPhantomNetwork = true,
            phantomNetworkSeconds = 9,
            isPlayingRadio = true
        )
        assertEquals("S002", SmartScenarioEngine.evaluateLiveContext(dashcamWifi) { true }?.id)

        // Phone Bluetooth Auto-Play enabled without car selected -> S051
        val btNeedsCar = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            bluetoothEnabled = true,
            hasBluetoothDevice = false,
            appUptimeSeconds = 30L
        )
        assertEquals("S051", SmartScenarioEngine.evaluateLiveContext(btNeedsCar) { true }?.id)
    }

    @Test
    fun isolatesWirelessAndroidAutoProjectionProperly() {
        // Auto Wi-Fi never triggers phantom network (S002), Wi-Fi podcast prompt (S005), or redundant phone UI banners
        val autoWifiCruising = LiveScenarioContext(
            deviceMode = DeviceRunMode.ANDROID_AUTO_PROJECTION,
            isAutoWifiLink = true,
            isOnline = true,
            speedHudEnabled = true,
            hasLocationPermission = true,
            speedKmh = 95,
            speedLimitKmh = 80,
            isOverSpeedLimit = true,
            isHighway = true,
            isDarkAmbient = true,
            isNightDimEnabled = false,
            isPlayingPodcast = true,
            podcastCachedCount = 0
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(autoWifiCruising) { true })

        // Critical phone overheat (>= 45C) & unplugged low battery (< 15%) DO protect phone during Auto Wi-Fi!
        val hotAutoWifiPhone = autoWifiCruising.copy(batteryTempC = 46.2f, hasRealBattery = true)
        assertEquals("S083", SmartScenarioEngine.evaluateLiveContext(hotAutoWifiPhone) { true }?.id)

        val lowBattAutoWifiPhone = autoWifiCruising.copy(batteryPercent = 12, isCharging = false, hasRealBattery = true)
        assertEquals("S082", SmartScenarioEngine.evaluateLiveContext(lowBattAutoWifiPhone) { true }?.id)

        // Tunnel outage during Auto Wi-Fi: silent if offline music rescue is ready, alerts S001 if no local tracks!
        val autoOutageRescued = LiveScenarioContext(
            deviceMode = DeviceRunMode.ANDROID_AUTO_PROJECTION,
            isAutoWifiLink = true,
            isOnline = false,
            offlineSeconds = 8,
            isPlayingRadio = true,
            offlineFallbackEnabled = true,
            hasMusicPermission = true,
            localTracksCount = 12
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(autoOutageRescued) { true })

        val autoOutageUnrescued = autoOutageRescued.copy(localTracksCount = 0)
        assertEquals("S001", SmartScenarioEngine.evaluateLiveContext(autoOutageUnrescued) { true }?.id)

        // Discrete shortcut tap on phone during Auto Wi-Fi triggers S044 explanation, but never on Direct Head-Unit
        assertEquals(
            "S044",
            SmartScenarioEngine.evaluateDiscreteEvent("S044", DeviceRunMode.ANDROID_AUTO_PROJECTION, false) { true }?.id
        )
        assertNull(
            SmartScenarioEngine.evaluateDiscreteEvent("S044", DeviceRunMode.DIRECT_HEAD_UNIT, false) { true }
        )
    }

    @Test
    fun isolatesDirectAndroidCarHeadUnitFromFakeBatteryAndPhonePrompts() {
        // Aftermarket 12V Android head-unit with fake kernel battery values (5% / 49C) + BT toggle in backup -> NULL!
        val fakeBatteryHeadUnit = LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
            hasRealBattery = true, // Even if Chinese ROM fakes EXTRA_PRESENT=true!
            batteryPercent = 5,
            batteryTempC = 49.0f,
            isCharging = false,
            bluetoothEnabled = true,
            hasBluetoothDevice = false,
            appUptimeSeconds = 30L
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(fakeBatteryHeadUnit) { true })

        // Weekday rush hour on parked Direct Head-Unit suggests 91.0 (S031), but suppresses once moving!
        val headUnitRushParked = LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
            isCarLandscape = true,
            isRushHourNow = true,
            isPlayingRadio = true,
            currentStationId = "fm999mhz",
            sensorVehicleMoving = false,
            appUptimeSeconds = 25L
        )
        assertEquals("S031", SmartScenarioEngine.evaluateLiveContext(headUnitRushParked) { true }?.id)

        val headUnitRushMoving = headUnitRushParked.copy(sensorVehicleMoving = true)
        assertNotEquals("S031", SmartScenarioEngine.evaluateLiveContext(headUnitRushMoving) { true }?.id)

        // Long-drive rest reminder fires on Direct Head-Unit
        val headUnitLongDrive = LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
            sensorVehicleMoving = true,
            continuousDriveMinutes = 125,
            restLimitMinutes = 120
        )
        assertEquals("S013", SmartScenarioEngine.evaluateLiveContext(headUnitLongDrive) { true }?.id)
    }
}
