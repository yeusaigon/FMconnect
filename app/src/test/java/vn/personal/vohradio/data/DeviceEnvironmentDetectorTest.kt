package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceEnvironmentDetectorTest {

    @Test
    fun classifiesStandalonePhonesFoldablesAndTabletsAccurately() {
        // Regular portrait smartphone
        val phonePortrait = RawEnvironmentSignals(
            hasRealBattery = true,
            hasProximitySensor = true,
            supportsPortraitScreen = true,
            isLandscape = false,
            screenWidthDp = 392
        )
        assertEquals(DeviceRunMode.STANDALONE_PHONE, DeviceEnvironmentDetector.classifyMode(phonePortrait))

        // Foldable or Tablet rotated to wide landscape (must NOT be misclassified as a Car Head-Unit!)
        val foldableLandscape = RawEnvironmentSignals(
            hasRealBattery = true,
            hasProximitySensor = false,
            supportsPortraitScreen = true,
            isLandscape = true,
            screenWidthDp = 840
        )
        assertEquals(DeviceRunMode.STANDALONE_PHONE, DeviceEnvironmentDetector.classifyMode(foldableLandscape))
    }

    @Test
    fun classifiesWirelessAndWiredAndroidAutoProjectionFromPhone() {
        // MediaLibrarySession sees Gearhead connected on phone
        val gearheadSession = RawEnvironmentSignals(
            isAndroidAutoSessionConnected = true,
            hasRealBattery = true,
            screenWidthDp = 392
        )
        assertEquals(DeviceRunMode.ANDROID_AUTO_PROJECTION, DeviceEnvironmentDetector.classifyMode(gearheadSession))

        // AndroidX CarConnection ContentProvider reports PROJECTION (2)
        val carConnProjection = RawEnvironmentSignals(
            carConnectionState = DeviceEnvironmentDetector.CAR_CONNECTION_PROJECTION,
            hasRealBattery = true
        )
        assertEquals(DeviceRunMode.ANDROID_AUTO_PROJECTION, DeviceEnvironmentDetector.classifyMode(carConnProjection))

        assertTrue(DeviceEnvironmentDetector.isAndroidAutoHostPackage("com.google.android.projection.gearhead"))
        assertFalse(DeviceEnvironmentDetector.isAndroidAutoHostPackage("vn.personal.vohradio"))
    }

    @Test
    fun classifiesDirectAndroidCarHeadUnitsAcrossOemVariants() {
        // 1. Battery-less 12V car head-unit
        val noBatteryHeadUnit = RawEnvironmentSignals(
            hasRealBattery = false,
            isLandscape = true,
            screenWidthDp = 680
        )
        assertEquals(DeviceRunMode.DIRECT_HEAD_UNIT, DeviceEnvironmentDetector.classifyMode(noBatteryHeadUnit))

        // 2. Aftermarket Zestech / Gotech / Teyes / UIS7862 head-unit (even if kernel fakes a 100% battery)
        assertTrue(DeviceEnvironmentDetector.matchesKnownHeadUnitFingerprint("sprd uis7862 zestech z800 pro"))
        assertTrue(DeviceEnvironmentDetector.matchesKnownHeadUnitFingerprint("FYT teyes cc3 2k"))
        assertTrue(DeviceEnvironmentDetector.matchesKnownHeadUnitFingerprint("alps ac8227l_demo gotech"))
        assertFalse(DeviceEnvironmentDetector.matchesKnownHeadUnitFingerprint("samsung SM-S928B qcom"))

        val aftermarketFakeBattery = RawEnvironmentSignals(
            hasRealBattery = true,
            isKnownHeadUnitHardware = true,
            isLandscape = true,
            screenWidthDp = 640
        )
        assertEquals(DeviceRunMode.DIRECT_HEAD_UNIT, DeviceEnvironmentDetector.classifyMode(aftermarketFakeBattery))

        // 3. Native Android Automotive OS / Car UI Mode
        val nativeAutomotive = RawEnvironmentSignals(
            hasAutomotiveFeature = true,
            carConnectionState = DeviceEnvironmentDetector.CAR_CONNECTION_NATIVE
        )
        assertEquals(DeviceRunMode.DIRECT_HEAD_UNIT, DeviceEnvironmentDetector.classifyMode(nativeAutomotive))

        // 4. Fixed landscape embedded screen without portrait support or proximity sensor
        val embeddedScreen = RawEnvironmentSignals(
            hasRealBattery = true,
            hasProximitySensor = false,
            supportsPortraitScreen = false,
            isLandscape = true,
            screenWidthDp = 720
        )
        assertEquals(DeviceRunMode.DIRECT_HEAD_UNIT, DeviceEnvironmentDetector.classifyMode(embeddedScreen))
    }
}
