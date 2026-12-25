package vn.personal.vohradio.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class MorningWeatherReport(
    val currentTempC: Int,
    val maxTempC: Int,
    val minTempC: Int,
    val rainChancePct: Int,
    val weatherCode: Int,
    val conditionVi: String,
    val spokenVi: String
)

/**
 * Fetches concise Vietnam weather forecast via Open-Meteo (free, open-source, ZERO API key).
 * Cached locally for 3 hours inside [DriverToolsRepository] to stay fast & network-light.
 */
object MorningWeatherService {
    private const val CACHE_TTL_MS = 3L * 60L * 60L * 1000L

    fun fetchWeatherSummary(
        repo: DriverToolsRepository,
        lat: Double?,
        lng: Double?,
        forceRefresh: Boolean = false
    ): String? {
        val now = System.currentTimeMillis()
        val cached = repo.getCachedWeatherSpeech()
        if (!forceRefresh && cached.isNotBlank() && now - repo.getCachedWeatherTimeMs() < CACHE_TTL_MS) {
            return cached
        }
        val city = DriverEmergencyCatalog.findCity(repo.getWeatherCityKey())
        val useLat = lat ?: city.lat
        val useLng = lng ?: city.lng
        val placeLabel = if (lat != null && lng != null) "khu vực của bạn" else city.nameVi
        val urlStr = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$useLat&longitude=$useLng" +
            "&current=temperature_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=1"
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                useCaches = false
                setRequestProperty("User-Agent", "FMConnect-Android/32.0")
            }
            if (conn.responseCode !in 200..299) return cached.takeIf { it.isNotBlank() }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val report = parseOpenMeteoJson(body, placeLabel) ?: return cached.takeIf { it.isNotBlank() }
            repo.saveCachedWeather(report.spokenVi, now)
            report.spokenVi
        } catch (_: Exception) {
            cached.takeIf { it.isNotBlank() }
        }
    }

    fun parseOpenMeteoJson(jsonText: String, placeLabel: String): MorningWeatherReport? {
        return try {
            val root = JSONObject(jsonText)
            val current = root.optJSONObject("current") ?: return null
            val tempNow = current.optDouble("temperature_2m", Double.NaN)
            if (tempNow.isNaN()) return null
            val code = current.optInt("weather_code", 0)
            val daily = root.optJSONObject("daily")
            val maxT = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, tempNow) ?: tempNow
            val minT = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, tempNow) ?: tempNow
            val rainPct = daily?.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0
            val condVi = wmoCodeToVietnamese(code)
            val curRound = tempNow.roundToInt()
            val maxRound = maxT.roundToInt()
            val minRound = minT.roundToInt()
            val rainPart = when {
                rainPct >= 60 -> " khả năng có mưa $rainPct phần trăm, chú ý trơn trượt."
                rainPct >= 30 -> " khả năng mưa nhẹ $rainPct phần trăm."
                else -> " trời ít mưa, thuận lợi lái xe."
            }
            val spoken = "Thời tiết $placeLabel hiện $curRound độ, $condVi, nhiệt độ từ $minRound đến $maxRound độ,$rainPart"
            MorningWeatherReport(curRound, maxRound, minRound, rainPct, code, condVi, spoken)
        } catch (_: Exception) {
            null
        }
    }

    fun wmoCodeToVietnamese(code: Int): String = when (code) {
        0 -> "trời quang đãng"
        1, 2 -> "nắng nhẹ, ít mây"
        3 -> "nhiều mây"
        45, 48 -> "có sương mù"
        51, 53, 55 -> "mưa phùn nhẹ"
        61, 63 -> "có mưa rào"
        65 -> "mưa to"
        80, 81, 82 -> "mưa rào rải rác"
        95, 96, 99 -> "có dông sét"
        else -> "mây thay đổi"
    }
}
