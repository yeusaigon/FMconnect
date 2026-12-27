package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveCaptionPolicyTest {

    @Test
    fun enforcesStrictPhoneOnlyAndInternationalOnlyEligibility() {
        // Eligible only on Standalone Phone (portrait, foldable, phone landscape) + International station
        assertTrue(LiveCaptionPolicy.isDeviceEligibleForCaptions(DeviceRunMode.STANDALONE_PHONE, UiPostureMode.PHONE_PORTRAIT, false))
        assertTrue(LiveCaptionPolicy.isDeviceEligibleForCaptions(DeviceRunMode.STANDALONE_PHONE, UiPostureMode.PHONE_LANDSCAPE, false))
        assertTrue(LiveCaptionPolicy.isDeviceEligibleForCaptions(DeviceRunMode.STANDALONE_PHONE, UiPostureMode.FOLDABLE_DUAL_PANE, false))

        // Blocked completely on Car Head-Units and Android Auto projection
        assertFalse(LiveCaptionPolicy.isDeviceEligibleForCaptions(DeviceRunMode.DIRECT_HEAD_UNIT, UiPostureMode.CAR_HEAD_UNIT_COCKPIT, true))
        assertFalse(LiveCaptionPolicy.isDeviceEligibleForCaptions(DeviceRunMode.ANDROID_AUTO_PROJECTION, UiPostureMode.PHONE_PORTRAIT, false))
        assertFalse(LiveCaptionPolicy.isDeviceEligibleForCaptions(DeviceRunMode.STANDALONE_PHONE, UiPostureMode.PHONE_LANDSCAPE, true))

        // Station eligibility: International only (BBC etc.), never VN/Podcast/Offline
        assertTrue(LiveCaptionPolicy.isStationEligibleForCaptions("intl_bbc"))
        assertTrue(LiveCaptionPolicy.isStationEligibleForCaptions("intl_fip"))
        assertFalse(LiveCaptionPolicy.isStationEligibleForCaptions("fm999mhz"))
        assertFalse(LiveCaptionPolicy.isStationEligibleForCaptions("vovgthcm"))
        assertFalse(LiveCaptionPolicy.isStationEligibleForCaptions("local_track_1"))
        assertFalse(LiveCaptionPolicy.isStationEligibleForCaptions("pod_vnexpress_1"))
    }

    @Test
    fun rollingSubtitleWindowTrimsCleanlyAtWordBoundaries() {
        val shortText = LiveCaptionPolicy.formatRollingSubtitleWindow(
            finalSentences = listOf("Good morning from London."),
            activePartial = "Today top news"
        )
        assertEquals("Good morning from London. Today top news", shortText)

        val longText = LiveCaptionPolicy.formatRollingSubtitleWindow(
            finalSentences = listOf(
                "Leaders gathered in Geneva today to discuss clean energy transition targets across Asia and Europe",
                "while market analysts closely watched central bank rate signals ahead of next quarter."
            ),
            activePartial = "Reporters say talks continue",
            maxChars = 90
        )
        assertTrue(longText.startsWith("…"))
        assertTrue(longText.length <= 92)
        assertTrue(longText.endsWith("Reporters say talks continue"))
    }

    @Test
    fun translationTriggerBalancesLiveResponsivenessAndDebounce() {
        assertTrue(LiveCaptionPolicy.shouldTriggerTranslation("Hello world", "", 0L, 1_000L, isFinal = true))
        // Ignore tiny partial noise < 4 chars or duplicate
        assertFalse(LiveCaptionPolicy.shouldTriggerTranslation("hi", "", 0L, 2_000L, isFinal = false))
        assertFalse(LiveCaptionPolicy.shouldTriggerTranslation("Hello world", "Hello world", 1_000L, 5_000L, isFinal = false))
        // Debounce partials within 1500ms unless finalized
        assertFalse(LiveCaptionPolicy.shouldTriggerTranslation("Hello world today news", "Hello world", 1_000L, 2_000L, isFinal = false))
        assertTrue(LiveCaptionPolicy.shouldTriggerTranslation("Hello world today news from BBC", "Hello world", 1_000L, 2_600L, isFinal = false))
    }

    @Test
    fun preventsZipSlipPathTraversalDuringModelExtraction() {
        val root = File("/tmp/fm_connect_test_model")
        assertNotNull(LiveCaptionPolicy.resolveSafeZipEntryFile(root, "am/final.mdl"))
        assertNull(LiveCaptionPolicy.resolveSafeZipEntryFile(root, "../../etc/passwd"))
        assertNull(LiveCaptionPolicy.resolveSafeZipEntryFile(root, "../outside.txt"))
        assertNull(LiveCaptionPolicy.resolveSafeZipEntryFile(root, ""))
    }
}
