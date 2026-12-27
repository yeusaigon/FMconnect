package vn.personal.vohradio.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONArray
import vn.personal.vohradio.data.VietnamCalendar
import java.text.Normalizer
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID

/**
 * Plays embedded Neural Vietnamese MP3 voice clips (Hoai My female / Nam Minh male) offline.
 * Zero network latency, studio-quality radio announcer tone.
 */
class VoicePromptPlayer(
    private val context: Context,
    private val volumeProvider: () -> Float = { 0.55f },
    private val onStartSpeaking: () -> Unit,
    private val onDoneSpeaking: () -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<String>()
    private var mediaPlayer: MediaPlayer? = null
    private var isPlayingSequence = false
    private var onSequenceComplete: (() -> Unit)? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsViAvailable = false
    private var pendingTtsText: String? = null
    private var ttsSpeaking = false
    private val speakingSafetyWatchdog = Runnable {
        if (ttsSpeaking || isPlayingSequence) {
            stopCurrent()
        }
    }

    private val supportedNames: Set<String> by lazy {
        try {
            val raw = context.assets.open("voice/names_index.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun normalizeKey(input: String): String {
        val replaced = input.replace('đ', 'd').replace('Đ', 'D')
        val nfd = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .trim()
            .replace(Regex("\\s+"), "_")
    }

    private fun assetExists(relPath: String): Boolean {
        return try {
            context.assets.openFd(relPath).use { true }
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveNameClips(voiceId: String, rawUserName: String): List<String> {
        val base = "voice/$voiceId"
        val clean = rawUserName.trim()
        if (clean.isEmpty()) return listOf("$base/sys/title_ban.mp3")

        val fullKey = normalizeKey(clean)
        if (fullKey in supportedNames && assetExists("$base/name/$fullKey.mp3")) {
            return listOf("$base/name/$fullKey.mp3")
        }

        val tokens = fullKey.split("_").filter { it.isNotBlank() }
        val result = mutableListOf<String>()

        if (tokens.size >= 2) {
            val honorific = tokens.first()
            val lastTwo = "${tokens[tokens.size - 2]}_${tokens.last()}"
            if (lastTwo in supportedNames && assetExists("$base/name/$lastTwo.mp3")) {
                return listOf("$base/name/$lastTwo.mp3")
            }
            if (honorific in setOf("anh", "chi", "em", "co", "chu", "bac", "ban")) {
                result.add("$base/sys/title_$honorific.mp3")
            }
            val givenName = tokens.last()
            if (givenName in supportedNames && assetExists("$base/name/$givenName.mp3")) {
                result.add("$base/name/$givenName.mp3")
                return result
            }
        } else if (tokens.size == 1) {
            val single = tokens[0]
            if (single in supportedNames && assetExists("$base/name/$single.mp3")) {
                return listOf("$base/name/$single.mp3")
            }
        }
        return listOf("$base/sys/title_ban.mp3")
    }

    fun playFrequency(voiceId: String, stationId: String) {
        val clip = "voice/$voiceId/freq/$stationId.mp3"
        if (assetExists(clip)) {
            playClips(listOf(clip))
        }
    }

    fun playDriveClip(voiceId: String, clipFileName: String) {
        val clip = "voice/$voiceId/drive/$clipFileName"
        if (assetExists(clip)) {
            playClips(listOf(clip))
        }
    }

    fun playRestReminder(voiceId: String, minutes: Int) {
        val key = when {
            minutes <= 60 -> "rest_60.mp3"
            minutes <= 90 -> "rest_90.mp3"
            minutes <= 120 -> "rest_120.mp3"
            else -> "rest_180.mp3"
        }
        playDriveClip(voiceId, key)
    }

    fun playStartupGreeting(
        voiceId: String,
        userName: String,
        onComplete: (() -> Unit)? = null
    ) {
        val base = "voice/$voiceId"
        val info = VietnamCalendar.buildTodayInfo(userName)
        val clips = mutableListOf<String>()

        clips.add("$base/sys/${info.timeGreetingKey}.mp3")
        clips.addAll(resolveNameClips(voiceId, userName))
        clips.add("$base/sys/hom_nay_la.mp3")
        clips.add("$base/sys/dow_${info.dayOfWeekIndex}.mp3")
        clips.add("$base/sys/ngay.mp3")
        clips.add("$base/num/n_${info.day}.mp3")
        clips.add("$base/sys/thang.mp3")
        clips.add("$base/num/n_${info.month}.mp3")

        val yearClip = "$base/num/y_${info.year}.mp3"
        if (assetExists(yearClip)) {
            clips.add("$base/sys/nam.mp3")
            clips.add(yearClip)
        }

        if (info.holidayKey != null) {
            val hClip = "$base/holiday/${info.holidayKey}.mp3"
            if (assetExists(hClip)) clips.add(hClip)
        }
        if (info.tetWishClip != null) {
            val wishClip = "$base/holiday/${info.tetWishClip}"
            if (assetExists(wishClip)) clips.add(wishClip)
        }

        val valid = clips.filter { assetExists(it) }
        if (valid.isNotEmpty()) {
            playClips(valid, onComplete)
        } else {
            onComplete?.invoke()
        }
    }

    /**
     * Speaks short dynamic Vietnamese prompts (speed limit quick-cycle, over-speed alert,
     * morning weather forecast) via Android system TextToSpeech, gracefully skipping if
     * the device lacks a Vietnamese TTS pack.
     */
    fun speakDynamicText(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        mainHandler.post {
            if (tts == null) {
                pendingTtsText = clean
                tts = TextToSpeech(context.applicationContext) { status ->
                    mainHandler.post {
                        if (status == TextToSpeech.SUCCESS) {
                            val engine = tts
                            val res = engine?.setLanguage(Locale("vi", "VN")) ?: TextToSpeech.LANG_MISSING_DATA
                            ttsViAvailable = res != TextToSpeech.LANG_MISSING_DATA &&
                                res != TextToSpeech.LANG_NOT_SUPPORTED
                            if (ttsViAvailable) {
                                engine?.setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .build()
                                )
                                engine?.setSpeechRate(1.02f)
                                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                    override fun onStart(utteranceId: String?) {
                                        mainHandler.post {
                                            if (!ttsSpeaking) {
                                                ttsSpeaking = true
                                                onStartSpeaking()
                                            }
                                        }
                                    }

                                    override fun onDone(utteranceId: String?) {
                                        mainHandler.post { finishTts() }
                                    }

                                    @Deprecated("Deprecated in Java")
                                    override fun onError(utteranceId: String?) {
                                        mainHandler.post { finishTts() }
                                    }
                                })
                                ttsReady = true
                                val queued = pendingTtsText
                                pendingTtsText = null
                                if (!queued.isNullOrBlank()) speakQueuedTts(queued)
                            } else {
                                pendingTtsText = null
                                ttsReady = false
                            }
                        } else {
                            pendingTtsText = null
                            ttsReady = false
                        }
                    }
                }
                return@post
            }
            if (!ttsReady) {
                pendingTtsText = clean
                return@post
            }
            if (ttsViAvailable) speakQueuedTts(clean)
        }
    }

    private fun speakQueuedTts(text: String) {
        val engine = tts ?: return
        val vol = volumeProvider().coerceIn(0.05f, 1.0f)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol) }
        val uttId = "fm_${UUID.randomUUID()}"
        try {
            mainHandler.removeCallbacks(speakingSafetyWatchdog)
            mainHandler.postDelayed(speakingSafetyWatchdog, 15_000L)
            val rc = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, uttId)
            if (rc != TextToSpeech.SUCCESS) {
                finishTts()
            }
        } catch (_: Exception) {
            finishTts()
        }
    }

    private fun finishTts() {
        mainHandler.removeCallbacks(speakingSafetyWatchdog)
        if (ttsSpeaking) {
            ttsSpeaking = false
            if (!isPlayingSequence) onDoneSpeaking()
        }
    }

    fun playTetWishSample(voiceId: String) {
        val base = "voice/$voiceId"
        val info = VietnamCalendar.buildTodayInfo("")
        val wishFile = info.tetWishClip ?: "tet_newyear.mp3"
        val clip = "$base/holiday/$wishFile"
        if (assetExists(clip)) {
            playClips(listOf(clip))
        }
    }

    private fun playClips(clips: List<String>, onComplete: (() -> Unit)? = null) {
        mainHandler.post {
            stopCurrent()
            queue.clear()
            queue.addAll(clips)
            onSequenceComplete = onComplete
            isPlayingSequence = true
            mainHandler.removeCallbacks(speakingSafetyWatchdog)
            mainHandler.postDelayed(speakingSafetyWatchdog, 20_000L)
            onStartSpeaking()
            playNext()
        }
    }

    private fun playNext() {
        val nextAsset = queue.pollFirst()
        if (nextAsset == null) {
            mainHandler.removeCallbacks(speakingSafetyWatchdog)
            isPlayingSequence = false
            val cb = onSequenceComplete
            onSequenceComplete = null
            onDoneSpeaking()
            cb?.invoke()
            return
        }
        try {
            val afd = context.assets.openFd(nextAsset)
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener {
                it.release()
                if (mediaPlayer === it) mediaPlayer = null
                playNext()
            }
            mp.setOnErrorListener { player, _, _ ->
                player.release()
                if (mediaPlayer === player) mediaPlayer = null
                playNext()
                true
            }
            mp.prepare()
            val vol = volumeProvider().coerceIn(0.05f, 1.0f)
            mp.setVolume(vol, vol)
            mp.start()
        } catch (_: Exception) {
            playNext()
        }
    }

    fun stopCurrent() {
        mainHandler.removeCallbacks(speakingSafetyWatchdog)
        queue.clear()
        onSequenceComplete = null
        mediaPlayer?.let {
            try {
                if (it.isPlaying) it.stop()
                it.release()
            } catch (_: Exception) { }
        }
        mediaPlayer = null
        if (isPlayingSequence) {
            isPlayingSequence = false
            onDoneSpeaking()
        }
        try {
            tts?.stop()
        } catch (_: Exception) { }
        finishTts()
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        stopCurrent()
        try {
            tts?.shutdown()
        } catch (_: Exception) { }
        tts = null
        ttsReady = false
    }
}
