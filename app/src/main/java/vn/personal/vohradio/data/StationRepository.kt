package vn.personal.vohradio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Collator
import java.util.Locale

class StationRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(): RadioConfig {
        val raw = context.assets.open("stations.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val array = root.getJSONArray("stations")
        val baseList = buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id")
                val cachedUrl = prefs.getString("$KEY_URL_PREFIX$id", null)
                val cachedProgram = prefs.getString("$KEY_PROGRAM_PREFIX$id", "") ?: ""
                add(
                    RadioStation(
                        id = id,
                        freq = obj.getString("freq"),
                        unit = obj.getString("unit"),
                        title = obj.getString("title"),
                        subtitle = obj.getString("subtitle"),
                        category = obj.optString("category", "news"),
                        color = obj.getString("color"),
                        streamUrl = cachedUrl ?: obj.getString("streamUrl"),
                        liveProgram = cachedProgram
                    )
                )
            }
        }
        val orderedList = if (isSortAZEnabled()) {
            val collator = Collator.getInstance(Locale("vi", "VN"))
            baseList.sortedWith(Comparator { a, b -> collator.compare(a.title, b.title) })
        } else {
            applyCustomOrder(baseList)
        }
        val savedStyle = prefs.getString(KEY_BROWSE_STYLE, root.optString("browseStyle", "grid")) ?: "grid"
        val autoPlay = isAutoPlayEnabled(root.optBoolean("autoPlayLastStation", true))
        return RadioConfig(savedStyle, autoPlay, orderedList)
    }

    private fun applyCustomOrder(list: List<RadioStation>): List<RadioStation> {
        val savedOrder = prefs.getString(KEY_STATION_ORDER, null) ?: return list
        val orderIds = savedOrder.split(",").filter { it.isNotBlank() }
        if (orderIds.isEmpty()) return list
        val map = list.associateBy { it.id }
        val ordered = orderIds.mapNotNull { map[it] }.toMutableList()
        list.forEach { if (it.id !in orderIds) ordered.add(it) }
        return ordered
    }

    fun saveStationOrder(orderedIds: List<String>) {
        prefs.edit()
            .putString(KEY_STATION_ORDER, orderedIds.joinToString(","))
            .putBoolean(KEY_SORT_AZ, false)
            .apply()
    }

    fun isSortAZEnabled(): Boolean = prefs.getBoolean(KEY_SORT_AZ, true)

    fun setSortAZEnabled(az: Boolean) {
        prefs.edit().putBoolean(KEY_SORT_AZ, az).apply()
    }

    fun isVoiceAnnounceEnabled(): Boolean = prefs.getBoolean(KEY_VOICE_ANNOUNCE, true)

    fun setVoiceAnnounceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE_ANNOUNCE, enabled).apply()
    }

    fun isGreetOnOpenEnabled(): Boolean = prefs.getBoolean(KEY_GREET_ON_OPEN, true)

    fun setGreetOnOpenEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GREET_ON_OPEN, enabled).apply()
    }

    fun isGreetOncePerDayEnabled(): Boolean = prefs.getBoolean(KEY_GREET_ONCE_PER_DAY, true)

    fun setGreetOncePerDayEnabled(oncePerDay: Boolean) {
        prefs.edit().putBoolean(KEY_GREET_ONCE_PER_DAY, oncePerDay).apply()
    }

    fun getLastGreetedDate(): String = prefs.getString(KEY_LAST_GREETED_DATE, "") ?: ""

    fun markGreetedToday() {
        prefs.edit().putString(KEY_LAST_GREETED_DATE, VietnamCalendar.todayDateKey()).apply()
    }

    fun clearLastGreetedDate() {
        prefs.edit().remove(KEY_LAST_GREETED_DATE).apply()
    }

    fun shouldAutoGreetToday(): Boolean {
        if (!isGreetOnOpenEnabled()) return false
        if (!isGreetOncePerDayEnabled()) return true
        return getLastGreetedDate() != VietnamCalendar.todayDateKey()
    }

    fun getUiTheme(): String = prefs.getString(KEY_UI_THEME, "dark") ?: "dark"

    fun setUiTheme(theme: String) {
        prefs.edit().putString(KEY_UI_THEME, theme).apply()
    }

    /** "system" | "vi" | "en" */
    fun getAppLanguage(): String = prefs.getString(KEY_APP_LANGUAGE, "system") ?: "system"

    fun setAppLanguage(lang: String) {
        prefs.edit().putString(KEY_APP_LANGUAGE, lang).apply()
    }

    fun isSmartScenariosEnabled(): Boolean = prefs.getBoolean(KEY_SMART_SCENARIOS, true)

    fun setSmartScenariosEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_SCENARIOS, enabled).apply()
    }

    fun isFoldableDualPaneEnabled(): Boolean = prefs.getBoolean(KEY_FOLDABLE_DUAL_PANE, true)

    fun setFoldableDualPaneEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOLDABLE_DUAL_PANE, enabled).apply()
    }

    fun isFoldableFlexTabletopEnabled(): Boolean = prefs.getBoolean(KEY_FOLDABLE_FLEX_TABLETOP, true)

    fun setFoldableFlexTabletopEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOLDABLE_FLEX_TABLETOP, enabled).apply()
    }

    fun isPhoneLandscapeRotationEnabled(): Boolean = prefs.getBoolean(KEY_PHONE_LANDSCAPE_ROTATION, true)

    fun setPhoneLandscapeRotationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PHONE_LANDSCAPE_ROTATION, enabled).apply()
    }

    /** "auto" | "car" (force 18-ch Car Head-Unit Cockpit) | "tablet" (force Dual-Pane / Phone Landscape) */
    fun getDisplayProfileOverride(): String = prefs.getString(KEY_DISPLAY_PROFILE_OVERRIDE, "auto") ?: "auto"

    fun setDisplayProfileOverride(profile: String) {
        prefs.edit().putString(KEY_DISPLAY_PROFILE_OVERRIDE, profile).apply()
    }

    fun getScenarioLastFiredMs(scenarioId: String): Long =
        prefs.getLong("$KEY_SCENARIO_COOLDOWN_PREFIX$scenarioId", 0L)

    fun setScenarioLastFiredMs(scenarioId: String, timestampMs: Long) {
        prefs.edit()
            .putLong("$KEY_SCENARIO_COOLDOWN_PREFIX$scenarioId", timestampMs)
            .putLong(KEY_LAST_ANY_SCENARIO_MS, timestampMs)
            .apply()
    }

    fun getLastAnyScenarioBannerMs(): Long =
        prefs.getLong(KEY_LAST_ANY_SCENARIO_MS, 0L)

    fun getVisualizerStyle(): String = prefs.getString(KEY_VISUALIZER_STYLE, "wave") ?: "wave"

    fun setVisualizerStyle(style: String) {
        prefs.edit().putString(KEY_VISUALIZER_STYLE, style).apply()
    }

    /** "last" = resume last played station, or specific station id (e.g. "vovgthcm") */
    fun getDefaultStartupStationId(): String = prefs.getString(KEY_DEFAULT_STARTUP_ID, "last") ?: "last"

    fun setDefaultStartupStationId(id: String) {
        prefs.edit().putString(KEY_DEFAULT_STARTUP_ID, id).apply()
    }

    fun getLastSyncTime(): String = prefs.getString(KEY_LAST_SYNC_TIME, "") ?: ""

    fun setLastSyncTime(label: String) {
        prefs.edit().putString(KEY_LAST_SYNC_TIME, label).apply()
    }

    fun resetSettingsToDefaults() {
        prefs.edit()
            .putBoolean(KEY_GREET_ON_OPEN, true)
            .putBoolean(KEY_GREET_ONCE_PER_DAY, true)
            .putBoolean(KEY_VOICE_ANNOUNCE, true)
            .putString(KEY_VOICE_ID, "hoaimy")
            .putInt(KEY_VOICE_VOLUME_PCT, 55)
            .putInt(KEY_DUCK_VOLUME_PCT, 14)
            .putString(KEY_UI_THEME, "dark")
            .putString(KEY_APP_LANGUAGE, "system")
            .putBoolean(KEY_SMART_SCENARIOS, true)
            .putBoolean(KEY_FOLDABLE_DUAL_PANE, true)
            .putBoolean(KEY_FOLDABLE_FLEX_TABLETOP, true)
            .putBoolean(KEY_PHONE_LANDSCAPE_ROTATION, true)
            .putString(KEY_DISPLAY_PROFILE_OVERRIDE, "auto")
            .putString(KEY_WALLPAPER_THEME, "midnight")
            .putString(KEY_VISUALIZER_STYLE, "wave")
            .putString(KEY_CAR_DOCK_SIDE, "auto")
            .putString(KEY_DEFAULT_STARTUP_ID, "last")
            .putBoolean(KEY_SORT_AZ, true)
            .putBoolean(KEY_DOUBLE_TAP_OPEN_PLAYER, true)
            .putString(KEY_BROWSE_STYLE, "grid")
            .putBoolean(KEY_HIGH_STABILITY_BUFFER, true)
            .putBoolean(KEY_AUTO_PLAY, true)
            .putBoolean(KEY_PAUSE_ON_NAV, false)
            .putBoolean(KEY_KEEP_SCREEN_ON, false)
            .putBoolean(KEY_KEEP_SCREEN_ON_CHARGING, true)
            .putBoolean(KEY_RUSH_HOUR_AUTO_910, false)
            .putBoolean(KEY_SMART_RESUME_MUSIC, true)
            .putBoolean(KEY_VALIDATE_REAL_INTERNET, true)
            .putBoolean(KEY_STEERING_TRIPLE_TOGGLE, true)
            .putInt(KEY_OFFLINE_FALLBACK_DELAY_SEC, 3)
            .putInt(KEY_SLEEP_TIMER_MIN, 0)
            .putLong(KEY_SLEEP_TIMER_END_AT_MS, 0L)
            .putBoolean(KEY_SLEEP_FADE_OUT, true)
            .putString(KEY_AUDIO_EQ_PRESET, "off")
            .putFloat(KEY_PODCAST_SPEED, 1.0f)
            .putBoolean(KEY_PODCAST_SKIP_SILENCE, false)
            .putBoolean(KEY_PODCAST_WIFI_CACHE, false)
            .putString(KEY_NIGHT_DIM_MODE, "off")
            .putBoolean(KEY_EVENING_RELAX_ENABLED, false)
            .putString(KEY_EVENING_RELAX_STATION_ID, "intl_swissjazz")
            .putBoolean(KEY_BT_AUTO_TRIGGER, false)
            .putBoolean(KEY_SPEED_HUD_ENABLED, false)
            .putInt(KEY_SPEED_ALERT_LIMIT_KMH, 80)
            .putBoolean(KEY_HIGHWAY_AUTO_VOICE_BOOST, true)
            .putInt(KEY_REST_REMINDER_MIN, 120)
            .putBoolean(KEY_AUTO_FALLBACK, true)
            .putBoolean(KEY_OFFLINE_MUSIC_FALLBACK, true)
            .putString(KEY_RADIO_BACK_MODE, RADIO_BACK_VOICE)
            .remove(KEY_STATION_ORDER)
            .apply()
    }

    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "") ?: ""

    fun setUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply()
    }

    fun getVoiceId(): String = prefs.getString(KEY_VOICE_ID, "hoaimy") ?: "hoaimy"

    fun setVoiceId(voiceId: String) {
        prefs.edit().putString(KEY_VOICE_ID, voiceId).apply()
    }

    /** Voice prompt volume (10..100%), default 55% for gentle, refined car audio announcements */
    fun getVoiceVolumePercent(): Int = prefs.getInt(KEY_VOICE_VOLUME_PCT, 55).coerceIn(10, 100)

    fun setVoiceVolumePercent(percent: Int) {
        prefs.edit().putInt(KEY_VOICE_VOLUME_PCT, percent.coerceIn(10, 100)).apply()
    }

    /** Radio/music ducking volume while speaking (5=Deep, 14=Medium, 25=Light) */
    fun getDuckVolumePercent(): Int = prefs.getInt(KEY_DUCK_VOLUME_PCT, 14).coerceIn(5, 40)

    fun setDuckVolumePercent(percent: Int) {
        prefs.edit().putInt(KEY_DUCK_VOLUME_PCT, percent.coerceIn(5, 40)).apply()
    }

    fun isDoubleTapOpenPlayerEnabled(): Boolean = prefs.getBoolean(KEY_DOUBLE_TAP_OPEN_PLAYER, true)

    fun setDoubleTapOpenPlayerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DOUBLE_TAP_OPEN_PLAYER, enabled).apply()
    }

    fun isSmartResumeEnabled(): Boolean = prefs.getBoolean(KEY_SMART_RESUME_MUSIC, true)

    fun setSmartResumeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_RESUME_MUSIC, enabled).apply()
    }

    fun isValidateRealInternetEnabled(): Boolean = prefs.getBoolean(KEY_VALIDATE_REAL_INTERNET, true)

    fun setValidateRealInternetEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VALIDATE_REAL_INTERNET, enabled).apply()
    }

    fun isSteeringTripleToggleEnabled(): Boolean = prefs.getBoolean(KEY_STEERING_TRIPLE_TOGGLE, true)

    fun setSteeringTripleToggleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STEERING_TRIPLE_TOGGLE, enabled).apply()
    }

    /** Cold-offline fallback delay in seconds: 3 (tunnel), 8 (balanced), 15 (patient) */
    fun getOfflineFallbackDelaySec(): Int = prefs.getInt(KEY_OFFLINE_FALLBACK_DELAY_SEC, 3).coerceIn(3, 15)

    fun setOfflineFallbackDelaySec(seconds: Int) {
        prefs.edit().putInt(KEY_OFFLINE_FALLBACK_DELAY_SEC, seconds.coerceIn(3, 15)).apply()
    }

    /** Car head-unit floating dock safe margin: "auto" | "left" | "right" | "off" */
    fun getCarDockSide(): String = prefs.getString(KEY_CAR_DOCK_SIDE, "auto") ?: "auto"

    fun setCarDockSide(side: String) {
        prefs.edit().putString(KEY_CAR_DOCK_SIDE, side).apply()
    }

    fun getWallpaperTheme(): String = prefs.getString(KEY_WALLPAPER_THEME, "midnight") ?: "midnight"

    fun setWallpaperTheme(theme: String) {
        prefs.edit().putString(KEY_WALLPAPER_THEME, theme).apply()
    }

    fun getCustomWallpaperFile(): File = File(context.filesDir, "custom_wallpaper.jpg")

    fun loadCustomWallpaperBitmap(): Bitmap? {
        if (getWallpaperTheme() != "custom") return null
        val file = getCustomWallpaperFile()
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun getLastStationId(): String? = prefs.getString(KEY_LAST_STATION_ID, null)

    fun setLastStationId(id: String) {
        prefs.edit().putString(KEY_LAST_STATION_ID, id).apply()
    }

    fun isGridMode(): Boolean = prefs.getString(KEY_BROWSE_STYLE, "grid") == "grid"

    fun setGridMode(grid: Boolean) {
        prefs.edit().putString(KEY_BROWSE_STYLE, if (grid) "grid" else "list").apply()
    }

    fun isAutoPlayEnabled(defaultValue: Boolean = true): Boolean =
        prefs.getBoolean(KEY_AUTO_PLAY, defaultValue)

    fun setAutoPlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PLAY, enabled).apply()
    }

    fun isHighStabilityBuffer(): Boolean = prefs.getBoolean(KEY_HIGH_STABILITY_BUFFER, true)

    fun setHighStabilityBuffer(high: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_STABILITY_BUFFER, high).apply()
    }

    fun getSleepTimerMinutes(): Int = prefs.getInt(KEY_SLEEP_TIMER_MIN, 0)

    fun setSleepTimerMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_SLEEP_TIMER_MIN, minutes).apply()
    }

    fun getSleepTimerEndAtMs(): Long = prefs.getLong(KEY_SLEEP_TIMER_END_AT_MS, 0L)

    fun setSleepTimerEndAtMs(endAtMs: Long) {
        prefs.edit().putLong(KEY_SLEEP_TIMER_END_AT_MS, endAtMs.coerceAtLeast(0L)).apply()
    }

    fun getRemainingSleepTimerMs(nowMs: Long = System.currentTimeMillis()): Long {
        val endAt = getSleepTimerEndAtMs()
        if (endAt <= 0L) return 0L
        return (endAt - nowMs).coerceAtLeast(0L)
    }

    /** Long-drive AI rest reminder interval: 0=Off, 60, 90, 120 (default), 180 minutes */
    fun getRestReminderMinutes(): Int = prefs.getInt(KEY_REST_REMINDER_MIN, 120)

    fun setRestReminderMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_REST_REMINDER_MIN, minutes).apply()
    }

    fun isAutoFallbackEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_FALLBACK, true)

    fun setAutoFallbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_FALLBACK, enabled).apply()
    }

    fun isOfflineMusicFallbackEnabled(): Boolean = prefs.getBoolean(KEY_OFFLINE_MUSIC_FALLBACK, true)

    fun setOfflineMusicFallbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OFFLINE_MUSIC_FALLBACK, enabled).apply()
    }

    /** "off" | "voice" (default: gentle AI announce) | "auto_after_track" (switch back to Radio when track finishes) */
    fun getRadioBackMode(): String = prefs.getString(KEY_RADIO_BACK_MODE, RADIO_BACK_VOICE) ?: RADIO_BACK_VOICE

    fun setRadioBackMode(mode: String) {
        prefs.edit().putString(KEY_RADIO_BACK_MODE, mode).apply()
    }

    fun getLastLocalTrackId(): String? = prefs.getString(KEY_LAST_LOCAL_TRACK_ID, null)

    fun getLastLocalPositionMs(): Long = prefs.getLong(KEY_LAST_LOCAL_POS_MS, 0L)

    fun saveLocalResumeState(trackId: String, positionMs: Long) {
        prefs.edit()
            .putString(KEY_LAST_LOCAL_TRACK_ID, trackId)
            .putLong(KEY_LAST_LOCAL_POS_MS, positionMs.coerceAtLeast(0L))
            .apply()
    }

    fun isRushHourAuto910Enabled(): Boolean = prefs.getBoolean(KEY_RUSH_HOUR_AUTO_910, false)

    fun setRushHourAuto910Enabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RUSH_HOUR_AUTO_910, enabled).apply()
    }

    fun resolveStartupStationId(stations: List<RadioStation>): String? {
        if (isEveningRelaxEnabled() && isEveningRelaxNow()) {
            return getEveningRelaxStationId()
        }
        if (isRushHourAuto910Enabled() && VietnamCalendar.isRushHourNow()) {
            if (stations.any { it.id == "vovgthcm" }) return "vovgthcm"
        }
        val preferred = getDefaultStartupStationId()
        if (preferred != "last" && stations.any { it.id == preferred }) return preferred
        return getLastStationId()?.takeIf { id -> stations.any { it.id == id } } ?: stations.firstOrNull()?.id
    }

    // ---- v18 Hardware, DSP, Podcast Pro, Routines & Parked Car Preferences ----
    fun getAudioEqPreset(): String = prefs.getString(KEY_AUDIO_EQ_PRESET, "off") ?: "off"
    fun setAudioEqPreset(preset: String) = prefs.edit().putString(KEY_AUDIO_EQ_PRESET, preset).apply()

    fun getPodcastSpeed(): Float = prefs.getFloat(KEY_PODCAST_SPEED, 1.0f).coerceIn(1.0f, 1.5f)
    fun setPodcastSpeed(speed: Float) = prefs.edit().putFloat(KEY_PODCAST_SPEED, speed.coerceIn(1.0f, 1.5f)).apply()

    fun isPodcastSkipSilenceEnabled(): Boolean = prefs.getBoolean(KEY_PODCAST_SKIP_SILENCE, false)
    fun setPodcastSkipSilenceEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_PODCAST_SKIP_SILENCE, enabled).apply()

    fun isPodcastWifiCacheEnabled(): Boolean = prefs.getBoolean(KEY_PODCAST_WIFI_CACHE, false)
    fun setPodcastWifiCacheEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_PODCAST_WIFI_CACHE, enabled).apply()

    fun isSleepFadeOutEnabled(): Boolean = prefs.getBoolean(KEY_SLEEP_FADE_OUT, true)
    fun setSleepFadeOutEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_SLEEP_FADE_OUT, enabled).apply()

    /** "off" | "on" | "auto" (auto uses ambient light sensor < 18 lux OR 20:00–05:30 clock) */
    fun getNightDimMode(): String = prefs.getString(KEY_NIGHT_DIM_MODE, "off") ?: "off"
    fun setNightDimMode(mode: String) = prefs.edit().putString(KEY_NIGHT_DIM_MODE, mode).apply()

    fun isEveningRelaxEnabled(): Boolean = prefs.getBoolean(KEY_EVENING_RELAX_ENABLED, false)
    fun setEveningRelaxEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_EVENING_RELAX_ENABLED, enabled).apply()

    fun getEveningRelaxStationId(): String {
        val id = prefs.getString(KEY_EVENING_RELAX_STATION_ID, "intl_swissjazz") ?: "intl_swissjazz"
        return if (id == "intl_swissclassic" || id == "intl_swisspop") "intl_rpmellow" else id
    }
    fun setEveningRelaxStationId(id: String) = prefs.edit().putString(KEY_EVENING_RELAX_STATION_ID, id).apply()

    fun isBtAutoTriggerEnabled(): Boolean = prefs.getBoolean(KEY_BT_AUTO_TRIGGER, false)
    fun setBtAutoTriggerEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_BT_AUTO_TRIGGER, enabled).apply()

    fun getBtCarDeviceAddress(): String? = prefs.getString(KEY_BT_CAR_ADDR, null)
    fun getBtCarDeviceName(): String? = prefs.getString(KEY_BT_CAR_NAME, null)
    fun setBtCarDevice(address: String?, name: String?) {
        prefs.edit().putString(KEY_BT_CAR_ADDR, address).putString(KEY_BT_CAR_NAME, name).apply()
    }

    fun isSpeedHudEnabled(): Boolean = prefs.getBoolean(KEY_SPEED_HUD_ENABLED, false)
    fun setSpeedHudEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_SPEED_HUD_ENABLED, enabled).apply()

    /** 0 = Off, 60, 80 (default), 100, 120 km/h */
    fun getSpeedAlertLimitKmh(): Int = prefs.getInt(KEY_SPEED_ALERT_LIMIT_KMH, 80)
    fun setSpeedAlertLimitKmh(limit: Int) = prefs.edit().putInt(KEY_SPEED_ALERT_LIMIT_KMH, limit).apply()

    fun isHighwayAutoVoiceBoostEnabled(): Boolean = prefs.getBoolean(KEY_HIGHWAY_AUTO_VOICE_BOOST, true)
    fun setHighwayAutoVoiceBoostEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_HIGHWAY_AUTO_VOICE_BOOST, enabled).apply()

    fun isKeepScreenOnChargingOnly(): Boolean = prefs.getBoolean(KEY_KEEP_SCREEN_ON_CHARGING, true)

    fun setKeepScreenOnChargingOnly(chargingOnly: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON_CHARGING, chargingOnly).apply()
    }

    fun isMusicShuffleEnabled(): Boolean = prefs.getBoolean(KEY_MUSIC_SHUFFLE, true)

    fun setMusicShuffleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MUSIC_SHUFFLE, enabled).apply()
    }

    /** 0 = Repeat All, 1 = Repeat One, 2 = Off */
    fun getMusicRepeatMode(): Int = prefs.getInt(KEY_MUSIC_REPEAT_MODE, 0)

    fun setMusicRepeatMode(mode: Int) {
        prefs.edit().putInt(KEY_MUSIC_REPEAT_MODE, mode).apply()
    }

    fun isPauseOnNavigationEnabled(): Boolean = prefs.getBoolean(KEY_PAUSE_ON_NAV, false)

    fun setPauseOnNavigationEnabled(pause: Boolean) {
        prefs.edit().putBoolean(KEY_PAUSE_ON_NAV, pause).apply()
    }

    fun isKeepScreenOnEnabled(): Boolean = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false)

    fun setKeepScreenOnEnabled(keepOn: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, keepOn).apply()
    }

    fun refreshLiveMetadataAndUrls(): Boolean {
        var updated = false
        val editor = prefs.edit()
        try {
            val vohHtml = fetchText(VOH_RADIO_PAGE)
            val vohUrls = Regex("""https://[^"\\]+\.m3u8""").findAll(vohHtml).map { it.value }.distinct().toList()
            val urlMarkers = mapOf(
                "fm999mhz" to "VOH-FM99.9",
                "fm956mhz" to "VOH-FM95.6",
                "fm877mhz" to "VOH-FM87.7",
                "fm925mhz" to "VOH-FM92.5",
                "am610khz" to "VOH-AM610"
            )
            urlMarkers.forEach { (id, marker) ->
                val match = vohUrls.firstOrNull { it.contains(marker) }
                if (match != null) {
                    editor.putString("$KEY_URL_PREFIX$id", match)
                    updated = true
                }
            }

            val nextDataMatch = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""").find(vohHtml)
            if (nextDataMatch != null) {
                val jsonText = nextDataMatch.groupValues[1]
                urlMarkers.keys.forEach { id ->
                    val blockRegex = Regex(""""id":"$id"[^}]{0,1200}""")
                    val block = blockRegex.find(jsonText)?.value
                    if (block != null) {
                        val radioTitle = Regex(""""radioTitle":"([^"]+)"""").find(block)?.groupValues?.get(1)
                        val catTitle = Regex(""""categoryTitle":"([^"]+)"""").find(block)?.groupValues?.get(1)
                        val combined = listOfNotNull(catTitle, radioTitle)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString(" · ")
                        if (combined.isNotBlank()) {
                            editor.putString("$KEY_PROGRAM_PREFIX$id", combined)
                            updated = true
                        }
                    }
                }
            }
        } catch (_: Exception) { }

        try {
            val vovHtml = fetchText(VOV_MEDIA_PAGE).replace("\\/", "/")
            val match = Regex("""https://[^"'\s\\]+vovGTHCM[^"'\s\\]*\.m3u8""").find(vovHtml)?.value
            if (match != null) {
                editor.putString("${KEY_URL_PREFIX}vovgthcm", match)
                updated = true
            }
        } catch (_: Exception) { }

        if (updated) editor.apply()
        return updated
    }

    private fun fetchText(urlString: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "FMConnectAuto/1.17")
            }
            if (conn.responseCode !in 200..299) {
                throw java.io.IOException("HTTP ${conn.responseCode}")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "voh_radio_prefs"
        private const val KEY_LAST_STATION_ID = "last_station_id"
        private const val KEY_BROWSE_STYLE = "browse_style"
        private const val KEY_AUTO_PLAY = "auto_play_last"
        private const val KEY_HIGH_STABILITY_BUFFER = "high_stability_buffer"
        private const val KEY_SLEEP_TIMER_MIN = "sleep_timer_min"
        private const val KEY_SLEEP_TIMER_END_AT_MS = "sleep_timer_end_at_ms"
        private const val KEY_SLEEP_FADE_OUT = "sleep_fade_out"
        private const val KEY_AUDIO_EQ_PRESET = "audio_eq_preset"
        private const val KEY_PODCAST_SPEED = "podcast_speed"
        private const val KEY_PODCAST_SKIP_SILENCE = "podcast_skip_silence"
        private const val KEY_PODCAST_WIFI_CACHE = "podcast_wifi_cache"
        private const val KEY_NIGHT_DIM_MODE = "night_dim_mode"
        private const val KEY_EVENING_RELAX_ENABLED = "evening_relax_enabled"
        private const val KEY_EVENING_RELAX_STATION_ID = "evening_relax_station_id"
        private const val KEY_BT_AUTO_TRIGGER = "bt_auto_trigger"
        private const val KEY_BT_CAR_ADDR = "bt_car_address"
        private const val KEY_BT_CAR_NAME = "bt_car_name"
        private const val KEY_SPEED_HUD_ENABLED = "speed_hud_enabled"
        private const val KEY_SPEED_ALERT_LIMIT_KMH = "speed_alert_limit_kmh"
        private const val KEY_HIGHWAY_AUTO_VOICE_BOOST = "highway_auto_voice_boost"
        private const val KEY_REST_REMINDER_MIN = "rest_reminder_min"
        private const val KEY_AUTO_FALLBACK = "auto_fallback_enabled"
        private const val KEY_OFFLINE_MUSIC_FALLBACK = "offline_music_fallback"
        private const val KEY_RADIO_BACK_MODE = "radio_back_mode"
        private const val KEY_LAST_LOCAL_TRACK_ID = "last_local_track_id"
        private const val KEY_LAST_LOCAL_POS_MS = "last_local_pos_ms"
        private const val KEY_RUSH_HOUR_AUTO_910 = "rush_hour_auto_910"
        private const val KEY_KEEP_SCREEN_ON_CHARGING = "keep_screen_on_charging"
        private const val KEY_MUSIC_SHUFFLE = "music_shuffle"
        const val RADIO_BACK_OFF = "off"
        const val RADIO_BACK_VOICE = "voice"
        const val RADIO_BACK_AUTO_AFTER_TRACK = "auto_after_track"
        private const val KEY_MUSIC_REPEAT_MODE = "music_repeat_mode"
        private const val KEY_PAUSE_ON_NAV = "pause_on_nav"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_SORT_AZ = "sort_az"
        private const val KEY_VOICE_ANNOUNCE = "voice_announce"
        private const val KEY_GREET_ON_OPEN = "greet_on_open"
        private const val KEY_GREET_ONCE_PER_DAY = "greet_once_per_day"
        private const val KEY_LAST_GREETED_DATE = "last_greeted_date"
        private const val KEY_UI_THEME = "ui_theme"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_SMART_SCENARIOS = "smart_scenarios_enabled"
        private const val KEY_FOLDABLE_DUAL_PANE = "foldable_dual_pane_enabled"
        private const val KEY_FOLDABLE_FLEX_TABLETOP = "foldable_flex_tabletop_enabled"
        private const val KEY_PHONE_LANDSCAPE_ROTATION = "phone_landscape_rotation_enabled"
        private const val KEY_DISPLAY_PROFILE_OVERRIDE = "display_profile_override"
        private const val KEY_SCENARIO_COOLDOWN_PREFIX = "sc_last_ms_"
        private const val KEY_LAST_ANY_SCENARIO_MS = "sc_last_any_ms"
        private const val KEY_VISUALIZER_STYLE = "visualizer_style"
        private const val KEY_DEFAULT_STARTUP_ID = "default_startup_id"
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_VOICE_ID = "voice_id"
        private const val KEY_VOICE_VOLUME_PCT = "voice_volume_pct"
        private const val KEY_DUCK_VOLUME_PCT = "duck_volume_pct"
        private const val KEY_DOUBLE_TAP_OPEN_PLAYER = "double_tap_open_player"
        private const val KEY_SMART_RESUME_MUSIC = "smart_resume_music"
        private const val KEY_VALIDATE_REAL_INTERNET = "validate_real_internet"
        private const val KEY_STEERING_TRIPLE_TOGGLE = "steering_triple_toggle"
        private const val KEY_OFFLINE_FALLBACK_DELAY_SEC = "offline_fallback_delay_sec"
        private const val KEY_CAR_DOCK_SIDE = "car_dock_side"
        private const val KEY_WALLPAPER_THEME = "wallpaper_theme"
        private const val KEY_STATION_ORDER = "station_order"
        private const val KEY_URL_PREFIX = "stream_url_"
        private const val KEY_PROGRAM_PREFIX = "program_"
        private const val VOH_RADIO_PAGE = "https://voh.com.vn/radio-01240711000000003.html"
        private const val VOV_MEDIA_PAGE = "https://vovmedia.vn/"

        fun formatSleepTimerCountdown(remainingMs: Long): String {
            if (remainingMs <= 0L) return "00:00"
            val totalSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }

        /** Smooth sleep-timer fade-out curve over the final 20 seconds */
        fun computeFadeOutVolume(remainingMs: Long, fadeWindowMs: Long = 20_000L): Float {
            if (remainingMs <= 0L) return 0f
            if (remainingMs >= fadeWindowMs) return 1f
            return (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
        }

        /** Night anti-glare clock fallback: 20:00–05:30 local HCMC time */
        fun isNightClockNow(cal: java.util.Calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))): Boolean {
            val mins = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            return mins >= 20 * 60 || mins < 5 * 60 + 30
        }

        /** Evening relax routine window: 21:00–05:00 local HCMC time */
        fun isEveningRelaxNow(cal: java.util.Calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))): Boolean {
            val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
            return h >= 21 || h < 5
        }
    }
}
