package vn.personal.vohradio.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Locale

data class PodcastChannel(
    val id: String,
    val badge: String,
    val subTag: String,
    val title: String,
    val description: String,
    val color: String,
    val rssUrl: String,
    val isCustom: Boolean = false
)

data class PodcastEpisode(
    val id: String,
    val channelId: String,
    val channelTitle: String,
    val title: String,
    val audioUrl: String,
    val dateLabel: String,
    val durationLabel: String,
    val color: String
)

data class PodcastSearchHit(
    val title: String,
    val author: String,
    val feedUrl: String
)

sealed class PodcastResolveResult {
    data class Ready(
        val channel: PodcastChannel,
        val previewEpisodesCount: Int,
        val latestEpisodeTitle: String
    ) : PodcastResolveResult()

    data class SearchResults(
        val query: String,
        val hits: List<PodcastSearchHit>
    ) : PodcastResolveResult()

    data class Guidance(
        val title: String,
        val message: String,
        val suggestedSearchTerm: String? = null
    ) : PodcastResolveResult()
}

/**
 * Dynamic RSS Podcast repository:
 * - Ships with 6 verified Vietnamese RSS channels.
 * - Supports user-added RSS / Apple Podcasts / HTML-autodiscovery / keyword search via iTunes API.
 * - Supports enable/disable per channel and home-screen display count cap (0, 2, 4, 6, or all)
 *   so the main car/mobile UI stays uncluttered.
 */
class PodcastRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheDir: File = File(appContext.filesDir, "podcast_cache").apply { mkdirs() }

    val defaultChannels: List<PodcastChannel> = listOf(
        PodcastChannel(
            id = "vnexpress",
            badge = "VNE",
            subTag = "HÔM NAY",
            title = "VnExpress Hôm nay",
            description = "Thời sự, công nghệ & góc nhìn mỗi sáng",
            color = "#BE123C",
            rssUrl = "https://vnexpress.net/rss/podcast/vnexpress-hom-nay.rss"
        ),
        PodcastChannel(
            id = "tuoitre",
            badge = "TT",
            subTag = "TIN TỨC",
            title = "Tuổi Trẻ Tin tức",
            description = "Bản tin nhanh sáng & tối cập nhật hằng ngày",
            color = "#0284C7",
            rssUrl = "https://podcast.tuoitre.vn/rss/chu-de/tin-tuc-7.rss"
        ),
        PodcastChannel(
            id = "triky",
            badge = "TK",
            subTag = "CẢM XÚC",
            title = "Tri Kỷ Cảm Xúc",
            description = "Tâm sự, chiêm nghiệm nhẹ nhàng lái xe đêm",
            color = "#7C3AED",
            rssUrl = "https://feeds.soundcloud.com/users/soundcloud:users:174938737/sounds.rss"
        ),
        PodcastChannel(
            id = "diemtin",
            badge = "ĐIỂM TIN",
            subTag = "24H",
            title = "VnExpress Điểm tin",
            description = "Tóm tắt nhanh tin nóng mỗi sáng",
            color = "#E11D48",
            rssUrl = "https://vnexpress.net/rss/podcast/diem-tin.rss"
        ),
        PodcastChannel(
            id = "hopden",
            badge = "HỘP ĐEN",
            subTag = "PHÓNG SỰ",
            title = "VnExpress Hộp đen",
            description = "Chuyện xã hội & góc nhìn sâu sắc",
            color = "#334155",
            rssUrl = "https://vnexpress.net/rss/podcast/hop-den.rss"
        ),
        PodcastChannel(
            id = "ntc",
            badge = "NTC",
            subTag = "TƯ DUY",
            title = "Người Thành Công",
            description = "Kinh doanh, bài học & phát triển bản thân",
            color = "#B45309",
            rssUrl = "https://anchor.fm/s/da72a47c/podcast/rss"
        )
    )

    /** All active (enabled) channels: defaults (not disabled) + user custom channels (not disabled). */
    val channels: List<PodcastChannel>
        get() {
            val disabled = getDisabledChannelIds()
            return getAllCatalogChannels().filter { it.id !in disabled }
        }

    fun getAllCatalogChannels(): List<PodcastChannel> {
        return getCustomChannels() + defaultChannels
    }

    fun getDisabledChannelIds(): Set<String> =
        prefs.getStringSet(KEY_DISABLED_IDS, emptySet())?.toSet() ?: emptySet()

    fun setChannelEnabled(channelId: String, enabled: Boolean) {
        val next = getDisabledChannelIds().toMutableSet()
        if (enabled) next.remove(channelId) else next.add(channelId)
        prefs.edit().putStringSet(KEY_DISABLED_IDS, next).apply()
    }

    fun isChannelEnabled(channelId: String): Boolean = channelId !in getDisabledChannelIds()

    /** Home screen display limit: 0 = hidden, 2, 4, 6 (default), -1 = all active */
    fun getHomeDisplayLimit(): Int = prefs.getInt(KEY_HOME_DISPLAY_LIMIT, 6)

    fun setHomeDisplayLimit(limit: Int) {
        prefs.edit().putInt(KEY_HOME_DISPLAY_LIMIT, limit).apply()
    }

    /** Channels shown on the Home screen after applying user's visual clutter cap. */
    fun getVisibleHomeChannels(): List<PodcastChannel> {
        val active = channels
        val limit = getHomeDisplayLimit()
        return when {
            limit == 0 -> emptyList()
            limit > 0 -> active.take(limit)
            else -> active
        }
    }

    fun getCustomChannels(): List<PodcastChannel> {
        val raw = prefs.getString(KEY_CUSTOM_CHANNELS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim()
                    val title = o.optString("title").trim()
                    val rss = o.optString("rssUrl").trim()
                    if (id.isEmpty() || title.isEmpty() || rss.isEmpty()) continue
                    add(
                        PodcastChannel(
                            id = id,
                            badge = o.optString("badge").ifBlank { buildMonogram(title) },
                            subTag = o.optString("subTag").ifBlank { "RSS" },
                            title = title,
                            description = o.optString("description").ifBlank { "Nguồn Podcast tùy chỉnh" },
                            color = o.optString("color").ifBlank { pickPaletteColor(title) },
                            rssUrl = rss,
                            isCustom = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addOrUpdateCustomChannel(channel: PodcastChannel) {
        val existing = getCustomChannels().toMutableList()
        val normUrl = channel.rssUrl.trim()
        val idx = existing.indexOfFirst { it.rssUrl.equals(normUrl, ignoreCase = true) || it.id == channel.id }
        val clean = channel.copy(isCustom = true)
        if (idx >= 0) existing[idx] = clean else existing.add(0, clean)
        saveCustomChannels(existing)
        setChannelEnabled(clean.id, true)
    }

    fun removeCustomChannel(channelId: String) {
        val remaining = getCustomChannels().filterNot { it.id == channelId }
        saveCustomChannels(remaining)
        val disabled = getDisabledChannelIds().toMutableSet().apply { remove(channelId) }
        prefs.edit()
            .remove("$KEY_CACHE_PREFIX$channelId")
            .putStringSet(KEY_DISABLED_IDS, disabled)
            .apply()
    }

    fun restoreDefaultChannels() {
        prefs.edit()
            .remove(KEY_DISABLED_IDS)
            .putInt(KEY_HOME_DISPLAY_LIMIT, 6)
            .apply()
    }

    private fun saveCustomChannels(list: List<PodcastChannel>) {
        val arr = JSONArray()
        for (ch in list) {
            arr.put(
                JSONObject()
                    .put("id", ch.id)
                    .put("badge", ch.badge)
                    .put("subTag", ch.subTag)
                    .put("title", ch.title)
                    .put("description", ch.description)
                    .put("color", ch.color)
                    .put("rssUrl", ch.rssUrl)
            )
        }
        prefs.edit().putString(KEY_CUSTOM_CHANNELS, arr.toString()).apply()
    }

    /**
     * Smart resolver for any user input (RSS URL, Apple Podcasts URL, Spotify URL, YouTube URL, website URL, or keyword):
     * Automatically extracts or searches public RSS feeds and provides clear Vietnamese guidance on unsupported links.
     */
    fun analyzeAndResolveInput(rawInput: String): PodcastResolveResult {
        val input = rawInput.trim()
        if (input.isEmpty()) {
            return PodcastResolveResult.Guidance(
                title = "Chưa nhập tên hoặc link",
                message = "Hãy dán link RSS / Apple Podcasts hoặc gõ tên kênh (ví dụ: Vietcetera, Hieu.TV, Đắp Chăn Nằm Nghe)."
            )
        }

        return when (classifyInputKind(input)) {
            InputKind.SPOTIFY -> {
                val hintTitle = extractHtmlPageTitle(input)
                    ?.replace(Regex("\\s*\\|\\s*Podcast on Spotify.*$", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    ?.takeIf { it.length in 2..60 && !it.equals("Spotify", ignoreCase = true) }
                PodcastResolveResult.Guidance(
                    title = "Link Spotify đóng quyền RSS",
                    message = if (hintTitle != null) {
                        "Spotify không cấp link RSS công khai trực tiếp. Mình đã nhận diện tên kênh là \"$hintTitle\" — hãy bấm Tìm bản RSS công khai bên dưới!"
                    } else {
                        "Link Spotify không mở RSS công khai cho app ngoài. Bạn hãy gõ tên kênh Podcast vào ô tìm kiếm để app tự lấy bản RSS chuẩn từ Apple Podcasts."
                    },
                    suggestedSearchTerm = hintTitle
                )
            }
            InputKind.YOUTUBE -> {
                val hintTitle = extractHtmlPageTitle(input)
                    ?.replace(Regex("\\s*-\\s*YouTube.*$", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    ?.takeIf { it.length in 2..60 && !it.equals("YouTube", ignoreCase = true) }
                PodcastResolveResult.Guidance(
                    title = "YouTube không phải luồng Podcast RSS",
                    message = "Link YouTube phát video đóng. Nhiều kênh Việt Nam có phát song song bản Audio Podcast — bấm tìm tên kênh trên kho Apple Podcasts ngay bên dưới.",
                    suggestedSearchTerm = hintTitle
                )
            }
            InputKind.APPLE_PODCAST -> {
                val appleId = extractApplePodcastId(input)
                if (appleId == null) {
                    PodcastResolveResult.Guidance(
                        title = "Link Apple Podcasts chưa đủ mã kênh",
                        message = "Hãy copy đầy đủ link có dạng ...id1234567890 hoặc gõ thẳng tên kênh để tìm."
                    )
                } else {
                    resolveApplePodcastById(appleId)
                }
            }
            InputKind.KEYWORD -> {
                val hits = searchItunesPodcasts(input)
                if (hits.isEmpty()) {
                    PodcastResolveResult.Guidance(
                        title = "Không tìm thấy \"$input\"",
                        message = "Thử gõ từ khóa ngắn hơn (không dấu hoặc tên tiếng Anh/Việt phổ biến), hoặc dán thẳng link RSS (.rss / .xml)."
                    )
                } else {
                    PodcastResolveResult.SearchResults(input, hits)
                }
            }
            InputKind.HTTP_URL -> resolveDirectOrHtmlUrl(input)
        }
    }

    private fun resolveApplePodcastById(appleId: String): PodcastResolveResult {
        return try {
            val raw = fetchText("https://itunes.apple.com/lookup?id=$appleId&entity=podcast")
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("results")
            val first = if (arr != null && arr.length() > 0) arr.getJSONObject(0) else null
            val feedUrl = first?.optString("feedUrl").orEmpty().trim()
            val title = first?.optString("collectionName").orEmpty().ifBlank { first?.optString("trackName").orEmpty() }
            if (feedUrl.isEmpty()) {
                PodcastResolveResult.Guidance(
                    title = "Kênh Apple Podcasts chưa mở RSS",
                    message = "Nhà xuất bản kênh này ẩn feedUrl công khai. Hãy thử tìm kênh khác hoặc dán link RSS gốc."
                )
            } else {
                verifyAndBuildChannelFromRss(feedUrl, fallbackTitle = title)
            }
        } catch (_: Exception) {
            PodcastResolveResult.Guidance(
                title = "Không kết nối được kho Apple Podcasts",
                message = "Kiểm tra lại kết nối mạng trên máy rồi thử lại nhé."
            )
        }
    }

    fun searchItunesPodcasts(term: String): List<PodcastSearchHit> {
        return try {
            val q = URLEncoder.encode(term.trim(), "UTF-8")
            val raw = fetchText("https://itunes.apple.com/search?media=podcast&limit=8&term=$q")
            val arr = JSONObject(raw).optJSONArray("results") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val feed = o.optString("feedUrl").trim()
                    val title = o.optString("collectionName").trim().ifBlank { o.optString("trackName").trim() }
                    val artist = o.optString("artistName").trim()
                    if (feed.startsWith("http") && title.isNotBlank()) {
                        add(PodcastSearchHit(title = title, author = artist, feedUrl = feed))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun resolveDirectOrHtmlUrl(url: String): PodcastResolveResult {
        val body = try {
            fetchText(url)
        } catch (_: Exception) {
            return PodcastResolveResult.Guidance(
                title = "Không mở được đường dẫn",
                message = "Kiểm tra lại link xem có gõ thiếu ký tự hay mạng đang chập chờn không:\n$url"
            )
        }

        val trimmed = body.trimStart()
        val looksXml = trimmed.startsWith("<") &&
            (trimmed.contains("<rss", ignoreCase = true) ||
                trimmed.contains("<feed", ignoreCase = true) ||
                trimmed.contains("<channel", ignoreCase = true))
        if (looksXml) {
            return buildReadyFromXml(url, body, fallbackTitle = "")
        }

        // HTML autodiscovery for <link rel="alternate" type="application/rss+xml" href="...">
        val discoveredRss = extractRssLinkFromHtml(body, url)
        if (discoveredRss != null) {
            return verifyAndBuildChannelFromRss(discoveredRss, fallbackTitle = extractTitleFromHtmlString(body).orEmpty())
        }

        return PodcastResolveResult.Guidance(
            title = "Trang web không chứa luồng RSS Podcast",
            message = "Đường dẫn bạn dán là trang web thường, không tìm thấy thẻ RSS audio. Hãy bấm tìm bằng TÊN kênh Podcast ở ô tìm kiếm để app tự lấy nguồn RSS chuẩn."
        )
    }

    fun verifyAndBuildChannelFromRss(rssUrl: String, fallbackTitle: String = ""): PodcastResolveResult {
        val body = try {
            fetchText(rssUrl)
        } catch (_: Exception) {
            return PodcastResolveResult.Guidance(
                title = "Không tải được nguồn RSS",
                message = "Máy chủ Podcast không phản hồi hoặc link RSS đã đổi:\n$rssUrl"
            )
        }
        return buildReadyFromXml(rssUrl, body, fallbackTitle)
    }

    private fun buildReadyFromXml(rssUrl: String, xmlText: String, fallbackTitle: String): PodcastResolveResult {
        val meta = parseChannelHeaderMeta(xmlText)
        val rawTitle = meta.first.ifBlank { fallbackTitle }.ifBlank { "Podcast mới" }
        val desc = meta.second.ifBlank { "Nguồn RSS tự thêm" }
        val customId = "c_${Integer.toHexString(rssUrl.lowercase(Locale.ROOT).hashCode())}"
        val ch = PodcastChannel(
            id = customId,
            badge = buildMonogram(rawTitle),
            subTag = "RSS",
            title = rawTitle,
            description = desc,
            color = pickPaletteColor(rawTitle),
            rssUrl = rssUrl,
            isCustom = true
        )
        val episodes = parseRss(ch, xmlText, maxCount = 12)
        if (episodes.isEmpty()) {
            return PodcastResolveResult.Guidance(
                title = "Nguồn RSS không có file âm thanh",
                message = "Link RSS này chỉ chứa tin đọc chữ (hoặc chưa có tập MP3/M4A). FM Connect chỉ phát nguồn Podcast có tệp âm thanh."
            )
        }
        // Cache immediately so opening the channel shows episodes right away!
        saveEpisodesCache(ch.id, episodes)
        return PodcastResolveResult.Ready(
            channel = ch,
            previewEpisodesCount = episodes.size,
            latestEpisodeTitle = episodes.first().title
        )
    }

    private fun fetchText(urlString: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "FMConnectAuto/1.26")
            }
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractHtmlPageTitle(url: String): String? {
        return try {
            extractTitleFromHtmlString(fetchText(url))
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTitleFromHtmlString(html: String): String? {
        val m = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
        return m?.groupValues?.get(1)?.let { cleanText(it) }?.takeIf { it.isNotBlank() }
    }

    fun getCachedEpisodes(channelId: String): List<PodcastEpisode> {
        val raw = prefs.getString("$KEY_CACHE_PREFIX$channelId", null) ?: return emptyList()
        val ch = getAllCatalogChannels().firstOrNull { it.id == channelId } ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val audioUrl = obj.optString("audioUrl")
                    if (audioUrl.isBlank()) continue
                    add(
                        PodcastEpisode(
                            id = obj.optString("id"),
                            channelId = channelId,
                            channelTitle = ch.title,
                            title = obj.optString("title"),
                            audioUrl = audioUrl,
                            dateLabel = obj.optString("dateLabel"),
                            durationLabel = obj.optString("durationLabel"),
                            color = ch.color
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAllCachedEpisodes(): List<PodcastEpisode> =
        channels.flatMap { getCachedEpisodes(it.id) }

    fun getLastRefreshLabel(): String = prefs.getString(KEY_LAST_REFRESH, "") ?: ""

    private fun saveEpisodesCache(channelId: String, eps: List<PodcastEpisode>) {
        val arr = JSONArray()
        eps.forEach { ep ->
            arr.put(
                JSONObject()
                    .put("id", ep.id)
                    .put("title", ep.title)
                    .put("audioUrl", ep.audioUrl)
                    .put("dateLabel", ep.dateLabel)
                    .put("durationLabel", ep.durationLabel)
            )
        }
        prefs.edit().putString("$KEY_CACHE_PREFIX$channelId", arr.toString()).apply()
    }

    fun refreshAllFeeds(): Boolean {
        var anyOk = false
        for (ch in channels) {
            val eps = fetchFeedEpisodes(ch, maxCount = 12)
            if (eps.isNotEmpty()) {
                anyOk = true
                saveEpisodesCache(ch.id, eps)
            }
        }
        if (anyOk) {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
            val stamp = String.format(
                Locale.US,
                "%02d:%02d · %02d/%02d",
                cal.get(java.util.Calendar.HOUR_OF_DAY),
                cal.get(java.util.Calendar.MINUTE),
                cal.get(java.util.Calendar.DAY_OF_MONTH),
                cal.get(java.util.Calendar.MONTH) + 1
            )
            prefs.edit().putString(KEY_LAST_REFRESH, stamp).apply()
        }
        return anyOk
    }

    private fun fetchFeedEpisodes(channel: PodcastChannel, maxCount: Int): List<PodcastEpisode> {
        return try {
            val xmlText = fetchText(channel.rssUrl)
            parseRss(channel, xmlText, maxCount)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseChannelHeaderMeta(xmlText: String): Pair<String, String> {
        return try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xmlText))
            var event = parser.eventType
            var inItem = false
            var title = ""
            var desc = ""
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase(Locale.ROOT)) {
                        "item", "entry" -> inItem = true
                        "title" -> if (!inItem && title.isEmpty()) title = cleanText(safeNextText(parser))
                        "description", "subtitle", "itunes:summary" -> if (!inItem && desc.isEmpty()) desc = cleanText(safeNextText(parser))
                    }
                }
                if (inItem) break
                event = parser.next()
            }
            title to desc
        } catch (_: Exception) {
            "" to ""
        }
    }

    private fun parseRss(channel: PodcastChannel, xmlText: String, maxCount: Int): List<PodcastEpisode> {
        val result = mutableListOf<PodcastEpisode>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xmlText))
        var event = parser.eventType
        var inItem = false
        var title = ""
        var pubDate = ""
        var duration = ""
        var audioUrl = ""

        while (event != XmlPullParser.END_DOCUMENT && result.size < maxCount) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.ROOT)) {
                        "item", "entry" -> {
                            inItem = true
                            title = ""; pubDate = ""; duration = ""; audioUrl = ""
                        }
                        "title" -> if (inItem) title = cleanText(safeNextText(parser))
                        "pubdate", "published", "updated" -> if (inItem && pubDate.isEmpty()) pubDate = cleanText(safeNextText(parser))
                        "duration", "itunes:duration" -> if (inItem) duration = cleanText(safeNextText(parser))
                        "enclosure", "media:content" -> if (inItem && audioUrl.isEmpty()) {
                            val u = parser.getAttributeValue(null, "url").orEmpty().trim()
                            val mime = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.ROOT)
                            if (u.startsWith("http") && (mime.isEmpty() || mime.startsWith("audio/") || mime.contains("mpeg") || u.contains(".mp3") || u.contains(".m4a"))) {
                                audioUrl = u
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if ((parser.name.equals("item", ignoreCase = true) || parser.name.equals("entry", ignoreCase = true)) && inItem) {
                        inItem = false
                        if (title.isNotBlank() && audioUrl.isNotBlank()) {
                            result.add(
                                PodcastEpisode(
                                    id = "pod_${channel.id}_${result.size}",
                                    channelId = channel.id,
                                    channelTitle = channel.title,
                                    title = title,
                                    audioUrl = audioUrl,
                                    dateLabel = formatShortDate(pubDate),
                                    durationLabel = formatDuration(duration),
                                    color = channel.color
                                )
                            )
                        }
                    }
                }
            }
            event = try {
                parser.next()
            } catch (_: Exception) {
                break
            }
        }
        return result
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            parser.nextText().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun cleanText(raw: String): String {
        val noTags = raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
        return Normalizer.normalize(noTags, Normalizer.Form.NFC)
    }

    private fun formatShortDate(raw: String): String {
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss z",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (p in patterns) {
            try {
                val d = SimpleDateFormat(p, Locale.ENGLISH).parse(raw) ?: continue
                return SimpleDateFormat("dd/MM", Locale.getDefault()).format(d)
            } catch (_: Exception) { }
        }
        return raw.take(10)
    }

    private fun formatDuration(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        if (clean.contains(":")) {
            return if (clean.startsWith("00:")) clean.removePrefix("00:") else clean
        }
        val secs = clean.toLongOrNull() ?: return ""
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
    }

    // Smart Resume per Podcast episode (clears cleanly when near the end < 15s left)
    fun getEpisodePositionMs(episodeId: String): Long =
        prefs.getLong("$KEY_POS_PREFIX$episodeId", 0L).coerceAtLeast(0L)

    fun saveEpisodePositionMs(episodeId: String, positionMs: Long, durationMs: Long = 0L) {
        if (episodeId.isBlank()) return
        val shouldClear = durationMs > 30_000L && positionMs >= durationMs - 15_000L
        if (shouldClear) {
            prefs.edit().remove("$KEY_POS_PREFIX$episodeId").apply()
        } else if (positionMs >= 3_000L) {
            prefs.edit().putLong("$KEY_POS_PREFIX$episodeId", positionMs).apply()
        }
    }

    // Offline Wi-Fi cache: max 1 latest MP3 per channel (capped at 40 MB/file)
    private fun cacheFileFor(channelId: String, episodeId: String): File {
        val safe = episodeId.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
        return File(cacheDir, "${channelId}__${safe}.mp3")
    }

    fun getCachedAudioFile(episode: PodcastEpisode): File? {
        val f = cacheFileFor(episode.channelId, episode.id)
        return if (f.exists() && f.length() > 64_000L) f else null
    }

    fun getCachedCount(): Int = cacheDir.listFiles()?.count { it.isFile && it.name.endsWith(".mp3") } ?: 0

    fun getTotalCacheSizeBytes(): Long =
        cacheDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    fun clearAudioCache() {
        cacheDir.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    fun isUnmeteredWifiNow(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    fun cacheLatestEpisodes(requireWifi: Boolean): Int {
        if (requireWifi && !isUnmeteredWifiNow()) return 0
        var saved = 0
        for (ch in channels) {
            val latest = getCachedEpisodes(ch.id).firstOrNull() ?: continue
            val target = cacheFileFor(ch.id, latest.id)
            if (target.exists() && target.length() > 64_000L) {
                saved++
                continue
            }
            val tmp = File(cacheDir, "${target.name}.part")
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(latest.audioUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "FMConnectAuto/1.26")
                }
                if (conn.responseCode !in 200..299) continue
                val maxBytes = 40L * 1024L * 1024L
                if (conn.contentLengthLong > maxBytes) continue
                var copied = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            copied += n
                            if (copied > maxBytes) throw java.io.IOException("Exceeds 40MB cap")
                            out.write(buf, 0, n)
                        }
                    }
                }
                if (copied > 64_000L) {
                    cacheDir.listFiles()?.forEach { old ->
                        if (old.isFile && old.name.startsWith("${ch.id}__") && old.name != target.name && old.name != tmp.name) {
                            old.delete()
                        }
                    }
                    if (tmp.renameTo(target)) saved++
                } else {
                    tmp.delete()
                }
            } catch (_: Throwable) {
                tmp.delete()
            } finally {
                conn?.disconnect()
            }
        }
        return saved
    }

    internal enum class InputKind {
        APPLE_PODCAST, SPOTIFY, YOUTUBE, HTTP_URL, KEYWORD
    }

    companion object {
        private const val PREFS_NAME = "fm_connect_podcasts"
        private const val KEY_CACHE_PREFIX = "pod_cache_"
        private const val KEY_POS_PREFIX = "pod_pos_"
        private const val KEY_LAST_REFRESH = "pod_last_refresh"
        private const val KEY_CUSTOM_CHANNELS = "pod_custom_channels"
        private const val KEY_DISABLED_IDS = "pod_disabled_ids"
        private const val KEY_HOME_DISPLAY_LIMIT = "pod_home_display_limit"

        fun isPodcastId(id: String?): Boolean = id != null && id.startsWith("pod_")

        internal fun classifyInputKind(raw: String): InputKind {
            val s = raw.trim().lowercase(Locale.ROOT)
            return when {
                s.contains("podcasts.apple.com") -> InputKind.APPLE_PODCAST
                s.contains("open.spotify.com") || s.contains("spotify.com") -> InputKind.SPOTIFY
                s.contains("youtube.com") || s.contains("youtu.be") -> InputKind.YOUTUBE
                s.startsWith("http://") || s.startsWith("https://") -> InputKind.HTTP_URL
                else -> InputKind.KEYWORD
            }
        }

        internal fun extractApplePodcastId(url: String): String? {
            return Regex("""/id(\d{5,15})""").find(url)?.groupValues?.get(1)
        }

        internal fun extractRssLinkFromHtml(html: String, baseUrl: String): String? {
            val linkRegex = Regex("""<link\b[^>]*>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            for (m in linkRegex.findAll(html)) {
                val tag = m.value
                val isFeed = tag.contains("application/rss+xml", ignoreCase = true) ||
                    tag.contains("application/atom+xml", ignoreCase = true)
                if (!isFeed) continue
                val href = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(tag)?.groupValues?.get(1)?.trim() ?: continue
                return try {
                    URL(URL(baseUrl), href).toString()
                } catch (_: Exception) {
                    if (href.startsWith("http")) href else null
                }
            }
            return null
        }

        internal fun buildMonogram(title: String): String {
            val words = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return "RSS"
            return if (words.size == 1) {
                words[0].take(3).uppercase(Locale.ROOT)
            } else {
                words.take(3).map { it.first().uppercaseChar() }.joinToString("")
            }
        }

        private fun pickPaletteColor(seed: String): String {
            val colors = listOf("#BE123C", "#0284C7", "#7C3AED", "#D97706", "#059669", "#DB2777", "#2563EB")
            val idx = ((seed.hashCode() % colors.size) + colors.size) % colors.size
            return colors[idx]
        }
    }
}
