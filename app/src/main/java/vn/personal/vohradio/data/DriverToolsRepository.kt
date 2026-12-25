package vn.personal.vohradio.data

import android.content.Context
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class QuietCabinSnapshot(
    val active: Boolean,
    val prevEqPreset: String = "off",
    val prevNightDimMode: String = "off",
    val prevVoiceAnnounce: Boolean = true
)

data class VehicleCareInfo(
    val plateLabel: String = "",
    val inspectionDate: String = "",
    val insuranceDate: String = "",
    val oilServiceDate: String = "",
    val oilServiceOdoNote: String = "",
    val warnDaysBefore: Int = 15,
    val remindersEnabled: Boolean = true,
    val lastNotifiedDate: String = ""
)

data class VehicleDueItem(
    val labelVi: String,
    val labelEn: String,
    val dateStr: String,
    val daysRemaining: Int
)

data class EmergencyContact(
    val groupVi: String,
    val groupEn: String,
    val labelVi: String,
    val labelEn: String,
    val phone: String,
    val isUrgent: Boolean = false
)

data class WeatherCityPreset(
    val key: String,
    val nameVi: String,
    val nameEn: String,
    val lat: Double,
    val lng: Double
)

/**
 * Pure Kotlin offline catalog of verified official Vietnam driver emergency & highway hotlines.
 * Zero private tow-truck spam; tap-to-dial uses ACTION_DIAL (requires zero CALL_PHONE permission).
 */
object DriverEmergencyCatalog {

    val officialContacts: List<EmergencyContact> = listOf(
        EmergencyContact("Khẩn cấp quốc gia", "National Emergency", "Cảnh sát phản ứng nhanh", "Police", "113", true),
        EmergencyContact("Khẩn cấp quốc gia", "National Emergency", "Cứu hỏa & Cứu nạn", "Fire & Rescue", "114", true),
        EmergencyContact("Khẩn cấp quốc gia", "National Emergency", "Cấp cứu y tế", "Ambulance", "115", true),
        EmergencyContact("Khẩn cấp quốc gia", "National Emergency", "Cục CSGT (sự cố cao tốc)", "Traffic Police Hotline", "19008099", true),
        EmergencyContact("Thu phí không dừng ETC", "ETC Toll Support", "Tổng đài VETC (phím 1 cứu hộ)", "VETC Hotline (press 1)", "19006010"),
        EmergencyContact("Thu phí không dừng ETC", "ETC Toll Support", "Tổng đài ePass", "ePass Hotline", "19009080"),
        EmergencyContact("Điều hành tuyến cao tốc", "Expressway Operations", "TP.HCM – Long Thành – Dầu Giây", "HCMC – Long Thanh – Dau Giay", "02862529191"),
        EmergencyContact("Điều hành tuyến cao tốc", "Expressway Operations", "Hà Nội – Hải Phòng (QL5B)", "Hanoi – Hai Phong (VIDIFI)", "19006989"),
        EmergencyContact("Điều hành tuyến cao tốc", "Expressway Operations", "Cầu Giẽ – Ninh Bình (VEC)", "Cau Gie – Ninh Binh (VEC)", "19001838"),
        EmergencyContact("Điều hành tuyến cao tốc", "Expressway Operations", "Nội Bài – Lào Cai (VEC)", "Noi Bai – Lao Cai (VEC)", "1900545592")
    )

    val weatherCities: List<WeatherCityPreset> = listOf(
        WeatherCityPreset("hcm", "TP.HCM", "Ho Chi Minh City", 10.8231, 106.6297),
        WeatherCityPreset("hn", "Hà Nội", "Hanoi", 21.0285, 105.8542),
        WeatherCityPreset("dn", "Đà Nẵng", "Da Nang", 16.0544, 108.2022),
        WeatherCityPreset("ct", "Cần Thơ", "Can Tho", 10.0452, 105.7469),
        WeatherCityPreset("hp", "Hải Phòng", "Hai Phong", 20.8449, 106.6881),
        WeatherCityPreset("hue", "Huế", "Hue", 16.4637, 107.5909),
        WeatherCityPreset("nt", "Nha Trang", "Nha Trang", 12.2388, 109.1967),
        WeatherCityPreset("dl", "Đà Lạt", "Da Lat", 11.9404, 108.4583),
        WeatherCityPreset("vt", "Vũng Tàu", "Vung Tau", 10.3460, 107.0843),
        WeatherCityPreset("bh", "Biên Hòa", "Bien Hoa", 10.9574, 106.8427)
    )

