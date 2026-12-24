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
    val rssUrl: String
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

/**
 * Parses and caches 3 actively-updated Vietnamese RSS Podcast feeds (Dec 2026 verified).
 * Uses Android's built-in XmlPullParser (zero external deps, NFC-normalized Vietnamese).
 */
class PodcastRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cacheDir: File = File(appContext.filesDir, "podcast_cache").apply { mkdirs() }

    val channels: List<PodcastChannel> = listOf(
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

    fun getCachedEpisodes(channelId: String): List<PodcastEpisode> {
        val raw = prefs.getString("$KEY_CACHE_PREFIX$channelId", null) ?: return emptyList()
        val ch = channels.firstOrNull { it.id == channelId } ?: return emptyList()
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

    fun refreshAllFeeds(): Boolean {
        var anyOk = false
        for (ch in channels) {
            val eps = fetchFeedEpisodes(ch, maxCount = 12)
            if (eps.isNotEmpty()) {
                anyOk = true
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
                prefs.edit().putString("$KEY_CACHE_PREFIX${ch.id}", arr.toString()).apply()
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
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(channel.rssUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "FMConnectAuto/1.19")
            }
            if (conn.responseCode !in 200..299) return emptyList()
            val xmlText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseRss(channel, xmlText, maxCount)
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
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
                        "item" -> {
                            inItem = true
                            title = ""; pubDate = ""; duration = ""; audioUrl = ""
                        }
                        "title" -> if (inItem) title = cleanText(safeNextText(parser))
                        "pubdate" -> if (inItem) pubDate = cleanText(safeNextText(parser))
                        "duration", "itunes:duration" -> if (inItem) duration = cleanText(safeNextText(parser))
                        "enclosure" -> if (inItem) {
                            val u = parser.getAttributeValue(null, "url").orEmpty().trim()
                            if (u.startsWith("http")) audioUrl = u
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && inItem) {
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
            "EEE, dd MMM yyyy HH:mm:ss z"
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
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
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
                    setRequestProperty("User-Agent", "FMConnectAuto/1.19")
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
                    // Remove older cached file for this channel before promoting new file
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

    companion object {
        private const val PREFS_NAME = "fm_connect_podcasts"
        private const val KEY_CACHE_PREFIX = "pod_cache_"
        private const val KEY_POS_PREFIX = "pod_pos_"
        private const val KEY_LAST_REFRESH = "pod_last_refresh"

        fun isPodcastId(id: String?): Boolean = id != null && id.startsWith("pod_")
    }
}
