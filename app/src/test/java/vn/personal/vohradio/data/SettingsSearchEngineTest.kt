package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchEngineTest {

    @Test
    fun findsByVietnameseWithAndWithoutDiacritics() {
        val accented = SettingsSearchEngine.search("Cảnh báo tốc độ")
        val unaccented = SettingsSearchEngine.search("canh bao toc do")
        assertTrue(accented.isNotEmpty())
        assertTrue(unaccented.isNotEmpty())
        assertEquals("gps_speed", accented.first().item.id)
        assertEquals("gps_speed", unaccented.first().item.id)
    }

    @Test
    fun findsByEnglishAndFuzzyTypos() {
        val enTimer = SettingsSearchEngine.search("sleep timer")
        assertEquals("sleep_timer", enTimer.firstOrNull()?.item?.id)

        val typoPodcast = SettingsSearchEngine.search("poscat")
        assertTrue(typoPodcast.any { it.item.id == "pod_add" || it.item.id == "pod_speed" })

        val typoBluetooth = SettingsSearchEngine.search("blutooth")
        assertEquals("bt_car", typoBluetooth.firstOrNull()?.item?.id)

        val typoLanguage = SettingsSearchEngine.search("langage")
        assertEquals("language", typoLanguage.firstOrNull()?.item?.id)
    }
}