    fun sanitizePhoneForDial(raw: String): String =
        raw.filter { it.isDigit() || it == '+' }

    fun findCity(key: String): WeatherCityPreset =
        weatherCities.firstOrNull { it.key == key } ?: weatherCities.first()
}

/**
 * Pure Kotlin helper for Google Maps 1-tap "Về Nhà / Đi Làm" navigation intents
 * without requiring Google Maps API keys or background location permissions.
 */
object DriverMapsHelper {
    private val LAT_LNG_REGEX = Regex("""(-?\d{1,2}\.\d{3,})\s*,\s*(-?\d{1,3}\.\d{3,})""")
    private val MAPS_AT_REGEX = Regex("""@(-?\d{1,2}\.\d{3,}),(-?\d{1,3}\.\d{3,})""")

    fun extractDestinationQuery(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            MAPS_AT_REGEX.find(trimmed)?.let { m ->
                return "${m.groupValues[1]},${m.groupValues[2]}"
            }
            val qMatch = Regex("""[?&](?:q|query|destination)=([^&]+)""").find(trimmed)
            if (qMatch != null) {
                return try {
                    java.net.URLDecoder.decode(qMatch.groupValues[1], "UTF-8").trim().takeIf { it.isNotEmpty() }
                } catch (_: Exception) {
                    qMatch.groupValues[1].trim().takeIf { it.isNotEmpty() }
                }
            }
        }
        LAT_LNG_REGEX.find(trimmed)?.let { m ->
            if (trimmed.length <= 42) return "${m.groupValues[1]},${m.groupValues[2]}"
        }
        return trimmed
    }

    fun buildNavigationUri(rawInput: String): String? {
        val dest = extractDestinationQuery(rawInput) ?: return null
        val encoded = java.net.URLEncoder.encode(dest, "UTF-8").replace("+", "%20")
        return "google.navigation:q=$encoded"
    }

    fun buildWebFallbackUrl(rawInput: String): String? {
        val dest = extractDestinationQuery(rawInput) ?: return null
        return "https://www.google.com/maps/dir/?api=1&destination=${java.net.URLEncoder.encode(dest, "UTF-8")}"
    }

    fun buildCoordinateShareText(lat: Double, lng: Double, english: Boolean): String {
        val latStr = String.format(Locale.US, "%.6f", lat)
        val lngStr = String.format(Locale.US, "%.6f", lng)
        val mapsLink = "https://maps.google.com/?q=$latStr,$lngStr"
        return if (english) {
            "My current GPS location: $latStr, $lngStr\n$mapsLink"
        } else {
            "Vị trí GPS hiện tại của tôi: $latStr, $lngStr\n$mapsLink"
        }
    }
}

/**
 * Pure Kotlin date math for Vehicle Expiry reminders (Đăng kiểm, Bảo hiểm TNDS, Thay nhớt).
 */
object VehicleCareEvaluator {
    private val VN_TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = VN_TZ }.format(nowMs)

    fun parseDaysUntil(dateStr: String, todayDateStr: String = todayKey()): Int? {
        val clean = dateStr.trim()
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(clean)) return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = VN_TZ
                isLenient = false
            }
            val target = fmt.parse(clean) ?: return null
            val today = fmt.parse(todayDateStr) ?: return null
            TimeUnit.MILLISECONDS.toDays(target.time - today.time).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun formatDisplayDate(isoDate: String): String {
        val parts = isoDate.trim().split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else isoDate.trim()
    }

    fun findDueItems(info: VehicleCareInfo, todayDateStr: String = todayKey()): List<VehicleDueItem> {
        val out = mutableListOf<VehicleDueItem>()
        val entries = listOf(
            Triple("Đăng kiểm", "Inspection", info.inspectionDate),
            Triple("Bảo hiểm TNDS", "Insurance", info.insuranceDate),
            Triple("Thay nhớt / Bảo dưỡng", "Oil / Service", info.oilServiceDate)
        )
        for ((vi, en, d) in entries) {
            val days = parseDaysUntil(d, todayDateStr) ?: continue
            if (days <= info.warnDaysBefore) {
                out.add(VehicleDueItem(vi, en, d, days))
            }
        }
        return out.sortedBy { it.daysRemaining }
    }

    fun buildReminderSummary(info: VehicleCareInfo, due: List<VehicleDueItem>, english: Boolean): String {
        if (due.isEmpty()) return ""
        val prefix = if (info.plateLabel.isNotBlank()) "${info.plateLabel}: " else ""
        val details = due.joinToString(" · ") { item ->
            val name = if (english) item.labelEn else item.labelVi
            when {
                item.daysRemaining < 0 -> if (english) "$name overdue ${-item.daysRemaining}d" else "$name quá hạn ${-item.daysRemaining} ngày"
                item.daysRemaining == 0 -> if (english) "$name due today" else "$name đến hạn hôm nay"
                else -> if (english) "$name in ${item.daysRemaining}d" else "$name còn ${item.daysRemaining} ngày"
            }
        }
        return "$prefix$details"
    }
}

