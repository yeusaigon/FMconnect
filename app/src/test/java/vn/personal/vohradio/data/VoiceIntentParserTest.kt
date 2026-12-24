package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceIntentParserTest {

    private val stations = listOf(
        RadioStation("vovgthcm", "VOVGT 91.0 HCM", "91.0", "MHz", "Giao thông", "", "#E11D48", "traffic", "https://example.com/910.m3u8"),
        RadioStation("fm999mhz", "FM 99.9", "99.9", "MHz", "Thời sự", "", "#0A84FF", "news", "https://example.com/999.m3u8"),
        RadioStation("fm956mhz", "FM 95.6", "95.6", "MHz", "Sức khỏe", "", "#D97706", "traffic", "https://example.com/956.m3u8"),
        RadioStation("fm877mhz", "FM 87.7", "87.7", "MHz", "Nhịp sống", "", "#059669", "news", "https://example.com/877.m3u8"),
        RadioStation("fm925mhz", "FM 92.5", "92.5", "MHz", "Âm nhạc", "", "#7C3AED", "music", "https://example.com/925.m3u8"),
        RadioStation("am610khz", "AM 610", "610", "AM", "Văn hóa", "", "#1B8DC4", "news", "https://example.com/610.m3u8"),
        RadioStation("intl_bbc", "BBC World Service", "24/7", "INTL", "Tin tức quốc tế", "", "#B91C1C", "intl", "https://example.com/bbc.m3u8"),
        RadioStation("intl_swissjazz", "Radio Swiss Jazz", "24/7", "INTL", "Jazz không lời", "", "#B45309", "intl", "https://example.com/jazz"),
        RadioStation("intl_groovesalad", "SomaFM Groove Salad", "24/7", "INTL", "Chill ambient", "", "#0D9488", "intl", "https://example.com/groove")
    )

    private val tracks = listOf(
        LocalTrack("local_1", "Bản Ballad Đêm Mưa", "Hà Anh Tuấn", 240_000L, "content://1"),
        LocalTrack("local_2", "Nonstop Remix Đường Dài", "DJ Việt", 3_000_000L, "content://2")
    )

    @Test
    fun resolveMatch_frequenciesAndStations() {
        assertEquals(false to "vovgthcm", VoiceIntentParser.resolveMatch("mở giao thông", stations, tracks, "fm999mhz", "local_1", true))
        assertEquals(false to "vovgthcm", VoiceIntentParser.resolveMatch("91.0", stations, tracks, "fm999mhz", "local_1", true))
        assertEquals(false to "fm999mhz", VoiceIntentParser.resolveMatch("99.9", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "fm956mhz", VoiceIntentParser.resolveMatch("đài 95.6", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "fm877mhz", VoiceIntentParser.resolveMatch("87.7", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "fm925mhz", VoiceIntentParser.resolveMatch("92.5", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "am610khz", VoiceIntentParser.resolveMatch("am 610", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "intl_bbc", VoiceIntentParser.resolveMatch("mở BBC", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "intl_swissjazz", VoiceIntentParser.resolveMatch("nghe Jazz", stations, tracks, "vovgthcm", "local_1", true))
        assertEquals(false to "intl_groovesalad", VoiceIntentParser.resolveMatch("nhạc chill", stations, tracks, "vovgthcm", "local_1", true))
    }

    @Test
    fun resolveMatch_musicAndDefaults() {
        assertEquals(true to "local_2", VoiceIntentParser.resolveMatch("mở nhạc", stations, tracks, "fm999mhz", "local_2", true))
        assertEquals(true to "local_1", VoiceIntentParser.resolveMatch("mở nhạc", stations, tracks, "fm999mhz", "local_2", false))
        assertEquals(true to "local_1", VoiceIntentParser.resolveMatch("Hà Anh Tuấn", stations, tracks, "fm999mhz", "local_2", true))
        assertEquals(false to "fm999mhz", VoiceIntentParser.resolveMatch("mở đài", stations, tracks, "fm999mhz", "local_2", true))
        assertEquals(false to "fm956mhz", VoiceIntentParser.resolveMatch("FM Connect", stations, tracks, "fm956mhz", "local_2", true))
        assertEquals(false to "fm877mhz", VoiceIntentParser.resolveMatch("", stations, tracks, "fm877mhz", "local_2", true))
    }
}
