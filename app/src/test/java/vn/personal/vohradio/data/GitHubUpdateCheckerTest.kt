package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun isNewerVersion_handlesSemverAndBuildTags() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.27.0", "1.25.0", 26L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("1.25.1", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.27.0", "1.27.0", 28L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.24.0", "1.25.0", 26L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v29", "1.27.0", 28L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v28", "1.27.0", 28L))
    }

    @Test
    fun isNewerVersion_handlesUnifiedV30MigrationCleanly() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v30.0", "1.27.1", 29L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v30.0", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v30.0", "30.0", 30L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v30.1", "30.0", 30L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v30.1", "30.1", 31L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v32.0", "30.1", 31L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v33.0", "32.0", 32L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v33.0", "33.0", 33L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v34.0", "33.0", 33L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v34.0", "34.0", 34L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v35.0", "34.0", 34L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v35.0", "35.0", 35L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v36.0", "35.0", 35L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v36.0", "36.0", 36L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v37.0", "36.0", 36L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v37.0", "37.0", 37L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v38.0", "37.0", 37L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v38.0", "38.0", 38L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v39.0", "38.0", 38L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v39.0", "39.0", 39L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v40.0", "39.0", 39L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v40.0", "40.0", 40L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v40.1", "40.0", 40L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v40.1", "40.1", 41L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v41.0", "40.1", 41L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v41.0", "41.0", 42L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v42.0", "41.0", 42L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v42.0", "42.0", 43L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v42.1", "42.0", 43L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v42.1", "42.1", 44L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v42.2", "42.1", 44L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v42.2", "42.2", 45L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v42.3", "42.2", 45L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v42.3", "42.3", 46L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.27.1", "30.0", 30L))
    }

    @Test
    fun isNewerVersion_handlesSuffixAndInvalidTags() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.27.1-hotfix", "1.27.0", 28L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("", "1.27.0", 28L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("release-latest", "1.27.0", 28L))
    }

    @Test
    fun webRedirectFallback_extractsTagAndApkDownloadUrlCleanly() {
        assertEquals(
            "v1.27.0",
            GitHubUpdateChecker.extractTagFromRedirectUrl("https://github.com/yeusaigon/FMconnect/releases/tag/v1.27.0")
        )
        assertNull(GitHubUpdateChecker.extractTagFromRedirectUrl("https://github.com/yeusaigon/FMconnect/releases"))

        val sampleAssetsHtml = """
            <ul>
              <li><a href="/yeusaigon/FMconnect/releases/download/v1.27.0/FM-Connect_2026-12-24_v28_release.apk">APK</a></li>
            </ul>
        """.trimIndent()
        assertEquals(
            "https://github.com/yeusaigon/FMconnect/releases/download/v1.27.0/FM-Connect_2026-12-24_v28_release.apk",
            GitHubUpdateChecker.extractApkDownloadUrlFromAssetsHtml(sampleAssetsHtml)
        )
        assertNull(GitHubUpdateChecker.extractApkDownloadUrlFromAssetsHtml("<a href=\"/source.tar.gz\">src</a>"))
    }

    @Test
    fun settingsOpenThrottleUsesSixtySecondCadenceCleanly() {
        val t0 = 1_000_000L
        assertFalse(GitHubUpdateChecker.shouldThrottleAutoCheck(0L, t0, GitHubUpdateChecker.SETTINGS_OPEN_CHECK_INTERVAL_MS))
        assertTrue(GitHubUpdateChecker.shouldThrottleAutoCheck(t0, t0 + 30_000L, GitHubUpdateChecker.SETTINGS_OPEN_CHECK_INTERVAL_MS))
        assertFalse(GitHubUpdateChecker.shouldThrottleAutoCheck(t0, t0 + 60_000L, GitHubUpdateChecker.SETTINGS_OPEN_CHECK_INTERVAL_MS))
        assertTrue(GitHubUpdateChecker.shouldThrottleAutoCheck(t0, t0 + 60_000L, GitHubUpdateChecker.AUTO_CHECK_INTERVAL_MS))
    }

    @Test
    fun formatConciseReleaseNotes_stripsMarkdownHashesAndTechnicalIds() {
        val raw = """
            ## FM Connect v42.2 (Build 45)

            - **Chuyển đổi 2 chiều Đài ↔ Nhạc máy:** Bổ sung nút **`Nhạc máy`** (`btnSheetToMusic`) trên Player nghe Đài.
            - **Đưa `Hẹn giờ` lên thanh trên cùng (`sheetHeader`):** Cho phép chọn `30 / 60 / 90 phút`.

            **SHA-256 (`FM-Connect_release.apk`):** `b0184b9be`
        """.trimIndent()
        val formatted = GitHubUpdateChecker.formatConciseReleaseNotes(raw)
        assertFalse(formatted.contains("##"))
        assertFalse(formatted.contains("**"))
        assertFalse(formatted.contains("`"))
        assertFalse(formatted.contains("btnSheetToMusic"))
        assertFalse(formatted.contains("sheetHeader"))
        assertFalse(formatted.contains("SHA-256"))
        assertTrue(formatted.contains("• Chuyển đổi 2 chiều Đài ↔ Nhạc máy"))
        assertTrue(formatted.contains("• Đưa Hẹn giờ lên thanh trên cùng"))
    }
}
