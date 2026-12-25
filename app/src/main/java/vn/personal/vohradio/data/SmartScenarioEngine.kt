package vn.personal.vohradio.data

enum class ScenarioCategory(val labelVi: String, val labelEn: String) {
    NETWORK("Mạng & Hầm", "Network & Tunnels"),
    SPEED_HIGHWAY("Tốc độ & Cao tốc", "Speed & Highway"),
    NIGHT_EYECARE("Ban đêm & Ánh sáng", "Night & Eye Care"),
    CALENDAR_ROUTINE("Lịch & Giờ giấc", "Calendar & Routines"),
    AUTO_SCREEN("Đầu xe & Màn hình", "Car Auto & Screens"),
    BLUETOOTH_AUDIO("Bluetooth & Âm thanh", "Bluetooth & Audio"),
    PODCAST_RSS("Podcast & Nguồn RSS", "Podcast & RSS"),
    OFFLINE_MUSIC("Nhạc máy & Resume", "Offline Music"),
    TIMER_BATTERY("Hẹn giờ, Pin & Backup", "Timer, Battery & Backup"),
    APP_SYSTEM("Tìm kiếm, Ngôn ngữ & Cập nhật", "Search, Language & Updates")
}

enum class ScenarioAction {
    NONE,
    OPEN_MUSIC_PERMISSION,
    OPEN_GPS_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    OPEN_PODCAST_SETTINGS,
    OPEN_THEME_SETTINGS,
    OPEN_VOICE_SETTINGS,
    OPEN_PLAYBACK_SETTINGS,
    SWITCH_TO_910,
    SWITCH_TO_MUSIC,
    SWITCH_TO_RADIO,
    TRIGGER_RECONNECT,
    OPEN_UPDATE_CHECK
}

/**
 * Strict activation discipline across the 100 scenarios:
 * - [LIVE_CONTEXT]: Evaluated from verified multi-sensor / hardware / network telemetry.
 * - [DISCRETE_EVENT]: Fired ONLY when a specific user action occurs (never polled randomly).
 * - [SILENT_PROTECTION]: Built-in background intelligence that works silently without unsolicited banners.
 */
enum class ScenarioTriggerKind {
    LIVE_CONTEXT,
    DISCRETE_EVENT,
    SILENT_PROTECTION
}

data class SmartScenario(
    val id: String,
    val category: ScenarioCategory,
    val titleVi: String,
    val titleEn: String,
    val messageVi: String,
    val messageEn: String,
    val action: ScenarioAction = ScenarioAction.NONE,
    val actionLabelVi: String? = null,
    val actionLabelEn: String? = null,
    val priority: Int = 50,
    val cooldownMs: Long = 30 * 60_000L,
    val triggerKind: ScenarioTriggerKind = ScenarioTriggerKind.SILENT_PROTECTION,
    val allowedModes: Set<DeviceRunMode> = MODE_ALL,
    val allowWhileMoving: Boolean = false
) {
    companion object {
        val MODE_ALL: Set<DeviceRunMode> = setOf(
            DeviceRunMode.STANDALONE_PHONE,
            DeviceRunMode.ANDROID_AUTO_PROJECTION,
            DeviceRunMode.DIRECT_HEAD_UNIT
        )
        val MODE_PHONE_AND_HEAD_UNIT: Set<DeviceRunMode> = setOf(
            DeviceRunMode.STANDALONE_PHONE,
            DeviceRunMode.DIRECT_HEAD_UNIT
        )
        val MODE_PHONE_AND_AUTO: Set<DeviceRunMode> = setOf(
            DeviceRunMode.STANDALONE_PHONE,
            DeviceRunMode.ANDROID_AUTO_PROJECTION
        )
        val MODE_PHONE_ONLY: Set<DeviceRunMode> = setOf(
            DeviceRunMode.STANDALONE_PHONE
        )
        val MODE_AUTO_PROJECTION_ONLY: Set<DeviceRunMode> = setOf(
            DeviceRunMode.ANDROID_AUTO_PROJECTION
        )
        val MODE_HEAD_UNIT_ONLY: Set<DeviceRunMode> = setOf(
            DeviceRunMode.DIRECT_HEAD_UNIT
        )
    }
}

data class LiveScenarioContext(
    val deviceMode: DeviceRunMode = DeviceRunMode.STANDALONE_PHONE,
    val isAutoWifiLink: Boolean = false,
    val isOnline: Boolean = true,
    val hasRawNetworkTransport: Boolean = true,
    val isPhantomNetwork: Boolean = false,
    val isUnmeteredWifi: Boolean = false,
    val offlineSeconds: Int = 0,
    val phantomNetworkSeconds: Int = 0,
    val streamErrorCount: Int = 0,
    val speedKmh: Int = 0,
    val speedLimitKmh: Int = 80,
    val isOverSpeedLimit: Boolean = false,
    val isHighway: Boolean = false,
    val recentPeakSpeedKmh: Int = 0,
    val recentSpeedDropKmh: Int = 0,
    val slowTrafficSustained: Boolean = false,
    val continuousDriveMinutes: Int = 0,
    val restLimitMinutes: Int = 120,
    val isDarkAmbient: Boolean = false,
    val isNightDimEnabled: Boolean = false,
    val hourOfDay: Int = 12,
    val isRushHourNow: Boolean = false,
    val rushHour910AutoEnabled: Boolean = false,
    val isTetWindow: Boolean = false,
    val isNewYearsEve: Boolean = false,
    val isTetFirst3Days: Boolean = false,
    val isHolidayNow: Boolean = false,
    val isCarLandscape: Boolean = false,
    val isWideScreen: Boolean = false,
    val isNativeCarUiMode: Boolean = false,
    val carDockMode: String = "auto",
    val batteryPercent: Int = 80,
    val batteryTempC: Float = 32f,
    val hasRealBattery: Boolean = true,
    val isCharging: Boolean = false,
    val sensorVehicleMoving: Boolean = false,
    val harshBrakingRecent: Boolean = false,
    val appUptimeSeconds: Long = 30L,
    val hasMusicPermission: Boolean = true,
    val localTracksCount: Int = 10,
    val hasLocationPermission: Boolean = true,
    val speedHudEnabled: Boolean = false,
    val highwayBoostEnabled: Boolean = true,
    val isEqManualOff: Boolean = true,
    val offlineFallbackEnabled: Boolean = true,
    val switchedToOfflineByRescue: Boolean = false,
    val radioBackMode: String = "voice",
    val bluetoothEnabled: Boolean = false,
    val hasBluetoothDevice: Boolean = false,
    val missingBluetoothConnectPermission: Boolean = false,
    val voicePromptsEnabled: Boolean = true,
    val voiceVolumePercent: Int = 55,
    val sleepTimerRemainingMin: Int = 0,
    val podcastDisplayLimit: Int = 6,
    val podcastChannelsCount: Int = 6,
    val podcastCachedCount: Int = 0,
    val podcastCacheBytes: Long = 0L,
    val podcastWifiAutoCacheEnabled: Boolean = false,
    val hasUpdateAvailable: Boolean = false,
    val isOnMusicTab: Boolean = false,
    val wantsOnlinePlayback: Boolean = false,
    val activeMediaIsPodcast: Boolean = false,
    val isPlayingRadio: Boolean = false,
    val isPlayingLocalMusic: Boolean = false,
    val isPlayingPodcast: Boolean = false,
    val currentStationId: String = ""
)

/**
 * 100 built-in smart situational scenarios (S001–S100) across 10 real driving & app domains.
 * Explicitly separates [DeviceRunMode.STANDALONE_PHONE], [DeviceRunMode.ANDROID_AUTO_PROJECTION] (Auto Wi-Fi / USB),
 * and [DeviceRunMode.DIRECT_HEAD_UNIT] (installed directly on Android car head-units) for zero cross-mode false alarms.
 */
object SmartScenarioEngine {

    private const val MIN = 60_000L
    private const val HOUR = 3600_000L
    private const val DAY = 24 * HOUR

