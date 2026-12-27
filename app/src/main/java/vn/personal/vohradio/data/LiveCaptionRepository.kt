package vn.personal.vohradio.data

import android.content.Context
import java.io.File

class LiveCaptionRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isCaptionsEnabled(): Boolean = prefs.getBoolean(KEY_CAPTIONS_ENABLED, false)

    fun setCaptionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CAPTIONS_ENABLED, enabled).apply()
    }

    fun isTranslateToViEnabled(): Boolean = prefs.getBoolean(KEY_TRANSLATE_VI, true)

    fun setTranslateToViEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TRANSLATE_VI, enabled).apply()
    }

    fun getVoskModelDir(): File = File(context.filesDir, VOSK_DIR_NAME)

    fun isAsrModelDownloaded(): Boolean {
        val dir = getVoskModelDir()
        if (!dir.exists() || !dir.isDirectory) return false
        return File(dir, "am/final.mdl").exists() &&
            File(dir, "conf/mfcc.conf").exists() &&
            File(dir, "graph").exists()
    }

    fun isMlKitViReadyCached(): Boolean = prefs.getBoolean(KEY_MLKIT_VI_READY, false)

    fun setMlKitViReadyCached(ready: Boolean) {
        prefs.edit().putBoolean(KEY_MLKIT_VI_READY, ready).apply()
    }

    fun isFullPackDownloaded(): Boolean = isAsrModelDownloaded() && isMlKitViReadyCached()

    fun getLocalStorageMb(): Long {
        val dir = getVoskModelDir()
        if (!dir.exists()) return 0L
        var bytes = 0L
        dir.walkTopDown().forEach { f -> if (f.isFile) bytes += f.length() }
        val mlkitEst = if (isMlKitViReadyCached()) 30L * 1024L * 1024L else 0L
        return ((bytes + mlkitEst) / (1024L * 1024L)).coerceAtLeast(if (bytes > 0L) 1L else 0L)
    }

    fun deleteVoskModelFiles() {
        val dir = getVoskModelDir()
        if (dir.exists()) dir.deleteRecursively()
        val tmp = File(context.filesDir, "${VOSK_DIR_NAME}_tmp")
        if (tmp.exists()) tmp.deleteRecursively()
        val zipTmp = File(context.cacheDir, VOSK_ZIP_NAME)
        if (zipTmp.exists()) zipTmp.delete()
        setCaptionsEnabled(false)
        setMlKitViReadyCached(false)
    }

    companion object {
        private const val PREFS_NAME = "fm_connect_live_captions"
        private const val KEY_CAPTIONS_ENABLED = "captions_enabled"
        private const val KEY_TRANSLATE_VI = "translate_vi"
        private const val KEY_MLKIT_VI_READY = "mlkit_vi_ready"
        const val VOSK_DIR_NAME = "vosk_en_model"
        const val VOSK_ZIP_NAME = "vosk-model-small-en-us-0.15.zip"
        const val VOSK_MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
    }
}
