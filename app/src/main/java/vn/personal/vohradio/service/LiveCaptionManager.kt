package vn.personal.vohradio.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import vn.personal.vohradio.data.LiveCaptionPolicy
import vn.personal.vohradio.data.LiveCaptionRepository
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream

data class LiveCaptionState(
    val engineActive: Boolean = false,
    val enText: String = "",
    val viText: String = "",
    val statusText: String = ""
)

/**
 * Phone-only optional offline ASR (Vosk English) + On-Device Translation (ML Kit en -> vi).
 * Never ships large models in the APK; downloads only on explicit user request and runs purely
 * on decoded ExoPlayer 16kHz PCM frames without requiring RECORD_AUDIO permission.
 */
object LiveCaptionManager {

    @Volatile
    var isCapturingActive: Boolean = false
        private set

    @Volatile
    var translateToVi: Boolean = true

    @Volatile
    var currentState: LiveCaptionState = LiveCaptionState()
        private set

    private val listeners = LinkedHashSet<(LiveCaptionState) -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pcmQueue = ArrayBlockingQueue<ShortArray>(24)
    private val workerRunning = AtomicBoolean(false)
    private val downloadCancelled = AtomicBoolean(false)
    private val workerExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "fm_caption_asr").apply { priority = Thread.NORM_PRIORITY - 1 }
    }
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "fm_caption_dl")
    }

    @Volatile
    private var voskModel: Model? = null
    @Volatile
    private var recognizer: Recognizer? = null
    @Volatile
    private var translator: Translator? = null
    @Volatile
    private var isDownloadingNow: Boolean = false

    private val finalSentences = ArrayDeque<String>()
    private var lastPartialEn: String = ""
    private var lastTranslatedEn: String = ""
    private var lastTranslateAtMs: Long = 0L
    private var lastEnEmitMs: Long = 0L

    fun addListener(listener: (LiveCaptionState) -> Unit) {
        synchronized(listeners) { listeners.add(listener) }
        listener(currentState)
    }

    fun removeListener(listener: (LiveCaptionState) -> Unit) {
        synchronized(listeners) { listeners.remove(listener) }
    }

    private fun publishState(state: LiveCaptionState) {
        currentState = state
        mainHandler.post {
            val snap = synchronized(listeners) { listeners.toList() }
            for (cb in snap) cb(state)
        }
    }

    fun offerPcm16k(samples: ShortArray) {
        if (!isCapturingActive) return
        // Non-blocking: drop oldest buffer if ASR falls behind so ExoPlayer audio NEVER glitches
        if (!pcmQueue.offer(samples)) {
            pcmQueue.poll()
            pcmQueue.offer(samples)
        }
    }

    fun startIfReady(context: Context, enableViTranslation: Boolean) {
        val repo = LiveCaptionRepository(context.applicationContext)
        translateToVi = enableViTranslation
        if (!repo.isAsrModelDownloaded()) {
            stop()
            return
        }
        if (workerRunning.get() && isCapturingActive) {
            publishState(currentState.copy(engineActive = true))
            return
        }
        pcmQueue.clear()
        finalSentences.clear()
        lastPartialEn = ""
        lastTranslatedEn = ""
        lastTranslateAtMs = 0L
        workerRunning.set(true)
        isCapturingActive = true
        publishState(LiveCaptionState(engineActive = true, enText = "", viText = "", statusText = "Đang nghe giọng tiếng Anh…"))

        val appCtx = context.applicationContext
        val modelPath = repo.getVoskModelDir().absolutePath
        workerExecutor.execute { runRecognitionLoop(appCtx, modelPath) }
    }

    fun stop() {
        isCapturingActive = false
        workerRunning.set(false)
        pcmQueue.clear()
        finalSentences.clear()
        lastPartialEn = ""
        lastTranslatedEn = ""
        publishState(LiveCaptionState(engineActive = false))
    }

    private fun ensureTranslator(): Translator {
        translator?.let { return it }
        val opts = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.VIETNAMESE)
            .build()
        return Translation.getClient(opts).also { translator = it }
    }

    private fun runRecognitionLoop(context: Context, modelPath: String) {
        try {
            LibVosk.setLogLevel(LogLevel.WARNINGS)
            val model = voskModel ?: Model(modelPath).also { voskModel = it }
            val rec = Recognizer(model, 16000f).apply {
                setEndpointerDelays(2.8f, 0.7f, 10.0f)
            }
            recognizer = rec
            ensureTranslator()

            while (workerRunning.get() && isCapturingActive) {
                val chunk = pcmQueue.poll(250, TimeUnit.MILLISECONDS) ?: continue
                val isFinal = rec.acceptWaveForm(chunk, chunk.size)
                val now = System.currentTimeMillis()
                if (isFinal) {
                    val txt = parseJsonField(rec.result, "text")
                    if (txt.isNotBlank()) {
                        if (finalSentences.size >= 3) finalSentences.removeFirst()
                        finalSentences.addLast(txt)
                        lastPartialEn = ""
                        emitCaptionsAndMaybeTranslate(now, isFinal = true)
                    }
                } else if (now - lastEnEmitMs >= 260L) {
                    val partial = parseJsonField(rec.partialResult, "partial")
                    if (partial != lastPartialEn) {
                        lastPartialEn = partial
                        lastEnEmitMs = now
                        emitCaptionsAndMaybeTranslate(now, isFinal = false)
                    }
                }
            }
        } catch (t: Throwable) {
            publishState(
                LiveCaptionState(
                    engineActive = false,
                    enText = "",
                    viText = "",
                    statusText = "Lỗi phụ đề: ${t.message ?: "khởi tạo"}"
                )
            )
            isCapturingActive = false
            workerRunning.set(false)
        } finally {
            try { recognizer?.close() } catch (_: Throwable) { }
            recognizer = null
            if (!isCapturingActive) {
                releaseHeavyResources()
            }
        }
    }

    private fun emitCaptionsAndMaybeTranslate(nowMs: Long, isFinal: Boolean) {
        val enWindow = LiveCaptionPolicy.formatRollingSubtitleWindow(finalSentences.toList(), lastPartialEn)
        if (enWindow.isBlank()) return
        val cur = currentState
        publishState(
            cur.copy(
                engineActive = true,
                enText = enWindow,
                viText = if (translateToVi) cur.viText else "",
                statusText = ""
            )
        )
        if (translateToVi && LiveCaptionPolicy.shouldTriggerTranslation(enWindow, lastTranslatedEn, lastTranslateAtMs, nowMs, isFinal)) {
            lastTranslatedEn = enWindow
            lastTranslateAtMs = nowMs
            val tr = ensureTranslator()
            tr.translate(enWindow)
                .addOnSuccessListener { viOut ->
                    if (isCapturingActive && translateToVi) {
                        publishState(currentState.copy(viText = viOut.trim()))
                    }
                }
        }
    }

    private fun releaseHeavyResources() {
        try { voskModel?.close() } catch (_: Throwable) { }
        voskModel = null
        try { translator?.close() } catch (_: Throwable) { }
        translator = null
    }

    private fun parseJsonField(raw: String?, field: String): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            JSONObject(raw).optString(field, "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    fun isDownloading(): Boolean = isDownloadingNow

    fun cancelDownload() {
        downloadCancelled.set(true)
    }

    fun downloadPackAsync(
        context: Context,
        onProgress: (percent: Int, stageLabel: String) -> Unit,
        onComplete: (success: Boolean, message: String) -> Unit
    ) {
        if (isDownloadingNow) return
        val appCtx = context.applicationContext
        val repo = LiveCaptionRepository(appCtx)
        isDownloadingNow = true
        downloadCancelled.set(false)

        fun postProgress(pct: Int, label: String) = mainHandler.post { onProgress(pct, label) }
        fun postDone(ok: Boolean, msg: String) = mainHandler.post {
            isDownloadingNow = false
            onComplete(ok, msg)
        }

        ioExecutor.execute {
            var conn: HttpURLConnection? = null
            val zipFile = File(appCtx.cacheDir, LiveCaptionRepository.VOSK_ZIP_NAME)
            val tmpDir = File(appCtx.filesDir, "${LiveCaptionRepository.VOSK_DIR_NAME}_tmp")
            val finalDir = repo.getVoskModelDir()

            try {
                // Step 1: Download Vosk small-en zip (~39.3 MB) unless already extracted
                if (!repo.isAsrModelDownloaded()) {
                    postProgress(2, "Đang kết nối tải gói nhận dạng tiếng Anh (~40 MB)…")
                    conn = (URL(LiveCaptionRepository.VOSK_MODEL_URL).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 12_000
                        readTimeout = 20_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "FMConnectAuto (Android)")
                    }
                    if (conn.responseCode !in 200..299) {
                        postDone(false, "Máy chủ gói tiếng Anh phản hồi lỗi (${conn.responseCode}).")
                        return@execute
                    }
                    val total = conn.contentLengthLong.coerceAtLeast(41_000_000L)
                    var downloaded = 0L
                    BufferedInputStream(conn.inputStream, 16_384).use { input ->
                        FileOutputStream(zipFile).use { output ->
                            val buf = ByteArray(16_384)
                            while (true) {
                                if (downloadCancelled.get()) {
                                    zipFile.delete()
                                    postDone(false, "Đã hủy tải gói phụ đề.")
                                    return@execute
                                }
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val pct = ((downloaded * 70L) / total).toInt().coerceIn(2, 70)
                                postProgress(pct, "Đang tải gói tiếng Anh (${downloaded / (1024 * 1024)}/${total / (1024 * 1024)} MB)…")
                            }
                        }
                    }

                    // Step 2: Safely unzip & flatten outer folder
                    postProgress(73, "Đang giải nén mô hình nhận dạng giọng nói…")
                    if (tmpDir.exists()) tmpDir.deleteRecursively()
                    tmpDir.mkdirs()
                    ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                        val buf = ByteArray(16_384)
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (downloadCancelled.get()) {
                                tmpDir.deleteRecursively()
                                zipFile.delete()
                                postDone(false, "Đã hủy tải gói phụ đề.")
                                return@execute
                            }
                            val strippedName = entry.name.substringAfter('/', entry.name)
                            if (strippedName.isNotEmpty() && strippedName != entry.name) {
                                val outFile = LiveCaptionPolicy.resolveSafeZipEntryFile(tmpDir, strippedName)
                                if (outFile != null) {
                                    if (entry.isDirectory) {
                                        outFile.mkdirs()
                                    } else {
                                        outFile.parentFile?.mkdirs()
                                        FileOutputStream(outFile).use { fos ->
                                            var len = zis.read(buf)
                                            while (len > 0) {
                                                fos.write(buf, 0, len)
                                                len = zis.read(buf)
                                            }
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                    zipFile.delete()

                    if (finalDir.exists()) finalDir.deleteRecursively()
                    if (!tmpDir.renameTo(finalDir) || !repo.isAsrModelDownloaded()) {
                        tmpDir.deleteRecursively()
                        postDone(false, "Giải nén mô hình tiếng Anh không hoàn chỉnh.")
                        return@execute
                    }
                }

                // Step 3: Download Google ML Kit On-Device EN -> VI Translation (~30 MB)
                postProgress(82, "Đang tải gói dịch Anh → Việt offline (~30 MB)…")
                val tr = ensureTranslator()
                val cond = DownloadConditions.Builder().build()
                Tasks.await(tr.downloadModelIfNeeded(cond), 120, TimeUnit.SECONDS)
                repo.setMlKitViReadyCached(true)
                postProgress(100, "Hoàn tất!")
                postDone(true, "Đã tải xong gói phụ đề & dịch tiếng Việt.")
            } catch (t: Throwable) {
                tmpDir.deleteRecursively()
                zipFile.delete()
                postDone(false, "Chưa tải xong gói phụ đề: ${t.message ?: "kiểm tra mạng Wi-Fi/4G"}")
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) { }
            }
        }
    }

    fun deleteAllModelsAsync(context: Context, onComplete: () -> Unit) {
        stop()
        releaseHeavyResources()
        val appCtx = context.applicationContext
        val repo = LiveCaptionRepository(appCtx)
        ioExecutor.execute {
            repo.deleteVoskModelFiles()
            try {
                val mgr = RemoteModelManager.getInstance()
                val enModel = TranslateRemoteModel.Builder(TranslateLanguage.ENGLISH).build()
                val viModel = TranslateRemoteModel.Builder(TranslateLanguage.VIETNAMESE).build()
                try { Tasks.await(mgr.deleteDownloadedModel(enModel), 10, TimeUnit.SECONDS) } catch (_: Throwable) { }
                try { Tasks.await(mgr.deleteDownloadedModel(viModel), 10, TimeUnit.SECONDS) } catch (_: Throwable) { }
            } catch (_: Throwable) { }
            mainHandler.post { onComplete() }
        }
    }
}
