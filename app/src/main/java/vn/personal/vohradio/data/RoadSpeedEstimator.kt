package vn.personal.vohradio.data

import android.location.Location
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class RoadSpeedEstimate(
    val limitKmh: Int,
    val roadName: String,
    val isEstimatedByClass: Boolean
)

/**
 * Best-effort OpenStreetMap (Overpass API) road speed limit lookup for Vietnam.
 * IMPORTANT HONESTY NOTE: Vietnam OSM explicit `maxspeed` coverage is sparse (<20%),
 * so when `maxspeed` is missing we fall back to Vietnam Circular 31/2019/TT-BGTVT
 * class defaults and flag [RoadSpeedEstimate.isEstimatedByClass] = true so UI shows `~`.
 * Throttled strictly (>= 50s AND >= 350m movement) to avoid overloading free public Overpass.
 */
class RoadSpeedEstimator {
    private var lastQueryAtMs = 0L
    private var lastQueryLat = 0.0
    private var lastQueryLng = 0.0
    private var lastEstimate: RoadSpeedEstimate? = null

    fun shouldQuery(lat: Double, lng: Double, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastQueryAtMs == 0L) return true
        if (nowMs - lastQueryAtMs < MIN_INTERVAL_MS) return false
        val dist = FloatArray(1)
        Location.distanceBetween(lastQueryLat, lastQueryLng, lat, lng, dist)
        return dist[0] >= MIN_DISTANCE_M
    }

    fun fetchNear(lat: Double, lng: Double, nowMs: Long = System.currentTimeMillis()): RoadSpeedEstimate? {
        if (!shouldQuery(lat, lng, nowMs)) return lastEstimate
        lastQueryAtMs = nowMs
        lastQueryLat = lat
        lastQueryLng = lng

        val ql = "[out:json][timeout:6];way(around:28,$lat,$lng)[\"highway\"~\"motorway|trunk|primary|secondary|tertiary|residential|unclassified\"];out tags 4;"
        val urlStr = "https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(ql, "UTF-8")
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_500
                readTimeout = 6_000
                useCaches = false
                setRequestProperty("User-Agent", "FMConnect-Android/32.0 (personal-radio-app)")
            }
            if (conn.responseCode !in 200..299) return lastEstimate
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val parsed = parseOverpassResponse(body)
            if (parsed != null) lastEstimate = parsed
            lastEstimate
        } catch (_: Exception) {
            lastEstimate
        }
    }

    fun reset() {
        lastQueryAtMs = 0L
        lastEstimate = null
    }

    companion object {
        private const val MIN_INTERVAL_MS = 50_000L
        private const val MIN_DISTANCE_M = 350f

        private val HIGHWAY_PRIORITY = mapOf(
            "motorway" to 7,
            "trunk" to 6,
            "primary" to 5,
            "secondary" to 4,
            "tertiary" to 3,
            "unclassified" to 2,
            "residential" to 1
        )

        fun parseMaxSpeedTag(raw: String?): Int? {
            if (raw.isNullOrBlank()) return null
            val first = raw.split(";", ",").first().trim()
            val digits = Regex("""(\d{2,3})""").find(first)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            return if (digits in 20..120) digits else null
        }

        fun defaultLimitForVietnamHighway(highwayClass: String?): Int? = when (highwayClass?.lowercase()) {
            "motorway" -> 100
            "trunk" -> 80
            "primary" -> 60
            "secondary" -> 60
            "tertiary" -> 50
            "unclassified" -> 50
            "residential" -> 40
            else -> null
        }

        fun parseOverpassResponse(jsonText: String): RoadSpeedEstimate? {
            return try {
                val root = JSONObject(jsonText)
                val elems = root.optJSONArray("elements") ?: return null
                var best: RoadSpeedEstimate? = null
                var bestScore = -1
                for (i in 0 until elems.length()) {
                    val tags = elems.optJSONObject(i)?.optJSONObject("tags") ?: continue
                    val hw = tags.optString("highway", "")
                    val explicit = parseMaxSpeedTag(tags.optString("maxspeed", ""))
                    val limit = explicit ?: defaultLimitForVietnamHighway(hw) ?: continue
                    val score = (if (explicit != null) 100 else 0) + (HIGHWAY_PRIORITY[hw] ?: 0)
                    if (score > bestScore) {
                        bestScore = score
                        val name = tags.optString("name", "").ifBlank { tags.optString("ref", "") }
                        best = RoadSpeedEstimate(
                            limitKmh = limit,
                            roadName = name,
                            isEstimatedByClass = explicit == null
                        )
                    }
                }
                best
            } catch (_: Exception) {
                null
            }
        }
    }
}