/**
 * Local SharedPreferences storage for all v32.0 driver utilities:
 * 1. "Im lặng để ngủ" (Quiet Cabin mode) + state snapshot
 * 2. Vehicle expiry reminder book (100% offline)
 * 3. Custom emergency hotlines (garage & insurance)
 * 4. Google Maps 1-tap Home / Work destinations
 * 5. Morning greeting weather settings
 * 6. Opt-in OpenStreetMap road speed limit auto-estimation toggle
 */
class DriverToolsRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ---- 1. "Im lặng để ngủ" (Quiet Cabin Mode) ----
    fun getQuietCabinSnapshot(): QuietCabinSnapshot = QuietCabinSnapshot(
        active = prefs.getBoolean(KEY_QUIET_ACTIVE, false),
        prevEqPreset = prefs.getString(KEY_QUIET_PREV_EQ, "off") ?: "off",
        prevNightDimMode = prefs.getString(KEY_QUIET_PREV_DIM, "off") ?: "off",
        prevVoiceAnnounce = prefs.getBoolean(KEY_QUIET_PREV_VOICE, true)
    )

    fun isQuietCabinActive(): Boolean = prefs.getBoolean(KEY_QUIET_ACTIVE, false)

    fun setQuietCabinState(snapshot: QuietCabinSnapshot) {
        prefs.edit()
            .putBoolean(KEY_QUIET_ACTIVE, snapshot.active)
            .putString(KEY_QUIET_PREV_EQ, snapshot.prevEqPreset)
            .putString(KEY_QUIET_PREV_DIM, snapshot.prevNightDimMode)
            .putBoolean(KEY_QUIET_PREV_VOICE, snapshot.prevVoiceAnnounce)
            .apply()
    }

    // ---- 2. Sổ Nhắc Hạn Xe ----
    fun loadVehicleCare(): VehicleCareInfo = VehicleCareInfo(
        plateLabel = prefs.getString(KEY_VEH_PLATE, "") ?: "",
        inspectionDate = prefs.getString(KEY_VEH_INSPECTION, "") ?: "",
        insuranceDate = prefs.getString(KEY_VEH_INSURANCE, "") ?: "",
        oilServiceDate = prefs.getString(KEY_VEH_OIL_DATE, "") ?: "",
        oilServiceOdoNote = prefs.getString(KEY_VEH_OIL_ODO, "") ?: "",
        warnDaysBefore = prefs.getInt(KEY_VEH_WARN_DAYS, 15).coerceIn(3, 60),
        remindersEnabled = prefs.getBoolean(KEY_VEH_REMIND_ON, true),
        lastNotifiedDate = prefs.getString(KEY_VEH_LAST_NOTIF, "") ?: ""
    )

    fun saveVehicleCare(info: VehicleCareInfo) {
        prefs.edit()
            .putString(KEY_VEH_PLATE, info.plateLabel.trim())
            .putString(KEY_VEH_INSPECTION, info.inspectionDate.trim())
            .putString(KEY_VEH_INSURANCE, info.insuranceDate.trim())
            .putString(KEY_VEH_OIL_DATE, info.oilServiceDate.trim())
            .putString(KEY_VEH_OIL_ODO, info.oilServiceOdoNote.trim())
            .putInt(KEY_VEH_WARN_DAYS, info.warnDaysBefore.coerceIn(3, 60))
            .putBoolean(KEY_VEH_REMIND_ON, info.remindersEnabled)
            .apply()
    }

    fun markVehicleNotifiedToday(dateKey: String = VehicleCareEvaluator.todayKey()) {
        prefs.edit().putString(KEY_VEH_LAST_NOTIF, dateKey).apply()
    }

    // ---- 3. Custom Emergency Numbers ----
    fun getCustomGaragePhone(): String = prefs.getString(KEY_CUSTOM_GARAGE, "") ?: ""
    fun setCustomGaragePhone(phone: String) {
        prefs.edit().putString(KEY_CUSTOM_GARAGE, phone.trim()).apply()
    }

    fun getCustomInsurancePhone(): String = prefs.getString(KEY_CUSTOM_INSURANCE, "") ?: ""
    fun setCustomInsurancePhone(phone: String) {
        prefs.edit().putString(KEY_CUSTOM_INSURANCE, phone.trim()).apply()
    }

    // ---- 4. Home / Work Google Maps 1-Tap ----
    fun getHomeDestination(): String = prefs.getString(KEY_MAP_HOME, "") ?: ""
    fun setHomeDestination(dest: String) {
        prefs.edit().putString(KEY_MAP_HOME, dest.trim()).apply()
    }

    fun getWorkDestination(): String = prefs.getString(KEY_MAP_WORK, "") ?: ""
    fun setWorkDestination(dest: String) {
        prefs.edit().putString(KEY_MAP_WORK, dest.trim()).apply()
    }

    // ---- 5. Weather in Morning Greeting ----
    fun isWeatherGreetingEnabled(): Boolean = prefs.getBoolean(KEY_WEATHER_GREET, true)
    fun setWeatherGreetingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEATHER_GREET, enabled).apply()
    }

    fun getWeatherCityKey(): String = prefs.getString(KEY_WEATHER_CITY, "hcm") ?: "hcm"
    fun setWeatherCityKey(key: String) {
        prefs.edit().putString(KEY_WEATHER_CITY, key).apply()
    }

    fun getCachedWeatherSpeech(): String = prefs.getString(KEY_WEATHER_CACHE_TEXT, "") ?: ""
    fun getCachedWeatherTimeMs(): Long = prefs.getLong(KEY_WEATHER_CACHE_AT, 0L)
    fun saveCachedWeather(speechVi: String, atMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putString(KEY_WEATHER_CACHE_TEXT, speechVi)
            .putLong(KEY_WEATHER_CACHE_AT, atMs)
            .apply()
    }

    // ---- 6. Auto OSM Road Speed Limit Mode (opt-in best-effort estimate) ----
    fun isSpeedAutoOsmEnabled(): Boolean = prefs.getBoolean(KEY_SPEED_AUTO_OSM, false)
    fun setSpeedAutoOsmEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPEED_AUTO_OSM, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "fm_connect_driver_tools"
        private const val KEY_QUIET_ACTIVE = "quiet_cabin_active"
        private const val KEY_QUIET_PREV_EQ = "quiet_prev_eq"
        private const val KEY_QUIET_PREV_DIM = "quiet_prev_dim"
        private const val KEY_QUIET_PREV_VOICE = "quiet_prev_voice"

        private const val KEY_VEH_PLATE = "veh_plate"
        private const val KEY_VEH_INSPECTION = "veh_inspection_date"
        private const val KEY_VEH_INSURANCE = "veh_insurance_date"
        private const val KEY_VEH_OIL_DATE = "veh_oil_date"
        private const val KEY_VEH_OIL_ODO = "veh_oil_odo"
        private const val KEY_VEH_WARN_DAYS = "veh_warn_days"
        private const val KEY_VEH_REMIND_ON = "veh_remind_enabled"
        private const val KEY_VEH_LAST_NOTIF = "veh_last_notif_date"

        private const val KEY_CUSTOM_GARAGE = "custom_garage_phone"
        private const val KEY_CUSTOM_INSURANCE = "custom_insurance_phone"

        private const val KEY_MAP_HOME = "map_home_dest"
        private const val KEY_MAP_WORK = "map_work_dest"

        private const val KEY_WEATHER_GREET = "weather_greeting_enabled"
        private const val KEY_WEATHER_CITY = "weather_city_key"
        private const val KEY_WEATHER_CACHE_TEXT = "weather_cache_text"
        private const val KEY_WEATHER_CACHE_AT = "weather_cache_at_ms"

        private const val KEY_SPEED_AUTO_OSM = "speed_auto_osm_enabled"
    }
}
