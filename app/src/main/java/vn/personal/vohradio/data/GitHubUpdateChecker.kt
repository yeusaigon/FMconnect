package vn.personal.vohradio.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?
)

/**
 * 2-tier GitHub Releases update checker built for Vietnam 4G mobile CGNAT resilience:
 * - Tier 1: GitHub REST API (`releases/latest`) for rich release notes + asset download URL.
 * - Tier 2 Fallback: GitHub Web Redirect (`github.com/.../releases/latest` -> `/tag/<tag>` + `expanded_assets/<tag>`)
 *   which bypasses the 60 req/hr unauthenticated REST API rate limit on shared carrier IPs!
 */
object GitHubUpdateChecker {

    const val REPO_URL = "https://github.com/yeusaigon/FMconnect"
    const val RELEASES_URL = "$REPO_URL/releases/latest"
    private const val API_LATEST_URL = "https://api.github.com/repos/yeusaigon/FMconnect/releases/latest"
    private const val EXPANDED_ASSETS_PREFIX = "$REPO_URL/releases/expanded_assets/"
    private const val PREFS_NAME = "fm_connect_updates"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_SKIPPED_TAG = "skipped_tag"
    const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L
    const val SETTINGS_OPEN_CHECK_INTERVAL_MS = 60_000L

    sealed class CheckResult {
        data class UpdateAvailable(val release: GitHubReleaseInfo, val userPreviouslySkipped: Boolean = false) : CheckResult()
        data object UpToDate : CheckResult()
        data object SkippedOrThrottled : CheckResult()
        data object Error : CheckResult()
    }

    internal fun shouldThrottleAutoCheck(lastCheckMs: Long, nowMs: Long, minIntervalMs: Long): Boolean {
        if (lastCheckMs <= 0L || minIntervalMs <= 0L) return false
        return (nowMs - lastCheckMs) < minIntervalMs
    }

