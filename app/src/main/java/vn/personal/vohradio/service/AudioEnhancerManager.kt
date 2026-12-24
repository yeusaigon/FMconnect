package vn.personal.vohradio.service

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer

/**
 * Zero-permission hardware DSP wrapper for highway driving clarity.
 * Uses Android's built-in LoudnessEnhancer + Equalizer safely wrapped in try/catch
 * so unsupported car head units degrade gracefully without crashing.
 */
class AudioEnhancerManager {

    private var currentSessionId: Int = 0
    private var currentPreset: String = PRESET_OFF
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null

    fun attachSession(audioSessionId: Int, preset: String) {
        if (audioSessionId <= 0) return
        if (audioSessionId != currentSessionId) {
            release()
            currentSessionId = audioSessionId
            try {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            } catch (_: Throwable) {
                loudnessEnhancer = null
            }
            try {
                equalizer = Equalizer(0, audioSessionId)
            } catch (_: Throwable) {
                equalizer = null
            }
        }
        applyPreset(preset)
    }

    fun applyPreset(preset: String) {
        currentPreset = preset
        val active = preset != PRESET_OFF

        // 1. Voice Boost (LoudnessEnhancer gain in millibels)
        try {
            loudnessEnhancer?.let { le ->
                when (preset) {
                    PRESET_VOICE -> {
                        le.setTargetGain(650) // Crisp speech above highway/tire noise
                        le.enabled = true
                    }
                    PRESET_BASS -> {
                        le.setTargetGain(200)
                        le.enabled = true
                    }
                    PRESET_NIGHT -> {
                        le.setTargetGain(150) // Gentle leveling for low night volume
                        le.enabled = true
                    }
                    else -> {
                        le.setTargetGain(0)
                        le.enabled = false
                    }
                }
            }
        } catch (_: Throwable) { }

        // 2. 5-band (or N-band) EQ shaping based on center frequency
        try {
            equalizer?.let { eq ->
                if (!active) {
                    eq.enabled = false
                    return@let
                }
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val bands = eq.numberOfBands.toInt()
                for (i in 0 until bands) {
                    val freqHz = eq.getCenterFreq(i.toShort()) / 1000
                    val targetMb = when (preset) {
                        PRESET_VOICE -> when {
                            freqHz < 200 -> -250      // Cut road rumble
                            freqHz < 600 -> 150
                            freqHz <= 4000 -> 450     // Presence boost for human voice
                            else -> 120
                        }
                        PRESET_BASS -> when {
                            freqHz < 160 -> 480       // Warm car-door speaker punch
                            freqHz < 500 -> 200
                            freqHz <= 3000 -> 0
                            else -> 180
                        }
                        PRESET_NIGHT -> when {
                            freqHz < 200 -> 180
                            freqHz <= 2000 -> 120
                            else -> -280              // Soften harsh highs at night
                        }
                        else -> 0
                    }
                    eq.setBandLevel(i.toShort(), targetMb.coerceIn(minLevel, maxLevel).toShort())
                }
                eq.enabled = true
            }
        } catch (_: Throwable) { }
    }

    fun release() {
        try { loudnessEnhancer?.release() } catch (_: Throwable) { }
        try { equalizer?.release() } catch (_: Throwable) { }
        loudnessEnhancer = null
        equalizer = null
        currentSessionId = 0
    }

    companion object {
        const val PRESET_OFF = "off"
        const val PRESET_VOICE = "voice"
        const val PRESET_BASS = "bass"
        const val PRESET_NIGHT = "night"
    }
}
