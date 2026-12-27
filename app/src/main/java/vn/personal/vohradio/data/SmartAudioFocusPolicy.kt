package vn.personal.vohradio.data

/**
 * Deterministic, pure Kotlin state machine governing Audio Focus interruptions
 * (Google Maps / Vietmap turn-by-turn navigation over wired/Bluetooth headphones,
 * phone/Zalo calls, Google Assistant, YouTube/Spotify takeover, and headphone unplug).
 *
 * Solves two notorious real-world Android/Samsung headphone bugs:
 * 1. Live HLS Radio stalling silently after a transient navigation pause (requires live-edge recovery).
 * 2. Bluetooth headphone navigation dropping AUDIOFOCUS_GAIN or sending permanent AUDIOFOCUS_LOSS
 *    while USAGE_ASSISTANCE_NAVIGATION_GUIDANCE is active — safely auto-resuming once navigation ends
 *    without ever hijacking intentional media apps (YouTube, Spotify, TikTok) or unplugged headphones.
 */
enum class FocusPauseReason {
    NONE,
    TRANSIENT_DUCK_PAUSE,
    TRANSIENT_LOSS,
    NAVIGATION_LOSS
}

data class ExternalAudioSnapshot(
    val navGuidanceActive: Boolean = false,
    val lastNavGuidanceActiveAtMs: Long = 0L,
    val voiceCallActive: Boolean = false,
    val otherMediaOrGameActive: Boolean = false,
    val audioModeIsNormal: Boolean = true
)

enum class FocusCommand {
    NONE,
    DUCK_VOLUME,
    RESTORE_VOLUME,
    PAUSE_KEEP_INTENT,
    STOP_CLEAR_INTENT,
    RESUME_EXACT,
    RESUME_LIVE_EDGE
}

data class FocusDecision(
    val command: FocusCommand = FocusCommand.NONE,
    val requestFocusBeforeResume: Boolean = false,
    val scheduleWatchdogCheckMs: Long = 0L
)

class SmartAudioFocusPolicy {

    var userWantsPlayback: Boolean = false
        private set

    var isExternalDucking: Boolean = false
        private set

    var pauseReason: FocusPauseReason = FocusPauseReason.NONE
        private set

    var focusLostAtMs: Long = 0L
        private set

    private var quietSinceMs: Long = 0L

    fun isPausedByFocus(): Boolean = pauseReason != FocusPauseReason.NONE

    fun shouldSuppressAppVoicePrompts(ext: ExternalAudioSnapshot = ExternalAudioSnapshot()): Boolean {
        return isExternalDucking || isPausedByFocus() || ext.navGuidanceActive || ext.voiceCallActive
    }

    fun onUserStartedPlayback() {
        userWantsPlayback = true
        isExternalDucking = false
        pauseReason = FocusPauseReason.NONE
        focusLostAtMs = 0L
        quietSinceMs = 0L
    }

    fun onUserExplicitPauseOrStop() {
        userWantsPlayback = false
        isExternalDucking = false
        pauseReason = FocusPauseReason.NONE
        focusLostAtMs = 0L
        quietSinceMs = 0L
    }

    /** Wired headphones unplugged or Bluetooth earbuds disconnected: never blast phone speakers. */
    fun onAudioBecomingNoisy(): FocusDecision {
        onUserExplicitPauseOrStop()
        return FocusDecision(command = FocusCommand.STOP_CLEAR_INTENT)
    }

