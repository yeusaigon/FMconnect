package vn.personal.vohradio.data

import java.util.Locale

data class LocalTrack(
    val id: String,          // e.g. "local_12345" or "local_saf_<hash>"
    val title: String,
    val artist: String,
    val durationMs: Long,
    val uriString: String,
    val albumArtUri: String? = null
) {
    fun durationLabel(): String = formatDuration(durationMs)

    companion object {
        const val MIN_DURATION_MS = 180_000L // Filter >= 3 minutes as requested

        fun formatDuration(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val m = totalSec / 60L
            val s = totalSec % 60L
            return String.format(Locale.US, "%d:%02d", m, s)
        }
    }
}
