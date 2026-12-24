package vn.personal.vohradio.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun isNewerVersion_handlesSemverAndBuildTags() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.26.0", "1.25.0", 26L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("1.25.1", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.25.0", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.24.0", "1.25.0", 26L))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v27", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v26", "1.25.0", 26L))
    }

    @Test
    fun isNewerVersion_handlesSuffixAndInvalidTags() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.26.0-hotfix", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("", "1.25.0", 26L))
        assertFalse(GitHubUpdateChecker.isNewerVersion("release-latest", "1.25.0", 26L))
    }
}
