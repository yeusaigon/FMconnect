package vn.personal.vohradio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.annotation.OptIn
import java.util.ArrayDeque
import java.util.Locale
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import vn.personal.vohradio.R
import vn.personal.vohradio.data.DeviceEnvironmentDetector
import vn.personal.vohradio.data.DeviceRunMode
import vn.personal.vohradio.data.ExternalAudioSnapshot
import vn.personal.vohradio.data.FocusCommand
import vn.personal.vohradio.data.FocusDecision
import vn.personal.vohradio.data.InternationalCatalog
import vn.personal.vohradio.data.DriverToolsRepository
import vn.personal.vohradio.data.LocalMusicRepository
import vn.personal.vohradio.data.LocalTrack
import vn.personal.vohradio.data.MorningWeatherService
import vn.personal.vohradio.data.PodcastRepository
import vn.personal.vohradio.data.RadioQueuePlanner
import vn.personal.vohradio.data.RadioQueueSyncMode
import vn.personal.vohradio.data.RadioStation
import vn.personal.vohradio.data.SmartAudioFocusPolicy
import vn.personal.vohradio.data.StationRepository
import vn.personal.vohradio.data.VoiceIntentParser
import vn.personal.vohradio.ui.MainActivity
import vn.personal.vohradio.widget.FMConnectWidgetProvider
import java.io.IOException
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class RadioPlaybackService : MediaLibraryService() {

    private lateinit var repository: StationRepository
    private lateinit var driverToolsRepo: DriverToolsRepository
    private lateinit var musicRepository: LocalMusicRepository
    private lateinit var podcastRepository: PodcastRepository
    private lateinit var player: ExoPlayer
    private lateinit var sessionPlayer: ForwardingPlayer
    private lateinit var voicePlayer: VoicePromptPlayer
    private val audioEnhancer = AudioEnhancerManager()
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var stations: List<RadioStation> = emptyList()
    private val internationalStations: List<RadioStation> = InternationalCatalog.stations
    @Volatile
    private var localTracks: List<LocalTrack> = emptyList()
    @Volatile
    private var isLocalQueueActive: Boolean = false
    @Volatile
    private var isPodcastQueueActive: Boolean = false
    private var isVoiceSpeaking: Boolean = false
    private var sleepFadeCap: Float = 1.0f
    private var audioManager: AudioManager? = null
    private var activeFocusRequest: AudioFocusRequest? = null
    private val audioFocusPolicy = SmartAudioFocusPolicy()
    private var internalFocusPauseInProgress: Boolean = false
    private var internalFocusResumeInProgress: Boolean = false
    @Volatile
    private var lastNavGuidanceSeenMs: Long = 0L
    @Volatile
    private var liveNavGuidanceActive: Boolean = false
    @Volatile
    private var liveExternalCallActive: Boolean = false
    @Volatile
    private var liveActiveMediaCount: Int = 0
    private var liveEndedRetryCount: Int = 0

    private fun currentEffectiveEqPreset(): String = repository.getAudioEqPreset()

    private fun applyPlayerVolume() {
        if (!::player.isInitialized) return
        val appDuck = if (isVoiceSpeaking) repository.getDuckVolumePercent() / 100f else 1.0f
        val navDuck = if (audioFocusPolicy.isExternalDucking) {
            minOf(repository.getDuckVolumePercent() / 100f, 0.22f)
        } else 1.0f
        player.volume = minOf(appDuck, navDuck, sleepFadeCap).coerceIn(0f, 1f)
    }

    private fun isLiveRadioActive(): Boolean = !isLocalQueueActive && !isPodcastQueueActive

    private fun isFocusPaused(): Boolean = audioFocusPolicy.isPausedByFocus()

    private fun snapshotExternalAudio(): ExternalAudioSnapshot {
        val am = audioManager
        val modeNormal = am == null || am.mode == AudioManager.MODE_NORMAL
        val ownMediaCount = (if (::player.isInitialized && player.isPlaying) 1 else 0) +
            (if (isVoiceSpeaking) 1 else 0)
        val otherMedia = liveActiveMediaCount > ownMediaCount
        return ExternalAudioSnapshot(
            navGuidanceActive = liveNavGuidanceActive,
            lastNavGuidanceActiveAtMs = lastNavGuidanceSeenMs,
            voiceCallActive = liveExternalCallActive || !modeNormal,
            otherMediaOrGameActive = otherMedia,
            audioModeIsNormal = modeNormal
        )
    }

    private val audioPlaybackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val list = configs ?: emptyList()
            var navNow = false
            var callNow = false
            var mediaCount = 0
            for (cfg in list) {
                val usage = cfg.audioAttributes.usage
                when (usage) {
                    android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE -> navNow = true
                    android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION,
                    android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING -> callNow = true
                    android.media.AudioAttributes.USAGE_MEDIA,
                    android.media.AudioAttributes.USAGE_GAME -> mediaCount++
                }
            }
            liveNavGuidanceActive = navNow
            if (navNow) lastNavGuidanceSeenMs = System.currentTimeMillis()
            liveExternalCallActive = callNow
            liveActiveMediaCount = mediaCount
            if (audioFocusPolicy.isPausedByFocus() || audioFocusPolicy.isExternalDucking) {
                mainHandler.post { runFocusWatchdogTick() }
            }
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        mainHandler.post {
            val ext = snapshotExternalAudio()
            val decision = audioFocusPolicy.onAudioFocusChange(
                focusChange = focusChange,
                nowMs = System.currentTimeMillis(),
                pauseOnNavigation = repository.isPauseOnNavigationEnabled(),
                isLiveRadio = isLiveRadioActive(),
                ext = ext
            )
            applyFocusDecision(decision)
        }
    }

    private val focusWatchdogRunnable = Runnable { runFocusWatchdogTick() }

    private fun runFocusWatchdogTick() {
        val decision = audioFocusPolicy.onWatchdogTick(
            nowMs = System.currentTimeMillis(),
            isLiveRadio = isLiveRadioActive(),
            ext = snapshotExternalAudio()
        )
        applyFocusDecision(decision)
    }

    private fun buildPlatformAudioAttributes(): android.media.AudioAttributes {
        val contentType = if (repository.isPauseOnNavigationEnabled()) {
            android.media.AudioAttributes.CONTENT_TYPE_SPEECH
        } else {
            android.media.AudioAttributes.CONTENT_TYPE_MUSIC
        }
        return android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(contentType)
            .build()
    }

    private fun requestAudioFocusForPlayback(requireImmediateGrant: Boolean = false): Boolean {
        val am = audioManager ?: return true
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(buildPlatformAudioAttributes())
            .setAcceptsDelayedFocusGain(true)
            .setWillPauseWhenDucked(repository.isPauseOnNavigationEnabled())
            .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
            .build()
        activeFocusRequest = req
        val res = try {
            am.requestAudioFocus(req)
        } catch (_: Throwable) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        return if (requireImmediateGrant) {
            res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED || res == AudioManager.AUDIOFOCUS_REQUEST_DELAYED
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        val req = activeFocusRequest ?: return
        try {
            am.abandonAudioFocusRequest(req)
        } catch (_: Throwable) { }
        activeFocusRequest = null
    }

    private fun syncFocusLiveFlags() {
        liveFocusPausedForNavOrCall = audioFocusPolicy.isPausedByFocus()
        liveUserWantsPlayback = audioFocusPolicy.userWantsPlayback
    }

    private fun applyFocusDecision(decision: FocusDecision) {
        mainHandler.removeCallbacks(focusWatchdogRunnable)
        syncFocusLiveFlags()
        if (!::player.isInitialized) return
        when (decision.command) {
            FocusCommand.DUCK_VOLUME, FocusCommand.RESTORE_VOLUME -> {
                applyPlayerVolume()
            }
            FocusCommand.PAUSE_KEEP_INTENT -> {
                voicePlayer.stopCurrent()
                internalFocusPauseInProgress = true
                player.pause()
                mainHandler.post { internalFocusPauseInProgress = false }
                pushWidgetUpdate(forcePlaying = false)
            }
            FocusCommand.STOP_CLEAR_INTENT -> {
                userWantsPlayback = false
                abandonAudioFocus()
                internalFocusPauseInProgress = true
                player.pause()
                mainHandler.post { internalFocusPauseInProgress = false }
                pushWidgetUpdate(forcePlaying = false)
            }
            FocusCommand.RESUME_LIVE_EDGE -> {
                if (!decision.requestFocusBeforeResume || requestAudioFocusForPlayback(requireImmediateGrant = true)) {
                    applyPlayerVolume()
                    internalFocusResumeInProgress = true
                    recoverLiveEdge()
                    mainHandler.post { internalFocusResumeInProgress = false }
                    pushWidgetUpdate()
                }
            }
            FocusCommand.RESUME_EXACT -> {
                if (!decision.requestFocusBeforeResume || requestAudioFocusForPlayback(requireImmediateGrant = true)) {
                    applyPlayerVolume()
                    internalFocusResumeInProgress = true
                    if (isLiveRadioActive() && player.playbackState != Player.STATE_READY) {
                        recoverLiveEdge()
                    } else {
                        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                            player.prepare()
                        }
                        player.play()
                    }
                    mainHandler.post { internalFocusResumeInProgress = false }
                    pushWidgetUpdate()
                }
            }
            FocusCommand.NONE -> Unit
        }
        if (decision.scheduleWatchdogCheckMs > 0L) {
            mainHandler.postDelayed(focusWatchdogRunnable, decision.scheduleWatchdogCheckMs)
        }
        syncFocusLiveFlags()
    }

    private fun applyPlaybackAudioParamsForActiveQueue() {
        if (!::player.isInitialized) return
        if (isPodcastQueueActive) {
            player.setPlaybackSpeed(repository.getPodcastSpeed())
            player.skipSilenceEnabled = repository.isPodcastSkipSilenceEnabled()
        } else {
            player.setPlaybackSpeed(1.0f)
            player.skipSilenceEnabled = false
        }
    }

    private fun isLocalMediaId(id: String?): Boolean = id?.startsWith("local_") == true
    private fun isPodcastMediaId(id: String?): Boolean = PodcastRepository.isPodcastId(id)
    private fun isCurrentlyLocalMusic(): Boolean = isLocalQueueActive

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var retryCount = 0
    private var userWantsPlayback = false
        set(value) {
            field = value
            liveUserWantsPlayback = value
        }
    private var connectivityManager: ConnectivityManager? = null
    private var lastAnnouncedStationId: String? = null

    // Feature 1: Long-drive AI rest reminder state
    private var continuousDriveMs = 0L
        set(value) {
            field = value
            liveContinuousDriveMinutes = (value / 60_000L).toInt()
        }
    private var pausedSinceMs = 0L
    private var lastRestThresholdMin = -1
    private var nextRestPromptMs = 0L
    private var lastHeartbeatMs = 0L

    // Feature 2: Auto signal recovery & smart offline fallback state
    private var bufferingStartedAtMs = 0L
    private var outageStartedAtMs = 0L
    private var announcedRetryForOutage = false
    private var lastFallbackSwitchMs = 0L
    private var localErrorStreak = 0
    private var switchedToOfflineDueToOutage = false
        set(value) {
            field = value
            liveSwitchedToOfflineByRescue = value
        }
    private var announcedRadioBackForOutage = false
    private var pendingAutoReturnRadio = false
    private var radioBackCheckScheduled = false
    private var offlineFallbackScheduled = false
    private var failedStationIdsInOutage = mutableSetOf<String>()
    private val playPauseTapTimes = ArrayDeque<Long>()
    private var lastSteeringToggleMs = 0L

    private val localPosSaverRunnable = object : Runnable {
        override fun run() {
            if (::player.isInitialized && (isLocalQueueActive || isPodcastQueueActive) && player.isPlaying) {
                persistCurrentMediaPosition()
                mainHandler.postDelayed(this, 5_000L)
            }
        }
    }

    private fun persistCurrentMediaPosition() {
        if (!::player.isInitialized || !repository.isSmartResumeEnabled()) return
        val id = player.currentMediaItem?.mediaId ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        if (isLocalQueueActive && isLocalMediaId(id)) {
            if (pos >= 1_000L) repository.saveLocalResumeState(id, pos)
        } else if (isPodcastQueueActive && isPodcastMediaId(id)) {
            val dur = player.duration.takeIf { it > 0L } ?: 0L
            podcastRepository.saveEpisodePositionMs(id, pos, dur)
        }
    }

    private fun persistCurrentLocalPosition() = persistCurrentMediaPosition()

    private fun cancelOfflineFallback() {
        offlineFallbackScheduled = false
        mainHandler.removeCallbacks(offlineMusicFallbackRunnable)
    }

    private fun cancelRadioBackCheck() {
        radioBackCheckScheduled = false
        mainHandler.removeCallbacks(radioBackCheckRunnable)
    }

    private fun coldOfflineDelayMs(): Long = repository.getOfflineFallbackDelaySec() * 1000L

    private fun midOutageDelayMs(): Long = (repository.getOfflineFallbackDelaySec() + 9) * 1000L

    private fun scheduleOfflineFallback(delayMs: Long) {
        if (!userWantsPlayback || isLocalQueueActive || !repository.isOfflineMusicFallbackEnabled()) return
        if (localTracks.isEmpty()) return
        if (offlineFallbackScheduled && delayMs >= midOutageDelayMs()) return
        offlineFallbackScheduled = true
        mainHandler.removeCallbacks(offlineMusicFallbackRunnable)
        mainHandler.postDelayed(offlineMusicFallbackRunnable, delayMs)
    }

    private fun triggerOfflineMusicFallback(ignoreInternetCheck: Boolean = false) {
        if (!::player.isInitialized || !userWantsPlayback || isLocalQueueActive) return
        if (!ignoreInternetCheck && hasActiveInternet()) return
        if (!repository.isOfflineMusicFallbackEnabled() || localTracks.isEmpty()) return
        switchedToOfflineDueToOutage = true
        announcedRadioBackForOutage = false
        pendingAutoReturnRadio = false
        failedStationIdsInOutage.clear()
        voicePlayer.playDriveClip(repository.getVoiceId(), "signal_offline_music.mp3")
        val useResume = repository.isSmartResumeEnabled()
        val savedId = if (useResume) repository.getLastLocalTrackId() else null
        val matchedTrack = localTracks.firstOrNull { it.id == savedId } ?: localTracks.first()
        val savedPos = if (useResume && matchedTrack.id == savedId) {
            repository.getLastLocalPositionMs().coerceIn(0L, (matchedTrack.durationMs - 3_000L).coerceAtLeast(0L))
        } else 0L
        playLocalMusicQueue(
            startTrackId = matchedTrack.id,
            useShuffle = repository.isMusicShuffleEnabled(),
            startPositionMs = savedPos
        )
    }

    private val radioBackCheckRunnable = Runnable {
        radioBackCheckScheduled = false
        if (!::player.isInitialized || !isLocalQueueActive || !switchedToOfflineDueToOutage) return@Runnable
        if (announcedRadioBackForOutage || !hasActiveInternet()) return@Runnable
        when (repository.getRadioBackMode()) {
            StationRepository.RADIO_BACK_VOICE -> {
                announcedRadioBackForOutage = true
                voicePlayer.playDriveClip(repository.getVoiceId(), "signal_radio_back.mp3")
            }
            StationRepository.RADIO_BACK_AUTO_AFTER_TRACK -> {
                announcedRadioBackForOutage = true
                pendingAutoReturnRadio = true
                voicePlayer.playDriveClip(repository.getVoiceId(), "signal_radio_back.mp3")
            }
        }
    }

    private fun scheduleRadioBackCheckIfNeeded() {
        if (!isLocalQueueActive || !switchedToOfflineDueToOutage || announcedRadioBackForOutage) return
        if (repository.getRadioBackMode() == StationRepository.RADIO_BACK_OFF) return
        if (radioBackCheckScheduled) return
        radioBackCheckScheduled = true
        mainHandler.postDelayed(radioBackCheckRunnable, 15_000L)
    }

    private val driveHeartbeatRunnable = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val dt = if (lastHeartbeatMs > 0L) (now - lastHeartbeatMs).coerceIn(0L, 60_000L) else 0L
            lastHeartbeatMs = now

            if (::player.isInitialized && player.isPlaying) {
                pausedSinceMs = 0L
                continuousDriveMs += dt
                val thresholdMin = repository.getRestReminderMinutes()
                if (thresholdMin != lastRestThresholdMin) {
                    lastRestThresholdMin = thresholdMin
                    nextRestPromptMs = thresholdMin * 60_000L
                }
                if (thresholdMin > 0 && continuousDriveMs >= nextRestPromptMs) {
                    if (isRealDrivingContextForVoiceRest() && !audioFocusPolicy.shouldSuppressAppVoicePrompts(snapshotExternalAudio())) {
                        voicePlayer.playRestReminder(repository.getVoiceId(), thresholdMin)
                    }
                    // Gentle follow-up every 30 minutes if still driving non-stop
                    nextRestPromptMs = continuousDriveMs + 30 * 60_000L
                }
            } else if (pausedSinceMs == 0L) {
                pausedSinceMs = now
            } else if (now - pausedSinceMs >= 10 * 60_000L) {
                // >= 10 min pause counts as a proper rest stop
                continuousDriveMs = 0L
                lastRestThresholdMin = -1
            }
            mainHandler.postDelayed(this, 30_000L)
        }
    }

    private val bufferingWatchdogRunnable = Runnable {
        if (::player.isInitialized && userWantsPlayback && !isFocusPaused() && !player.isPlaying && bufferingStartedAtMs > 0L) {
            handleStreamOutageStep(reason = "stall")
        }
    }

    private fun hasActiveInternet(): Boolean {
        val cm = connectivityManager ?: (getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        val hasNet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!repository.isValidateRealInternetEnabled()) return hasNet
        return hasNet && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private val offlineMusicFallbackRunnable = Runnable {
        offlineFallbackScheduled = false
        triggerOfflineMusicFallback(ignoreInternetCheck = false)
    }

    private fun handleStreamOutageStep(reason: String) {
        if (!userWantsPlayback || isLocalQueueActive) return
        if (!hasActiveInternet()) {
            // Truly offline (or unvalidated/captive Wi-Fi): switch fast to offline Music
            scheduleOfflineFallback(delayMs = if (reason == "cold_offline") coldOfflineDelayMs() else midOutageDelayMs())
            return
        }
        // Keep Podcasts on their own episode stream when internet is present (never hijack to 91.0 Radio)
        if (isPodcastQueueActive) {
            if (reason == "stall" || reason == "error") {
                mainHandler.postDelayed({
                    if (userWantsPlayback && isPodcastQueueActive && !player.isPlaying) {
                        player.prepare()
                        player.play()
                    }
                }, 4_000L)
            }
            return
        }
        val currentId = player.currentMediaItem?.mediaId ?: return
        failedStationIdsInOutage.add(currentId)
        // Fake/dead validated network: both independent CDNs failed -> escalate to offline Music!
        if (repository.isValidateRealInternetEnabled() &&
            failedStationIdsInOutage.size >= 2 &&
            repository.isOfflineMusicFallbackEnabled() &&
            localTracks.isNotEmpty()
        ) {
            triggerOfflineMusicFallback(ignoreInternetCheck = true)
            return
        }
        if (!repository.isAutoFallbackEnabled()) return
        val now = System.currentTimeMillis()
        if (outageStartedAtMs == 0L) outageStartedAtMs = now
        val elapsedMs = now - outageStartedAtMs

        if (!announcedRetryForOutage) {
            announcedRetryForOutage = true
            voicePlayer.playDriveClip(repository.getVoiceId(), "signal_retry.mp3")
            refreshMetadataAsync(notifyPlayer = true)
            mainHandler.postDelayed(bufferingWatchdogRunnable, 10_000L)
            return
        }

        // Only escalate to independent CDN fallback after >= 15s outage + 60s anti-ping-pong cooldown
        if (elapsedMs >= 15_000L && now - lastFallbackSwitchMs >= 60_000L) {
            val targetId = if (currentId == "vovgthcm") "fm999mhz" else "vovgthcm"
            val targetIdx = stations.indexOfFirst { it.id == targetId }
            if (targetIdx >= 0) {
                lastFallbackSwitchMs = now
                outageStartedAtMs = 0L
                announcedRetryForOutage = false
                lastAnnouncedStationId = targetId // avoid double voice announce
                val clip = if (targetId == "vovgthcm") "signal_fallback_910.mp3" else "signal_fallback_999.mp3"
                voicePlayer.playDriveClip(repository.getVoiceId(), clip)
                switchToRadioQueue(targetId, suppressVoiceAnnounce = true)
                notifyAutoBrowseChanged()
            }
        } else if (reason == "stall") {
            mainHandler.postDelayed(bufferingWatchdogRunnable, 6_000L)
        }
    }

    private val sleepFadeRunnable = object : Runnable {
        override fun run() {
            val endAt = repository.getSleepTimerEndAtMs()
            if (endAt <= 0L) {
                sleepFadeCap = 1.0f
                applyPlayerVolume()
                return
            }
            val remMs = endAt - System.currentTimeMillis()
            if (remMs <= 0L) {
                sleepFadeCap = 0f
                applyPlayerVolume()
                return
            }
            sleepFadeCap = if (repository.isSleepFadeOutEnabled()) {
                StationRepository.computeFadeOutVolume(remMs, 20_000L)
            } else 1.0f
            applyPlayerVolume()
            val nextDelay = if (remMs <= 22_000L) 450L else (remMs - 20_000L).coerceAtMost(5_000L)
            mainHandler.postDelayed(this, nextDelay)
        }
    }

    private val sleepTimerRunnable = Runnable {
        mainHandler.removeCallbacks(sleepFadeRunnable)
        userWantsPlayback = false
        persistCurrentMediaPosition()
        player.pause()
        sleepFadeCap = 1.0f
        applyPlayerVolume()
        repository.setSleepTimerMinutes(0)
        repository.setSleepTimerEndAtMs(0L)
        notifyAutoBrowseChanged()
        pushWidgetUpdate()
    }

    private val metadataRefreshRunnable = object : Runnable {
        override fun run() {
            refreshMetadataAsync(notifyPlayer = true)
            mainHandler.postDelayed(this, 5 * 60_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = StationRepository(this)
        driverToolsRepo = DriverToolsRepository(this)
        musicRepository = LocalMusicRepository(this)
        podcastRepository = PodcastRepository(this)
        stations = repository.loadConfig().stations
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        try {
            audioManager?.registerAudioPlaybackCallback(audioPlaybackCallback, mainHandler)
        } catch (_: Throwable) { }
        rescanLocalMusicAsync()
        refreshPodcastsAsync()

        voicePlayer = VoicePromptPlayer(
            context = this,
            volumeProvider = { repository.getVoiceVolumePercent() / 100f },
            onStartSpeaking = {
                mainHandler.post {
                    isVoiceSpeaking = true
                    applyPlayerVolume()
                }
            },
            onDoneSpeaking = {
                mainHandler.post {
                    isVoiceSpeaking = false
                    applyPlayerVolume()
                }
            }
        )

        player = buildResilientPlayer()
        audioEnhancer.attachSession(player.audioSessionId, currentEffectiveEqPreset())

        sessionPlayer = object : ForwardingPlayer(player) {
            override fun seekToNext() {
                seekToNextMediaItem()
            }

            override fun seekToNextMediaItem() {
                if (isLiveRadioActive()) {
                    stepUnifiedRadio(forward = true)
                } else {
                    super.seekToNextMediaItem()
                }
            }

            override fun seekToPrevious() {
                if (isLiveRadioActive()) {
                    stepUnifiedRadio(forward = false)
                } else {
                    super.seekToPrevious()
                }
            }

            override fun seekToPreviousMediaItem() {
                if (isLiveRadioActive()) {
                    stepUnifiedRadio(forward = false)
                } else {
                    super.seekToPreviousMediaItem()
                }
            }
        }

        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, sessionPlayer, libraryCallback)
            .setSessionActivity(launchIntent)
            .build()

        mediaLibrarySession?.setCustomLayout(buildCustomActions())

        val unifiedStations = buildUnifiedRadioStations()
        val unifiedItems = buildStationMediaItems(unifiedStations)
        val initialIndex = RadioQueuePlanner.indexOfStation(unifiedStations, resolveLastRadioStationId())
        lastAnnouncedStationId = unifiedStations.getOrNull(initialIndex)?.id
        player.shuffleModeEnabled = false
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.setMediaItems(unifiedItems, initialIndex, C.TIME_UNSET)

        registerNetworkCallback()
        // Restore or clean up persisted sleep timer countdown across process restarts
        val savedEndAt = repository.getSleepTimerEndAtMs()
        if (savedEndAt > 0L) {
            val remMs = savedEndAt - System.currentTimeMillis()
            if (remMs > 0L) {
                mainHandler.postDelayed(sleepTimerRunnable, remMs)
                mainHandler.post(sleepFadeRunnable)
            } else {
                repository.setSleepTimerMinutes(0)
                repository.setSleepTimerEndAtMs(0L)
            }
        }
        lastHeartbeatMs = System.currentTimeMillis()
        mainHandler.postDelayed(driveHeartbeatRunnable, 30_000L)
        mainHandler.post(metadataRefreshRunnable)
        pushWidgetUpdate()
    }

    private var lastWidgetSig: String = ""

    private fun pushWidgetUpdate(forcePlaying: Boolean? = null) {
        if (!::player.isInitialized) return
        val mediaId = player.currentMediaItem?.mediaId
        val isLocal = isLocalMediaId(mediaId)
        val playing = forcePlaying ?: player.isPlaying
        val meta = player.currentMediaItem?.mediaMetadata
        val state = if (isLocal) {
            val track = localTracks.firstOrNull { it.id == mediaId }
            val title = track?.title ?: meta?.title?.toString() ?: "Nhạc Offline"
            val artist = track?.artist ?: meta?.artist?.toString() ?: "Nhạc máy"
            val artUri = track?.albumArtUri ?: meta?.artworkUri?.toString()
            FMConnectWidgetProvider.WidgetState(
                mediaId = mediaId,
                title = title,
                subtitle = if (playing) "♪ $artist" else "Tạm dừng · $artist",
                isPlaying = playing,
                isLocal = true,
                accentHex = "#8B5CF6",
                artUri = artUri,
                badgeLabel = "MUSIC OFFLINE",
                compactTitle = title.take(12),
                compactSub = if (playing) "● Nhạc máy" else "Offline"
            )
        } else if (mediaId != null && isPodcastMediaId(mediaId)) {
            val ch = podcastRepository.channels.firstOrNull { mediaId.startsWith("pod_${it.id}_") }
            val ep = if (ch != null) podcastRepository.getCachedEpisodes(ch.id).firstOrNull { it.id == mediaId } else null
            FMConnectWidgetProvider.WidgetState(
                mediaId = mediaId,
                title = ep?.title ?: ch?.title ?: "Podcast",
                subtitle = if (playing) "● ${ch?.title ?: "Podcast"}" else "Tạm dừng · ${ch?.title ?: "Podcast"}",
                isPlaying = playing,
                isLocal = false,
                accentHex = ch?.color ?: "#7C3AED",
                artUri = null,
                badgeLabel = "PODCAST",
                compactTitle = FMConnectWidgetProvider.podcastMonogram(ch?.id),
                compactSub = if (playing) "● Podcast" else "Podcast"
            )
        } else {
            val allLive = stations + internationalStations
            val resolvedId = mediaId?.takeIf { id -> allLive.any { it.id == id } } ?: resolveLastRadioStationId()
            val station = allLive.firstOrNull { it.id == resolvedId }
            val isIntl = InternationalCatalog.isInternationalId(station?.id)
            val title = station?.title ?: "FM Connect"
            val unit = when (station?.id) {
                "am610khz" -> "AM"
                "vovgthcm" -> "HCM"
                else -> "MHz"
            }
            val sub = when {
                playing && !station?.liveProgram.isNullOrBlank() -> "● ${station?.liveProgram}"
                playing && isIntl -> "● Đang phát · 24/7"
                playing -> "● Đang phát · Chạm để mở"
                player.playbackState == Player.STATE_BUFFERING && userWantsPlayback -> "Đang kết nối..."
                station != null && isIntl -> station.subtitle
                station != null -> "Chạm ▶ để nghe ${station.freq}"
                else -> "Chạm để mở FM Connect"
            }
            FMConnectWidgetProvider.WidgetState(
                mediaId = station?.id,
                title = title,
                subtitle = sub,
                isPlaying = playing,
                isLocal = false,
                accentHex = station?.color ?: "#0A84FF",
                artUri = null,
                badgeLabel = when {
                    isIntl -> "RADIO 24/7"
                    station?.id == "am610khz" -> "AM LIVE"
                    station?.id == "vovgthcm" -> "GIAO THÔNG"
                    else -> "FM LIVE"
                },
                compactTitle = if (isIntl) FMConnectWidgetProvider.intlShortName(station?.id) else (station?.freq ?: "FM"),
                compactSub = when {
                    playing && isIntl -> "● 24/7"
                    isIntl -> "24/7"
                    playing -> "● $unit"
                    else -> unit
                }
            )
        }
        val sig = "${state.mediaId}|${state.title}|${state.subtitle}|${state.isPlaying}|${state.accentHex}|${state.artUri}|${state.badgeLabel}"
        if (sig != lastWidgetSig) {
            lastWidgetSig = sig
            FMConnectWidgetProvider.saveAndBroadcast(this, state)
        }
    }

    private fun isRealDrivingContextForVoiceRest(): Boolean {
        if (isAndroidAutoConnected || liveBtCarConnected) return true
        val battIntent = try {
            applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Throwable) {
            null
        }
        val present = battIntent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: true
        val level = battIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val tempTenths = battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
        val hasRealBattery = present && level >= 0 && tempTenths in 50..800
        val env = DeviceEnvironmentDetector.detect(
            context = this,
            hasRealBattery = hasRealBattery,
            isAndroidAutoSessionConnected = isAndroidAutoConnected
        )
        return env.mode != DeviceRunMode.STANDALONE_PHONE
    }

    private fun ensureWidgetForegroundNotification() {
        val channelId = "default_channel_id"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm != null && nm.getNotificationChannel(channelId) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "Phát thanh FM Connect",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val openIntent = PendingIntent.getActivity(
            this,
            901,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_tab_radio)
            .setContentTitle("FM Connect")
            .setContentText("Đang chuẩn bị phát thanh...")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
        try {
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, 1001, notif, fgType)
        } catch (_: Exception) { }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val act = intent?.action
        if (act == ACTION_BT_CAR_CONNECTED) {
            liveBtCarConnected = true
            ensureWidgetForegroundNotification()
            VehicleReminderNotifier.checkAndNotifyDue(this)
            val target = resolveLastRadioStationId()
            if (target != null) switchToRadioQueue(target)
            pushWidgetUpdate()
            return super.onStartCommand(intent, flags, startId)
        }
        if (act == ACTION_BT_CAR_DISCONNECTED) {
            liveBtCarConnected = false
            persistCurrentMediaPosition()
            userWantsPlayback = false
            if (::player.isInitialized && player.isPlaying) {
                player.pause()
                stopForeground(STOP_FOREGROUND_DETACH)
            }
            pushWidgetUpdate(forcePlaying = false)
            return super.onStartCommand(intent, flags, startId)
        }
        if (act == ACTION_WIDGET_TOGGLE_PLAY || act == ACTION_WIDGET_PREV || act == ACTION_WIDGET_NEXT) {
            ensureWidgetForegroundNotification()
            when (act) {
                ACTION_WIDGET_TOGGLE_PLAY -> {
                    if (player.isPlaying) {
                        userWantsPlayback = false
                        player.pause()
                        stopForeground(STOP_FOREGROUND_DETACH)
                    } else if (isLocalQueueActive && player.mediaItemCount > 0) {
                        userWantsPlayback = true
                        player.prepare()
                        player.play()
                    } else {
                        val targetId = resolveLastRadioStationId()
                        if (targetId != null) switchToRadioQueue(targetId)
                    }
                }
                ACTION_WIDGET_PREV -> {
                    if (player.mediaItemCount == 0) {
                        resolveLastRadioStationId()?.let { switchToRadioQueue(it) }
                    } else {
                        userWantsPlayback = true
                        sessionPlayer.seekToPreviousMediaItem()
                        if (!player.isPlaying) {
                            player.prepare()
                            player.play()
                        }
                    }
                }
                ACTION_WIDGET_NEXT -> {
                    if (player.mediaItemCount == 0) {
                        resolveLastRadioStationId()?.let { switchToRadioQueue(it) }
                    } else {
                        userWantsPlayback = true
                        sessionPlayer.seekToNextMediaItem()
                        if (!player.isPlaying) {
                            player.prepare()
                            player.play()
                        }
                    }
                }
            }
            pushWidgetUpdate()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun announceChannel(stationId: String?, prevStationId: String? = null) {
        if (!repository.isVoiceAnnounceEnabled() || stationId == null) return
        if (audioFocusPolicy.shouldSuppressAppVoicePrompts(snapshotExternalAudio())) return
        if (PodcastRepository.isPodcastId(stationId) || isLocalMediaId(stationId)) return
        if (InternationalCatalog.isInternationalId(stationId)) {
            if (RadioQueuePlanner.didCrossIntoInternational(prevStationId, stationId)) {
                val title = internationalStations.firstOrNull { it.id == stationId }?.title.orEmpty()
                val text = if (title.isNotBlank()) "Chuyển sang đài quốc tế, $title" else "Chuyển sang đài quốc tế"
                voicePlayer.speakDynamicText(text)
            }
            return
        }
        voicePlayer.playFrequency(repository.getVoiceId(), stationId)
    }

    private fun buildResilientPlayer(): ExoPlayer {
        val highStability = repository.isHighStabilityBuffer()
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (highStability) 25_000 else 15_000,
                if (highStability) 60_000 else 35_000,
                if (highStability) 1_400 else 900,
                if (highStability) 2_500 else 1_800
            )
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(10_000)
            .setUserAgent("FMConnectAuto/1.19")

        // Crucial: DefaultDataSource handles BOTH http/https radio AND content:// / file:// local music!
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val retryPolicy = object : DefaultLoadErrorHandlingPolicy() {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                if (isLocalQueueActive) return C.TIME_UNSET
                return if (loadErrorInfo.errorCount <= 3) 1_000L else 2_500L
            }

            override fun getMinimumLoadableRetryCount(dataType: Int): Int {
                return if (isLocalQueueActive) 1 else if (isPodcastQueueActive) 4 else 12
            }
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(retryPolicy)

        // Inject lossless pass-through FFT processor (zero RECORD_AUDIO permission required)
        val visualizerProcessor = AudioVisualizerProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(visualizerProcessor))
                    .build()
            }
        }

        return ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(buildAudioAttributes(), false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                addListener(playerListener)
            }
    }

    private fun buildAudioAttributes(): AudioAttributes {
        val contentType = if (repository.isPauseOnNavigationEnabled()) {
            C.AUDIO_CONTENT_TYPE_SPEECH
        } else {
            C.AUDIO_CONTENT_TYPE_MUSIC
        }
        return AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(contentType)
            .build()
    }

    private fun buildUnifiedRadioStations(): List<RadioStation> =
        RadioQueuePlanner.buildUnifiedStations(stations, internationalStations)

    private fun buildUnifiedRadioMediaItems(): List<MediaItem> =
        buildStationMediaItems(buildUnifiedRadioStations())

    private fun stepUnifiedRadio(forward: Boolean) {
        val unified = buildUnifiedRadioStations()
        if (unified.isEmpty()) return
        val curId = player.currentMediaItem?.mediaId ?: resolveLastRadioStationId()
        val curIdx = RadioQueuePlanner.indexOfStation(unified, curId)
        val nextIdx = if (forward) {
            RadioQueuePlanner.nextIndex(curIdx, unified.size)
        } else {
            RadioQueuePlanner.prevIndex(curIdx, unified.size)
        }
        val nextStation = unified.getOrNull(nextIdx) ?: return
        val queueMismatch = player.mediaItemCount != unified.size ||
            (0 until player.mediaItemCount).any { idx -> player.getMediaItemAt(idx).mediaId != unified[idx].id }
        player.shuffleModeEnabled = false
        player.repeatMode = Player.REPEAT_MODE_ALL
        if (queueMismatch) {
            val wasWantsPlay = userWantsPlayback || player.isPlaying || player.playWhenReady
            player.setMediaItems(buildStationMediaItems(unified), nextIdx, C.TIME_UNSET)
            if (wasWantsPlay) {
                userWantsPlayback = true
                ensurePlaybackFocusBeforePlay()
                player.prepare()
                player.play()
            }
            val prevId = curId
            if (nextStation.id != prevId) {
                repository.setLastStationId(nextStation.id)
                lastAnnouncedStationId = nextStation.id
                if (wasWantsPlay) announceChannel(nextStation.id, prevStationId = prevId)
            }
            pushWidgetUpdate()
        } else {
            player.seekToDefaultPosition(nextIdx)
            if (player.playbackState == Player.STATE_IDLE && (userWantsPlayback || player.playWhenReady)) {
                player.prepare()
                player.play()
            }
        }
    }

    private fun resolveLastRadioStationId(): String? {
        val unified = buildUnifiedRadioStations()
        return RadioQueuePlanner.resolveStartupStationId(unified, repository.getLastStationId())
    }

    private fun buildCustomActions(): List<CommandButton> {
        if (isPodcastQueueActive) {
            val back15 = CommandButton.Builder()
                .setDisplayName("-15s")
                .setIconResId(R.drawable.ic_replay_15)
                .setSessionCommand(SessionCommand(CMD_SEEK_BACK_15, Bundle.EMPTY))
                .build()
            val fwd30 = CommandButton.Builder()
                .setDisplayName("+30s")
                .setIconResId(R.drawable.ic_forward_30)
                .setSessionCommand(SessionCommand(CMD_SEEK_FORWARD_30, Bundle.EMPTY))
                .build()
            val radioBtn = CommandButton.Builder()
                .setDisplayName("Về Radio")
                .setIconResId(R.drawable.ic_tab_radio)
                .setSessionCommand(SessionCommand(CMD_JUMP_LAST_RADIO, Bundle.EMPTY))
                .build()
            return listOf(back15, fwd30, radioBtn)
        }
        if (isLocalQueueActive) {
            val lastId = resolveLastRadioStationId()
            val lastStation = buildUnifiedRadioStations().firstOrNull { it.id == lastId }
            val shortLabel = if (lastStation != null) "Radio ${lastStation.freq}" else "Về Radio"
            val backRadioButton = CommandButton.Builder()
                .setDisplayName(shortLabel)
                .setIconResId(R.drawable.ic_tab_radio)
                .setSessionCommand(SessionCommand(CMD_JUMP_LAST_RADIO, Bundle.EMPTY))
                .build()

            val secondButton = if (lastId != "vovgthcm") {
                CommandButton.Builder()
                    .setDisplayName("91.0 HCM")
                    .setIconResId(R.drawable.ic_tab_traffic)
                    .setSessionCommand(SessionCommand(CMD_JUMP_VOVGT, Bundle.EMPTY))
                    .build()
            } else {
                CommandButton.Builder()
                    .setDisplayName("99.9 MHz")
                    .setIconResId(R.drawable.ic_tab_radio)
                    .setSessionCommand(SessionCommand(CMD_PLAY_STATION_ID, Bundle.EMPTY))
                    .setExtras(Bundle().apply { putString(EXTRA_STATION_ID, "fm999mhz") })
                    .build()
            }
            return listOf(backRadioButton, secondButton)
        }

        val vovgtButton = CommandButton.Builder()
            .setDisplayName("91.0 HCM")
            .setIconResId(R.drawable.ic_tab_traffic)
            .setSessionCommand(SessionCommand(CMD_JUMP_VOVGT, Bundle.EMPTY))
            .build()

        val musicToggleButton = CommandButton.Builder()
            .setDisplayName("Nhạc máy")
            .setIconResId(R.drawable.ic_tab_music)
            .setSessionCommand(SessionCommand(CMD_TOGGLE_RADIO_MUSIC, Bundle.EMPTY))
            .build()

        val refreshButton = CommandButton.Builder()
            .setDisplayName("Làm mới")
            .setIconResId(R.drawable.ic_action_refresh)
            .setSessionCommand(SessionCommand(CMD_RECONNECT, Bundle.EMPTY))
            .build()

        return listOf(vovgtButton, musicToggleButton, refreshButton)
    }

    private fun toggleRadioMusicMode() {
        if (isLocalQueueActive) {
            resolveLastRadioStationId()?.let { switchToRadioQueue(it, allowAnnounceSame = true) }
        } else {
            val useResume = repository.isSmartResumeEnabled()
            val savedId = if (useResume) repository.getLastLocalTrackId() else null
            val matched = localTracks.firstOrNull { it.id == savedId } ?: localTracks.firstOrNull()
            val savedPos = if (useResume && matched != null && matched.id == savedId) {
                repository.getLastLocalPositionMs().coerceIn(0L, (matched.durationMs - 3_000L).coerceAtLeast(0L))
            } else 0L
            playLocalMusicQueue(matched?.id, repository.isMusicShuffleEnabled(), savedPos)
        }
    }

    private fun resolveVoiceMatch(rawQuery: String): Pair<Boolean, String?> =
        VoiceIntentParser.resolveMatch(
            rawQuery = rawQuery,
            stations = stations + internationalStations,
            tracks = localTracks,
            lastRadioStationId = resolveLastRadioStationId(),
            lastLocalTrackId = repository.getLastLocalTrackId(),
            useSmartResume = repository.isSmartResumeEnabled()
        )

    private fun handleVoiceQuery(rawQuery: String) {
        val (isMusic, targetId) = resolveVoiceMatch(rawQuery)
        if (isMusic) {
            val useResume = repository.isSmartResumeEnabled()
            val track = localTracks.firstOrNull { it.id == targetId }
            val startPos = if (useResume && track != null && track.id == repository.getLastLocalTrackId()) {
                repository.getLastLocalPositionMs().coerceIn(0L, (track.durationMs - 3_000L).coerceAtLeast(0L))
            } else 0L
            switchedToOfflineDueToOutage = false
            pendingAutoReturnRadio = false
            cancelRadioBackCheck()
            playLocalMusicQueue(targetId, repository.isMusicShuffleEnabled(), startPos)
        } else {
            val stationId = targetId ?: stations.firstOrNull()?.id ?: return
            switchToRadioQueue(stationId, allowAnnounceSame = true)
        }
    }

    private fun updateCustomActions() {
        mediaLibrarySession?.setCustomLayout(buildCustomActions())
    }

    private fun registerNetworkCallback() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, networkCallback)
        } catch (_: Exception) { }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainHandler.post {
                if (hasActiveInternet()) {
                    cancelOfflineFallback()
                    if (isLocalQueueActive) {
                        scheduleRadioBackCheckIfNeeded()
                    } else if (userWantsPlayback && !player.isPlaying) {
                        recoverLiveEdge()
                    }
                }
            }
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            mainHandler.post {
                val hasNet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val validated = if (repository.isValidateRealInternetEnabled()) {
                    hasNet && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                } else {
                    hasNet
                }
                if (validated) {
                    cancelOfflineFallback()
                    if (isLocalQueueActive) {
                        scheduleRadioBackCheckIfNeeded()
                    } else if (userWantsPlayback && !isFocusPaused() && !player.isPlaying) {
                        recoverLiveEdge()
                    }
                } else if (!hasActiveInternet()) {
                    cancelRadioBackCheck()
                    if (userWantsPlayback && !isLocalQueueActive) {
                        scheduleOfflineFallback(delayMs = midOutageDelayMs())
                    }
                }
            }
        }

        override fun onLost(network: Network) {
            mainHandler.post {
                if (!hasActiveInternet()) {
                    cancelRadioBackCheck()
                    if (userWantsPlayback && !isLocalQueueActive) {
                        scheduleOfflineFallback(delayMs = midOutageDelayMs())
                    }
                }
            }
        }
    }

    private fun rescanLocalMusicAsync() {
        ioExecutor.execute {
            val found = musicRepository.scanTracks()
            mainHandler.post {
                localTracks = found
                notifyAutoBrowseChanged()
            }
        }
    }

    private fun buildLocalMusicMediaItems(): List<MediaItem> {
        val fallbackBytes = ArtworkGenerator.getMusicArtworkBytes(repository.getWallpaperTheme())
        return localTracks.map { track ->
            val metaBuilder = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setSubtitle("${track.artist} · ${track.durationLabel()}")
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsBrowsable(false)
                .setIsPlayable(true)
            if (!track.albumArtUri.isNullOrBlank()) {
                metaBuilder.setArtworkUri(Uri.parse(track.albumArtUri))
            } else {
                metaBuilder.setArtworkData(fallbackBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.parse(track.uriString))
                .setMediaMetadata(metaBuilder.build())
                .build()
        }
    }

    private fun applyMusicRepeatMode(mode: Int) {
        player.repeatMode = when (mode) {
            1 -> Player.REPEAT_MODE_ONE
            2 -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_ALL
        }
    }

    private fun playLocalMusicQueue(startTrackId: String?, useShuffle: Boolean, startPositionMs: Long = 0L) {
        if (localTracks.isEmpty()) {
            ioExecutor.execute {
                val found = musicRepository.scanTracks()
                mainHandler.post {
                    localTracks = found
                    notifyAutoBrowseChanged()
                    if (localTracks.isNotEmpty()) {
                        startLocalQueueNow(startTrackId, useShuffle, startPositionMs)
                    }
                }
            }
            return
        }
        startLocalQueueNow(startTrackId, useShuffle, startPositionMs)
    }

    private fun ensurePlaybackFocusBeforePlay() {
        audioFocusPolicy.onUserStartedPlayback()
        mainHandler.removeCallbacks(focusWatchdogRunnable)
        requestAudioFocusForPlayback()
        syncFocusLiveFlags()
        applyPlayerVolume()
    }

    private fun startLocalQueueNow(startTrackId: String?, useShuffle: Boolean, startPositionMs: Long = 0L) {
        val items = buildLocalMusicMediaItems()
        if (items.isEmpty()) return
        val startIdx = if (startTrackId != null) {
            items.indexOfFirst { it.mediaId == startTrackId }.coerceAtLeast(0)
        } else 0
        val targetTrack = localTracks.getOrNull(startIdx)
        val safePosMs = if (targetTrack != null && startPositionMs > 0L) {
            startPositionMs.coerceIn(0L, (targetTrack.durationMs - 3_000L).coerceAtLeast(0L))
        } else 0L
        cancelOfflineFallback()
        localErrorStreak = 0
        isLocalQueueActive = true
        isPodcastQueueActive = false
        userWantsPlayback = true
        ensurePlaybackFocusBeforePlay()
        applyPlaybackAudioParamsForActiveQueue()
        player.shuffleModeEnabled = useShuffle
        applyMusicRepeatMode(repository.getMusicRepeatMode())
        player.setMediaItems(items, startIdx, safePosMs)
        player.prepare()
        player.play()
        updateCustomActions()
        notifyAutoBrowseChanged()
        pushWidgetUpdate()
    }

    private fun refreshPodcastsAsync() {
        ioExecutor.execute {
            val ok = podcastRepository.refreshAllFeeds()
            if (repository.isPodcastWifiCacheEnabled()) {
                podcastRepository.cacheLatestEpisodes(requireWifi = true)
            }
            if (ok) {
                mainHandler.post { notifyAutoBrowseChanged() }
            }
        }
    }

    private fun buildPodcastEpisodeMediaItems(channelId: String): List<MediaItem> {
        val ch = podcastRepository.channels.firstOrNull { it.id == channelId } ?: return emptyList()
        val theme = repository.getWallpaperTheme()
        val art = ArtworkGenerator.getPodcastArtworkBytes(ch.id, ch.badge, ch.subTag, ch.color, theme)
        return podcastRepository.getCachedEpisodes(channelId).map { ep ->
            val cachedFile = podcastRepository.getCachedAudioFile(ep)
            val mediaUri = if (cachedFile != null) Uri.fromFile(cachedFile) else Uri.parse(ep.audioUrl)
            val offlineTag = if (cachedFile != null) "Offline" else null
            val sub = listOfNotNull(
                offlineTag,
                ep.dateLabel.takeIf { it.isNotBlank() },
                ep.durationLabel.takeIf { it.isNotBlank() },
                ch.title
            ).joinToString(" · ")
            MediaItem.Builder()
                .setMediaId(ep.id)
                .setUri(mediaUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(ep.title)
                        .setArtist(ch.title)
                        .setSubtitle(sub)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setArtworkData(art, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        .build()
                )
                .build()
        }
    }

    private fun playPodcastEpisode(channelId: String, episodeId: String?) {
        val items = buildPodcastEpisodeMediaItems(channelId)
        if (items.isEmpty()) return
        val idx = if (episodeId != null) items.indexOfFirst { it.mediaId == episodeId }.coerceAtLeast(0) else 0
        val targetId = items.getOrNull(idx)?.mediaId
        val resumeMs = if (repository.isSmartResumeEnabled() && targetId != null) {
            podcastRepository.getEpisodePositionMs(targetId)
        } else 0L
        persistCurrentMediaPosition()
        cancelOfflineFallback()
        cancelRadioBackCheck()
        switchedToOfflineDueToOutage = false
        pendingAutoReturnRadio = false
        isLocalQueueActive = false
        isPodcastQueueActive = true
        userWantsPlayback = true
        ensurePlaybackFocusBeforePlay()
        player.shuffleModeEnabled = false
        player.repeatMode = Player.REPEAT_MODE_OFF
        applyPlaybackAudioParamsForActiveQueue()
        player.setMediaItems(items, idx, resumeMs)
        player.prepare()
        player.play()
        updateCustomActions()
        pushWidgetUpdate()
    }

    private fun switchToRadioQueue(
        targetStationId: String,
        allowAnnounceSame: Boolean = false,
        suppressVoiceAnnounce: Boolean = false
    ) {
        if (isLocalQueueActive) persistCurrentLocalPosition()
        val wasLocal = isLocalQueueActive
        val wasPodcast = isPodcastQueueActive
        val prevRadioId = if (!wasLocal && !wasPodcast) player.currentMediaItem?.mediaId else null
        val unifiedList = buildUnifiedRadioStations()
        val idx = unifiedList.indexOfFirst { it.id == targetStationId }
        if (idx < 0) return
        switchedToOfflineDueToOutage = false
        announcedRadioBackForOutage = false
        pendingAutoReturnRadio = false
        failedStationIdsInOutage.clear()
        cancelRadioBackCheck()
        mainHandler.removeCallbacks(localPosSaverRunnable)
        isLocalQueueActive = false
        isPodcastQueueActive = false
        userWantsPlayback = true
        ensurePlaybackFocusBeforePlay()
        applyPlaybackAudioParamsForActiveQueue()
        player.shuffleModeEnabled = false
        player.repeatMode = Player.REPEAT_MODE_ALL
        val curFirstId = if (player.mediaItemCount > 0) player.getMediaItemAt(0).mediaId else null
        val needsQueueRebuild = wasLocal || wasPodcast ||
            player.mediaItemCount != unifiedList.size ||
            isLocalMediaId(curFirstId) ||
            isPodcastMediaId(curFirstId)
        if (needsQueueRebuild) {
            player.setMediaItems(buildStationMediaItems(unifiedList), idx, C.TIME_UNSET)
            lastAnnouncedStationId = targetStationId
            if (!suppressVoiceAnnounce) announceChannel(targetStationId, prevStationId = prevRadioId)
        } else {
            val sameStation = player.currentMediaItem?.mediaId == targetStationId
            player.seekToDefaultPosition(idx)
            if (sameStation && allowAnnounceSame && !suppressVoiceAnnounce) {
                announceChannel(targetStationId, prevStationId = prevRadioId)
            }
        }
        player.prepare()
        player.play()
        updateCustomActions()
        if (!hasActiveInternet()) scheduleOfflineFallback(delayMs = coldOfflineDelayMs())
    }

    private fun recoverLiveEdge() {
        if (isPodcastQueueActive) {
            player.prepare()
            player.play()
            return
        }
        val count = player.mediaItemCount
        if (count <= 0) {
            resolveLastRadioStationId()?.let { switchToRadioQueue(it) }
            return
        }
        val idx = player.currentMediaItemIndex.coerceIn(0, count - 1)
        player.seekToDefaultPosition(idx)
        player.prepare()
        player.play()
    }

    private fun findLastStationIndex(): Int {
        return RadioQueuePlanner.indexOfStation(buildUnifiedRadioStations(), resolveLastRadioStationId())
    }

    private fun buildPlayableMediaItems(filterCategory: String? = null): List<MediaItem> {
        val list = if (filterCategory == null) stations else stations.filter { it.category == filterCategory || it.id == "fm999mhz" }
        return buildStationMediaItems(list)
    }

    private fun buildStationMediaItems(list: List<RadioStation>): List<MediaItem> {
        val theme = repository.getWallpaperTheme()
        val customBg = repository.loadCustomWallpaperBitmap()
        val showGridSubtitle = !repository.isGridMode()
        return list.map { station ->
            val displaySub = if (station.liveProgram.isNotBlank()) station.liveProgram else station.subtitle
            val metadata = MediaMetadata.Builder()
                .setTitle(station.title)
                .setArtist(displaySub)
                .apply {
                    if (showGridSubtitle) setSubtitle(displaySub)
                    else if (station.liveProgram.isNotBlank()) setSubtitle(station.liveProgram)
                }
                .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setArtworkData(
                    ArtworkGenerator.getStationArtworkBytes(station, theme, customBg),
                    MediaMetadata.PICTURE_TYPE_FRONT_COVER
                )
                .build()

            MediaItem.Builder()
                .setMediaId(station.id)
                .setUri(Uri.parse(station.streamUrl))
                .setMediaMetadata(metadata)
                .build()
        }
    }

    private fun refreshMetadataAsync(notifyPlayer: Boolean) {
        ioExecutor.execute {
            if (repository.refreshLiveMetadataAndUrls()) {
                val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                val stamp = String.format(Locale.US, "%02d:%02d hôm nay", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
                repository.setLastSyncTime(stamp)
                mainHandler.post {
                    val wasPlaying = player.isPlaying
                    val currentId = player.currentMediaItem?.mediaId ?: resolveLastRadioStationId()
                    stations = repository.loadConfig().stations
                    if (notifyPlayer && !isCurrentlyLocalMusic() && !isPodcastQueueActive) {
                        val currentIds = (0 until player.mediaItemCount).map { i -> player.getMediaItemAt(i).mediaId }
                        val currentUris = (0 until player.mediaItemCount).map { i ->
                            player.getMediaItemAt(i).localConfiguration?.uri?.toString().orEmpty()
                        }
                        val plan = RadioQueuePlanner.planMetadataSync(
                            currentQueueIds = currentIds,
                            currentQueueUris = currentUris,
                            currentStationId = currentId,
                            vnStations = stations,
                            intlStations = internationalStations
                        )
                        if (plan.mode == RadioQueueSyncMode.REBUILD_UNIFIED_QUEUE) {
                            val updatedItems = buildStationMediaItems(plan.unifiedStations)
                            lastAnnouncedStationId = updatedItems.getOrNull(plan.targetIndex)?.mediaId
                            player.shuffleModeEnabled = false
                            player.repeatMode = Player.REPEAT_MODE_ALL
                            player.setMediaItems(updatedItems, plan.targetIndex, C.TIME_UNSET)
                            if (wasPlaying || userWantsPlayback) {
                                player.prepare()
                                player.play()
                            }
                        }
                    }
                    notifyAutoBrowseChanged()
                }
            }
        }
    }

    private fun notifyAutoBrowseChanged() {
        mediaLibrarySession?.notifyChildrenChanged(ROOT_ID, 4, null)
        mediaLibrarySession?.notifyChildrenChanged(TAB_ALL, stations.size, null)
        mediaLibrarySession?.notifyChildrenChanged(TAB_EXPLORE, 4, null)
        mediaLibrarySession?.notifyChildrenChanged(TAB_INTL, internationalStations.size, null)
        podcastRepository.channels.forEach { ch ->
            mediaLibrarySession?.notifyChildrenChanged("pod_ch_${ch.id}", podcastRepository.getCachedEpisodes(ch.id).size, null)
        }
        mediaLibrarySession?.notifyChildrenChanged(TAB_MUSIC, localTracks.size.coerceAtLeast(1), null)
        mediaLibrarySession?.notifyChildrenChanged(TAB_SETTINGS, 5, null)
        mediaLibrarySession?.notifyChildrenChanged("setting_voice", 4, null)
        mediaLibrarySession?.notifyChildrenChanged("setting_display", 2, null)
        mediaLibrarySession?.notifyChildrenChanged("setting_signal", 4, null)
        mediaLibrarySession?.notifyChildrenChanged("setting_timer", 5, null)
        mediaLibrarySession?.notifyChildrenChanged("setting_rest", 5, null)
    }

    private fun applySleepTimer(minutes: Int) {
        mainHandler.removeCallbacks(sleepTimerRunnable)
        mainHandler.removeCallbacks(sleepFadeRunnable)
        sleepFadeCap = 1.0f
        applyPlayerVolume()
        val safeMinutes = minutes.coerceAtLeast(0)
        repository.setSleepTimerMinutes(safeMinutes)
        if (safeMinutes > 0) {
            val delayMs = safeMinutes * 60_000L
            repository.setSleepTimerEndAtMs(System.currentTimeMillis() + delayMs)
            mainHandler.postDelayed(sleepTimerRunnable, delayMs)
            mainHandler.post(sleepFadeRunnable)
        } else {
            repository.setSleepTimerEndAtMs(0L)
        }
        notifyAutoBrowseChanged()
        pushWidgetUpdate()
    }

    private fun reloadStationsAndArtwork() {
        val wasPlaying = player.isPlaying
        val wasLocal = isCurrentlyLocalMusic()
        val currentId = player.currentMediaItem?.mediaId ?: repository.getLastStationId()
        ArtworkGenerator.clearCache()
        stations = repository.loadConfig().stations
        player.setAudioAttributes(buildAudioAttributes(), false)
        if (userWantsPlayback && !isFocusPaused()) {
            requestAudioFocusForPlayback()
        }
        if (!wasLocal && !isPodcastQueueActive) {
            val items = buildUnifiedRadioMediaItems()
            val idx = items.indexOfFirst { it.mediaId == currentId }.coerceAtLeast(0)
            lastAnnouncedStationId = items.getOrNull(idx)?.mediaId
            player.shuffleModeEnabled = false
            player.repeatMode = Player.REPEAT_MODE_ALL
            player.setMediaItems(items, idx, C.TIME_UNSET)
            if (wasPlaying) {
                player.prepare()
                player.play()
            }
        }
        notifyAutoBrowseChanged()
        pushWidgetUpdate()
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEnhancer.attachSession(audioSessionId, currentEffectiveEqPreset())
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val newId = mediaItem?.mediaId ?: return
            retryCount = 0
            val wasLocal = isLocalQueueActive
            val wasPod = isPodcastQueueActive
            isLocalQueueActive = isLocalMediaId(newId)
            isPodcastQueueActive = isPodcastMediaId(newId)
            if (wasLocal != isLocalQueueActive || wasPod != isPodcastQueueActive) {
                applyPlaybackAudioParamsForActiveQueue()
                updateCustomActions()
            }
            // If user chose "auto_after_track" when Radio signal returned, switch back after track ends!
            if (wasLocal && isLocalQueueActive && pendingAutoReturnRadio &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && hasActiveInternet()
            ) {
                val targetId = resolveLastRadioStationId()
                if (targetId != null) {
                    mainHandler.post { switchToRadioQueue(targetId) }
                    return
                }
            }
            // Never announce MHz frequency or overwrite last radio station when playing offline Music or Podcast!
            if (isLocalQueueActive || isPodcastQueueActive) {
                LiveCaptionManager.stop()
                lastAnnouncedStationId = newId
                if (isLocalQueueActive && repository.isSmartResumeEnabled()) {
                    repository.saveLocalResumeState(newId, player.currentPosition.coerceAtLeast(0L))
                }
                pushWidgetUpdate()
                return
            }
            val prevStationId = lastAnnouncedStationId
            if (!InternationalCatalog.isInternationalId(newId)) {
                LiveCaptionManager.stop()
            }
            repository.setLastStationId(newId)
            if (userWantsPlayback && newId != prevStationId) {
                lastAnnouncedStationId = newId
                announceChannel(newId, prevStationId = prevStationId)
            } else {
                lastAnnouncedStationId = newId
            }
            pushWidgetUpdate()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) {
                if (internalFocusPauseInProgress) {
                    internalFocusPauseInProgress = false
                    // Focus pause (Google Maps / Call): preserve userWantsPlayback for automatic resume!
                    persistCurrentLocalPosition()
                    mainHandler.removeCallbacks(localPosSaverRunnable)
                    cancelOfflineFallback()
                    return
                }
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
                    audioFocusPolicy.onAudioBecomingNoisy()
                } else {
                    audioFocusPolicy.onUserExplicitPauseOrStop()
                }
                userWantsPlayback = false
                mainHandler.removeCallbacks(focusWatchdogRunnable)
                abandonAudioFocus()
                syncFocusLiveFlags()
                persistCurrentLocalPosition()
                mainHandler.removeCallbacks(localPosSaverRunnable)
                cancelOfflineFallback()
            } else {
                if (!internalFocusResumeInProgress) {
                    audioFocusPolicy.onUserStartedPlayback()
                    mainHandler.removeCallbacks(focusWatchdogRunnable)
                    requestAudioFocusForPlayback()
                }
                userWantsPlayback = true
                syncFocusLiveFlags()
                applyPlayerVolume()
                if (!isLocalQueueActive && !hasActiveInternet()) {
                    scheduleOfflineFallback(delayMs = coldOfflineDelayMs())
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            AudioVisualizerHub.isPlayingLive = isPlaying
            if (!isPlaying) {
                LiveCaptionManager.stop()
            }
            if (isPlaying) {
                retryCount = 0
                liveEndedRetryCount = 0
                localErrorStreak = 0
                bufferingStartedAtMs = 0L
                outageStartedAtMs = 0L
                announcedRetryForOutage = false
                failedStationIdsInOutage.clear()
                mainHandler.removeCallbacks(bufferingWatchdogRunnable)
                if (isLocalQueueActive || isPodcastQueueActive) {
                    mainHandler.removeCallbacks(localPosSaverRunnable)
                    mainHandler.postDelayed(localPosSaverRunnable, 5_000L)
                }
            } else {
                persistCurrentLocalPosition()
                mainHandler.removeCallbacks(localPosSaverRunnable)
            }
            pushWidgetUpdate(forcePlaying = isPlaying)
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            pushWidgetUpdate()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_BUFFERING && userWantsPlayback && !isFocusPaused()) {
                if (bufferingStartedAtMs == 0L) bufferingStartedAtMs = System.currentTimeMillis()
                mainHandler.removeCallbacks(bufferingWatchdogRunnable)
                mainHandler.postDelayed(bufferingWatchdogRunnable, 12_000L)
                pushWidgetUpdate()
            } else if (playbackState == Player.STATE_READY) {
                bufferingStartedAtMs = 0L
                liveEndedRetryCount = 0
                mainHandler.removeCallbacks(bufferingWatchdogRunnable)
                pushWidgetUpdate()
            } else if (playbackState == Player.STATE_ENDED &&
                userWantsPlayback &&
                !isFocusPaused() &&
                isLiveRadioActive()
            ) {
                // Live HLS/Icecast stream ended unexpectedly (server reset / playlist rollover): recover cleanly!
                if (liveEndedRetryCount < 3) {
                    liveEndedRetryCount++
                    mainHandler.postDelayed({
                        if (userWantsPlayback && !isFocusPaused() && isLiveRadioActive()) {
                            recoverLiveEdge()
                        }
                    }, liveEndedRetryCount * 1_500L)
                } else {
                    handleStreamOutageStep(reason = "ended")
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!userWantsPlayback || isFocusPaused()) return
            if (isLocalQueueActive) {
                val failedTitle = player.currentMediaItem?.mediaMetadata?.title?.toString() ?: "bài hát"
                if (localErrorStreak < 3 && player.hasNextMediaItem()) {
                    localErrorStreak++
                    mainHandler.post {
                        android.widget.Toast.makeText(
                            this@RadioPlaybackService,
                            "Bỏ qua file lỗi: $failedTitle",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        player.seekToNextMediaItem()
                        player.prepare()
                        player.play()
                    }
                } else {
                    mainHandler.post {
                        android.widget.Toast.makeText(
                            this@RadioPlaybackService,
                            "Không phát được nhạc (${error.errorCodeName})",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
                return
            }
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                mainHandler.post { recoverLiveEdge() }
                return
            }
            if (retryCount < 3) {
                retryCount++
                mainHandler.postDelayed({ if (userWantsPlayback) recoverLiveEdge() }, retryCount * 2_000L)
            } else {
                handleStreamOutageStep(reason = "error")
            }
        }
    }

    private fun drawableUri(resId: Int): Uri =
        Uri.parse("android.resource://$packageName/$resId")

    private fun browsableItem(
        id: String,
        title: String,
        subtitle: String,
        iconRes: Int,
        styleHint: Int? = null
    ): MediaItem {
        val extras = Bundle()
        if (styleHint != null) {
            extras.putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, styleHint)
            extras.putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, styleHint)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
            .setArtworkUri(drawableUri(iconRes))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(metadata)
            .build()
    }

    // Google Design for Driving + Settings 2.0: 5 ultra-minimal color-coded rows, instant inline updates
    private fun buildSettingsRootItems(): List<MediaItem> {
        val voiceState = if (repository.isVoiceAnnounceEnabled()) {
            if (repository.getVoiceId() == "namminh") "BẬT · Nam Minh" else "BẬT · Hoài My"
        } else "Tắt"
        val gridLabel = if (repository.isGridMode()) "Lưới 3×2" else "Danh sách"
        val bufLabel = if (repository.isHighStabilityBuffer()) "Đệm 60s" else "Nhanh 15s"
        val signalSub = if (repository.isOfflineMusicFallbackEnabled()) {
            "$bufLabel · Mất mạng → Nhạc máy (${localTracks.size})"
        } else {
            "$bufLabel · Chỉ Radio"
        }
        val remTimerMs = repository.getRemainingSleepTimerMs()
        val timerLabel = when {
            remTimerMs >= 60_000L -> "Còn ${(remTimerMs + 59_999L) / 60_000L}p"
            remTimerMs > 0L -> "Dưới 1p"
            else -> "Tắt"
        }
        val restMin = repository.getRestReminderMinutes()
        val restLabel = if (restMin > 0) "Mỗi ${if (restMin == 90) "1,5" else (restMin / 60).toString()}h" else "Tắt"

        return listOf(
            browsableItem("setting_voice", "Đọc tần số", voiceState, R.drawable.ic_aa_voice),
            browsableItem("setting_display", "Hiển thị kênh", gridLabel, R.drawable.ic_aa_display),
            browsableItem("setting_signal", "Sóng & Dự phòng", signalSub, R.drawable.ic_aa_signal),
            browsableItem("setting_timer", "Hẹn giờ tắt", timerLabel, R.drawable.ic_aa_timer),
            browsableItem("setting_rest", "Nhắc nghỉ lái", restLabel, R.drawable.ic_aa_rest)
        )
    }

    private fun buildVoiceSettingItems(): List<MediaItem> {
        val on = repository.isVoiceAnnounceEnabled()
        val isMale = repository.getVoiceId() == "namminh"
        val volPct = repository.getVoiceVolumePercent()
        return listOf(
            browsableItem("opt_voice_hoaimy", if (on && !isMale) "✓ Nữ · Hoài My" else "Nữ · Hoài My", "Đọc tần số giọng nữ", if (on && !isMale) R.drawable.ic_aa_check else R.drawable.ic_aa_voice),
            browsableItem("opt_voice_namminh", if (on && isMale) "✓ Nam · Nam Minh" else "Nam · Nam Minh", "Đọc tần số giọng nam", if (on && isMale) R.drawable.ic_aa_check else R.drawable.ic_aa_voice),
            browsableItem("opt_voice_vol", "Âm lượng giọng: $volPct%", "Chạm để xoay 100 → 80 → 60 → 40 → 25%", R.drawable.ic_aa_voice),
            browsableItem("opt_voice_off", if (!on) "✓ Tắt đọc tần số" else "Tắt đọc tần số", "Chuyển kênh im lặng", if (!on) R.drawable.ic_aa_check else R.drawable.ic_tab_settings)
        )
    }

    private fun buildDisplaySettingItems(): List<MediaItem> {
        val grid = repository.isGridMode()
        return listOf(
            browsableItem("opt_display_grid", if (grid) "✓ Lưới 3×2" else "Lưới 3×2", "Ô to dễ bấm khi lái xe", if (grid) R.drawable.ic_aa_check else R.drawable.ic_aa_display),
            browsableItem("opt_display_list", if (!grid) "✓ Danh sách" else "Danh sách dọc", "Hiện đủ tên đài", if (!grid) R.drawable.ic_aa_check else R.drawable.ic_nav_order)
        )
    }

    private fun buildSignalSettingItems(): List<MediaItem> {
        val buf60 = repository.isHighStabilityBuffer()
        val fb = repository.isAutoFallbackEnabled()
        val offMusic = repository.isOfflineMusicFallbackEnabled()
        val backMode = repository.getRadioBackMode()
        val backLabel = when (backMode) {
            StationRepository.RADIO_BACK_OFF -> "Tắt"
            StationRepository.RADIO_BACK_AUTO_AFTER_TRACK -> "Hết bài tự về"
            else -> "Nhắc giọng AI"
        }
        return listOf(
            browsableItem("opt_sig_buf", if (buf60) "Đệm sóng: Siêu ổn định 60s" else "Đệm sóng: Tải nhanh 15s", "Chạm để chuyển 60s ↔ 15s", if (buf60) R.drawable.ic_aa_check else R.drawable.ic_aa_signal),
            browsableItem("opt_sig_fb", if (fb) "✓ Tự cứu sóng VOH ↔ VOVGT" else "Tự cứu sóng VOH ↔ VOVGT", if (fb) "Đang BẬT · Chạm để tắt" else "Đang TẮT · Chạm để bật", if (fb) R.drawable.ic_aa_check else R.drawable.ic_aa_signal),
            browsableItem("opt_sig_offmusic", if (offMusic) "✓ Mất mạng → Nhạc máy (${localTracks.size})" else "Mất mạng → Nhạc máy (${localTracks.size})", if (offMusic) "Đang BẬT · Chạm để tắt" else "Đang TẮT · Chạm để bật", if (offMusic) R.drawable.ic_aa_check else R.drawable.ic_tab_music),
            browsableItem("opt_sig_back", "Có sóng Radio lại: $backLabel", "Chạm để đổi chế độ", if (backMode != StationRepository.RADIO_BACK_OFF) R.drawable.ic_aa_check else R.drawable.ic_aa_signal)
        )
    }

    private fun buildTimerSettingItems(): List<MediaItem> {
        val cur = repository.getSleepTimerMinutes()
        return listOf(
            browsableItem("opt_timer_0", if (cur == 0) "✓ Tắt hẹn giờ" else "Tắt hẹn giờ", "Phát liên tục", if (cur == 0) R.drawable.ic_aa_check else R.drawable.ic_aa_timer),
            browsableItem("opt_timer_15", if (cur == 15) "✓ 15 phút" else "15 phút", "Tự dừng sau 15 phút", if (cur == 15) R.drawable.ic_aa_check else R.drawable.ic_aa_timer),
            browsableItem("opt_timer_30", if (cur == 30) "✓ 30 phút" else "30 phút", "Tự dừng sau 30 phút", if (cur == 30) R.drawable.ic_aa_check else R.drawable.ic_aa_timer),
            browsableItem("opt_timer_60", if (cur == 60) "✓ 60 phút" else "60 phút", "Tự dừng sau 60 phút", if (cur == 60) R.drawable.ic_aa_check else R.drawable.ic_aa_timer),
            browsableItem("opt_timer_90", if (cur == 90) "✓ 90 phút" else "90 phút", "Tự dừng sau 90 phút", if (cur == 90) R.drawable.ic_aa_check else R.drawable.ic_aa_timer)
        )
    }

    private fun buildRestSettingItems(): List<MediaItem> {
        val cur = repository.getRestReminderMinutes()
        return listOf(
            browsableItem("opt_rest_0", if (cur == 0) "✓ Tắt nhắc nghỉ" else "Tắt nhắc nghỉ", "Không nhắc tự động", if (cur == 0) R.drawable.ic_aa_check else R.drawable.ic_aa_rest),
            browsableItem("opt_rest_60", if (cur == 60) "✓ Mỗi 1h" else "Mỗi 1h", "Cao tốc / chạy đêm", if (cur == 60) R.drawable.ic_aa_check else R.drawable.ic_aa_rest),
            browsableItem("opt_rest_90", if (cur == 90) "✓ Mỗi 1,5h" else "Mỗi 1,5h", "Nhắc nhẹ giọng AI", if (cur == 90) R.drawable.ic_aa_check else R.drawable.ic_aa_rest),
            browsableItem("opt_rest_120", if (cur == 120) "✓ Mỗi 2h" else "Mỗi 2h", "Khuyến nghị an toàn", if (cur == 120) R.drawable.ic_aa_check else R.drawable.ic_aa_rest),
            browsableItem("opt_rest_180", if (cur == 180) "✓ Mỗi 3h" else "Mỗi 3h", "Đường dài liên tỉnh", if (cur == 180) R.drawable.ic_aa_check else R.drawable.ic_aa_rest)
        )
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            if (DeviceEnvironmentDetector.isAndroidAutoHostPackage(controller.packageName)) {
                isAndroidAutoConnected = true
            } else if (session.connectedControllers.any { DeviceEnvironmentDetector.isAndroidAutoHostPackage(it.packageName) }) {
                isAndroidAutoConnected = true
            }
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_JUMP_VOVGT, Bundle.EMPTY))
                .add(SessionCommand(CMD_JUMP_LAST_RADIO, Bundle.EMPTY))
                .add(SessionCommand(CMD_TOGGLE_RADIO_MUSIC, Bundle.EMPTY))
                .add(SessionCommand(CMD_VOICE_QUERY, Bundle.EMPTY))
                .add(SessionCommand(CMD_RECONNECT, Bundle.EMPTY))
                .add(SessionCommand(CMD_RELOAD_CONFIG, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(CMD_REFRESH_METADATA, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_STATION_ID, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_GREETING, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_TET_WISH, Bundle.EMPTY))
                .add(SessionCommand(CMD_PREVIEW_VOICE, Bundle.EMPTY))
                .add(SessionCommand(CMD_TEST_REST_VOICE, Bundle.EMPTY))
                .add(SessionCommand(CMD_RESET_DRIVE_TIMER, Bundle.EMPTY))
                .add(SessionCommand(CMD_TEST_FALLBACK_VOICE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_REST_REMINDER, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_LOCAL_TRACK, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_PODCAST, Bundle.EMPTY))
                .add(SessionCommand(CMD_REFRESH_PODCASTS, Bundle.EMPTY))
                .add(SessionCommand(CMD_SEEK_BACK_15, Bundle.EMPTY))
                .add(SessionCommand(CMD_SEEK_FORWARD_30, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_EQ_PRESET, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_PODCAST_PRO, Bundle.EMPTY))
                .add(SessionCommand(CMD_CACHE_PODCASTS_NOW, Bundle.EMPTY))
                .add(SessionCommand(CMD_RESCAN_MUSIC, Bundle.EMPTY))
                .add(SessionCommand(CMD_TOGGLE_SHUFFLE, Bundle.EMPTY))
                .add(SessionCommand(CMD_CYCLE_REPEAT, Bundle.EMPTY))
                .add(SessionCommand(CMD_SPEAK_TEXT, Bundle.EMPTY))
                .add(SessionCommand(CMD_SPEAK_WEATHER, Bundle.EMPTY))
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setCustomLayout(buildCustomActions())
                .build()
        }

        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ) {
            isAndroidAutoConnected = session.connectedControllers.any {
                it != controller && DeviceEnvironmentDetector.isAndroidAutoHostPackage(it.packageName)
            }
            super.onDisconnected(session, controller)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_JUMP_VOVGT -> switchToRadioQueue("vovgthcm")
                CMD_JUMP_LAST_RADIO -> {
                    val lastId = resolveLastRadioStationId() ?: return@onCustomCommand Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    switchToRadioQueue(lastId)
                }
                CMD_TOGGLE_RADIO_MUSIC -> toggleRadioMusicMode()
                CMD_VOICE_QUERY -> {
                    val q = args.getString(EXTRA_QUERY).orEmpty()
                    handleVoiceQuery(q)
                }
                CMD_PLAY_STATION_ID -> {
                    val id = args.getString(EXTRA_STATION_ID)
                        ?: customCommand.customExtras.getString(EXTRA_STATION_ID)
                        ?: return@onCustomCommand Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    switchToRadioQueue(id, allowAnnounceSame = true)
                }
                CMD_PLAY_LOCAL_TRACK -> {
                    val trackId = args.getString(EXTRA_TRACK_ID)
                    val useShuffle = args.getBoolean(EXTRA_SHUFFLE, repository.isMusicShuffleEnabled())
                    val resumeMs = args.getLong(EXTRA_RESUME_MS, 0L)
                    switchedToOfflineDueToOutage = false
                    announcedRadioBackForOutage = false
                    pendingAutoReturnRadio = false
                    cancelRadioBackCheck()
                    repository.setMusicShuffleEnabled(useShuffle)
                    playLocalMusicQueue(trackId, useShuffle, resumeMs)
                }
                CMD_RESCAN_MUSIC -> rescanLocalMusicAsync()
                CMD_REFRESH_PODCASTS -> refreshPodcastsAsync()
                CMD_SEEK_BACK_15 -> {
                    if (isPodcastQueueActive || isLocalQueueActive) {
                        player.seekTo((player.currentPosition - 15_000L).coerceAtLeast(0L))
                    }
                }
                CMD_SEEK_FORWARD_30 -> {
                    if (isPodcastQueueActive || isLocalQueueActive) {
                        val dur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                        player.seekTo((player.currentPosition + 30_000L).coerceAtMost(dur))
                    }
                }
                CMD_SET_EQ_PRESET -> {
                    val preset = args.getString(EXTRA_EQ_PRESET, AudioEnhancerManager.PRESET_OFF)
                    repository.setAudioEqPreset(preset)
                    audioEnhancer.attachSession(player.audioSessionId, currentEffectiveEqPreset())
                }
                CMD_SET_PODCAST_PRO -> {
                    applyPlaybackAudioParamsForActiveQueue()
                }
                CMD_CACHE_PODCASTS_NOW -> {
                    ioExecutor.execute {
                        podcastRepository.cacheLatestEpisodes(requireWifi = false)
                        mainHandler.post { notifyAutoBrowseChanged() }
                    }
                }
                CMD_PLAY_PODCAST -> {
                    val chId = args.getString(EXTRA_CHANNEL_ID) ?: return@onCustomCommand Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    val epId = args.getString(EXTRA_EPISODE_ID)
                    playPodcastEpisode(chId, epId)
                }
                CMD_TOGGLE_SHUFFLE -> {
                    val next = !repository.isMusicShuffleEnabled()
                    repository.setMusicShuffleEnabled(next)
                    if (isCurrentlyLocalMusic()) player.shuffleModeEnabled = next
                }
                CMD_CYCLE_REPEAT -> {
                    val next = (repository.getMusicRepeatMode() + 1) % 3
                    repository.setMusicRepeatMode(next)
                    if (isCurrentlyLocalMusic()) applyMusicRepeatMode(next)
                }
                CMD_PLAY_GREETING -> {
                    val includeWeather = driverToolsRepo.isWeatherGreetingEnabled()
                    voicePlayer.playStartupGreeting(repository.getVoiceId(), repository.getUserName()) {
                        if (includeWeather) {
                            ioExecutor.execute {
                                val loc = DriverToolsRepository.captureLastKnownLocation(this@RadioPlaybackService)
                                val speech = MorningWeatherService.fetchWeatherSummary(
                                    driverToolsRepo,
                                    loc?.first,
                                    loc?.second
                                )
                                if (!speech.isNullOrBlank()) {
                                    voicePlayer.speakDynamicText(speech)
                                }
                            }
                        }
                    }
                }
                CMD_SPEAK_TEXT -> {
                    val text = args.getString(EXTRA_SPEECH_TEXT).orEmpty()
                    if (text.isNotBlank()) {
                        voicePlayer.speakDynamicText(text)
                    }
                }
                CMD_SPEAK_WEATHER -> {
                    ioExecutor.execute {
                        val loc = DriverToolsRepository.captureLastKnownLocation(this@RadioPlaybackService)
                        val speech = MorningWeatherService.fetchWeatherSummary(
                            driverToolsRepo,
                            loc?.first,
                            loc?.second,
                            forceRefresh = true
                        )
                        if (!speech.isNullOrBlank()) {
                            voicePlayer.speakDynamicText(speech)
                        }
                    }
                }
                CMD_PLAY_TET_WISH -> {
                    voicePlayer.playTetWishSample(repository.getVoiceId())
                }
                CMD_PREVIEW_VOICE -> {
                    val sampleId = player.currentMediaItem?.mediaId ?: "fm999mhz"
                    voicePlayer.playFrequency(repository.getVoiceId(), sampleId)
                }
                CMD_TEST_REST_VOICE -> {
                    val mins = repository.getRestReminderMinutes().let { if (it > 0) it else 120 }
                    voicePlayer.playRestReminder(repository.getVoiceId(), mins)
                }
                CMD_RESET_DRIVE_TIMER -> {
                    continuousDriveMs = 0L
                    lastRestThresholdMin = -1
                }
                CMD_TEST_FALLBACK_VOICE -> {
                    voicePlayer.playDriveClip(repository.getVoiceId(), "signal_fallback_910.mp3")
                }
                CMD_SET_REST_REMINDER -> {
                    repository.setRestReminderMinutes(args.getInt(EXTRA_MINUTES, 120))
                    lastRestThresholdMin = -1
                    notifyAutoBrowseChanged()
                }
                CMD_RECONNECT -> {
                    userWantsPlayback = true
                    recoverLiveEdge()
                }
                CMD_RELOAD_CONFIG -> reloadStationsAndArtwork()
                CMD_SET_SLEEP_TIMER -> applySleepTimer(args.getInt(EXTRA_MINUTES, 0))
                CMD_REFRESH_METADATA -> refreshMetadataAsync(notifyPlayer = true)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val styleValue = if (repository.isGridMode()) {
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
            } else {
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
            }
            val extras = Bundle().apply {
                putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, styleValue)
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
            }

            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("FM Connect")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                        .build()
                )
                .build()

            return Futures.immediateFuture(
                LibraryResult.ofItem(rootItem, LibraryParams.Builder().setExtras(extras).build())
            )
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val styleValue = if (repository.isGridMode()) {
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
            } else {
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
            }

            val items: List<MediaItem> = when (parentId) {
                ROOT_ID -> listOf(
                    browsableItem(TAB_ALL, "Radio VN (${stations.size})", "FM · AM · Giao thông", R.drawable.ic_tab_radio, styleValue),
                    browsableItem(TAB_EXPLORE, "Quốc tế & Podcast", "${internationalStations.size} đài 24/7 · ${podcastRepository.channels.size} Podcast VN", R.drawable.ic_globe, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM),
                    browsableItem(TAB_MUSIC, "Music (${localTracks.size})", "Nhạc offline ≥ 3 phút", R.drawable.ic_tab_music, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM),
                    browsableItem(TAB_SETTINGS, "Cài đặt", "5 mục nhanh khi lái xe", R.drawable.ic_tab_settings, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
                )
                TAB_ALL -> buildPlayableMediaItems()
                TAB_TRAFFIC -> buildPlayableMediaItems(filterCategory = "traffic")
                TAB_EXPLORE -> buildExploreItems()
                TAB_INTL -> buildStationMediaItems(internationalStations)
                "pod_ch_vnexpress" -> buildPodcastEpisodeMediaItems("vnexpress")
                "pod_ch_tuoitre" -> buildPodcastEpisodeMediaItems("tuoitre")
                "pod_ch_triky" -> buildPodcastEpisodeMediaItems("triky")
                "pod_ch_diemtin" -> buildPodcastEpisodeMediaItems("diemtin")
                "pod_ch_hopden" -> buildPodcastEpisodeMediaItems("hopden")
                "pod_ch_ntc" -> buildPodcastEpisodeMediaItems("ntc")
                TAB_MUSIC -> {
                    if (localTracks.isNotEmpty()) {
                        buildLocalMusicMediaItems()
                    } else {
                        listOf(
                            browsableItem(
                                "music_empty_hint",
                                "Chưa có nhạc offline ≥ 3 phút",
                                "Mở tab Music trên điện thoại để cấp quyền đọc nhạc",
                                R.drawable.ic_tab_music
                            )
                        )
                    }
                }
                TAB_SETTINGS -> buildSettingsRootItems()

                "setting_voice" -> buildVoiceSettingItems()
                "opt_voice_hoaimy" -> { repository.setVoiceAnnounceEnabled(true); repository.setVoiceId("hoaimy"); notifyAutoBrowseChanged(); voicePlayer.playFrequency("hoaimy", "fm999mhz"); buildVoiceSettingItems() }
                "opt_voice_namminh" -> { repository.setVoiceAnnounceEnabled(true); repository.setVoiceId("namminh"); notifyAutoBrowseChanged(); voicePlayer.playFrequency("namminh", "fm999mhz"); buildVoiceSettingItems() }
                "opt_voice_vol" -> {
                    val cur = repository.getVoiceVolumePercent()
                    val next = when {
                        cur > 80 -> 80
                        cur > 60 -> 60
                        cur > 40 -> 40
                        cur > 25 -> 25
                        else -> 100
                    }
                    repository.setVoiceVolumePercent(next)
                    notifyAutoBrowseChanged()
                    voicePlayer.playFrequency(repository.getVoiceId(), "fm999mhz")
                    buildVoiceSettingItems()
                }
                "opt_voice_off" -> { repository.setVoiceAnnounceEnabled(false); notifyAutoBrowseChanged(); buildVoiceSettingItems() }

                "setting_display" -> buildDisplaySettingItems()
                "opt_display_grid" -> { repository.setGridMode(true); notifyAutoBrowseChanged(); buildDisplaySettingItems() }
                "opt_display_list" -> { repository.setGridMode(false); notifyAutoBrowseChanged(); buildDisplaySettingItems() }

                "setting_signal" -> buildSignalSettingItems()
                "opt_sig_buf" -> { repository.setHighStabilityBuffer(!repository.isHighStabilityBuffer()); notifyAutoBrowseChanged(); buildSignalSettingItems() }
                "opt_sig_fb" -> { repository.setAutoFallbackEnabled(!repository.isAutoFallbackEnabled()); notifyAutoBrowseChanged(); buildSignalSettingItems() }
                "opt_sig_offmusic" -> { repository.setOfflineMusicFallbackEnabled(!repository.isOfflineMusicFallbackEnabled()); notifyAutoBrowseChanged(); buildSignalSettingItems() }
                "opt_sig_back" -> {
                    val next = when (repository.getRadioBackMode()) {
                        StationRepository.RADIO_BACK_VOICE -> StationRepository.RADIO_BACK_AUTO_AFTER_TRACK
                        StationRepository.RADIO_BACK_AUTO_AFTER_TRACK -> StationRepository.RADIO_BACK_OFF
                        else -> StationRepository.RADIO_BACK_VOICE
                    }
                    repository.setRadioBackMode(next)
                    notifyAutoBrowseChanged()
                    buildSignalSettingItems()
                }

                "setting_timer" -> buildTimerSettingItems()
                "opt_timer_0" -> { applySleepTimer(0); buildTimerSettingItems() }
                "opt_timer_15" -> { applySleepTimer(15); buildTimerSettingItems() }
                "opt_timer_30" -> { applySleepTimer(30); buildTimerSettingItems() }
                "opt_timer_60" -> { applySleepTimer(60); buildTimerSettingItems() }
                "opt_timer_90" -> { applySleepTimer(90); buildTimerSettingItems() }

                "setting_rest" -> buildRestSettingItems()
                "opt_rest_0" -> { repository.setRestReminderMinutes(0); lastRestThresholdMin = -1; notifyAutoBrowseChanged(); buildRestSettingItems() }
                "opt_rest_60" -> { repository.setRestReminderMinutes(60); lastRestThresholdMin = -1; notifyAutoBrowseChanged(); buildRestSettingItems() }
                "opt_rest_90" -> { repository.setRestReminderMinutes(90); lastRestThresholdMin = -1; notifyAutoBrowseChanged(); buildRestSettingItems() }
                "opt_rest_120" -> { repository.setRestReminderMinutes(120); lastRestThresholdMin = -1; notifyAutoBrowseChanged(); buildRestSettingItems() }
                "opt_rest_180" -> { repository.setRestReminderMinutes(180); lastRestThresholdMin = -1; notifyAutoBrowseChanged(); buildRestSettingItems() }

                else -> emptyList()
            }

            val resultExtras = Bundle().apply {
                val contentStyle = if (parentId == TAB_MUSIC || parentId == TAB_SETTINGS || parentId.startsWith("setting_") || parentId.startsWith("opt_")) {
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                } else {
                    styleValue
                }
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, contentStyle)
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
            }
            return Futures.immediateFuture(
                LibraryResult.ofItemList(
                    ImmutableList.copyOf(items),
                    LibraryParams.Builder().setExtras(resultExtras).build()
                )
            )
        }

        private fun buildExploreItems(): List<MediaItem> {
            val intlHeader = browsableItem(TAB_INTL, "Radio Quốc tế 24/7 (${internationalStations.size})", "BBC · Swiss Jazz · Groove · RP · FIP", R.drawable.ic_globe, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
            val pods = podcastRepository.channels.map { ch ->
                val latest = podcastRepository.getCachedEpisodes(ch.id).firstOrNull()
                val sub = if (latest != null) "${latest.dateLabel} · ${latest.title}" else ch.description
                browsableItem("pod_ch_${ch.id}", ch.title, sub, R.drawable.ic_podcast, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
            }
            return listOf(intlHeader) + pods
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = when {
                isLocalMediaId(mediaId) -> buildLocalMusicMediaItems().firstOrNull { it.mediaId == mediaId }
                InternationalCatalog.isInternationalId(mediaId) -> buildStationMediaItems(internationalStations).firstOrNull { it.mediaId == mediaId }
                isPodcastMediaId(mediaId) -> {
                    val chId = podcastRepository.channels.firstOrNull { mediaId.startsWith("pod_${it.id}_") }?.id
                    if (chId != null) buildPodcastEpisodeMediaItems(chId).firstOrNull { it.mediaId == mediaId } else null
                }
                else -> buildPlayableMediaItems().firstOrNull { it.mediaId == mediaId }
            }
            return if (item != null) {
                Futures.immediateFuture(LibraryResult.ofItem(item, null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            if (repository.isSteeringTripleToggleEnabled()) {
                val event = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                }
                if (event != null &&
                    event.action == KeyEvent.ACTION_DOWN &&
                    event.repeatCount == 0 &&
                    (event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || event.keyCode == KeyEvent.KEYCODE_HEADSETHOOK)
                ) {
                    val now = System.currentTimeMillis()
                    while (playPauseTapTimes.isNotEmpty() && now - (playPauseTapTimes.peekFirst() ?: 0L) > 950L) {
                        playPauseTapTimes.pollFirst()
                    }
                    playPauseTapTimes.addLast(now)
                    if (playPauseTapTimes.size >= 3 && now - lastSteeringToggleMs > 1_200L) {
                        playPauseTapTimes.clear()
                        lastSteeringToggleMs = now
                        mainHandler.post { toggleRadioMusicMode() }
                        return true
                    }
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val q = VoiceIntentParser.normalize(query)
            val allLive = stations + internationalStations
            val radioCount = allLive.count {
                q.isEmpty() ||
                    VoiceIntentParser.normalize(it.title).contains(q) ||
                    VoiceIntentParser.normalize(it.freq).contains(q) ||
                    VoiceIntentParser.normalize(it.subtitle).contains(q)
            }
            val musicCount = localTracks.count {
                q.isEmpty() ||
                    VoiceIntentParser.normalize(it.title).contains(q) ||
                    VoiceIntentParser.normalize(it.artist).contains(q)
            }
            session.notifySearchResultChanged(browser, query, radioCount + musicCount, params)
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val q = VoiceIntentParser.normalize(query)
            val allLive = stations + internationalStations
            val matchingStations = buildStationMediaItems(allLive).filterIndexed { idx, _ ->
                val s = allLive.getOrNull(idx) ?: return@filterIndexed false
                q.isEmpty() ||
                    VoiceIntentParser.normalize(s.title).contains(q) ||
                    VoiceIntentParser.normalize(s.freq).contains(q) ||
                    VoiceIntentParser.normalize(s.subtitle).contains(q)
            }
            val matchingTracks = buildLocalMusicMediaItems().filterIndexed { idx, _ ->
                val t = localTracks.getOrNull(idx) ?: return@filterIndexed false
                q.isEmpty() ||
                    VoiceIntentParser.normalize(t.title).contains(q) ||
                    VoiceIntentParser.normalize(t.artist).contains(q)
            }
            val combined = matchingStations + matchingTracks
            val from = (page * pageSize).coerceAtMost(combined.size)
            val to = (from + pageSize).coerceAtMost(combined.size)
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(combined.subList(from, to)), params)
            )
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val searchQuery = mediaItems.firstOrNull { !it.requestMetadata.searchQuery.isNullOrBlank() }
                ?.requestMetadata?.searchQuery
            if (searchQuery != null || mediaItems.isEmpty()) {
                val (isMusic, targetId) = resolveVoiceMatch(searchQuery.orEmpty())
                if (isMusic) {
                    val musicItems = buildLocalMusicMediaItems()
                    if (musicItems.isNotEmpty()) {
                        val idx = musicItems.indexOfFirst { it.mediaId == targetId }.coerceAtLeast(0)
                        val track = localTracks.getOrNull(idx)
                        val savedPos = if (repository.isSmartResumeEnabled() && track != null && track.id == repository.getLastLocalTrackId()) {
                            repository.getLastLocalPositionMs().coerceIn(0L, (track.durationMs - 3_000L).coerceAtLeast(0L))
                        } else 0L
                        switchedToOfflineDueToOutage = false
                        pendingAutoReturnRadio = false
                        cancelRadioBackCheck()
                        isLocalQueueActive = true
                        isPodcastQueueActive = false
                        userWantsPlayback = true
                        player.shuffleModeEnabled = repository.isMusicShuffleEnabled()
                        applyMusicRepeatMode(repository.getMusicRepeatMode())
                        mainHandler.post { updateCustomActions() }
                        return Futures.immediateFuture(
                            MediaSession.MediaItemsWithStartPosition(musicItems, idx, savedPos)
                        )
                    }
                }
                val allItems = buildUnifiedRadioMediaItems()
                val idx = allItems.indexOfFirst { it.mediaId == targetId }.let {
                    if (it >= 0) it else findLastStationIndex()
                }
                isLocalQueueActive = false
                isPodcastQueueActive = false
                userWantsPlayback = true
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_ALL
                val resolvedId = allItems.getOrNull(idx)?.mediaId
                val prevId = lastAnnouncedStationId
                if (resolvedId != null && resolvedId != prevId) {
                    lastAnnouncedStationId = resolvedId
                    mainHandler.post { announceChannel(resolvedId, prevStationId = prevId) }
                }
                mainHandler.post { updateCustomActions() }
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(allItems, idx, C.TIME_UNSET)
                )
            }

            val requestedId = mediaItems.getOrNull(startIndex)?.mediaId
                ?: mediaItems.firstOrNull()?.mediaId
            if (isLocalMediaId(requestedId)) {
                val musicItems = buildLocalMusicMediaItems()
                val idx = musicItems.indexOfFirst { it.mediaId == requestedId }.coerceAtLeast(0)
                val targetTrack = localTracks.getOrNull(idx)
                val savedPos = if (repository.isSmartResumeEnabled() && targetTrack != null && targetTrack.id == repository.getLastLocalTrackId()) {
                    repository.getLastLocalPositionMs().coerceIn(0L, (targetTrack.durationMs - 3_000L).coerceAtLeast(0L))
                } else 0L
                switchedToOfflineDueToOutage = false
                pendingAutoReturnRadio = false
                isLocalQueueActive = true
                isPodcastQueueActive = false
                userWantsPlayback = true
                lastAnnouncedStationId = musicItems.getOrNull(idx)?.mediaId
                player.shuffleModeEnabled = repository.isMusicShuffleEnabled()
                applyMusicRepeatMode(repository.getMusicRepeatMode())
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(musicItems, idx, savedPos)
                )
            }
            if (requestedId != null && isPodcastMediaId(requestedId)) {
                val chId = podcastRepository.channels.firstOrNull { requestedId.startsWith("pod_${it.id}_") }?.id
                if (chId != null) {
                    val podItems = buildPodcastEpisodeMediaItems(chId)
                    val idx = podItems.indexOfFirst { it.mediaId == requestedId }.coerceAtLeast(0)
                    val resumeMs = if (repository.isSmartResumeEnabled()) {
                        podcastRepository.getEpisodePositionMs(requestedId)
                    } else 0L
                    isLocalQueueActive = false
                    isPodcastQueueActive = true
                    userWantsPlayback = true
                    player.shuffleModeEnabled = false
                    player.repeatMode = Player.REPEAT_MODE_OFF
                    mainHandler.post {
                        applyPlaybackAudioParamsForActiveQueue()
                        updateCustomActions()
                    }
                    return Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(podItems, idx, resumeMs)
                    )
                }
            }
            val allItems = buildUnifiedRadioMediaItems()
            val resolvedIndex = allItems.indexOfFirst { it.mediaId == requestedId }.let {
                if (it >= 0) it else findLastStationIndex()
            }
            isLocalQueueActive = false
            isPodcastQueueActive = false
            userWantsPlayback = true
            player.shuffleModeEnabled = false
            player.repeatMode = Player.REPEAT_MODE_ALL
            val resolvedId = allItems.getOrNull(resolvedIndex)?.mediaId
            val prevId = lastAnnouncedStationId
            if (resolvedId != null && resolvedId != prevId) {
                lastAnnouncedStationId = resolvedId
                mainHandler.post { announceChannel(resolvedId, prevStationId = prevId) }
            }
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(allItems, resolvedIndex, C.TIME_UNSET)
            )
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val allItems = buildUnifiedRadioMediaItems()
            val autoPlay = repository.isAutoPlayEnabled()
            isLocalQueueActive = false
            isPodcastQueueActive = false
            userWantsPlayback = autoPlay
            player.shuffleModeEnabled = false
            player.repeatMode = Player.REPEAT_MODE_ALL
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(allItems, findLastStationIndex(), C.TIME_UNSET)
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaLibrarySession

    override fun onDestroy() {
        isAndroidAutoConnected = false
        liveBtCarConnected = false
        liveContinuousDriveMinutes = 0
        liveSwitchedToOfflineByRescue = false
        liveUserWantsPlayback = false
        liveFocusPausedForNavOrCall = false
        persistCurrentLocalPosition()
        pushWidgetUpdate(forcePlaying = false)
        mainHandler.removeCallbacksAndMessages(null)
        abandonAudioFocus()
        try {
            audioManager?.unregisterAudioPlaybackCallback(audioPlaybackCallback)
        } catch (_: Throwable) { }
        AudioVisualizerHub.isPlayingLive = false
        LiveCaptionManager.stop()
        voicePlayer.release()
        audioEnhancer.release()
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) { }
        ioExecutor.shutdownNow()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isAndroidAutoConnected: Boolean = false
        @Volatile
        var liveBtCarConnected: Boolean = false
        @Volatile
        var liveContinuousDriveMinutes: Int = 0
        @Volatile
        var liveSwitchedToOfflineByRescue: Boolean = false
        @Volatile
        var liveUserWantsPlayback: Boolean = false
        @Volatile
        var liveFocusPausedForNavOrCall: Boolean = false

        const val ROOT_ID = "voh_root"
        const val TAB_ALL = "tab_all"
        const val TAB_TRAFFIC = "tab_traffic"
        const val TAB_EXPLORE = "tab_explore"
        const val TAB_INTL = "tab_intl"
        const val TAB_MUSIC = "tab_music"
        const val TAB_SETTINGS = "tab_settings"

        const val CMD_PLAY_PODCAST = "vn.personal.vohradio.CMD_PLAY_PODCAST"
        const val CMD_REFRESH_PODCASTS = "vn.personal.vohradio.CMD_REFRESH_PODCASTS"
        const val CMD_SEEK_BACK_15 = "vn.personal.vohradio.CMD_SEEK_BACK_15"
        const val CMD_SEEK_FORWARD_30 = "vn.personal.vohradio.CMD_SEEK_FORWARD_30"
        const val CMD_SET_EQ_PRESET = "vn.personal.vohradio.CMD_SET_EQ_PRESET"
        const val CMD_SET_PODCAST_PRO = "vn.personal.vohradio.CMD_SET_PODCAST_PRO"
        const val CMD_CACHE_PODCASTS_NOW = "vn.personal.vohradio.CMD_CACHE_PODCASTS_NOW"
        const val ACTION_BT_CAR_CONNECTED = "vn.personal.vohradio.ACTION_BT_CAR_CONNECTED"
        const val ACTION_BT_CAR_DISCONNECTED = "vn.personal.vohradio.ACTION_BT_CAR_DISCONNECTED"
        const val EXTRA_EQ_PRESET = "eq_preset"
        const val EXTRA_CHANNEL_ID = "channel_id"
        const val EXTRA_EPISODE_ID = "episode_id"

        const val CMD_JUMP_VOVGT = "vn.personal.vohradio.CMD_JUMP_VOVGT"
        const val CMD_JUMP_LAST_RADIO = "vn.personal.vohradio.CMD_JUMP_LAST_RADIO"
        const val CMD_TOGGLE_RADIO_MUSIC = "vn.personal.vohradio.CMD_TOGGLE_RADIO_MUSIC"
        const val CMD_VOICE_QUERY = "vn.personal.vohradio.CMD_VOICE_QUERY"
        const val EXTRA_QUERY = "query"
        const val ACTION_WIDGET_TOGGLE_PLAY = "vn.personal.vohradio.WIDGET_TOGGLE_PLAY"
        const val ACTION_WIDGET_PREV = "vn.personal.vohradio.WIDGET_PREV"
        const val ACTION_WIDGET_NEXT = "vn.personal.vohradio.WIDGET_NEXT"
        const val CMD_RECONNECT = "vn.personal.vohradio.CMD_RECONNECT"
        const val CMD_RELOAD_CONFIG = "vn.personal.vohradio.CMD_RELOAD_CONFIG"
        const val CMD_SET_SLEEP_TIMER = "vn.personal.vohradio.CMD_SET_SLEEP_TIMER"
        const val CMD_REFRESH_METADATA = "vn.personal.vohradio.CMD_REFRESH_METADATA"
        const val CMD_PLAY_STATION_ID = "vn.personal.vohradio.CMD_PLAY_STATION_ID"
        const val CMD_PLAY_GREETING = "vn.personal.vohradio.CMD_PLAY_GREETING"
        const val CMD_PLAY_TET_WISH = "vn.personal.vohradio.CMD_PLAY_TET_WISH"
        const val CMD_PREVIEW_VOICE = "vn.personal.vohradio.CMD_PREVIEW_VOICE"
        const val CMD_TEST_REST_VOICE = "vn.personal.vohradio.CMD_TEST_REST_VOICE"
        const val CMD_RESET_DRIVE_TIMER = "vn.personal.vohradio.CMD_RESET_DRIVE_TIMER"
        const val CMD_TEST_FALLBACK_VOICE = "vn.personal.vohradio.CMD_TEST_FALLBACK_VOICE"
        const val CMD_SET_REST_REMINDER = "vn.personal.vohradio.CMD_SET_REST_REMINDER"
        const val CMD_PLAY_LOCAL_TRACK = "vn.personal.vohradio.CMD_PLAY_LOCAL_TRACK"
        const val CMD_RESCAN_MUSIC = "vn.personal.vohradio.CMD_RESCAN_MUSIC"
        const val CMD_TOGGLE_SHUFFLE = "vn.personal.vohradio.CMD_TOGGLE_SHUFFLE"
        const val CMD_CYCLE_REPEAT = "vn.personal.vohradio.CMD_CYCLE_REPEAT"
        const val CMD_SPEAK_TEXT = "vn.personal.vohradio.CMD_SPEAK_TEXT"
        const val CMD_SPEAK_WEATHER = "vn.personal.vohradio.CMD_SPEAK_WEATHER"
        const val EXTRA_SPEECH_TEXT = "speech_text"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_STATION_ID = "station_id"
        const val EXTRA_TRACK_ID = "track_id"
        const val EXTRA_SHUFFLE = "shuffle"
        const val EXTRA_RESUME_MS = "resume_ms"
    }
}