    fun checkLatestRelease(
        context: Context,
        currentVersionName: String,
        currentVersionCode: Long,
        manual: Boolean,
        minIntervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): CheckResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!manual) {
            val last = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
            if (shouldThrottleAutoCheck(last, now, minIntervalMs)) return CheckResult.SkippedOrThrottled
        }
        if (!isNetworkAvailable(context)) return CheckResult.Error

        val release = fetchViaRestApi(currentVersionName)
            ?: fetchViaWebRedirectFallback(currentVersionName)
            ?: return CheckResult.Error

        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()

        if (!isNewerVersion(release.tagName, currentVersionName, currentVersionCode)) {
            return CheckResult.UpToDate
        }
        val skipped = !manual && prefs.getString(KEY_SKIPPED_TAG, null) == release.tagName
        return CheckResult.UpdateAvailable(release, userPreviouslySkipped = skipped)
    }

    private fun fetchViaRestApi(currentVersionName: String): GitHubReleaseInfo? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(API_LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "FMConnectAuto/$currentVersionName (Android)")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseReleaseJson(body)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchViaWebRedirectFallback(currentVersionName: String): GitHubReleaseInfo? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                useCaches = false
                setRequestProperty("User-Agent", "FMConnectAuto/$currentVersionName (Android)")
            }
            val code = conn.responseCode
            val location = conn.getHeaderField("Location").orEmpty()
            val tag = extractTagFromRedirectUrl(location)
                ?: if (code in 200..299) extractTagFromRedirectUrl(conn.url?.toString().orEmpty()) else null
            if (tag.isNullOrBlank()) return null

            val apkUrl = fetchApkUrlFromExpandedAssets(tag, currentVersionName)
            GitHubReleaseInfo(
                tagName = tag,
                title = "FM Connect $tag",
                notes = "Bản phát hành mới $tag đã sẵn sàng trên GitHub Releases.",
                htmlUrl = "$REPO_URL/releases/tag/$tag",
                apkDownloadUrl = apkUrl
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchApkUrlFromExpandedAssets(tag: String, currentVersionName: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("$EXPANDED_ASSETS_PREFIX$tag").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                useCaches = false
                setRequestProperty("User-Agent", "FMConnectAuto/$currentVersionName (Android)")
            }
            if (conn.responseCode !in 200..299) return null
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            extractApkDownloadUrlFromAssetsHtml(html)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun markTagSkipped(context: Context, tagName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SKIPPED_TAG, tagName)
            .apply()
    }

    internal fun extractTagFromRedirectUrl(url: String): String? {
        val m = Regex("""/releases/tag/([^/?#\s]+)""").find(url) ?: return null
        return m.groupValues[1].trim().takeIf { it.isNotEmpty() }
    }

    internal fun extractApkDownloadUrlFromAssetsHtml(html: String): String? {
        val m = Regex("""href="([^"]+/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE).find(html)
            ?: return null
        val path = m.groupValues[1].trim()
        return if (path.startsWith("http", ignoreCase = true)) path else "https://github.com$path"
    }

    internal fun formatConciseReleaseNotes(rawBody: String, maxBullets: Int = 3, maxChars: Int = 220): String {
        if (rawBody.isBlank()) return ""
        val cleanLines = rawBody.lines().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() ||
                trimmed.startsWith("#") ||
                trimmed.startsWith("---") ||
                trimmed.startsWith("***") ||
                trimmed.contains("SHA-256", ignoreCase = true) ||
                trimmed.contains("SHA256", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return@mapNotNull null
            }
            var plain = trimmed
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace(Regex("""\s*\([^)]*(?:\.kt|\.xml|_|btn[A-Z]\w*|tv[A-Z]\w*|sheet[A-Z]\w*|MainActivity)[^)]*\)"""), "")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
            if (plain.startsWith("- ") || plain.startsWith("* ") || plain.startsWith("+ ")) {
                plain = "• " + plain.substring(2).trim()
            } else if (plain.startsWith("• ")) {
                plain = "• " + plain.substring(2).trim()
            }
            plain = plain.replace("::", ":").trim()
            plain.takeIf { it.length > 2 }
        }.take(maxBullets)

        if (cleanLines.isEmpty()) return ""
        val joined = cleanLines.joinToString("\n")
        if (joined.length <= maxChars) return joined
        val cut = joined.take(maxChars)
        val lastSpace = cut.lastIndexOf(' ')
        return (if (lastSpace > maxChars / 2) cut.substring(0, lastSpace) else cut).trimEnd('.', ',', ':', ';', ' ') + "…"
    }

    internal fun parseReleaseJson(jsonText: String): GitHubReleaseInfo? {
        val obj = JSONObject(jsonText)
        if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) return null
        val tag = obj.optString("tag_name").trim()
        if (tag.isEmpty()) return null
        val title = obj.optString("name").trim().ifEmpty { tag }
        val rawBody = obj.optString("body").trim()
        val notes = formatConciseReleaseNotes(rawBody)
        val htmlUrl = obj.optString("html_url").trim().ifEmpty { RELEASES_URL }

        var apkUrl: String? = null
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val dl = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                    apkUrl = dl
                    break
                }
            }
        }
        return GitHubReleaseInfo(
            tagName = tag,
            title = title,
            notes = notes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl
        )
    }

    internal fun isNewerVersion(
        remoteTag: String,
        currentVersionName: String,
        currentVersionCode: Long
    ): Boolean {
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-").substringBefore("+")
        val cleanLocal = currentVersionName.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-").substringBefore("+")

        val remoteParts = cleanRemote.split(".").mapNotNull { it.toIntOrNull() }
        val localParts = cleanLocal.split(".").mapNotNull { it.toIntOrNull() }
        if (remoteParts.isEmpty()) return false

        // Support integer release tags like "v27" compared against versionCode
        if (remoteParts.size == 1 && !cleanRemote.contains('.')) {
            return remoteParts[0].toLong() > currentVersionCode
        }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