    val allScenarios: List<SmartScenario> = listOf(
        // 1. NETWORK & TUNNELS (S001 - S010)
        SmartScenario("S001", ScenarioCategory.NETWORK, "Vào vùng mất mạng (hầm / khuất sóng)", "Signal Lost (Tunnel / Dead Zone)",
            "Mất kết nối Internet thực — tự chuyển sang Nhạc máy nếu đã bật Tự cứu sóng.",
            "Internet signal lost — switching to Offline Music if rescue is enabled.",
            ScenarioAction.OPEN_PLAYBACK_SETTINGS, "Cài đặt", "Settings", 90, 15 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_ALL, allowWhileMoving = true),
        SmartScenario("S002", ScenarioCategory.NETWORK, "Mạng Wi-Fi / 4G không có Internet thực", "Network Without Real Internet",
            "Đang kết nối mạng nhưng không có dữ liệu (Wi-Fi cam hành trình hoặc hết 4G).",
            "Connected to Wi-Fi/cell without internet data (e.g. dashcam Wi-Fi or depleted SIM).",
            ScenarioAction.OPEN_PLAYBACK_SETTINGS, "Kiểm tra", "Check", 84, 30 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S003", ScenarioCategory.NETWORK, "Độ trễ đệm cao ở vùng sóng yếu", "Weak Signal Buffering",
            "Sóng chập chờn — nên bật Bộ đệm ổn định 60s để tránh vấp tiếng.",
            "Spotty signal — enable 60s High-Stability Buffer to prevent audio dropouts.",
            ScenarioAction.OPEN_PLAYBACK_SETTINGS, "Bật 60s", "Enable 60s", 64, 2 * HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S004", ScenarioCategory.NETWORK, "Đã có sóng Radio trở lại", "Radio Signal Restored",
            "Kết nối Internet đã ổn định trở lại sau khi qua vùng mất sóng.",
            "Internet connection is stable again after leaving the dead zone.",
            ScenarioAction.SWITCH_TO_RADIO, "Về Radio", "Back to Radio", 85, 10 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S005", ScenarioCategory.NETWORK, "Wi-Fi cố định sẵn sàng tải Podcast", "Broadband Wi-Fi Ready for Podcasts",
            "Đang nghe Podcast trên Wi-Fi — bật Tự tải sẵn để đi xe qua hầm không lo mất mạng.",
            "Listening to Podcasts on Wi-Fi — enable Auto-Cache for offline driving.",
            ScenarioAction.OPEN_PODCAST_SETTINGS, "Tải sẵn", "Auto-Cache", 42, 7 * DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_ONLY, allowWhileMoving = false),
        SmartScenario("S006", ScenarioCategory.NETWORK, "Gián đoạn luồng máy chủ đài", "Station Stream Interrupted",
            "Mạng vẫn thông nhưng luồng đài gián đoạn — chạm Làm mới để kết nối lại.",
            "Internet is active but stream stalled — tap Refresh to reconnect.",
            ScenarioAction.TRIGGER_RECONNECT, "Làm mới", "Refresh", 88, 5 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S007", ScenarioCategory.NETWORK, "Đứt mạng giữa chuyến (độ trễ chống giật)", "Mid-Trip Drop Guard",
            "Chờ mạng hồi phục ngắn trước khi chuyển sang nhạc offline để âm thanh mượt.",
            "Waiting briefly for signal recovery before switching to offline tracks.",
            ScenarioAction.NONE, null, null, 65, 30 * MIN,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S008", ScenarioCategory.NETWORK, "Mất mạng khi nghe Podcast trực tuyến", "Offline During Online Podcast",
            "Mất mạng khi phát Podcast — bật Tự tải Wi-Fi để nghe mượt khi qua hầm.",
            "Signal lost on Podcast — enable Wi-Fi Auto-Cache for offline listening.",
            ScenarioAction.OPEN_PODCAST_SETTINGS, "Bật cache", "Enable", 82, 30 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S009", ScenarioCategory.NETWORK, "Tự động chuyển luồng dự phòng", "Automatic Backup CDN Fallback",
            "Máy chủ chính bận, hệ thống tự chuyển sang luồng dự phòng độc lập.",
            "Primary stream busy, automatically switched to independent backup CDN.",
            ScenarioAction.NONE, null, null, 72, 30 * MIN,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S010", ScenarioCategory.NETWORK, "Khôi phục phát trực tuyến mượt mà", "Live Stream Restored Cleanly",
            "Đã khôi phục kết nối phát thanh trực tuyến sau khi có mạng lại.",
            "Live streaming connection restored cleanly.",
            ScenarioAction.NONE, null, null, 40, 30 * MIN,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),

        // 2. SPEED & HIGHWAY (S011 - S020)
        SmartScenario("S011", ScenarioCategory.SPEED_HIGHWAY, "Cảnh báo vượt ngưỡng tốc độ GPS", "GPS Speed Limit Exceeded",
            "Tốc độ GPS thực đang vượt ngưỡng cài đặt — chú ý giữ tốc độ an toàn!",
            "Verified GPS speed exceeded your configured limit — drive safely!",
            ScenarioAction.NONE, null, null, 99, 2 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S012", ScenarioCategory.SPEED_HIGHWAY, "Chế độ Cao tốc (≥ 75 km/h)", "Highway Mode Active (>= 75 km/h)",
            "Tốc độ cao tốc ổn định — tự tăng độ rõ giọng nói để át tiếng ồn gió/lốp.",
            "Sustained highway speed — boosting vocal clarity over cabin road noise.",
            ScenarioAction.NONE, null, null, 80, 60 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S013", ScenarioCategory.SPEED_HIGHWAY, "Nhắc nghỉ lái đường dài", "Long-Drive Rest Reminder",
            "Đã lái xe liên tục chạm mốc nghỉ ngơi — hãy tìm trạm dừng thư giãn nhé!",
            "Continuous driving reached your rest interval — pull over for a short break!",
            ScenarioAction.NONE, null, null, 95, 30 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S014", ScenarioCategory.SPEED_HIGHWAY, "Bật GPS HUD nhưng thiếu quyền Vị trí", "Speed HUD Needs Location Permission",
            "Bạn đang bật đồng hồ tốc độ nhưng chưa cấp quyền Vị trí chính xác.",
            "Speed HUD is enabled without Location permission. Grant to measure speed.",
            ScenarioAction.OPEN_GPS_SETTINGS, "Cấp quyền", "Grant", 70, DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S015", ScenarioCategory.SPEED_HIGHWAY, "Xe đang dừng an toàn (0 km/h)", "Vehicle Stationary (0 km/h)",
            "Xe đang dừng — cho phép thao tác tìm kiếm và quản lý nguồn Podcast đầy đủ.",
            "Vehicle stopped — full settings search and podcast management available.",
            ScenarioAction.NONE, null, null, 20, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S016", ScenarioCategory.SPEED_HIGHWAY, "Di chuyển chậm nội đô giờ cao điểm", "Slow Rush-Hour Urban Traffic",
            "Đang di chuyển chậm kéo dài — chuyển nhanh VOV Giao thông 91.0 để xem kẹt xe?",
            "Sustained slow urban traffic — switch to 91.0 Traffic Radio for road updates?",
            ScenarioAction.SWITCH_TO_910, "Mở 91.0", "Open 91.0", 81, 4 * HOUR,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S017", ScenarioCategory.SPEED_HIGHWAY, "Phát hiện phanh gấp ở tốc độ cao", "Hard Braking Verified (GPS + IMU)",
            "Ghi nhận giảm tốc gấp — chú ý giữ khoảng cách an toàn với xe trước!",
            "Hard deceleration verified by GPS & sensors — keep safe following distance!",
            ScenarioAction.NONE, null, null, 94, 10 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S018", ScenarioCategory.SPEED_HIGHWAY, "Lọc nhiễu tín hiệu GPS trong hầm/nhà", "Indoor & Tunnel GPS Noise Filtered",
            "Tự động bỏ qua các xung nhảy tốc độ GPS ảo khi mất vệ tinh hoặc ở trong nhà.",
            "Automatically rejects multipath GPS speed spikes indoors or inside tunnels.",
            ScenarioAction.NONE, null, null, 30, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S019", ScenarioCategory.SPEED_HIGHWAY, "Giảm tốc rời cao tốc vào nội đô", "Exited Highway Speed",
            "Tốc độ đã hạ ổn định dưới 55 km/h — khôi phục EQ âm thanh tiêu chuẩn.",
            "Speed settled below 55 km/h — restored standard audio EQ profile.",
            ScenarioAction.NONE, null, null, 25, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S020", ScenarioCategory.SPEED_HIGHWAY, "Đặt lại đồng hồ quãng đường chuyến", "Trip Odometer Reset",
            "Nhấn giữ chip tốc độ GPS ở góc trên bất kỳ lúc nào để đặt lại số km về 0.0.",
            "Long-press the GPS speed pill anytime to reset trip distance to 0.0 km.",
            ScenarioAction.NONE, null, null, 15, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),

        // 3. NIGHT & EYE CARE (S021 - S030)
        SmartScenario("S021", ScenarioCategory.NIGHT_EYECARE, "Đang đi xe trời tối — gợi ý Chống chói", "Night Cabin Anti-Glare Tip",
            "Trời tối nhưng Chống chói đang tắt — bật Tự động để dịu ánh sáng hắt kính lái.",
            "Night cabin detected — enable Auto Night Dimmer to reduce windshield glare.",
            ScenarioAction.OPEN_THEME_SETTINGS, "Bật dịu mắt", "Enable Dim", 80, 12 * HOUR,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S022", ScenarioCategory.NIGHT_EYECARE, "Cảm biến ánh sáng tự bật lọc ấm qua hầm", "Tunnel Low-Light Auto Filter",
            "Ánh sáng < 18 lux — lớp lọc hổ phách dịu mắt tự động bật khi đi qua hầm tối.",
            "Ambient light < 18 lux — warm anti-glare overlay engaged automatically.",
            ScenarioAction.NONE, null, null, 50, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S023", ScenarioCategory.NIGHT_EYECARE, "Lái xe khuya (00h–04h) cần tỉnh táo", "Late-Night Driving Alert (00:00–04:00)",
            "Đang di chuyển khung giờ khuya dễ buồn ngủ — dừng nghỉ ngay nếu thấy mỏi mắt!",
            "Driving during late-night fatigue hours — pull over immediately if drowsy!",
            ScenarioAction.NONE, null, null, 92, 3 * HOUR,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S024", ScenarioCategory.NIGHT_EYECARE, "Khung giờ thư giãn sau 21h tối", "Evening Relax Routine (After 21:00)",
            "Tự động mở kênh Jazz / Acoustic êm dịu khi khởi động buổi tối (nếu bật).",
            "Automatically starts soothing Jazz or Acoustic stations on evening drives.",
            ScenarioAction.NONE, null, null, 35, 12 * HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S025", ScenarioCategory.NIGHT_EYECARE, "Tự nhả lớp chống chói khi ra nắng", "Daylight Brightness Restored",
            "Ánh sáng > 120 lux ổn định — tự tắt lớp phủ tối để chữ rõ nét dưới nắng.",
            "Bright daylight (> 120 lux) confirmed — anti-glare dimmer disengaged cleanly.",
            ScenarioAction.NONE, null, null, 30, 12 * HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S026", ScenarioCategory.NIGHT_EYECARE, "Khôi phục độ sáng chuẩn lúc bình minh", "Dawn Brightness Recovery",
            "Sau 05:30 sáng, hệ thống tự nhả chế độ tối theo giờ để màn hình rõ ràng.",
            "After 05:30 AM, clock-based night dimmer disengages automatically.",
            ScenarioAction.NONE, null, null, 20, 12 * HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S027", ScenarioCategory.NIGHT_EYECARE, "Tương phản cao cho màn hình đầu xe ban đêm", "High-Contrast Car Cockpit Night Tokens",
            "Tự tăng độ tương phản thẻ đài và chữ trạng thái trên màn hình ngang đầu xe.",
            "Enhanced card contrast and legible status indicators on landscape head-units.",
            ScenarioAction.NONE, null, null, 22, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_HEAD_UNIT_ONLY),
        SmartScenario("S028", ScenarioCategory.NIGHT_EYECARE, "EQ Ban đêm dịu tai trong khoang xe tĩnh", "Night EQ Cabin Comfort",
            "Chế độ EQ Ban đêm cân bằng dải trầm/cao nhẹ nhàng cho chuyến đi khuya.",
            "Night EQ balances low and high frequencies gently for quiet cabins.",
            ScenarioAction.NONE, null, null, 25, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S029", ScenarioCategory.NIGHT_EYECARE, "Lọc cảm biến ánh sáng ảo 0 lux trên đầu xe", "Head-Unit Dummy Light Sensor Guard",
            "Tự bỏ qua cảm biến ánh sáng ảo báo 0 lux ban ngày trên một số đầu Android ô tô.",
            "Ignores uncalibrated 0-lux stub light sensors during daytime on aftermarket head-units.",
            ScenarioAction.NONE, null, null, 18, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_HEAD_UNIT_ONLY),
        SmartScenario("S030", ScenarioCategory.NIGHT_EYECARE, "Sóng âm cực quang dịu mắt ban đêm", "Low-Distraction Night Visualizer",
            "Hiệu ứng sóng âm tự điều chỉnh độ mượt và độ sáng không gây chói mắt.",
            "Audio visualizer adapts glow intensity so it never distracts night driving.",
            ScenarioAction.NONE, null, null, 10, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),

        // 4. CALENDAR & ROUTINES (S031 - S040)
        SmartScenario("S031", ScenarioCategory.CALENDAR_ROUTINE, "Giờ cao điểm trên đầu xe — mở nhanh 91.0?", "Rush Hour on Head-Unit — Open 91.0?",
            "Đang giờ cao điểm (T2–T6) — chạm chuyển sang VOV Giao thông 91.0 trước khi lăn bánh?",
            "Weekday rush hour — tap to switch to 91.0 Traffic Radio before pulling out?",
            ScenarioAction.SWITCH_TO_910, "Nghe 91.0", "Listen 91.0", 78, 6 * HOUR,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_HEAD_UNIT_ONLY, allowWhileMoving = false),
        SmartScenario("S032", ScenarioCategory.CALENDAR_ROUTINE, "Chúc mừng Năm mới Xuân Bính Ngọ / Đinh Mùi", "Happy Lunar New Year",
            "Chúc bạn và gia đình vạn dặm bình an, thượng lộ bình an trên mọi hành trình đầu xuân!",
            "Wishing you and your family safe, joyful journeys this Lunar New Year!",
            ScenarioAction.NONE, null, null, 79, DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S033", ScenarioCategory.CALENDAR_ROUTINE, "Lời chúc ngày Lễ Việt Nam", "Vietnamese Holiday Greeting",
            "Tự động lồng lời chúc ngày Lễ Việt Nam ngắn gọn vào bản tin chào đầu ngày.",
            "Includes concise Vietnamese holiday wishes in your first daily voice briefing.",
            ScenarioAction.NONE, null, null, 60, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S034", ScenarioCategory.CALENDAR_ROUTINE, "Đêm Giao thừa Âm lịch bình an", "Safe Lunar New Year's Eve",
            "Đêm Giao thừa sum vầy — chúc bạn vững tay lái, về nhà đón năm mới an toàn!",
            "Lunar New Year's Eve — drive safely home to celebrate with loved ones!",
            ScenarioAction.NONE, null, null, 83, DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S035", ScenarioCategory.CALENDAR_ROUTINE, "Cuối tuần T7/CN tạm nghỉ chuyển 91.0", "Weekend Rush-Hour Auto-Switch Paused",
            "Thứ Bảy và Chủ Nhật tự tắt ưu tiên 91.0 giờ cao điểm để bạn nghe nhạc thư giãn.",
            "Automatically pauses weekday 91.0 rush-hour redirect on Saturdays and Sundays.",
            ScenarioAction.NONE, null, null, 15, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S036", ScenarioCategory.CALENDAR_ROUTINE, "Lời chào đầu ngày theo lịch Âm Dương", "Solar & Lunar Morning Briefing",
            "Đọc gọn thứ ngày và lời chúc an toàn vào lần mở đầu tiên trong ngày.",
            "Announces date and safe-driving wish on your first session of the day.",
            ScenarioAction.NONE, null, null, 20, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S037", ScenarioCategory.CALENDAR_ROUTINE, "Chống lặp lời chào trong cùng một ngày", "Once-Per-Day Greeting Guard",
            "Đã chào hôm nay thì các lần mở sau vào thẳng đài/nhạc đang nghe, không đọc lặp.",
            "Skips duplicate greetings later the same day and resumes audio directly.",
            ScenarioAction.NONE, null, null, 15, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S038", ScenarioCategory.CALENDAR_ROUTINE, "Cá nhân hóa lời chào theo tên tài xế", "Driver Name Voice Personalization",
            "Hoài My & Nam Minh tự ghép danh xưng phù hợp theo tên bạn cài đặt.",
            "Voice announcers personalize greetings using your configured display name.",
            ScenarioAction.NONE, null, null, 18, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S039", ScenarioCategory.CALENDAR_ROUTINE, "Tự phát tiếp kênh gần nhất khi nổ máy", "Instant Startup Audio Resume",
            "Mở app hoặc nổ máy đầu xe sẽ tự phát tiếp kênh gần nhất theo cấu hình.",
            "Automatically resumes your pinned or last-played station on startup.",
            ScenarioAction.NONE, null, null, 16, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S040", ScenarioCategory.CALENDAR_ROUTINE, "Hạ nhẹ nhạc nền khi đọc tên tần số", "Smooth Audio Ducking on Station Switch",
            "Tự hạ êm âm lượng nhạc nền trong 1–2 giây đọc tên kênh để không giật mình.",
            "Gently ducks stream volume while announcing station frequency changes.",
            ScenarioAction.NONE, null, null, 15, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),

        // 5. CAR AUTO & MULTI-SCREEN (S041 - S050)
        SmartScenario("S041", ScenarioCategory.AUTO_SCREEN, "Bố cục Đầu Android Ô tô 18 kênh trực diện", "Direct Head-Unit 18-Channel Cockpit",
            "Tự nhận diện đầu Android xe — dàn đủ 6 đài VN, 6 Quốc tế và Podcast không cần cuộn.",
            "Android car head-unit recognized — displaying full multi-column cockpit layout.",
            ScenarioAction.NONE, null, null, 35, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_HEAD_UNIT_ONLY),
        SmartScenario("S042", ScenarioCategory.AUTO_SCREEN, "Tách biệt Máy tính bảng/Màn gập với Đầu xe", "Tablet & Foldable vs Head-Unit Separation",
            "Xoay ngang điện thoại gập/tablet dùng bố cục 2 cột nhưng không kích hoạt cảnh báo xe ảo.",
            "Landscape tablets and foldables get wide UI without false car head-unit alerts.",
            ScenarioAction.NONE, null, null, 25, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_ONLY),
        SmartScenario("S043", ScenarioCategory.AUTO_SCREEN, "Đang tắt chừa lề thanh bên trên màn hình xe", "Car Side-Dock Safe Margin Disabled",
            "Màn hình xe có thanh điều hướng bên — bật Tự động/Trái/Phải nếu nút mép bị che.",
            "Car UI has a side rail — set Dock Margin to Auto/Left/Right if edges overlap.",
            ScenarioAction.OPEN_THEME_SETTINGS, "Chỉnh lề", "Adjust", 58, 30 * DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_HEAD_UNIT_ONLY, allowWhileMoving = false),
        SmartScenario("S044", ScenarioCategory.AUTO_SCREEN, "Đang kết nối Android Auto từ điện thoại", "Connected via Android Auto Projection",
            "Trên Android Auto (Wi-Fi/USB), Google khóa mở app ngoài; thanh Shortcut dùng trực tiếp trên điện thoại hoặc đầu Android xe.",
            "Android Auto restricts launching external apps; shortcuts apply on phone or direct Android head-units.",
            ScenarioAction.NONE, null, null, 65, DAY,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_AUTO_PROJECTION_ONLY, allowWhileMoving = false),
        SmartScenario("S045", ScenarioCategory.AUTO_SCREEN, "Widget 4×1 & 2×1 đồng bộ trực tiếp", "Live Home Screen Widgets (4x1 & 2x1)",
            "Cập nhật màu nhận diện và tên chương trình trực tiếp ngay ngoài màn hình chính.",
            "Syncs live station colors and program titles directly to home screen widgets.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S046", ScenarioCategory.AUTO_SCREEN, "Chạm lần 2 vào đài đang phát để mở Player lớn", "Second Tap Expands Full Player",
            "Chạm 1 lần phát ngay ở thanh dưới, chạm lại chính đài đó để mở toàn màn hình.",
            "First tap plays immediately; tapping the active station again opens full player.",
            ScenarioAction.NONE, null, null, 18, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S047", ScenarioCategory.AUTO_SCREEN, "Nút vô lăng Next 3 nhịp chuyển Radio ↔ Nhạc", "Steering Wheel Triple-Next Mode Switch",
            "Bấm nhanh nút Next trên vô lăng 3 lần để đổi giữa Radio trực tuyến và Nhạc máy.",
            "Triple-press Steering Wheel Next to toggle between live Radio and Offline Music.",
            ScenarioAction.NONE, null, null, 28, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S048", ScenarioCategory.AUTO_SCREEN, "Tắt thông báo màn điện thoại khi chiếu Auto Wi-Fi", "Quiet Phone Screen During Auto Wi-Fi",
            "Khi đang chiếu Android Auto Wi-Fi/USB, tự ẩn các gợi ý giao diện trên màn điện thoại.",
            "Suppresses visual phone UI tips while projecting to Android Auto Wi-Fi or USB.",
            ScenarioAction.NONE, null, null, 15, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_AUTO_PROJECTION_ONLY),
        SmartScenario("S049", ScenarioCategory.AUTO_SCREEN, "Điều khiển giọng nói qua Google Assistant / Gemini", "Google Assistant & Gemini Voice Control",
            "Hỗ trợ câu lệnh thoại mở đài VOH/VOV, đài Quốc tế hoặc phát Nhạc máy khi lái xe.",
            "Supports hands-free voice intents to play stations or offline music on the road.",
            ScenarioAction.NONE, null, null, 22, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S050", ScenarioCategory.AUTO_SCREEN, "Điều hướng Back nhiều tầng mượt mà", "Multi-Layer Predictive Back",
            "Phím Back từ Player lớn hoặc trang con Cài đặt luôn thu về đúng trang trước.",
            "Back gesture from full player or sub-settings cleanly returns step by step.",
            ScenarioAction.NONE, null, null, 10, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),

        // 6. BLUETOOTH & AUDIO DSP (S051 - S060)
        SmartScenario("S051", ScenarioCategory.BLUETOOTH_AUDIO, "Bật Tự phát Bluetooth nhưng chưa chọn xe", "Bluetooth Auto-Play Needs Car Device",
            "Bạn đã bật Bluetooth Auto-Play trên điện thoại nhưng chưa chọn tên Bluetooth của xe.",
            "Bluetooth Auto-Play is on — please select your car's paired Bluetooth name.",
            ScenarioAction.OPEN_BLUETOOTH_SETTINGS, "Chọn xe", "Pick Car", 68, DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_ONLY, allowWhileMoving = false),
        SmartScenario("S052", ScenarioCategory.BLUETOOTH_AUDIO, "Thiếu quyền Thiết bị lân cận cho Bluetooth", "Bluetooth Auto-Play Needs Permission",
            "Cấp quyền Thiết bị lân cận (Android 12+) để điện thoại tự phát khi lên xe.",
            "Grant Nearby Devices permission so playback starts automatically in your car.",
            ScenarioAction.OPEN_BLUETOOTH_SETTINGS, "Cấp quyền", "Grant", 76, DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_ONLY, allowWhileMoving = false),
        SmartScenario("S053", ScenarioCategory.BLUETOOTH_AUDIO, "Tự động phát khi điện thoại nối Bluetooth xe", "Auto-Resume on Car Bluetooth Connect",
            "Nhận diện đúng địa chỉ MAC Bluetooth xe đã chọn để tự phát tiếp chương trình.",
            "Matches your selected car Bluetooth address to auto-resume audio seamlessly.",
            ScenarioAction.NONE, null, null, 65, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_ONLY),
        SmartScenario("S054", ScenarioCategory.BLUETOOTH_AUDIO, "Tự tạm dừng khi tắt máy ngắt Bluetooth xe", "Auto-Pause on Car Bluetooth Disconnect",
            "Ngắt Bluetooth xe tự dừng phát ngay để không vang tiếng ra loa ngoài điện thoại.",
            "Pauses immediately on car Bluetooth disconnect to prevent phone speaker leak.",
            ScenarioAction.NONE, null, null, 65, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_ONLY),
        SmartScenario("S055", ScenarioCategory.BLUETOOTH_AUDIO, "Nhường âm thanh chỉ đường Google Maps / Vietmap", "Navigation Audio Focus Ducking",
            "Tự hạ nhỏ hoặc tạm dừng theo cài đặt khi ứng dụng dẫn đường đọc hướng rẽ.",
            "Automatically ducks or pauses during turn-by-turn navigation voice prompts.",
            ScenarioAction.NONE, null, null, 35, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S056", ScenarioCategory.BLUETOOTH_AUDIO, "EQ Giọng nói chống ù trầm khoang xe", "Cabin Voice Clarity EQ",
            "Lọc bớt dải ù trầm dưới 150Hz giúp nghe thời sự VOH/VOV rõ chữ trên loa ô tô.",
            "Attenuates low cabin boom so news and talk radio remain crisp and clear.",
            ScenarioAction.NONE, null, null, 25, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S057", ScenarioCategory.BLUETOOTH_AUDIO, "EQ Tăng Bass cho nhạc Offline sôi động", "Dynamic Bass Boost DSP",
            "Tăng lực dải trầm cho danh sách nhạc MP3/FLAC/M4A lưu trong thiết bị.",
            "Enhances low-end punch when playing offline tracks in your vehicle.",
            ScenarioAction.NONE, null, null, 22, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S058", ScenarioCategory.BLUETOOTH_AUDIO, "Phân tích sóng âm PCM nội bộ 0 quyền Micro", "Zero-Mic Internal PCM Visualizer",
            "Lấy mẫu biên độ trực tiếp từ luồng giải mã ExoPlayer, tuyệt đối không dùng Micro.",
            "Reads PCM buffers directly inside ExoPlayer with zero microphone permission.",
            ScenarioAction.NONE, null, null, 15, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S059", ScenarioCategory.BLUETOOTH_AUDIO, "Âm lượng đọc tên kênh đang để rất thấp", "Voice Announcer Volume Very Low",
            "Giọng đọc đang bật nhưng âm lượng ≤ 15% — tăng lên 50% để nghe rõ trên xe.",
            "Voice prompts are on at <= 15% volume — consider 50% for cabin clarity.",
            ScenarioAction.OPEN_VOICE_SETTINGS, "Chỉnh âm", "Adjust", 60, 7 * DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_HEAD_UNIT_ONLY, allowWhileMoving = false),
        SmartScenario("S060", ScenarioCategory.BLUETOOTH_AUDIO, "Tự dừng khi có cuộc gọi đến & phát lại", "Phone Call Audio Interruption Guard",
            "Cuộc gọi đến tự động nhường âm thanh hoàn toàn và phát tiếp sau khi cúp máy.",
            "Cleanly pauses during incoming phone calls and resumes after hang-up.",
            ScenarioAction.NONE, null, null, 18, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),

        // 7. PODCAST & RSS SOURCES (S061 - S070)
        SmartScenario("S061", ScenarioCategory.PODCAST_RSS, "Đã ghim nguồn Podcast mới lên đầu trang chủ", "New Podcast Pinned to Home Top",
            "Kênh Podcast vừa thêm đã được đưa lên vị trí đầu tiên và tự mở hiển thị.",
            "Newly added podcast is pinned first and visible on your Home screen.",
            ScenarioAction.NONE, null, null, 60, 10 * MIN,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S062", ScenarioCategory.PODCAST_RSS, "Tự nối vòng tuần hoàn Việt Nam → Quốc tế → Podcast", "Seamless Cross-Catalog Next/Prev Loop",
            "Bấm Next trên vô lăng đi xuyên suốt Đài VN → Quốc tế → Podcast mới nhất rồi vòng lại.",
            "Steering-wheel Next cycles seamlessly through VN Radio, International, and Podcasts.",
            ScenarioAction.NONE, null, null, 35, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S063", ScenarioCategory.PODCAST_RSS, "Tùy chỉnh số lượng Podcast ngoài trang chủ", "Clean Home Podcast Count Control",
            "Cho phép chọn Ẩn, 2, 4, 6 hoặc Tất cả kênh Podcast để trang chủ luôn thoáng.",
            "Choose Hidden, 2, 4, 6, or All podcast channels to keep Home uncluttered.",
            ScenarioAction.NONE, null, null, 30, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S064", ScenarioCategory.PODCAST_RSS, "Tự động giải mã link Apple Podcasts sang RSS", "Apple Podcasts to RSS Auto-Resolver",
            "Dán link Apple Podcasts bất kỳ, hệ thống tự tách ID và lấy luồng RSS audio gốc.",
            "Automatically resolves Apple Podcasts links into direct public audio RSS feeds.",
            ScenarioAction.NONE, null, null, 35, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S065", ScenarioCategory.PODCAST_RSS, "Link Spotify / YouTube không mở RSS công khai", "Closed Spotify / YouTube Link Detected",
            "Spotify/YouTube đóng RSS — hãy bấm tìm theo TÊN kênh để lấy nguồn RSS công khai.",
            "Spotify/YouTube block open RSS — search by channel NAME to find its public RSS.",
            ScenarioAction.OPEN_PODCAST_SETTINGS, "Tìm theo tên", "Search Name", 66, 2 * MIN,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S066", ScenarioCategory.PODCAST_RSS, "Quét thẻ RSS ẩn tự động từ trang web", "Website HTML RSS Autodiscovery",
            "Tự dò thẻ application/rss+xml bên trong mã HTML khi người dùng dán link website.",
            "Scans webpage HTML headers automatically to discover embedded podcast RSS feeds.",
            ScenarioAction.NONE, null, null, 30, DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S067", ScenarioCategory.PODCAST_RSS, "Nguồn RSS chỉ có bài đọc chữ, không có audio", "Text-Only RSS Feed Rejected",
            "Link RSS vừa dán không chứa tệp âm thanh MP3/M4A nên đã được chặn để tránh lỗi.",
            "This RSS feed contains articles without audio files and was safely skipped.",
            ScenarioAction.NONE, null, null, 65, 2 * MIN,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S068", ScenarioCategory.PODCAST_RSS, "Bộ nhớ đệm Podcast offline trên 250 MB", "Podcast Offline Cache Above 250 MB",
            "Đã lưu nhiều tập Podcast offline — có thể dọn bớt cache nếu bộ nhớ máy đầy.",
            "Offline podcast cache exceeds 250 MB — clear old episodes anytime in Settings.",
            ScenarioAction.OPEN_PODCAST_SETTINGS, "Quản lý", "Manage", 52, 7 * DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S069", ScenarioCategory.PODCAST_RSS, "Tốc độ 1.25×/1.5× & Cắt khoảng lặng riêng cho Podcast", "Podcast-Only Speed & Silence Skip",
            "Chỉ áp dụng tăng tốc cho Podcast, tự trả về 1.0× chuẩn ngay khi chuyển sang Radio/Nhạc.",
            "Applies speed boost & silence skip strictly to Podcasts, resetting to 1.0x for Radio/Music.",
            ScenarioAction.NONE, null, null, 22, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S070", ScenarioCategory.PODCAST_RSS, "Nhớ chính xác từng giây nghe dở mỗi tập Podcast", "Per-Episode Timestamp Memory",
            "Tự lưu vị trí nghe mỗi 5 giây và khi tạm dừng để mở lại nghe tiếp ngay.",
            "Persists episode progress every 5 seconds for effortless resume.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),

        // 8. OFFLINE MUSIC & RESUME (S071 - S080)
        SmartScenario("S071", ScenarioCategory.OFFLINE_MUSIC, "Cần quyền đọc Nhạc cho chế độ Offline", "Audio Permission Needed for Offline Music",
            "Cấp quyền đọc file âm thanh để phát Nhạc máy và tự cứu sóng khi mất mạng.",
            "Grant Audio permission to play local tracks and enable dead-zone rescue.",
            ScenarioAction.OPEN_MUSIC_PERMISSION, "Cấp quyền", "Grant", 72, 3 * DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_ALL, allowWhileMoving = false),
        SmartScenario("S072", ScenarioCategory.OFFLINE_MUSIC, "Chưa có bài nhạc ≥ 3 phút trong thiết bị", "No Music Tracks >= 3 Minutes Found",
            "App lọc bỏ file chuông/ghi âm ngắn < 3 phút — hãy chép nhạc hoặc liên khúc ≥ 3 phút.",
            "Short ringtones (< 3 min) are excluded — add full songs or mixes >= 3 minutes.",
            ScenarioAction.NONE, null, null, 68, 3 * DAY,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S073", ScenarioCategory.OFFLINE_MUSIC, "Smart Resume nhớ đúng giây nhạc máy đang nghe", "Offline Track Smart Resume",
            "Mở lại bài nhạc hoặc liên khúc dài sẽ phát tiếp từ đúng giây đang nghe dở.",
            "Long mixes and local tracks resume right where you left off.",
            ScenarioAction.NONE, null, null, 30, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S074", ScenarioCategory.OFFLINE_MUSIC, "Tự xóa mốc nghe dở khi bài hát về 15 giây cuối", "Clean Reset Near Track End",
            "Khi nghe tới cuối bài, mốc nhớ cũ tự đặt lại về đầu cho lần nghe sau.",
            "Clears saved resume offset automatically when a track finishes.",
            ScenarioAction.NONE, null, null, 15, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S075", ScenarioCategory.OFFLINE_MUSIC, "Nút Radio 1 chạm ngay trên màn hình Nhạc", "1-Tap Radio Return on Music Player",
            "Chạm nút Radio cạnh Hẹn giờ trên Player Nhạc để nhảy về ngay đài vừa nghe.",
            "Tap the Radio button beside Timer on the Music screen to jump back to live radio.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S076", ScenarioCategory.OFFLINE_MUSIC, "Mặc định Trộn bài & Lặp danh sách cho đường dài", "Hands-Free Auto Shuffle & Loop",
            "Tự động trộn ngẫu nhiên và phát nối tiếp toàn bộ kho nhạc máy không bị ngắt quãng.",
            "Shuffles and loops your entire offline music library continuously.",
            ScenarioAction.NONE, null, null, 18, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S077", ScenarioCategory.OFFLINE_MUSIC, "Đã tự chuyển sang Nhạc máy do mất sóng", "Switched to Offline Music (No Signal)",
            "Vùng mất mạng Internet — đang phát tạm Nhạc máy, sẽ báo khi có sóng Radio lại.",
            "No internet signal — playing Offline Music and monitoring for Radio recovery.",
            ScenarioAction.NONE, null, null, 93, 10 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = true),
        SmartScenario("S078", ScenarioCategory.OFFLINE_MUSIC, "Tự quay lại kênh Radio sau khi hết bài offline", "Smooth Auto-Return to Radio After Song",
            "Khi có sóng lại, chờ phát trọn bài nhạc đang nghe rồi mới chuyển êm về Radio.",
            "Waits for the current offline song to finish before returning smoothly to Radio.",
            ScenarioAction.NONE, null, null, 70, HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S079", ScenarioCategory.OFFLINE_MUSIC, "Tìm nhanh bài hát offline có dấu & không dấu", "Instant Offline Track Filtering",
            "Thanh tìm kiếm tab Music hiển thị tổng số bài và lọc tức thì theo tên bài/ca sĩ.",
            "Music search bar shows total track count and filters songs as you type.",
            ScenarioAction.NONE, null, null, 25, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S080", ScenarioCategory.OFFLINE_MUSIC, "Tự quét nhạc mới chép vào bộ nhớ / USB đầu xe", "USB & Local Storage Music Scanner",
            "Tự động cập nhật danh sách MP3/FLAC/M4A trên cả bộ nhớ máy và USB cắm đầu xe.",
            "Scans internal storage and attached head-unit USB drives for audio tracks.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),

        // 9. TIMER, BATTERY & BACKUP (S081 - S090)
        SmartScenario("S081", ScenarioCategory.TIMER_BATTERY, "Hẹn giờ tắt sắp hoàn tất (còn ≤ 2 phút)", "Sleep Timer Ending Soon (<= 2 min)",
            "Hẹn giờ sắp hết — âm lượng sẽ giảm dần êm ái rồi tự dừng phát.",
            "Sleep timer finishing soon — audio will gently fade out and pause.",
            ScenarioAction.NONE, null, null, 74, 10 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S082", ScenarioCategory.TIMER_BATTERY, "Pin điện thoại yếu (< 15%) và chưa cắm sạc", "Low Phone Battery (< 15%) Unplugged",
            "Pin dưới 15% (nhất là khi chạy Auto Wi-Fi/4G) — hãy cắm sạc để không sập nguồn.",
            "Phone battery below 15% — plug into car power to keep audio & Auto Wi-Fi stable.",
            ScenarioAction.NONE, null, null, 89, 30 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_AUTO, allowWhileMoving = true),
        SmartScenario("S083", ScenarioCategory.TIMER_BATTERY, "Điện thoại quá nhiệt (≥ 45°C)", "Phone Overheating (>= 45°C)",
            "Nhiệt độ pin điện thoại cao (nắng kính lái / Auto Wi-Fi) — hãy làm mát thiết bị!",
            "High phone battery temperature (sunlight or Auto Wi-Fi) — cool device down!",
            ScenarioAction.NONE, null, null, 96, 20 * MIN,
            ScenarioTriggerKind.LIVE_CONTEXT, SmartScenario.MODE_PHONE_AND_AUTO, allowWhileMoving = true),
        SmartScenario("S084", ScenarioCategory.TIMER_BATTERY, "Giảm âm mượt 20 giây cuối hẹn giờ", "20-Second Smooth Sleep Fade-Out",
            "Hạ âm lượng tuyến tính trong 20 giây cuối trước khi dừng hẳn.",
            "Smoothly ramps volume down over the final 20 seconds before stopping.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S085", ScenarioCategory.TIMER_BATTERY, "Chỉ giữ sáng màn hình khi đang cắm sạc xe", "Smart Keep-Screen-On Charging Guard",
            "Bảo vệ pin điện thoại: tự nhả cờ giữ sáng màn hình ngay khi rút dây sạc.",
            "Protects phone battery by releasing Keep-Screen-On when unplugged from power.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_ONLY),
        SmartScenario("S086", ScenarioCategory.TIMER_BATTERY, "Đã khôi phục cấu hình từ bản sao lưu", "Configuration Backup Restored",
            "Đã nạp lại đầy đủ cài đặt, danh sách kênh Podcast và ứng dụng ghim.",
            "Restored all preferences, custom podcast feeds, and pinned driver apps.",
            ScenarioAction.NONE, null, null, 65, MIN,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S087", ScenarioCategory.TIMER_BATTERY, "Tự làm mới link stream & lịch phát VOH / VOV", "Live VOH/VOV Stream Endpoint Sync",
            "Định kỳ đồng bộ token luồng phát và tên chương trình trực tiếp từ máy chủ đài.",
            "Periodically refreshes stream URLs and live program titles in the background.",
            ScenarioAction.NONE, null, null, 35, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S088", ScenarioCategory.TIMER_BATTERY, "Đã đưa toàn bộ cài đặt về mặc định chuẩn", "Factory Default Settings Restored",
            "Giao diện, âm lượng giọng đọc và thứ tự kênh đã quay về cấu hình chuẩn.",
            "Appearance, voice levels, and station order have been reset to defaults.",
            ScenarioAction.NONE, null, null, 65, MIN,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S089", ScenarioCategory.TIMER_BATTERY, "Tiến trình Media3 chạy nền bền bỉ cùng bản đồ", "Foreground Media3 Navigation Coexistence",
            "Giữ phát thanh ổn định ngay cả khi mở Google Maps / Vietmap toàn màn hình.",
            "Maintains uninterrupted audio playback behind full-screen navigation apps.",
            ScenarioAction.NONE, null, null, 12, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S090", ScenarioCategory.TIMER_BATTERY, "Bỏ qua cảnh báo pin trên đầu Android không pin", "Battery-Less Car Head-Unit Guard",
            "Tự nhận biết đầu Android xe chạy điện 12V để không báo pin yếu hay nhiệt pin ảo.",
            "Detects 12V battery-less car head-units to suppress false battery notifications.",
            ScenarioAction.NONE, null, null, 25, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_HEAD_UNIT_ONLY),

        // 10. SEARCH, LANGUAGE & UPDATES (S091 - S100)
        SmartScenario("S091", ScenarioCategory.APP_SYSTEM, "Kiểm tra bản cập nhật mới từ GitHub Releases", "GitHub Releases Update Notifier",
            "Tự đối chiếu phiên bản mới mỗi 12 giờ từ kho mã nguồn yeusaigon/FMconnect.",
            "Checks GitHub Releases every 12 hours for newer signed APK updates.",
            ScenarioAction.OPEN_UPDATE_CHECK, "Xem bản mới", "Update", 91, 12 * HOUR,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S092", ScenarioCategory.APP_SYSTEM, "Song ngữ Tiếng Việt ↔ English tức thì", "Instant Vietnamese / English UI",
            "Đổi ngôn ngữ hiển thị ngay trong Cài đặt mà không mất bất kỳ dữ liệu nào.",
            "Switches interface language immediately while preserving all user data.",
            ScenarioAction.NONE, null, null, 22, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S093", ScenarioCategory.APP_SYSTEM, "Từ điển tìm kiếm Cài đặt chịu lỗi chính tả", "Typo-Tolerant Bilingual Settings Search",
            "Hỗ trợ gõ không dấu, tiếng Anh hoặc lệch 1–2 ký tự vẫn trỏ đúng mục cài đặt.",
            "Matches unaccented Vietnamese, English keywords, and minor typos cleanly.",
            ScenarioAction.NONE, null, null, 25, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S094", ScenarioCategory.APP_SYSTEM, "Tự mở trang con & nháy sáng dòng vừa tìm", "Auto-Scroll & Highlight Matched Setting",
            "Chạm kết quả tìm kiếm sẽ nhảy thẳng tới đúng công tắc và nháy viền nhận diện.",
            "Jumps directly to the matched setting sub-page and highlights the row.",
            ScenarioAction.NONE, null, null, 20, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S095", ScenarioCategory.APP_SYSTEM, "Không thể kiểm tra cập nhật khi mất Internet", "Offline During Manual Update Check",
            "Thiết bị chưa có kết nối Internet thực — hãy thử kiểm tra lại khi có Wi-Fi/4G.",
            "No active internet connection — please check for updates once back online.",
            ScenarioAction.NONE, null, null, 65, 30_000L,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S096", ScenarioCategory.APP_SYSTEM, "Ghi nhớ bỏ qua phiên bản cập nhật đã đóng", "Skipped Release Tag Memory",
            "Không nhắc lại bản cập nhật bạn đã chọn Bỏ qua cho tới khi có bản mới hơn.",
            "Remembers skipped version tags until an even newer release is published.",
            ScenarioAction.NONE, null, null, 18, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_PHONE_AND_HEAD_UNIT),
        SmartScenario("S097", ScenarioCategory.APP_SYSTEM, "Giới hạn tối đa 5 ứng dụng trên thanh Shortcut", "Maximum 5 Driver Dock Shortcuts",
            "Tối đa ghim 5 ứng dụng để nút bấm trên màn hình xe luôn to, rõ và an toàn.",
            "Driver dock is capped at 5 apps so touch targets stay large and safe.",
            ScenarioAction.NONE, null, null, 62, 15_000L,
            ScenarioTriggerKind.DISCRETE_EVENT, SmartScenario.MODE_PHONE_AND_HEAD_UNIT, allowWhileMoving = false),
        SmartScenario("S098", ScenarioCategory.APP_SYSTEM, "Nhận diện câu lệnh thoại không dấu & tần số tắt", "Accent-Free Voice Station Matching",
            "Hiểu linh hoạt cả \"91\", \"giao thong\", \"bbc\", \"fip\" hay \"mo nhac\".",
            "Parses shorthand frequencies, unaccented Vietnamese, and English station names.",
            ScenarioAction.NONE, null, null, 18, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S099", ScenarioCategory.APP_SYSTEM, "Không quyền Micro, không theo dõi vị trí ngầm", "Strict Zero-Spyware Permission Policy",
            "Chỉ dùng quyền tối thiểu khi người dùng bật, mã nguồn minh bạch trên GitHub.",
            "Zero microphone, zero background location — open-source on GitHub.",
            ScenarioAction.NONE, null, null, 14, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL),
        SmartScenario("S100", ScenarioCategory.APP_SYSTEM, "Đồng bộ chống báo lặp khi xoay màn hình / đổi ngôn ngữ", "Persistent Anti-Spam Scenario Cooldowns",
            "Lưu mốc thời gian thông báo bền vững để xoay màn hình không bao giờ bị báo lặp.",
            "Persists scenario cooldowns across screen rotations and locale changes.",
            ScenarioAction.NONE, null, null, 12, 7 * DAY,
            ScenarioTriggerKind.SILENT_PROTECTION, SmartScenario.MODE_ALL)
    )

    /**
     * Evaluates verified live telemetry against the 3 operating modes:
     * - [DeviceRunMode.STANDALONE_PHONE]
     * - [DeviceRunMode.ANDROID_AUTO_PROJECTION] (Wireless Auto Wi-Fi / Wired USB)
     * - [DeviceRunMode.DIRECT_HEAD_UNIT] (Direct Android Car Head-Unit / AAOS)
     *
     * Strictly guarantees:
     * 1. Zero [ScenarioTriggerKind.SILENT_PROTECTION] or [ScenarioTriggerKind.DISCRETE_EVENT] leaks.
     * 2. Zero cross-mode mismatches (e.g. no Bluetooth car-pair prompt on head-units, no phone UI banners on Auto Wi-Fi,
     *    no head-unit dock tips on rotated phones/foldables/tablets, no Auto Wi-Fi mistaken for captive or home Wi-Fi).
     * 3. Dual-sensor physics verification for harsh braking (S017): sustained IMU deceleration with stable orientation
     *    PLUS real GPS speed drop (>= 15 km/h from >= 35 km/h).
     */
    fun evaluateLiveContext(
        ctx: LiveScenarioContext,
        isScenarioEligible: (SmartScenario) -> Boolean
    ): SmartScenario? {
        val triggeredIds = mutableListOf<String>()
        val anyAudioPlaying = ctx.isPlayingRadio || ctx.isPlayingLocalMusic || ctx.isPlayingPodcast
        val gpsRoadActive = ctx.hasLocationPermission && ctx.speedHudEnabled &&
            (ctx.speedKmh >= 10 || (ctx.slowTrafficSustained && ctx.speedKmh in 5..22))
        val gpsCruising = ctx.hasLocationPermission && ctx.speedHudEnabled && ctx.speedKmh >= 18
        // Only a true Direct Head-Unit may infer motion from chassis vibration when GPS is off;
        // rotated phones, foldables, and tablets (STANDALONE_PHONE) strictly require GPS confirmation!
        val inVehicleMoving = gpsRoadActive ||
            (ctx.deviceMode == DeviceRunMode.DIRECT_HEAD_UNIT && ctx.sensorVehicleMoving)

        // --- A. CRITICAL SAFETY & HARDWARE ALERTS ---
        // S011: Verified GPS speed over limit (suppressed on phone screen when projecting Android Auto)
        if (ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION &&
            ctx.speedHudEnabled &&
            ctx.hasLocationPermission &&
            ctx.isOverSpeedLimit &&
            ctx.speedLimitKmh > 0 &&
            ctx.speedKmh > ctx.speedLimitKmh
        ) {
            triggeredIds.add("S011")
        }

        // S083: Real phone battery thermal overheat >= 45°C (never on 12V battery-less car head-units!)
        if (ctx.deviceMode != DeviceRunMode.DIRECT_HEAD_UNIT &&
            ctx.hasRealBattery &&
            ctx.batteryTempC in 45.0f..75.0f
        ) {
            triggeredIds.add("S083")
        }

        // S017: Harsh braking — requires BOTH sustained IMU braking (orientation-locked) AND real GPS speed drop!
        val harshBrakePhysicsVerified = ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION &&
            ctx.harshBrakingRecent &&
            ctx.hasLocationPermission &&
            ctx.speedHudEnabled &&
            ctx.recentPeakSpeedKmh >= 35 &&
            ctx.recentSpeedDropKmh >= 15
        if (harshBrakePhysicsVerified) {
            triggeredIds.add("S017")
        }

        // S013: Continuous driving rest reminder (never fires when sitting at home on a phone at 0 km/h!)
        if (ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION &&
            ctx.restLimitMinutes > 0 &&
            ctx.continuousDriveMinutes >= ctx.restLimitMinutes &&
            (ctx.deviceMode == DeviceRunMode.DIRECT_HEAD_UNIT || gpsCruising)
        ) {
            triggeredIds.add("S013")
        }

        // S023: Late-night fatigue window (00:00–04:00) — requires real vehicle movement on phones!
        val lateNightDrivingValid = ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION &&
            ctx.hourOfDay in 0..4 &&
            anyAudioPlaying &&
            (
                (gpsCruising && ctx.speedKmh >= 20) ||
                    (ctx.deviceMode == DeviceRunMode.DIRECT_HEAD_UNIT && (!ctx.speedHudEnabled || !ctx.hasLocationPermission))
                )
        if (lateNightDrivingValid) {
            triggeredIds.add("S023")
        }

        // S002 vs S001 / S008 / S077: Network diagnostics (Auto Wi-Fi local link is NEVER treated as phantom Wi-Fi!)
        val activelyStreamingOnline = !ctx.isPlayingLocalMusic &&
            (ctx.isPlayingRadio || ctx.isPlayingPodcast || ctx.wantsOnlinePlayback || ctx.streamErrorCount > 0)

        if (!ctx.isOnline) {
            if (ctx.isPhantomNetwork &&
                !ctx.isAutoWifiLink &&
                ctx.phantomNetworkSeconds >= 8 &&
                activelyStreamingOnline &&
                ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION
            ) {
                triggeredIds.add("S002")
            } else if (ctx.offlineSeconds >= 6 && !ctx.isPhantomNetwork) {
                when {
                    ctx.switchedToOfflineByRescue && ctx.isPlayingLocalMusic -> {
                        if (ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION) {
                            triggeredIds.add("S077")
                        }
                    }
                    !inVehicleMoving &&
                        ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION &&
                        !ctx.isPlayingLocalMusic &&
                        (ctx.isPlayingPodcast || (ctx.wantsOnlinePlayback && ctx.activeMediaIsPodcast)) &&
                        !ctx.podcastWifiAutoCacheEnabled -> {
                        triggeredIds.add("S008")
                    }
                    activelyStreamingOnline -> {
                        // On Android Auto projection, only surface S001 on phone if offline rescue could not take over
                        val autoNeedsAttention = ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION ||
                            !ctx.offlineFallbackEnabled ||
                            !ctx.hasMusicPermission ||
                            ctx.localTracksCount == 0
                        if (autoNeedsAttention) {
                            triggeredIds.add("S001")
                        }
                    }
                }
            }
        } else {
            // Online: check stream server error (S006) or silent-mode signal recovery prompt (S004)
            if (ctx.streamErrorCount >= 2 &&
                activelyStreamingOnline &&
                ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION
            ) {
                triggeredIds.add("S006")
            }
            if (ctx.switchedToOfflineByRescue &&
                ctx.isPlayingLocalMusic &&
                ctx.radioBackMode == "off" &&
                ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION
            ) {
                triggeredIds.add("S004")
            }
        }

        // S082: Real battery low (< 15%) unplugged — active on Standalone Phone AND Wireless Auto Wi-Fi, NEVER on Head-Units
        if (ctx.deviceMode != DeviceRunMode.DIRECT_HEAD_UNIT &&
            ctx.hasRealBattery &&
            ctx.batteryPercent in 2..14 &&
            !ctx.isCharging &&
            (!inVehicleMoving || ctx.deviceMode == DeviceRunMode.ANDROID_AUTO_PROJECTION || ctx.batteryPercent <= 8)
        ) {
            triggeredIds.add("S082")
        }

        // --- B. VERIFIED IN-MOTION DRIVING ASSISTS ---
        if (gpsRoadActive && ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION) {
            if (gpsCruising && ctx.isHighway && ctx.speedKmh >= 75 && ctx.highwayBoostEnabled && ctx.isEqManualOff) {
                triggeredIds.add("S012")
            }
            if (gpsCruising && ctx.isDarkAmbient && !ctx.isNightDimEnabled) {
                triggeredIds.add("S021")
            }
            if (ctx.isRushHourNow &&
                ctx.slowTrafficSustained &&
                ctx.speedKmh in 5..22 &&
                ctx.isPlayingRadio &&
                ctx.currentStationId != "vovgthcm"
            ) {
                triggeredIds.add("S016")
            }
        }

        // --- C. STATIONARY / PARKED SETUP & CABIN CHECKS (suppressed in first 20s and while moving) ---
        if (!inVehicleMoving && ctx.appUptimeSeconds >= 20L) {
            if (ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION) {
                if (ctx.speedHudEnabled && !ctx.hasLocationPermission) {
                    triggeredIds.add("S014")
                }
                if (ctx.isOnMusicTab && ctx.hasMusicPermission && ctx.localTracksCount == 0) {
                    triggeredIds.add("S072")
                }
                if (ctx.sleepTimerRemainingMin in 1..2 && anyAudioPlaying) {
                    triggeredIds.add("S081")
                }
                if (ctx.isNewYearsEve) {
                    triggeredIds.add("S034")
                } else if (ctx.isTetFirst3Days) {
                    triggeredIds.add("S032")
                }
                if (ctx.podcastCacheBytes >= 250L * 1024L * 1024L) {
                    triggeredIds.add("S068")
                }
            }

            // S071: Only prompt for Audio permission when user visits Music tab OR actually hit a stream error with rescue enabled
            if (!ctx.hasMusicPermission &&
                (ctx.isOnMusicTab || (ctx.offlineFallbackEnabled && ctx.streamErrorCount > 0 && ctx.deviceMode != DeviceRunMode.ANDROID_AUTO_PROJECTION))
            ) {
                triggeredIds.add("S071")
            }

            // Phone-only setup checks (never on Direct Head-Units or Android Auto projection)
            if (ctx.deviceMode == DeviceRunMode.STANDALONE_PHONE) {
                if (ctx.bluetoothEnabled) {
                    if (ctx.missingBluetoothConnectPermission) {
                        triggeredIds.add("S052")
                    } else if (!ctx.hasBluetoothDevice) {
                        triggeredIds.add("S051")
                    }
                }
                if (ctx.isOnline &&
                    ctx.isUnmeteredWifi &&
                    !ctx.isAutoWifiLink &&
                    ctx.speedKmh == 0 &&
                    ctx.isPlayingPodcast &&
                    ctx.podcastCachedCount == 0 &&
                    !ctx.podcastWifiAutoCacheEnabled &&
                    ctx.appUptimeSeconds >= 35L
                ) {
                    triggeredIds.add("S005")
                }
            }

            // Direct Head-Unit-only checks (never on rotated phones, foldables, tablets, or Auto Wi-Fi!)
            if (ctx.deviceMode == DeviceRunMode.DIRECT_HEAD_UNIT) {
                if (ctx.isDarkAmbient && !ctx.isNightDimEnabled) {
                    triggeredIds.add("S021")
                }
                if (ctx.isRushHourNow &&
                    !ctx.rushHour910AutoEnabled &&
                    ctx.isPlayingRadio &&
                    ctx.currentStationId != "vovgthcm"
                ) {
                    triggeredIds.add("S031")
                }
                if (ctx.voicePromptsEnabled && ctx.voiceVolumePercent in 1..15) {
                    triggeredIds.add("S059")
                }
                if (ctx.isNativeCarUiMode && ctx.carDockMode == "off") {
                    triggeredIds.add("S043")
                }
            }
        }

        return triggeredIds
            .asSequence()
            .distinct()
            .mapNotNull { id -> allScenarios.firstOrNull { it.id == id } }
            .filter { sc ->
                sc.triggerKind == ScenarioTriggerKind.LIVE_CONTEXT &&
                    ctx.deviceMode in sc.allowedModes &&
                    (!inVehicleMoving || sc.allowWhileMoving) &&
                    isScenarioEligible(sc)
            }
            .maxByOrNull { it.priority }
    }

    /**
     * Evaluates an explicit discrete event scenario (e.g. S044, S061, S065, S067, S086, S088, S095, S097),
     * enforcing mode compatibility, distraction safety while driving, and cooldowns.
     */
    fun evaluateDiscreteEvent(
        scenarioId: String,
        deviceMode: DeviceRunMode,
        inVehicleMoving: Boolean,
        isScenarioEligible: (SmartScenario) -> Boolean
    ): SmartScenario? {
        val sc = allScenarios.firstOrNull { it.id == scenarioId } ?: return null
        if (sc.triggerKind != ScenarioTriggerKind.DISCRETE_EVENT) return null
        if (deviceMode !in sc.allowedModes) return null
        if (inVehicleMoving && !sc.allowWhileMoving) return null
        if (!isScenarioEligible(sc)) return null
        return sc
    }

    fun filterByQuery(query: String, category: ScenarioCategory? = null): List<SmartScenario> {
        val q = SettingsSearchEngine.normalize(query)
        return allScenarios.filter { sc ->
            val catMatch = category == null || sc.category == category
            if (!catMatch) return@filter false
            if (q.isEmpty()) return@filter true
            val hay = SettingsSearchEngine.normalize(
                "${sc.id} ${sc.category.labelVi} ${sc.category.labelEn} ${sc.titleVi} ${sc.titleEn} ${sc.messageVi} ${sc.messageEn}"
            )
            hay.contains(q)
        }
    }
}
