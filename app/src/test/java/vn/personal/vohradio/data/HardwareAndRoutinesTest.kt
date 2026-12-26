package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HardwareAndRoutinesTest {

    private fun hcmCal(hour: Int, minute: Int): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }

    @Test
    fun internationalCatalog_has6UniqueStationsWithoutSwissClassicPop() {
        val list = InternationalCatalog.stations
        assertEquals(6, list.size)
        assertEquals(6, list.map { it.id }.toSet().size)
        assertTrue(list.all { it.streamUrl.startsWith("https://") })
        assertFalse(list.any { it.id == "intl_swissclassic" || it.id == "intl_swisspop" })
        assertTrue(list.any { it.id == "intl_rpmellow" })
        assertTrue(list.any { it.id == "intl_fip" })
    }

    @Test
    fun voiceIntentParser_matches2NewIntlStations() {
        val stations = InternationalCatalog.stations
        assertEquals(false to "intl_rpmellow", VoiceIntentParser.resolveMatch("nghe mellow", stations, emptyList(), "fm999mhz", null, true))
        assertEquals(false to "intl_fip", VoiceIntentParser.resolveMatch("đài pháp fip", stations, emptyList(), "fm999mhz", null, true))
        assertEquals(false to "intl_paradise", VoiceIntentParser.resolveMatch("radio paradise", stations, emptyList(), "fm999mhz", null, true))
    }

    @Test
    fun fadeOutAndNightWindows() {
        assertEquals(1f, StationRepository.computeFadeOutVolume(25_000L), 0.001f)
        assertEquals(0.5f, StationRepository.computeFadeOutVolume(10_000L), 0.001f)
        assertEquals(0f, StationRepository.computeFadeOutVolume(0L), 0.001f)

        assertTrue(StationRepository.isNightClockNow(hcmCal(20, 0)))
        assertTrue(StationRepository.isNightClockNow(hcmCal(4, 59)))
        assertFalse(StationRepository.isNightClockNow(hcmCal(12, 0)))
    }
}
