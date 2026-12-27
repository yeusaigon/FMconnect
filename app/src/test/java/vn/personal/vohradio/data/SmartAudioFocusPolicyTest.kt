package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAudioFocusPolicyTest {

    @Test
    fun headphoneMapsDuckingDoesNotPauseRadioAndRestoresVolumeCleanly() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        val duck = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS_TRANSIENT_CAN_DUCK,
            nowMs = 10_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true, lastNavGuidanceActiveAtMs = 10_000L)
        )
        assertEquals(FocusCommand.DUCK_VOLUME, duck.command)
        assertTrue(policy.userWantsPlayback)
        assertTrue(policy.isExternalDucking)
        assertFalse(policy.isPausedByFocus())
        assertTrue(policy.shouldSuppressAppVoicePrompts())

        val gain = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_GAIN,
            nowMs = 14_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot()
        )
        assertEquals(FocusCommand.RESTORE_VOLUME, gain.command)
        assertFalse(policy.isExternalDucking)
        assertTrue(policy.userWantsPlayback)
    }

    @Test
    fun headphoneMapsTransientLossResumesLiveRadioWithLiveEdgeRecovery() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        val pause = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS_TRANSIENT,
            nowMs = 20_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true, lastNavGuidanceActiveAtMs = 20_000L)
        )
        assertEquals(FocusCommand.PAUSE_KEEP_INTENT, pause.command)
        assertTrue(policy.userWantsPlayback)
        assertTrue(policy.isPausedByFocus())

        // 5 seconds later Google Maps finishes speaking -> FOCUS_GAIN returns
        val resume = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_GAIN,
            nowMs = 25_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot()
        )
        assertEquals(FocusCommand.RESUME_LIVE_EDGE, resume.command)
        assertFalse(policy.isPausedByFocus())
        assertTrue(policy.userWantsPlayback)
    }

    @Test
    fun bluetoothHeadphoneDroppedGainWatchdogAutoResumesAfterMapsFinishes() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS_TRANSIENT,
            nowMs = 10_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true, audioModeIsNormal = false)
        )

        // Maps still talking over BT SCO at 12s -> keep waiting
        val stillTalking = policy.onWatchdogTick(
            nowMs = 12_000L,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true, audioModeIsNormal = false)
        )
        assertEquals(FocusCommand.NONE, stillTalking.command)
        assertTrue(stillTalking.scheduleWatchdogCheckMs > 0L)

        // Maps finished at 14s, mode returned to normal -> start quiet debounce
        val quietStart = policy.onWatchdogTick(
            nowMs = 14_000L,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = false, audioModeIsNormal = true)
        )
        assertEquals(FocusCommand.NONE, quietStart.command)

        // After 1.6s quiet debounce (15.6s) -> auto-resumes live radio & re-requests focus!
        val autoResume = policy.onWatchdogTick(
            nowMs = 15_600L,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = false, audioModeIsNormal = true)
        )
        assertEquals(FocusCommand.RESUME_LIVE_EDGE, autoResume.command)
        assertTrue(autoResume.requestFocusBeforeResume)
        assertFalse(policy.isPausedByFocus())
    }

    @Test
    fun roguePermanentFocusLossDuringActiveNavigationAutoResumesOnceMapsFinishes() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        val loss = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS,
            nowMs = 30_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true, lastNavGuidanceActiveAtMs = 30_000L)
        )
        assertEquals(FocusCommand.PAUSE_KEEP_INTENT, loss.command)
        assertEquals(FocusPauseReason.NAVIGATION_LOSS, policy.pauseReason)
        assertTrue(policy.userWantsPlayback)

        // Maps ends at 34s -> quiet debounce starts
        policy.onWatchdogTick(34_000L, isLiveRadio = true, ext = ExternalAudioSnapshot())
        // 1s later at 35s -> auto-resumes radio cleanly!
        val resume = policy.onWatchdogTick(35_000L, isLiveRadio = true, ext = ExternalAudioSnapshot())
        assertEquals(FocusCommand.RESUME_LIVE_EDGE, resume.command)
        assertTrue(resume.requestFocusBeforeResume)
    }

    @Test
    fun youtubeOrSpotifyFocusLossYieldsPermanentlyAndNeverHijacks() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        val loss = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS,
            nowMs = 50_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(otherMediaOrGameActive = true)
        )
        assertEquals(FocusCommand.STOP_CLEAR_INTENT, loss.command)
        assertFalse(policy.userWantsPlayback)
        assertFalse(policy.isPausedByFocus())

        // Even later ticks or FOCUS_GAIN never hijack back
        assertEquals(FocusCommand.NONE, policy.onWatchdogTick(55_000L, true, ExternalAudioSnapshot()).command)
        assertEquals(
            FocusCommand.NONE,
            policy.onAudioFocusChange(SmartAudioFocusPolicy.FOCUS_GAIN, 56_000L, false, true, ExternalAudioSnapshot()).command
        )
    }

    @Test
    fun headphoneUnplugBecomingNoisyStopsCleanlyAndNeverBlastsSpeaker() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        val noisy = policy.onAudioBecomingNoisy()
        assertEquals(FocusCommand.STOP_CLEAR_INTENT, noisy.command)
        assertFalse(policy.userWantsPlayback)
        assertFalse(policy.isPausedByFocus())
    }

    @Test
    fun explicitUserPauseDuringMapsCancelsAutoResume() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS_TRANSIENT,
            nowMs = 10_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true)
        )
        policy.onUserExplicitPauseOrStop()

        val gain = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_GAIN,
            nowMs = 14_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot()
        )
        assertEquals(FocusCommand.NONE, gain.command)
        assertFalse(policy.userWantsPlayback)
    }

    @Test
    fun offlineMusicOrPodcastResumesExactPositionNotLiveEdge() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS_TRANSIENT,
            nowMs = 10_000L,
            pauseOnNavigation = true,
            isLiveRadio = false,
            ext = ExternalAudioSnapshot(navGuidanceActive = true)
        )
        val resume = policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_GAIN,
            nowMs = 20_000L,
            pauseOnNavigation = true,
            isLiveRadio = false,
            ext = ExternalAudioSnapshot()
        )
        assertEquals(FocusCommand.RESUME_EXACT, resume.command)
    }

    @Test
    fun stuckDuckingWithoutGainRestoresVolumeAfterQuietDebounce() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS_TRANSIENT_CAN_DUCK,
            nowMs = 1_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true)
        )
        assertTrue(policy.isExternalDucking)

        policy.onWatchdogTick(4_000L, isLiveRadio = true, ext = ExternalAudioSnapshot())
        val restored = policy.onWatchdogTick(6_500L, isLiveRadio = true, ext = ExternalAudioSnapshot())
        assertEquals(FocusCommand.RESTORE_VOLUME, restored.command)
        assertFalse(policy.isExternalDucking)
    }

    @Test
    fun navigationLossSafetyCapPreventsStaleResumptionAfter45Seconds() {
        val policy = SmartAudioFocusPolicy()
        policy.onUserStartedPlayback()

        policy.onAudioFocusChange(
            focusChange = SmartAudioFocusPolicy.FOCUS_LOSS,
            nowMs = 10_000L,
            pauseOnNavigation = false,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true, lastNavGuidanceActiveAtMs = 10_000L)
        )
        val expired = policy.onWatchdogTick(
            nowMs = 56_000L,
            isLiveRadio = true,
            ext = ExternalAudioSnapshot(navGuidanceActive = true)
        )
        assertEquals(FocusCommand.STOP_CLEAR_INTENT, expired.command)
        assertFalse(policy.userWantsPlayback)
    }
}
