package vn.personal.vohradio.data

import java.text.Normalizer
import java.util.Locale

/**
 * Pure-Kotlin Vietnamese voice query parser for Google Assistant / Gemini & Android Auto Search.
 * Handles diacritic-free matching, frequencies, international stations, offline tracks, and defaults.
 */
object VoiceIntentParser {

    fun normalize(raw: String): String {
        val replaced = raw.replace('đ', 'd').replace('Đ', 'D')
        return Normalizer.normalize(replaced, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .trim()
    }

    /**
     * Returns Pair(isMusic, targetId).
     * When isMusic == false, targetId is a VN or International station ID.
     */
    fun resolveMatch(
        rawQuery: String,
        stations: List<RadioStation>,
        tracks: List<LocalTrack>,
        lastRadioStationId: String?,
        lastLocalTrackId: String?,
        useSmartResume: Boolean
    ): Pair<Boolean, String?> {
        val q = normalize(rawQuery)
        if (q.isEmpty()) return false to lastRadioStationId

        // Direct frequency / international station triggers first
        when {
            q.contains("91.0") || q.contains("91 ") || q == "91" || q.contains("giao thong") || q.contains("vov") ->
                return false to "vovgthcm"
            q.contains("99.9") || q.contains("99 ") || q == "99" ->
                return false to "fm999mhz"
            q.contains("95.6") || q.contains("95 ") || q == "95" ->
                return false to "fm956mhz"
            q.contains("87.7") || q.contains("87 ") || q == "87" ->
                return false to "fm877mhz"
            q.contains("92.5") || q.contains("92 ") || q == "92" ->
                return false to "fm925mhz"
            q.contains("610") || q.contains("am 610") ->
                return false to "am610khz"
            q.contains("bbc") || q.contains("world service") || q.contains("quoc te") ->
                return false to "intl_bbc"
            q.contains("jazz") || q.contains("swiss") ->
                return false to "intl_swissjazz"
            q.contains("mellow") || q.contains("acoustic") ->
                return false to "intl_rpmellow"
            q.contains("fip") || q.contains("phap") || q.contains("france") ->
                return false to "intl_fip"
            q.contains("paradise") || q.contains("rock") || q.contains("indie") ->
                return false to "intl_paradise"
            q.contains("chill") || q.contains("groove") || q.contains("somafm") || q.contains("ambient") ->
                return false to "intl_groovesalad"
        }

        // Offline music triggers
        val wantsMusic = q.contains("nhac") || q.contains("music") || q.contains("offline") ||
            q.contains("bai hat") || q.contains("remix") || q.contains("bolero") || q.contains("playlist")
        if (wantsMusic) {
            val savedId = if (useSmartResume) lastLocalTrackId else null
            val specific = tracks.firstOrNull {
                val nt = normalize(it.title)
                q.length >= 4 && nt.contains(q)
            }
            return true to (specific?.id ?: savedId ?: tracks.firstOrNull()?.id)
        }

        // Specific track title/artist match
        val matchedTrack = tracks.firstOrNull {
            val nt = normalize(it.title)
            val na = normalize(it.artist)
            q.length >= 4 && (nt.contains(q) || na.contains(q))
        }
        if (matchedTrack != null) return true to matchedTrack.id

        // Exact station title / frequency match
        val matchedStation = stations.firstOrNull {
            val nt = normalize(it.title)
            val nf = normalize(it.freq)
            nt.contains(q) || nf.contains(q)
        }
        if (matchedStation != null) return false to matchedStation.id

        // Generic ("mở đài", "radio", "fm connect", etc.) -> play latest Radio station immediately
        return false to lastRadioStationId
    }
}
