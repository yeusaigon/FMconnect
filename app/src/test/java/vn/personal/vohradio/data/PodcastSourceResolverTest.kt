package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PodcastSourceResolverTest {

    @Test
    fun classifiesAppleSpotifyYoutubeHttpAndKeywords() {
        assertEquals(
            PodcastRepository.InputKind.APPLE_PODCAST,
            PodcastRepository.classifyInputKind("https://podcasts.apple.com/vn/podcast/have-a-sip/id1508090969")
        )
        assertEquals(
            PodcastRepository.InputKind.SPOTIFY,
            PodcastRepository.classifyInputKind("https://open.spotify.com/show/12345678")
        )
        assertEquals(
            PodcastRepository.InputKind.YOUTUBE,
            PodcastRepository.classifyInputKind("https://youtu.be/abcxyz")
        )
        assertEquals(
            PodcastRepository.InputKind.HTTP_URL,
            PodcastRepository.classifyInputKind("https://vnexpress.net/rss/podcast/vnexpress-hom-nay.rss")
        )
        assertEquals(
            PodcastRepository.InputKind.KEYWORD,
            PodcastRepository.classifyInputKind("Vietcetera Have A Sip")
        )
    }

    @Test
    fun extractsApplePodcastIdCleanly() {
        assertEquals(
            "1508090969",
            PodcastRepository.extractApplePodcastId("https://podcasts.apple.com/vn/podcast/have-a-sip/id1508090969?uo=4")
        )
        assertNull(PodcastRepository.extractApplePodcastId("https://podcasts.apple.com/vn/browse"))
    }

    @Test
    fun extractsRssLinkFromHtmlAutodiscovery() {
        val html = """
            <html><head>
            <link rel="stylesheet" href="/style.css">
            <link rel="alternate" type="application/rss+xml" title="Podcast Feed" href="/rss/podcast.xml">
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://example.com/rss/podcast.xml",
            PodcastRepository.extractRssLinkFromHtml(html, "https://example.com/shows/daily")
        )
    }

    @Test
    fun buildsCleanMonogramForCustomPodcasts() {
        assertEquals("HAS", PodcastRepository.buildMonogram("Have A Sip"))
        assertEquals("HIE", PodcastRepository.buildMonogram("HieuTV"))
        assertEquals("RSS", PodcastRepository.buildMonogram("   "))
    }
}
