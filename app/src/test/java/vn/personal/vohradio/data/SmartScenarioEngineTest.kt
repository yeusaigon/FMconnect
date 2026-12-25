package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        // Verify S059 routes directly to Voice settings (not Playback)
        val s059 = all.first { it.id == "S059" }
        assertEquals(ScenarioAction.OPEN_VOICE_SETTINGS, s059.action)
    }

    @Test
    fun firstLaunchDefaultRadioListeningIsCompletelySilentAcrossAllThreeModes() {
        for (mode in DeviceRunMode.entries) {
            val defaultFirstUse = LiveScenarioContext(
                deviceMode = mode,
                isOnline = true,
                isUnmeteredWifi = mode == DeviceRunMode.STANDALONE_PHONE,
                offlineFallbackEnabled = true,
                hasMusicPermission = false,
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
        val stationaryPhoneTilt = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            sensorVehicleMoving = true,
            harshBrakingRecent = true,
            speedKmh = 0
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(stationaryPhoneTilt) { true })

        val foldableLandscapeShake = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            isCarLandscape = true,
            isWideScreen = true,
            sensorVehicleMoving = true,
            harshBrakingRecent = true,
            speedKmh = 0
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(foldableLandscapeShake) { true })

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

        // Dashcam Wi-Fi at t=6s must NOT misclassify as S001; waits until t>=8s to fire S002
        val dashcamEarly = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            isOnline = false,
            offlineSeconds = 6,
            isPhantomNetwork = true,
            phantomNetworkSeconds = 6,
            isPlayingRadio = true
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(dashcamEarly) { true })

        val dashcamConfirmed = dashcamEarly.copy(offlineSeconds = 9, phantomNetworkSeconds = 9)
        assertEquals("S002", SmartScenarioEngine.evaluateLiveContext(dashcamConfirmed) { true }?.id)

        // Phone Bluetooth Auto-Play enabled without car selected -> S051, missing BT perm -> S052
        val btNeedsCar = LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE,
            bluetoothEnabled = true,
            hasBluetoothDevice = false,
            appUptimeSeconds = 30L
        )
        assertEquals("S051", SmartScenarioEngine.evaluateLiveContext(btNeedsCar) { true }?.id)
        assertEquals(
            "S052",
            SmartScenarioEngine.evaluateLiveContext(btNeedsCar.copy(missingBluetoothConnectPermission = true)) { true }?.id
        )
    }

    @Test
    fun isolatesWirelessAndroidAutoProjectionProperly() {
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

        val hotAutoWifiPhone = autoWifiCruising.copy(batteryTempC = 46.2f, hasRealBattery = true)
        assertEquals("S083", SmartScenarioEngine.evaluateLiveContext(hotAutoWifiPhone) { true }?.id)

        val lowBattAutoWifiPhone = autoWifiCruising.copy(batteryPercent = 12, isCharging = false, hasRealBattery = true)
        assertEquals("S082", SmartScenarioEngine.evaluateLiveContext(lowBattAutoWifiPhone) { true }?.id)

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
        val fakeBatteryHeadUnit = LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
            hasRealBattery = true,
            batteryPercent = 5,
            batteryTempC = 49.0f,
            isCharging = false,
            bluetoothEnabled = true,
            hasBluetoothDevice = false,
            appUptimeSeconds = 30L
        )
        assertNull(SmartScenarioEngine.evaluateLiveContext(fakeBatteryHeadUnit) { true })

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

        val headUnitLongDrive = LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
            sensorVehicleMoving = true,
            continuousDriveMinutes = 125,
            restLimitMinutes = 120
        )
        assertEquals("S013", SmartScenarioEngine.evaluateLiveContext(headUnitLongDrive) { true }?.id)
    }

    @Test
    fun verifiesEveryLiveContextAndDiscreteEventScenarioPrecisely() {
        // Every remaining LIVE_CONTEXT scenario triggers accurately in its exact intended condition
        // S004: online after outage rescue when voice notice is off
        assertEquals("S004", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isOnline = true, switchedToOfflineByRescue = true, isPlayingLocalMusic = true, radioBackMode = "off"
        )) { true }?.id)

        // S005: stationary home broadband Wi-Fi while actively listening to Podcast
        assertEquals("S005", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE, isOnline = true, isUnmeteredWifi = true,
            isPlayingPodcast = true, podcastCachedCount = 0, podcastWifiAutoCacheEnabled = false, appUptimeSeconds = 40L
        )) { true }?.id)

        // S006: online stream server errors >= 2
        assertEquals("S006", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isOnline = true, streamErrorCount = 2, isPlayingRadio = true
        )) { true }?.id)

        // S008: offline parked while listening to uncached Podcast
        assertEquals("S008", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isOnline = false, offlineSeconds = 7, isPlayingPodcast = true, podcastWifiAutoCacheEnabled = false
        )) { true }?.id)

        // S011: GPS speed limit exceeded
        assertEquals("S011", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            speedHudEnabled = true, hasLocationPermission = true, speedKmh = 92, speedLimitKmh = 80, isOverSpeedLimit = true
        )) { true }?.id)

        // S012: Highway auto voice boost ONLY when EQ is manual off
        val hwCtx = LiveScenarioContext(
            speedHudEnabled = true, hasLocationPermission = true, speedKmh = 82, isHighway = true,
            highwayBoostEnabled = true, isEqManualOff = true
        )
        assertEquals("S012", SmartScenarioEngine.evaluateLiveContext(hwCtx) { true }?.id)
        assertNull(SmartScenarioEngine.evaluateLiveContext(hwCtx.copy(isEqManualOff = false)) { true })

        // S014: Speed HUD enabled without Location permission
        assertEquals("S014", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            speedHudEnabled = true, hasLocationPermission = false, appUptimeSeconds = 25L
        )) { true }?.id)

        // S016: Sustained slow urban rush-hour traffic (10 km/h)
        assertEquals("S016", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            speedHudEnabled = true, hasLocationPermission = true, speedKmh = 10, slowTrafficSustained = true,
            isRushHourNow = true, isPlayingRadio = true, currentStationId = "fm999mhz"
        )) { true }?.id)

        // S021: Night driving anti-glare tip (requires real cruising on phone)
        assertEquals("S021", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE, speedHudEnabled = true, hasLocationPermission = true,
            speedKmh = 35, isDarkAmbient = true, isNightDimEnabled = false
        )) { true }?.id)

        // S023: Late-night driving at 2 AM with verified motion
        assertEquals("S023", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE, speedHudEnabled = true, hasLocationPermission = true,
            speedKmh = 40, hourOfDay = 2, isPlayingRadio = true
        )) { true }?.id)

        // S032 & S034: Tet first 3 days & Lunar New Year's Eve when parked
        assertEquals("S032", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isTetFirst3Days = true, appUptimeSeconds = 25L
        )) { true }?.id)
        assertEquals("S034", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isNewYearsEve = true, appUptimeSeconds = 25L
        )) { true }?.id)

        // S043: Native Car UI with dock margin turned off
        assertEquals("S043", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT, isNativeCarUiMode = true, carDockMode = "off", appUptimeSeconds = 25L
        )) { true }?.id)

        // S059: Low voice volume on Direct Head-Unit only
        assertEquals("S059", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT, voicePromptsEnabled = true, voiceVolumePercent = 12, appUptimeSeconds = 25L
        )) { true }?.id)
        assertNull(SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            deviceMode = DeviceRunMode.STANDALONE_PHONE, voicePromptsEnabled = true, voiceVolumePercent = 12, appUptimeSeconds = 25L
        )) { true })

        // S068: Podcast cache >= 250 MB
        assertEquals("S068", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            podcastCacheBytes = 260L * 1024L * 1024L, appUptimeSeconds = 25L
        )) { true }?.id)

        // S071 & S072: Music tab missing permission or empty >= 3 min tracks
        assertEquals("S071", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isOnMusicTab = true, hasMusicPermission = false, appUptimeSeconds = 25L
        )) { true }?.id)
        assertEquals("S072", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isOnMusicTab = true, hasMusicPermission = true, localTracksCount = 0, appUptimeSeconds = 25L
        )) { true }?.id)

        // S077: Switched to offline music by outage rescue
        assertEquals("S077", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isOnline = false, offlineSeconds = 7, switchedToOfflineByRescue = true, isPlayingLocalMusic = true
        )) { true }?.id)

        // S081: Sleep timer ending within 2 minutes
        assertEquals("S081", SmartScenarioEngine.evaluateLiveContext(LiveScenarioContext(
            isPlayingRadio = true, sleepTimerRemainingMin = 2, appUptimeSeconds = 25L
        )) { true }?.id)

        // All 8 DISCRETE_EVENT scenarios respect mode & moving guard, and all 64 SILENT_PROTECTION never fire
        val discrete = SmartScenarioEngine.allScenarios.filter { it.triggerKind == ScenarioTriggerKind.DISCRETE_EVENT }
        assertEquals(8, discrete.size)
        for (sc in discrete) {
            val allowedMode = sc.allowedModes.first()
            assertEquals(sc.id, SmartScenarioEngine.evaluateDiscreteEvent(sc.id, allowedMode, inVehicleMoving = false) { true }?.id)
            assertNull(SmartScenarioEngine.evaluateDiscreteEvent(sc.id, allowedMode, inVehicleMoving = true) { true })
        }
        val silent = SmartScenarioEngine.allScenarios.filter { it.triggerKind == ScenarioTriggerKind.SILENT_PROTECTION }
        assertEquals(64, silent.size)
        for (sc in silent) {
            for (m in DeviceRunMode.entries) {
                assertNull(SmartScenarioEngine.evaluateDiscreteEvent(sc.id, m, inVehicleMoving = false) { true })
            }
        }
    }

    @Test
    fun combinatorialThreeModeSafetyMatrixGuaranteesZeroCrossModeViolations() {
        val forbiddenOnHeadUnit = setOf("S082", "S083", "S051", "S052", "S005", "S044")
        val forbiddenOnAutoProj = setOf("S002", "S005", "S011", "S012", "S016", "S017", "S021", "S023", "S031", "S043", "S051", "S052", "S059")
        val forbiddenOnPhone = setOf("S031", "S043", "S059", "S044")

        val speeds = listOf(0, 12, 45, 95)
        val onlineStates = listOf(true, false)
        val phantomStates = listOf(false, true)
        val battLevels = listOf(10, 80)
        val temps = listOf(33f, 47f)

        var checkedCases = 0
        for (mode in DeviceRunMode.entries) {
            for (spd in speeds) {
                for (online in onlineStates) {
                    for (phantom in phantomStates) {
                        for (batt in battLevels) {
                            for (temp in temps) {
                                checkedCases++
                                val ctx = LiveScenarioContext(
                                    deviceMode = mode,
                                    isAutoWifiLink = mode == DeviceRunMode.ANDROID_AUTO_PROJECTION,
                                    isOnline = online,
                                    isPhantomNetwork = !online && phantom && mode != DeviceRunMode.ANDROID_AUTO_PROJECTION,
                                    isUnmeteredWifi = online && mode == DeviceRunMode.STANDALONE_PHONE,
                                    offlineSeconds = if (online) 0 else 10,
                                    phantomNetworkSeconds = if (!online && phantom) 10 else 0,
                                    speedHudEnabled = true,
                                    hasLocationPermission = true,
                                    speedKmh = spd,
                                    speedLimitKmh = 80,
                                    isOverSpeedLimit = spd > 80,
                                    isHighway = spd >= 75,
                                    slowTrafficSustained = spd in 6..22,
                                    recentPeakSpeedKmh = if (spd == 45) 65 else spd,
                                    recentSpeedDropKmh = if (spd == 45) 20 else 0,
                                    harshBrakingRecent = spd == 45,
                                    sensorVehicleMoving = spd >= 12,
                                    batteryPercent = batt,
                                    batteryTempC = temp,
                                    hasRealBattery = true,
                                    isCharging = false,
                                    isDarkAmbient = true,
                                    isNightDimEnabled = false,
                                    hourOfDay = 2,
                                    isRushHourNow = true,
                                    bluetoothEnabled = true,
                                    hasBluetoothDevice = false,
                                    isNativeCarUiMode = mode == DeviceRunMode.DIRECT_HEAD_UNIT,
                                    carDockMode = "off",
                                    voicePromptsEnabled = true,
                                    voiceVolumePercent = 10,
                                    isPlayingRadio = true,
                                    currentStationId = "fm999mhz",
                                    appUptimeSeconds = 40L
                                )

                                // Drain EVERY eligible scenario in priority order (not just the top 1!)
                                val firedIds = mutableSetOf<String>()
                                while (true) {
                                    val next = SmartScenarioEngine.evaluateLiveContext(ctx) { sc -> sc.id !in firedIds } ?: break
                                    assertEquals(ScenarioTriggerKind.LIVE_CONTEXT, next.triggerKind)
                                    assertTrue("${next.id} disallowed in $mode", mode in next.allowedModes)
                                    val moving = spd >= 10 || (mode == DeviceRunMode.DIRECT_HEAD_UNIT && ctx.sensorVehicleMoving)
                                    assertTrue("${next.id} unsafe while moving", !moving || next.allowWhileMoving)
                                    when (mode) {
                                        DeviceRunMode.DIRECT_HEAD_UNIT ->
                                            assertFalse("${next.id} leaked on DIRECT_HEAD_UNIT", next.id in forbiddenOnHeadUnit)
                                        DeviceRunMode.ANDROID_AUTO_PROJECTION ->
                                            assertFalse("${next.id} leaked on ANDROID_AUTO_PROJECTION", next.id in forbiddenOnAutoProj)
                                        DeviceRunMode.STANDALONE_PHONE ->
                                            assertFalse("${next.id} leaked on STANDALONE_PHONE", next.id in forbiddenOnPhone)
                                    }
                                    firedIds.add(next.id)
                                }
                            }
                        }
                    }
                }
            }
        }
        assertEquals(192, checkedCases)
    }
}
