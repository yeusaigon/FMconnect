package vn.personal.vohradio.data

import java.io.File

/**
 * Pure Kotlin policy & helpers for optional Phone-only Live Subtitles (English -> Vietnamese)
 * on International 24/7 radio streams. Zero Android dependencies for fast JVM unit testing.
 */
object LiveCaptionPolicy {

    const val MODEL_PACK_APPROX_MB = 70
    const val MAX_SUBTITLE_WINDOW_CHARS = 155
    const val PARTIAL_TRANSLATE_DEBOUNCE_MS = 1_500L

    /**
     * Strictly Phone-only: disabled on Android Car Head-Units, Android Auto projection,
     * and car landscape cockpits so drivers never face moving text or extra CPU load.
     */
    fun isDeviceEligibleForCaptions(
        envMode: DeviceRunMode,
        postureMode: UiPostureMode,
        isCarLandscape: Boolean
    ): Boolean {
        if (envMode != DeviceRunMode.STANDALONE_PHONE) return false
        if (isCarLandscape) return false
        if (postureMode == UiPostureMode.CAR_HEAD_UNIT_COCKPIT) return false
        return true
    }

    /**
     * Live captions apply only to International 24/7 streams (e.g. BBC World Service).
     */
    fun isStationEligibleForCaptions(stationId: String?): Boolean {
        return InternationalCatalog.isInternationalId(stationId)
    }

    fun formatRollingSubtitleWindow(
        finalSentences: List<String>,
        activePartial: String,
        maxChars: Int = MAX_SUBTITLE_WINDOW_CHARS
    ): String {
        val parts = ArrayList<String>(finalSentences.size + 1)
        for (s in finalSentences) {
            val clean = s.trim()
            if (clean.isNotEmpty()) parts.add(clean)
        }
        val pClean = activePartial.trim()
        if (pClean.isNotEmpty()) parts.add(pClean)
        val joined = parts.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        if (joined.length <= maxChars) return joined
        val sliced = joined.takeLast(maxChars)
        val firstSpace = sliced.indexOf(' ')
        return if (firstSpace in 1 until 18) "…${sliced.substring(firstSpace + 1)}" else "…$sliced"
    }

    fun shouldTriggerTranslation(
        sourceText: String,
        lastTranslatedSource: String,
        lastTranslatedAtMs: Long,
        nowMs: Long,
        isFinal: Boolean
    ): Boolean {
        val clean = sourceText.trim()
        if (clean.length < 4 || clean == lastTranslatedSource) return false
        if (isFinal) return true
        if ((nowMs - lastTranslatedAtMs) < PARTIAL_TRANSLATE_DEBOUNCE_MS) return false
        val newWords = clean.length - lastTranslatedSource.length
        return lastTranslatedSource.isEmpty() || newWords >= 10 || !clean.startsWith(lastTranslatedSource)
    }

    /** Zip-Slip safe target resolution when unpacking downloaded ASR models. */
    fun resolveSafeZipEntryFile(destDir: File, entryName: String): File? {
        if (entryName.isBlank()) return null
        val destCanonical = destDir.canonicalFile
        val target = File(destCanonical, entryName).canonicalFile
        val destPathWithSep = if (destCanonical.path.endsWith(File.separator)) {
            destCanonical.path
        } else {
            destCanonical.path + File.separator
        }
        return if (target.path.startsWith(destPathWithSep)) target else null
    }
}
