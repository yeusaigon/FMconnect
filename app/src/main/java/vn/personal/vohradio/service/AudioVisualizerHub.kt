package vn.personal.vohradio.service

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared lock-free spectrum bridge between ExoPlayer's audio thread and AudioVisualizerView.
 * Runs completely offline inside Media3 — zero RECORD_AUDIO permission required.
 */
object AudioVisualizerHub {
    const val BAND_COUNT = 28

    @Volatile
    var isUiObserving: Boolean = false

    @Volatile
    var isPlayingLive: Boolean = false

    private val lock = Any()
    private val bands = FloatArray(BAND_COUNT)
    private var peak = 0f

    fun publishBands(newBands: FloatArray, newPeak: Float) {
        synchronized(lock) {
            for (i in 0 until BAND_COUNT) {
                val target = newBands[i].coerceIn(0f, 1f)
                val cur = bands[i]
                // Fast attack, graceful fluid decay (Apple Music feel)
                bands[i] = if (target > cur) cur + (target - cur) * 0.58f else cur + (target - cur) * 0.16f
            }
            peak = if (newPeak > peak) peak + (newPeak - peak) * 0.6f else peak + (newPeak - peak) * 0.15f
        }
    }

    fun decayIdle() {
        synchronized(lock) {
            for (i in 0 until BAND_COUNT) bands[i] *= 0.86f
            peak *= 0.86f
        }
    }

    fun snapshotInto(outBands: FloatArray): Float {
        synchronized(lock) {
            System.arraycopy(bands, 0, outBands, 0, minOf(outBands.size, BAND_COUNT))
            return peak
        }
    }
}

/**
 * Lossless pass-through Media3 BaseAudioProcessor that analyzes live PCM audio with a
 * lightweight 256-point Radix-2 FFT only when Player lớn is visible on screen.
 */
@UnstableApi
class AudioVisualizerProcessor : BaseAudioProcessor() {

    private val fftSize = 256
    private val hann = FloatArray(fftSize) { i ->
        (0.5f * (1f - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val sampleRing = FloatArray(fftSize)
    private var ringPos = 0
    private var samplesSinceFft = 0

    // Pre-allocated scratch buffers (zero allocations on audio thread)
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val rawBands = FloatArray(AudioVisualizerHub.BAND_COUNT)

    // Pre-allocated 16kHz mono speech tap for optional Phone-only Live Captions
    private val captionChunkSize = 2048
    private val captionChunk = ShortArray(captionChunkSize)
    private var captionChunkPos = 0
    private var captionPhase = 0.0
    private var prevCaptionMono = 0f

    // Log-spaced bin indices across bins 1..120 (~170 Hz .. 10 kHz at 44.1/48 kHz)
    private val binStarts = IntArray(AudioVisualizerHub.BAND_COUNT)
    private val binEnds = IntArray(AudioVisualizerHub.BAND_COUNT)

    init {
        val maxBin = fftSize / 2 - 4
        for (i in 0 until AudioVisualizerHub.BAND_COUNT) {
            val t0 = i.toDouble() / AudioVisualizerHub.BAND_COUNT
            val t1 = (i + 1).toDouble() / AudioVisualizerHub.BAND_COUNT
            val b0 = (1 + (maxBin - 1) * Math.pow(t0, 1.85)).toInt().coerceIn(1, maxBin)
            val b1 = (1 + (maxBin - 1) * Math.pow(t1, 1.85)).toInt().coerceIn(b0 + 1, maxBin + 1)
            binStarts[i] = b0
            binEnds[i] = b1
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        ) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val needViz = AudioVisualizerHub.isUiObserving
        val needCap = LiveCaptionManager.isCapturingActive
        if (needViz || needCap) {
            val startPos = inputBuffer.position()
            val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
            val srcRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

            if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
                val frameBytes = channels * 2
                var pos = startPos
                while (pos + frameBytes <= inputBuffer.limit()) {
                    val s0 = inputBuffer.getShort(pos) / 32768f
                    val mono = if (needCap && channels >= 2) {
                        val s1 = inputBuffer.getShort(pos + 2) / 32768f
                        (s0 + s1) * 0.5f
                    } else s0
                    if (needViz) pushSample(s0)
                    if (needCap) pushCaptionSample(mono, srcRate)
                    pos += frameBytes
                }
            } else if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
                val frameBytes = channels * 4
                var pos = startPos
                while (pos + frameBytes <= inputBuffer.limit()) {
                    val s0 = inputBuffer.getFloat(pos).coerceIn(-1f, 1f)
                    val mono = if (needCap && channels >= 2) {
                        val s1 = inputBuffer.getFloat(pos + 4).coerceIn(-1f, 1f)
                        (s0 + s1) * 0.5f
                    } else s0
                    if (needViz) pushSample(s0)
                    if (needCap) pushCaptionSample(mono, srcRate)
                    pos += frameBytes
                }
            }
        }

        // Lossless audio pass-through
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    private fun pushCaptionSample(mono: Float, srcRate: Int) {
        val smoothed = (prevCaptionMono + mono) * 0.5f
        prevCaptionMono = mono
        captionPhase += 16000.0 / srcRate.toDouble()
        while (captionPhase >= 1.0) {
            captionPhase -= 1.0
            captionChunk[captionChunkPos++] = (smoothed.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            if (captionChunkPos >= captionChunkSize) {
                captionChunkPos = 0
                LiveCaptionManager.offerPcm16k(captionChunk.copyOf())
            }
        }
    }

    private fun pushSample(s: Float) {
        sampleRing[ringPos] = s
        ringPos = (ringPos + 1) % fftSize
        samplesSinceFft++
        // Update spectrum every ~1024 samples (~22 ms at 44.1/48 kHz -> ~45 fps)
        if (samplesSinceFft >= 1024) {
            samplesSinceFft = 0
            computeSpectrum()
        }
    }

    private fun computeSpectrum() {
        var sumSq = 0f
        for (i in 0 until fftSize) {
            val v = sampleRing[(ringPos + i) % fftSize]
            sumSq += v * v
            real[i] = v * hann[i]
            imag[i] = 0f
        }
        val rms = sqrt(sumSq / fftSize)
        fft256(real, imag)

        var maxBand = 0f
        for (b in 0 until AudioVisualizerHub.BAND_COUNT) {
            var acc = 0f
            var cnt = 0
            for (k in binStarts[b] until binEnds[b]) {
                val re = real[k]
                val im = imag[k]
                acc += sqrt(re * re + im * im)
                cnt++
            }
            val mag = if (cnt > 0) acc / cnt else 0f
            // Speech-friendly dB scaling so voice radio & music both animate richly
            val db = 20f * log10((mag * 0.25f + 1e-5f).toDouble()).toFloat()
            val norm = ((db + 52f) / 42f).coerceIn(0f, 1f)
            rawBands[b] = norm
            if (norm > maxBand) maxBand = norm
        }
        AudioVisualizerHub.publishBands(rawBands, (rms * 3.8f).coerceAtMost(maxBand.coerceAtLeast(rms * 3.2f)))
    }

    // Iterative in-place Radix-2 Cooley-Tukey FFT (256 points, zero allocations)
    private fun fft256(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wlenRe = cos(ang).toFloat()
            val wlenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wlenRe - wIm * wlenIm
                    wIm = wRe * wlenIm + wIm * wlenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    override fun onFlush() {
        sampleRing.fill(0f)
        ringPos = 0
        samplesSinceFft = 0
        captionChunkPos = 0
        captionPhase = 0.0
        prevCaptionMono = 0f
    }

    override fun onReset() {
        onFlush()
    }
}
