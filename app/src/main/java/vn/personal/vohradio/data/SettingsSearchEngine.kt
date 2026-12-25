package vn.personal.vohradio.data

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

data class SettingsSearchItem(
    val id: String,
    val subPage: String,
    val targetViewKey: String,
    val titleVi: String,
    val titleEn: String,
    val descVi: String,
    val descEn: String,
    val keywords: String
)

data class SettingsSearchResult(
    val item: SettingsSearchItem,
    val score: Int
)

/**
 * Bilingual (Vietnamese with/without diacritics + English) fuzzy search dictionary
 * for FM Connect settings. Pure Kotlin for fast unit testing & instant UI filtering.
 */
object SettingsSearchEngine {

    const val SUB_HUB = "hub"
    const val SUB_VOICE = "voice"
    const val SUB_THEME = "theme"
    const val SUB_ORDER = "order"
    const val SUB_PODCAST = "podcast"
    const val SUB_PLAYBACK = "playback"
    const val SUB_GUIDE = "guide"

    val dictionary: List<SettingsSearchItem> = listOf(
        // Voice & Greeting
        SettingsSearchItem(
            "user_name", SUB_VOICE, "etUserName",
            "Tên người dùng & Lời chào", "User Name & Greeting",
            "Đặt tên gọi để giọng AI chào khi mở app", "Set your name for AI startup greeting",
            "ten nguoi dung ho ten chao buoi sang user name profile avatar greeting"
        ),
        SettingsSearchItem(
            "greet_open", SUB_VOICE, "switchGreetOnOpen",
            "Chào ngày tháng & Lễ Tết khi mở", "Startup Date & Holiday Greeting",
            "Đọc thứ ngày âm dương và chúc Tết tài xế", "Speak date, holidays and Tet wishes on launch",
            "chao khi mo ung dung ngay thang am lich le tet greeting launch open date holiday"
        ),
        SettingsSearchItem(
            "greet_once", SUB_VOICE, "switchGreetOncePerDay",
            "Chỉ chào 1 lần mỗi ngày", "Greet Once Per Day",
            "Tránh đọc lại lời chào nếu mở lại trong ngày", "Skip repeating greeting within the same day",
            "chao 1 lan mot ngay once per day repeat chao lai"
        ),
        SettingsSearchItem(
            "voice_gender", SUB_VOICE, "btnVoiceFemale",
            "Chọn giọng đọc (Hoài My / Nam Minh)", "Announcer Voice (Hoai My / Nam Minh)",
            "Đổi giọng nữ miền Nam hoặc nam phát thanh viên", "Choose female or male Vietnamese studio voice",
            "giong doc hoai my nam minh giong nu giong nam voice announcer tts mp3"
        ),
        SettingsSearchItem(
            "voice_announce", SUB_VOICE, "switchVoiceAnnounce",
            "Đọc tần số khi chuyển kênh", "Announce Frequency on Switch",
            "Tự động đọc tên/số kênh khi next đài", "Speak frequency number when switching channels",
            "doc tan so chuyen dai next kenh announce frequency station speech"
        ),
        SettingsSearchItem(
            "voice_vol", SUB_VOICE, "sliderVoiceVolume",
            "Âm lượng giọng đọc AI", "Voice Prompt Volume",
            "Chỉnh độ to nhỏ khi giọng AI thông báo", "Adjust loudness of voice prompts",
            "am luong giong doc to nho loa volume voice loudness"
        ),
        SettingsSearchItem(
            "duck_vol", SUB_VOICE, "btnDuckMid",
            "Mức hạ tiếng Radio khi đọc", "Radio Ducking Level",
            "Giảm nhẹ, vừa hay sâu tiếng nhạc/đài lúc AI nói", "Lower background audio while speaking",
            "ha tieng giam am luong radio ducking background audio"
        ),
        SettingsSearchItem(
            "eq_preset", SUB_VOICE, "btnEqVoice",
            "Bộ chỉnh âm EQ (Giọng nói / Bass / Đêm)", "Audio Equalizer (Voice / Bass / Night)",
            "Tối ưu giọng MC, tăng trầm hoặc nghe đêm êm ái", "Voice clarity, bass boost or night mode EQ",
            "equalizer eq am thanh bass giong noi ban dem audio preset dsp"
        ),

        // Theme, Language & Auto Display
        SettingsSearchItem(
            "language", SUB_THEME, "languageSettingsCard",
            "Ngôn ngữ (Tiếng Việt / English)", "App Language (Vietnamese / English)",
            "Chuyển đổi giao diện song ngữ Việt - Anh tức thì", "Switch app UI between Vietnamese and English",
            "ngon ngu tieng viet tieng anh english vietnamese language locale translation dich"
        ),
        SettingsSearchItem(
            "ui_theme", SUB_THEME, "btnThemeDark",
            "Chế độ Sáng / Tối / Tự động", "Appearance (Dark / Light / System)",
            "Chọn nền tối bảo vệ mắt hoặc sáng ban ngày", "Choose dark mode, light mode or follow system",
            "giao dien sang toi dark light system mode theme nen"
        ),
        SettingsSearchItem(
            "wallpaper", SUB_THEME, "btnWpCrimson",
            "Hình nền & Màu sắc chủ đề", "Wallpaper & Color Theme",
            "Xanh đêm, Đen OLED, Xám, Ruby hoặc ảnh riêng", "Midnight, OLED black, Titanium, Crimson or custom photo",
            "hinh nen background wallpaper anh rieng mau sac oled crimson ruby titanium"
        ),
        SettingsSearchItem(
            "night_dim", SUB_THEME, "btnDimAuto",
            "Chống chói kính lái ban đêm", "Night Anti-Glare Dimmer",
            "Lọc ánh sáng hổ phách dịu mắt theo cảm biến", "Warm amber overlay at night using light sensor",
            "chong choi ban dem anh sang vang dimmer night amber light sensor lux"
        ),
        SettingsSearchItem(
            "visualizer", SUB_THEME, "btnVisWave",
            "Hiệu ứng sóng âm Player", "Audio Visualizer Effect",
            "Chọn Cực quang AI, Cột phổ hoặc Vòng hạt", "Aurora wave, spectrum bars or harmonic pulse",
            "song am hieu ung cuc quang cot pho vong hat visualizer spectrum aurora"
        ),
        SettingsSearchItem(
            "widgets", SUB_THEME, "btnPinWidgetFull",
            "Đưa Widget ra màn hình chính", "Pin Home Screen Widgets",
            "Ghim thanh 4x1 hoặc ô nhỏ 2x1 ngoài màn hình", "Add 4x1 bar or 2x1 compact launcher widget",
            "widget man hinh chinh ghim pin 4x1 2x1 desktop home screen"
        ),
        SettingsSearchItem(
            "car_dock", SUB_THEME, "btnDockAuto",
            "Mép thanh ứng dụng đầu xe Auto", "Car Head-Unit Dock Margin",
            "Tự động chừa lề cho thanh điều hướng trái/phải xe", "Safe padding for car launcher left or right dock",
            "dau xe auto dock le mep trai phai che giao dien head unit margin"
        ),
        SettingsSearchItem(
            "foldable_dual_pane", SUB_THEME, "switchFoldableDualPane",
            "Màn hình Gập 2 khung (Dual-Pane)", "Foldable & Tablet Dual-Pane Layout",
            "Tránh nếp gập giữa, chọn kênh trái & phát nhạc phải tức thì", "Hinge-aware split screen with channel list left & live studio player right",
            "man hinh gap z fold pixel fold dual pane 2 khung nep gap tablet"
        ),
        SettingsSearchItem(
            "foldable_flex_mode", SUB_THEME, "switchFoldableFlexMode",
            "Chế độ Gập chữ L đặt bàn (Flex Mode)", "Foldable L-Shape Flex Tabletop Mode",
            "Nửa trên hiện bìa lớn + GPS, nửa dưới bàn bấm 6 đài nhanh", "Top half display stage with bottom flat tactile preset console",
            "gap chu l flex tabletop dat ban tap lo half opened ban le ngang"
        ),
        SettingsSearchItem(
            "phone_landscape", SUB_THEME, "switchPhoneLandscape",
            "Cho phép xoay ngang điện thoại", "Allow Phone Landscape Rotation",
            "Tự chuyển Navigation Rail & bố cục CarPlay mini khi xoay ngang", "Use side Navigation Rail & compact cockpit when phone is mounted horizontally",
            "xoay ngang dien thoai landscape kep cua gio car mount rotate"
        ),

        // Channels & Smart Routines
        SettingsSearchItem(
            "startup_station", SUB_ORDER, "chipGroupStartup",
            "Kênh phát mặc định khi mở app", "Default Startup Station",
            "Phát lại kênh gần nhất hoặc chọn 1 đài cố định", "Resume last station or pin a startup channel",
            "kenh mac dinh khoi dong mo app startup station default channel"
        ),
        SettingsSearchItem(
            "rush_910", SUB_ORDER, "switchRushHour910",
            "Giờ cao điểm tự bật 91.0 HCM", "Rush Hour Auto VOV Traffic 91.0",
            "T2-T6 khung 6h30-9h và 16h30-19h ưu tiên 91.0", "Auto prioritize 91.0 traffic during weekday rush hours",
            "gio cao diem ket xe 91.0 vov giao thong rush hour traffic auto"
        ),
        SettingsSearchItem(
            "evening_relax", SUB_ORDER, "switchEveningRelax",
            "Lịch thư giãn lái đêm sau 21h", "Evening Relax Routine (After 9 PM)",
            "Tự chuyển Jazz / Acoustic êm dịu khi mở muộn", "Auto switch to Jazz or Acoustic late at night",
            "thu gian lai dem 21h jazz groove mellow evening relax night routine"
        ),
        SettingsSearchItem(
            "sort_az", SUB_ORDER, "switchSortAZ",
            "Sắp xếp & Thứ tự kênh Radio", "Station Sorting & Custom Order",
            "Xếp theo A-Z hoặc kéo thả thứ tự yêu thích", "Sort A-Z or drag custom channel order",
            "sap xep thu tu kenh a-z keo tha order sort stations"
        ),
        SettingsSearchItem(
            "double_tap", SUB_ORDER, "switchDoubleTapPlayer",
            "Bấm 2 lần mở Player lớn", "Double Tap to Open Full Player",
            "Chạm kênh đang phát để phóng to màn hình nghe", "Tap active station again to expand full player",
            "bam 2 lan phong to player lon double tap expand"
        ),

        // Podcasts & Offline Music
        SettingsSearchItem(
            "pod_speed", SUB_PODCAST, "btnPodSpeed125",
            "Tốc độ phát Podcast (1.0× / 1.25× / 1.5×)", "Podcast Playback Speed",
            "Chỉnh tốc độ nghe nhanh tiết kiệm thời gian", "Adjust playback speed 1.0x, 1.25x or 1.5x",
            "toc do podcast nhanh cham speed 1.25 1.5 1.0"
        ),
        SettingsSearchItem(
            "pod_silence", SUB_PODCAST, "switchPodcastSkipSilence",
            "Cắt khoảng lặng Podcast", "Skip Silence in Podcasts",
            "Tự động bỏ qua đoạn im lặng khi nói", "Automatically skip silent pauses while talking",
            "cat khoang lang im lang skip silence podcast"
        ),
        SettingsSearchItem(
            "pod_cache", SUB_PODCAST, "switchPodcastWifiCache",
            "Tự tải Podcast mới khi có Wi-Fi", "Auto-Cache Podcasts on Wi-Fi",
            "Lưu sẵn tập mới để nghe mượt qua vùng mất sóng", "Pre-download latest episodes on unmetered Wi-Fi",
            "tai podcast wifi offline cache luu tap moi"
        ),
        SettingsSearchItem(
            "pod_limit", SUB_PODCAST, "podcastSourceSection",
            "Số lượng Podcast hiện ngoài trang chủ", "Home Podcast Channel Display Count",
            "Chọn Ẩn, 2, 4, 6 hoặc Tất cả để khỏi rối mắt", "Show Hidden, 2, 4, 6 or All podcasts on home screen",
            "so luong podcast hien thi trang chu an bot roi mat limit count"
        ),
        SettingsSearchItem(
            "pod_add", SUB_PODCAST, "etPodcastSourceInput",
            "Thêm & Phân tích nguồn Podcast (RSS / Apple / Tên)", "Add & Analyze Podcast Source (RSS / Search)",
            "Dán link RSS, Apple Podcasts hoặc gõ tên tìm kênh", "Paste RSS/Apple URL or search show name",
            "them nguon podcast rss apple link tim kenh source add url spotify youtube poscat podcat"
        ),

        // Driving, Auto, Timers & Hardware
        SettingsSearchItem(
            "sleep_timer", SUB_PLAYBACK, "btnTimer30",
            "Hẹn giờ tắt tự động (15–90 phút)", "Sleep Timer (15–90 min)",
            "Tự động đếm ngược và tắt phát khi ngủ quên", "Countdown auto-stop playback timer",
            "hen gio tat ngu dong ho sleep timer countdown 15 30 45 60 90 fade out"
        ),
        SettingsSearchItem(
            "rest_reminder", SUB_PLAYBACK, "btnRest120",
            "Nhắc nghỉ lái đường dài (1h–3h)", "Long-Drive Rest Reminder",
            "Giọng AI nhắc nghỉ ngơi khi chạy xe liên tục", "AI voice reminder to rest on long trips",
            "nhac nghi lai duong dai met moi rest reminder break fatigue"
        ),
        SettingsSearchItem(
            "gps_speed", SUB_PLAYBACK, "switchSpeedHud",
            "GPS Tốc độ & Cảnh báo vượt tốc độ", "GPS Speed HUD & Speed Limit Alert",
            "Hiện km/h, quãng đường và cảnh báo quá 60–120 km/h", "Show km/h HUD, trip distance & speeding alerts",
            "gps toc do van toc vuot toc do km/h cao toc speed hud alert limit"
        ),
        SettingsSearchItem(
            "highway_boost", SUB_PLAYBACK, "switchHighwayAutoVoiceBoost",
            "Cao tốc tự tăng độ rõ giọng nói", "Highway Auto Voice Clarity Boost",
            "Khi chạy > 75 km/h tự khử ù gió tăng dải giọng", "Boost voice clarity automatically above 75 km/h",
            "cao toc tang giong on gio highway voice boost"
        ),
        SettingsSearchItem(
            "bt_car", SUB_PLAYBACK, "switchBtAutoTrigger",
            "Bluetooth xe tự phát / tự dừng", "Car Bluetooth Auto-Play / Auto-Pause",
            "Nổ máy kết nối xe tự phát, tắt máy tự tạm dừng", "Auto resume on car Bluetooth connect & pause on disconnect",
            "bluetooth bt xe hoi tu phat tu dung blutooth ket noi car stereo"
        ),
        SettingsSearchItem(
            "offline_fallback", SUB_PLAYBACK, "switchOfflineMusicFallback",
            "Cứu sóng mất mạng & Chuyển Nhạc máy", "Offline Rescue & Auto Music Fallback",
            "Qua hầm / mất 4G tự chuyển sang nhạc offline", "Auto switch to local music when signal drops in tunnels",
            "cuu song mat mang ham tunnel offline fallback tu phat nhac"
        ),
        SettingsSearchItem(
            "smart_resume", SUB_PLAYBACK, "switchSmartResume",
            "Nhớ giây đang nghe dở (Smart Resume)", "Smart Resume Playback Position",
            "Mở lại đúng đoạn nhạc hoặc Podcast đang nghe", "Resume tracks and podcasts from exact second left off",
            "nho giay nghe do smart resume tiep tuc vi tri"
        ),
        SettingsSearchItem(
            "radio_back", SUB_PLAYBACK, "btnRadioBackVoice",
            "Báo & Quay lại khi có sóng Radio", "Radio Signal Return Mode",
            "Tự báo bằng giọng hoặc quay lại đài khi có 4G", "Voice notice or auto switch back when internet returns",
            "co song tro lai radio back mode 4g mang"
        ),
        SettingsSearchItem(
            "aa_layout", SUB_PLAYBACK, "btnAaGrid",
            "Bố cục Android Auto (Lưới / Danh sách)", "Android Auto Layout (Grid / List)",
            "Chỉnh kiểu hiển thị trên màn hình Android Auto", "Choose Grid or List browse view on Android Auto",
            "android auto luoi danh sach grid list aa"
        ),
        SettingsSearchItem(
            "buffer", SUB_PLAYBACK, "btnBuf60",
            "Chống giật & Bộ đệm (60s / 15s)", "Anti-Stutter Buffer (60s / 15s)",
            "Tăng bộ đệm 60s cho đường đèo núi sóng yếu", "60s buffer for weak cellular zones vs 15s low latency",
            "chong giat lag bo dem buffer 60s 15s song yeu"
        ),
        SettingsSearchItem(
            "keep_screen", SUB_PLAYBACK, "switchKeepScreenOn",
            "Giữ sáng màn hình (chỉ khi cắm sạc)", "Keep Screen On (While Charging)",
            "Tránh tắt màn hình khi đang phát nhạc trên xe", "Prevent screen timeout while playing in the car",
            "giu sang man hinh cam sac pin keep screen on charging"
        ),
        SettingsSearchItem(
            "driver_dock", SUB_PLAYBACK, "switchShowDriverDock",
            "Thanh ứng dụng nhanh cho tài xế", "Driver Quick App Shortcuts Dock",
            "Ghim tối đa 5 app (Google Maps, Zalo, Spotify...)", "Pin up to 5 driving apps like Maps or Spotify",
            "shortcut ung dung lai xe google maps spotify dock app nhanh"
        ),
        SettingsSearchItem(
            "steering", SUB_PLAYBACK, "switchSteeringTripleToggle",
            "Bấm vô lăng 3 lần chuyển Radio ↔ Music", "Triple-Tap Steering Next: Radio ↔ Music",
            "Thao tác nhanh trên phím vô lăng không cần nhìn", "Triple press Next button on steering wheel to toggle mode",
            "vo lang phim bam 3 lan chuyen che do steering wheel toggle"
        ),
        SettingsSearchItem(
            "scenarios", SUB_PLAYBACK, "scenarioSettingsCard",
            "Thông báo tình huống thông minh", "Smart Situational Notifications",
            "Cảm biến gia tốc, ánh sáng, nhiệt pin & cảnh báo khi cần", "Sensor-fused alerts for speed, thermal, signal & battery",
            "kich ban thong bao tinh huong cam bien gia toc nhiet pin thong minh scenario alert notification"
        ),
        SettingsSearchItem(
            "backup", SUB_PLAYBACK, "btnExportBackup",
            "Sao lưu & Khôi phục cấu hình (.json)", "Backup & Restore Settings (.json)",
            "Xuất toàn bộ cài đặt & kênh Podcast sang máy mới", "Export and import settings and custom podcasts",
            "sao luu khoi phuc backup restore json export import"
        ),
        SettingsSearchItem(
            "sync_voh", SUB_PLAYBACK, "btnSyncVoh",
            "Đồng bộ link đài VOH / VOV mới", "Sync Live Station URLs",
            "Cập nhật link luồng phát và tên chương trình mới", "Refresh station stream URLs and live program metadata",
            "dong bo cap nhat dai voh vov sync stream url"
        ),
        SettingsSearchItem(
            "guide_updates", SUB_GUIDE, "btnBackFromGuide",
            "Hướng dẫn sử dụng nhanh & Điều khiển giọng nói", "Quick Guide & Voice Commands",
            "Cách ra lệnh Google Assistant, cài Auto, phím tắt", "Assistant voice commands, Android Auto & tips guide",
            "huong dan su dung google assistant gemini giong noi guide help"
        ),
        SettingsSearchItem(
            "check_update", SUB_HUB, "btnCallAuthor",
            "Kiểm tra cập nhật & Tác giả GitHub", "Check Updates & GitHub Author",
            "Kiểm tra phiên bản APK mới trên GitHub yeusaigon", "Check GitHub Releases for latest version & feedback",
            "cap nhat phien ban moi update github tac gia author version"
        ),
        SettingsSearchItem(
            "quiet_sleep", SUB_HUB, "btnResetDefaults",
            "Im lặng để ngủ (Quiet Sleep)", "Quiet Sleep Mode",
            "Giảm 50% âm lượng, EQ đêm, tắt giọng đọc & dịu mắt", "50% volume, EQ Night, mute voice prompts & warm dim",
            "im lang de ngu ngu yen tren xe quiet cabin sleep mode yen lang giam am luong"
        ),
        SettingsSearchItem(
            "vehicle_care", SUB_HUB, "btnResetDefaults",
            "Sổ Nhắc Hạn Xe & Test thông báo", "Vehicle Expiry Book & Test Alert",
            "Nhắc Đăng kiểm, Bảo hiểm TNDS, thay nhớt 100% offline", "Track inspection, insurance, oil change & test notification",
            "dang kiem bao hiem tnds thay nhot bao duong nhac han xe test thong bao vehicle reminder"
        ),
        SettingsSearchItem(
            "emergency_rescue", SUB_HUB, "btnResetDefaults",
            "Cứu hộ & Tọa độ GPS (100% Offline)", "Rescue & GPS Coordinates (Offline)",
            "113/114/115, Cục CSGT, VETC/ePass & gửi SMS tọa độ", "113/114/115, Traffic Police, VETC/ePass & GPS copy/SMS",
            "cuu ho khan cap 113 114 115 csgt vetc epass toa do gps bao hiem garage emergency"
        ),
        SettingsSearchItem(
            "maps_home_work", SUB_HUB, "btnResetDefaults",
            "Mở nhanh Maps Về Nhà / Đi Làm", "Google Maps Home / Work",
            "Gắn nút dẫn đường 1 chạm trên thanh lái xe", "Pin 1-tap Home and Work Google Maps navigation pills",
            "ve nha di lam cong ty google maps dan duong nhanh home work navigation"
        ),
        SettingsSearchItem(
            "weather_greeting", SUB_HUB, "btnResetDefaults",
            "Thời tiết buổi sáng & Tốc độ OSM", "Morning Weather & Auto OSM Speed",
            "Đọc thời tiết Open-Meteo & dò tốc độ đường OSM", "Append Open-Meteo weather & opt-in OSM road speed limit",
            "thoi tiet buoi sang mua nang open meteo toc do doan duong tu dong osm weather speed"
        ),
        SettingsSearchItem(
            "display_profile", SUB_THEME, "btnProfileCar",
            "Phân biệt Đầu Android ô tô / Tablet", "Device Display Profile (Head-Unit / Tablet)",
            "Chọn Tự động, Đầu Android xe hoặc Tablet / Màn hình gập nếu đầu xe bị hẹp", "Switch Auto, Android Car Head-Unit, or Tablet / Foldable mode manually",
            "dau android o to xe hoi tablet man hinh hep ti le chia doi split screen profile car unit"
        )
    )

