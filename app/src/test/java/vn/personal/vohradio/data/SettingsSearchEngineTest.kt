package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchEngineTest {

    @Test
    fun findsByVietnameseWithAndWithoutDiacritics() {
        val accented = SettingsSearchEngine.search("Nhắc nghỉ lái")
        val unaccented = SettingsSearchEngine.search("nhac nghi lai")
        assertTrue(accented.isNotEmpty())
        assertTrue(unaccented.isNotEmpty())
        assertEquals("rest_reminder", accented.first().item.id)
        assertEquals("rest_reminder", unaccented.first().item.id)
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

    @Test
    fun findsFoldableFlexAndLandscapeSettingsInBothLanguages() {
        assertEquals("foldable_dual_pane", SettingsSearchEngine.search("màn hình gập").firstOrNull()?.item?.id)
        assertEquals("foldable_dual_pane", SettingsSearchEngine.search("man hinh gap").firstOrNull()?.item?.id)
        assertEquals("foldable_dual_pane", SettingsSearchEngine.search("z fold").firstOrNull()?.item?.id)
        assertEquals("foldable_flex_mode", SettingsSearchEngine.search("flex mode").firstOrNull()?.item?.id)
        assertEquals("foldable_flex_mode", SettingsSearchEngine.search("gap chu l").firstOrNull()?.item?.id)
        assertEquals("phone_landscape", SettingsSearchEngine.search("xoay ngang").firstOrNull()?.item?.id)
        assertEquals("phone_landscape", SettingsSearchEngine.search("landscape").firstOrNull()?.item?.id)
    }

    @Test
    fun findsV32DriverUtilitiesInBothLanguages() {
        assertEquals("vehicle_care", SettingsSearchEngine.search("dang kiem").firstOrNull()?.item?.id)
        assertEquals("emergency_rescue", SettingsSearchEngine.search("cuu ho 113").firstOrNull()?.item?.id)
        assertEquals("maps_home_work", SettingsSearchEngine.search("ve nha").firstOrNull()?.item?.id)
        assertEquals("weather_greeting", SettingsSearchEngine.search("thoi tiet").firstOrNull()?.item?.id)
        assertEquals("display_profile", SettingsSearchEngine.search("dau android").firstOrNull()?.item?.id)
    }

    @Test
    fun syncVohAndSmartResumeRouteToActualSubPagesWithoutStaleGpsCopy() {
        val syncItem = SettingsSearchEngine.dictionary.first { it.id == "sync_voh" }
        val resumeItem = SettingsSearchEngine.dictionary.first { it.id == "smart_resume" }
        val flexItem = SettingsSearchEngine.dictionary.first { it.id == "foldable_flex_mode" }
        val scenarioItem = SettingsSearchEngine.dictionary.first { it.id == "scenarios" }

        assertEquals(SettingsSearchEngine.SUB_ORDER, syncItem.subPage)
        assertEquals(SettingsSearchEngine.SUB_PODCAST, resumeItem.subPage)
        assertTrue(!flexItem.descVi.contains("GPS", ignoreCase = true))
        assertTrue(!scenarioItem.descEn.contains("speed", ignoreCase = true))
        assertTrue(!scenarioItem.descVi.contains("gia tốc", ignoreCase = true))
    }
}