    fun onAudioFocusChange(
        focusChange: Int,
        nowMs: Long,
        pauseOnNavigation: Boolean,
        isLiveRadio: Boolean,
        ext: ExternalAudioSnapshot
    ): FocusDecision {
        return when (focusChange) {
            FOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (!userWantsPlayback) return FocusDecision()
                if (pauseOnNavigation) {
                    isExternalDucking = false
                    pauseReason = FocusPauseReason.TRANSIENT_DUCK_PAUSE
                    focusLostAtMs = nowMs
                    quietSinceMs = 0L
                    FocusDecision(
                        command = FocusCommand.PAUSE_KEEP_INTENT,
                        scheduleWatchdogCheckMs = WATCHDOG_POLL_MS
                    )
                } else {
                    isExternalDucking = true
                    FocusDecision(
                        command = FocusCommand.DUCK_VOLUME,
                        scheduleWatchdogCheckMs = DUCK_WATCHDOG_POLL_MS
                    )
                }
            }

            FOCUS_LOSS_TRANSIENT -> {
                if (!userWantsPlayback) return FocusDecision()
                isExternalDucking = false
                pauseReason = FocusPauseReason.TRANSIENT_LOSS
                focusLostAtMs = nowMs
                quietSinceMs = 0L
                FocusDecision(
                    command = FocusCommand.PAUSE_KEEP_INTENT,
                    scheduleWatchdogCheckMs = WATCHDOG_POLL_MS
                )
            }

            FOCUS_LOSS -> {
                if (!userWantsPlayback) return FocusDecision()
                // Distinguish rogue navigation apps over BT headphones from genuine media apps (YouTube/Spotify)
                val navRecentlyActive = ext.navGuidanceActive ||
                    (ext.lastNavGuidanceActiveAtMs > 0L && (nowMs - ext.lastNavGuidanceActiveAtMs) <= NAV_RECENT_WINDOW_MS)
                if (navRecentlyActive && !ext.otherMediaOrGameActive) {
                    isExternalDucking = false
                    pauseReason = FocusPauseReason.NAVIGATION_LOSS
                    focusLostAtMs = nowMs
                    quietSinceMs = 0L
                    FocusDecision(
                        command = FocusCommand.PAUSE_KEEP_INTENT,
                        scheduleWatchdogCheckMs = WATCHDOG_POLL_MS
                    )
                } else {
                    onUserExplicitPauseOrStop()
                    FocusDecision(command = FocusCommand.STOP_CLEAR_INTENT)
                }
            }

            FOCUS_GAIN -> {
                val wasDucking = isExternalDucking
                val prevPause = pauseReason
                val pausedDurationMs = if (focusLostAtMs > 0L) (nowMs - focusLostAtMs).coerceAtLeast(0L) else 0L
                isExternalDucking = false
                pauseReason = FocusPauseReason.NONE
                focusLostAtMs = 0L
                quietSinceMs = 0L

                if (!userWantsPlayback) {
                    return if (wasDucking) FocusDecision(command = FocusCommand.RESTORE_VOLUME) else FocusDecision()
                }
                if (prevPause != FocusPauseReason.NONE) {
                    val needLiveEdge = isLiveRadio && pausedDurationMs >= LIVE_EDGE_RECOVERY_THRESHOLD_MS
                    FocusDecision(
                        command = if (needLiveEdge) FocusCommand.RESUME_LIVE_EDGE else FocusCommand.RESUME_EXACT
                    )
                } else if (wasDucking) {
                    FocusDecision(command = FocusCommand.RESTORE_VOLUME)
                } else {
                    FocusDecision()
                }
            }

            else -> FocusDecision()
        }
    }

    /**
     * Periodic watchdog called while ducked or paused by focus loss to recover cleanly when
     * Samsung/Android Bluetooth stacks drop AUDIOFOCUS_GAIN after Google Maps finishes speaking.
     */
    fun onWatchdogTick(
        nowMs: Long,
        isLiveRadio: Boolean,
        ext: ExternalAudioSnapshot
    ): FocusDecision {
        if (!userWantsPlayback) return FocusDecision()

        // 1. Stuck ducking guard (if Maps finished speaking over BT and dropped AUDIOFOCUS_GAIN)
        if (isExternalDucking) {
            if (ext.navGuidanceActive || ext.voiceCallActive) {
                quietSinceMs = 0L
                return FocusDecision(scheduleWatchdogCheckMs = DUCK_WATCHDOG_POLL_MS)
            }
            if (quietSinceMs == 0L) {
                quietSinceMs = nowMs
                return FocusDecision(scheduleWatchdogCheckMs = DUCK_WATCHDOG_POLL_MS)
            }
            return if (nowMs - quietSinceMs >= DUCK_RECOVERY_QUIET_MS) {
                isExternalDucking = false
                quietSinceMs = 0L
                FocusDecision(command = FocusCommand.RESTORE_VOLUME)
            } else {
                FocusDecision(scheduleWatchdogCheckMs = DUCK_WATCHDOG_POLL_MS)
            }
        }

        if (pauseReason == FocusPauseReason.NONE) return FocusDecision()

        // 2. If another media/game app took over in the meantime (YouTube/Spotify), yield cleanly forever!
        if (ext.otherMediaOrGameActive) {
            onUserExplicitPauseOrStop()
            return FocusDecision(command = FocusCommand.STOP_CLEAR_INTENT)
        }

        val elapsedSinceLoss = if (focusLostAtMs > 0L) (nowMs - focusLostAtMs).coerceAtLeast(0L) else 0L

        // 3. Bounded safety cap for NAVIGATION_LOSS so it never resurrects radio minutes later unexpectedly
        if (pauseReason == FocusPauseReason.NAVIGATION_LOSS && elapsedSinceLoss > MAX_NAV_LOSS_WAIT_MS) {
            onUserExplicitPauseOrStop()
            return FocusDecision(command = FocusCommand.STOP_CLEAR_INTENT)
        }

        // 4. While navigation, phone call, or BT SCO call-mode is still active, keep waiting quietly
        if (ext.navGuidanceActive || ext.voiceCallActive || !ext.audioModeIsNormal) {
            quietSinceMs = 0L
            return FocusDecision(scheduleWatchdogCheckMs = WATCHDOG_POLL_MS)
        }

        // 5. All external interruptions are quiet — wait debounce before auto-resuming
        val requiredQuietMs = when (pauseReason) {
            FocusPauseReason.NAVIGATION_LOSS -> NAV_QUIET_DEBOUNCE_MS
            FocusPauseReason.TRANSIENT_DUCK_PAUSE -> NAV_QUIET_DEBOUNCE_MS
            FocusPauseReason.TRANSIENT_LOSS -> TRANSIENT_QUIET_DEBOUNCE_MS
            FocusPauseReason.NONE -> return FocusDecision()
        }
        if (quietSinceMs == 0L) {
            quietSinceMs = nowMs
            return FocusDecision(scheduleWatchdogCheckMs = WATCHDOG_POLL_MS)
        }
        if (nowMs - quietSinceMs < requiredQuietMs) {
            return FocusDecision(scheduleWatchdogCheckMs = WATCHDOG_POLL_MS)
        }

        val needLiveEdge = isLiveRadio && elapsedSinceLoss >= LIVE_EDGE_RECOVERY_THRESHOLD_MS
        pauseReason = FocusPauseReason.NONE
        focusLostAtMs = 0L
        quietSinceMs = 0L
        return FocusDecision(
            command = if (needLiveEdge) FocusCommand.RESUME_LIVE_EDGE else FocusCommand.RESUME_EXACT,
            requestFocusBeforeResume = true
        )
    }

    companion object {
        // Mirror android.media.AudioManager constants so this policy stays 100% pure JVM testable
        const val FOCUS_GAIN = 1
        const val FOCUS_LOSS = -1
        const val FOCUS_LOSS_TRANSIENT = -2
        const val FOCUS_LOSS_TRANSIENT_CAN_DUCK = -3

        const val LIVE_EDGE_RECOVERY_THRESHOLD_MS = 2_500L
        const val NAV_RECENT_WINDOW_MS = 2_500L
        const val NAV_QUIET_DEBOUNCE_MS = 900L
        const val TRANSIENT_QUIET_DEBOUNCE_MS = 1_500L
        const val DUCK_RECOVERY_QUIET_MS = 2_200L
        const val MAX_NAV_LOSS_WAIT_MS = 45_000L
        const val WATCHDOG_POLL_MS = 500L
        const val DUCK_WATCHDOG_POLL_MS = 800L
    }
}