    fun normalize(raw: String): String {
        val replaced = raw.replace('đ', 'd').replace('Đ', 'D')
        val nfd = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9.\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun search(query: String, limit: Int = 10): List<SettingsSearchResult> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        val qTokens = q.split(" ").filter { it.isNotEmpty() }

        val scored = mutableListOf<SettingsSearchResult>()
        for (item in dictionary) {
            val haystack = normalize("${item.titleVi} ${item.titleEn} ${item.descVi} ${item.descEn} ${item.keywords}")
            val titleNorm = normalize("${item.titleVi} ${item.titleEn}")
            val hayTokens = haystack.split(" ").filter { it.isNotEmpty() }

            var score = 0
            if (titleNorm.contains(q)) {
                score += 120
            } else if (haystack.contains(q)) {
                score += 85
            }

            var matchedTokens = 0
            for (qt in qTokens) {
                var bestTokenScore = 0
                for (ht in hayTokens) {
                    when {
                        ht == qt -> bestTokenScore = maxOf(bestTokenScore, 45)
                        ht.startsWith(qt) -> bestTokenScore = maxOf(bestTokenScore, 34)
                        qt.length >= 3 && ht.contains(qt) -> bestTokenScore = maxOf(bestTokenScore, 24)
                        qt.length >= 3 && abs(ht.length - qt.length) <= 2 -> {
                            val maxDist = if (qt.length >= 5) 2 else 1
                            val d = levenshtein(qt, ht)
                            if (d <= maxDist) {
                                bestTokenScore = maxOf(bestTokenScore, if (d == 1) 22 else 14)
                            }
                        }
                    }
                }
                if (bestTokenScore > 0) {
                    matchedTokens++
                    score += bestTokenScore
                }
            }

            // Require every query token to match (directly or fuzzy) when multi-word, or at least solid score
            if (matchedTokens == qTokens.size || score >= 85) {
                scored.add(SettingsSearchResult(item, score))
            }
        }

        return scored.sortedWith(
            compareByDescending<SettingsSearchResult> { it.score }
                .thenBy { it.item.titleVi }
        ).take(limit)
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            for (j in 0..b.length) prev[j] = curr[j]
        }
        return prev[b.length]
    }
}
