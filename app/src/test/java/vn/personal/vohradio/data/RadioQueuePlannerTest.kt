package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioQueuePlannerTest {

    private fun sampleVnStations(): List<RadioStation> = listOf(
        RadioStation("am610khz", "610", "AM", "VOH AM 610", "", "news", "#2563EB", "https://vn/610"),
        RadioStation("fm877mhz", "87.7", "MHz", "VOH FM 87.7", "", "news", "#0D9488", "https://vn/877"),
        RadioStation("vovgthcm", "91.0", "HCM", "VOV Giao thông", "", "traffic", "#DC2626", "https://vn/910"),
        RadioStation("fm925mhz", "92.5", "MHz", "VOH FM 92.5", "", "music", "#7C3AED", "https://vn/925"),
        RadioStation("fm956mhz", "95.6", "MHz", "VOH FM 95.6", "", "traffic", "#D97706", "https://vn/956"),
        RadioStation("fm999mhz", "99.9", "MHz", "VOH FM 99.9", "", "news", "#0284C7", "https://vn/999")
    )

    @Test
    fun unifiedQueueOrdersAllVietnamThenInternationalWithoutDuplicates() {
        val vn = sampleVnStations()
        val unified = RadioQueuePlanner.buildUnifiedStations(vn)
        assertEquals(12, unified.size)
        assertEquals("am610khz", unified.first().id)
        assertEquals("fm999mhz", unified[5].id)
        assertEquals(InternationalCatalog.stations.first().id, unified[6].id)
        assertEquals(InternationalCatalog.stations.last().id, unified.last().id)
    }

    @Test
    fun cyclingNextTransitionsVietnamLastToInternationalFirstAndBackToVietnam() {
        val unified = RadioQueuePlanner.buildUnifiedStations(sampleVnStations())
        val n = unified.size
        // Last VN station (index 5) -> Next -> First International station (index 6)
        val crossToIntl = RadioQueuePlanner.nextIndex(5, n)
        assertEquals(6, crossToIntl)
        assertTrue(InternationalCatalog.isInternationalId(unified[crossToIntl].id))
        assertTrue(RadioQueuePlanner.didCrossIntoInternational(unified[5].id, unified[crossToIntl].id))

        // Last International station (index 11) -> Next -> First VN station (index 0)
        val wrapToVn = RadioQueuePlanner.nextIndex(11, n)
        assertEquals(0, wrapToVn)
        assertFalse(InternationalCatalog.isInternationalId(unified[wrapToVn].id))
    }

    @Test
    fun cyclingPrevTransitionsVietnamFirstToInternationalLastAndBackAcrossBoundary() {
        val unified = RadioQueuePlanner.buildUnifiedStations(sampleVnStations())
        val n = unified.size
        // First VN station (index 0) -> Prev -> Last International station (index 11)
        val prevToLastIntl = RadioQueuePlanner.prevIndex(0, n)
        assertEquals(11, prevToLastIntl)
        assertTrue(InternationalCatalog.isInternationalId(unified[prevToLastIntl].id))

        // First International station (index 6) -> Prev -> Last VN station (index 5)
        val prevToLastVn = RadioQueuePlanner.prevIndex(6, n)
        assertEquals(5, prevToLastVn)
        assertFalse(InternationalCatalog.isInternationalId(unified[prevToLastVn].id))
    }

    @Test
    fun resumesBothVietnamAndInternationalLastStationCleanly() {
        val unified = RadioQueuePlanner.buildUnifiedStations(sampleVnStations())
        assertEquals("intl_bbc", RadioQueuePlanner.resolveStartupStationId(unified, "intl_bbc"))
        assertEquals(6, RadioQueuePlanner.indexOfStation(unified, "intl_bbc"))
        assertEquals("vovgthcm", RadioQueuePlanner.resolveStartupStationId(unified, "vovgthcm"))
        assertEquals(2, RadioQueuePlanner.indexOfStation(unified, "vovgthcm"))
        // Unknown or null station safely falls back to index 0
        assertEquals("am610khz", RadioQueuePlanner.resolveStartupStationId(unified, "unknown_id"))
        assertEquals(0, RadioQueuePlanner.indexOfStation(unified, "unknown_id"))
    }

    @Test
    fun metadataRefreshPreservesAll12UnifiedStationsAndNeverDropsInternationalQueue() {
        val vn = sampleVnStations()
        val unified = RadioQueuePlanner.buildUnifiedStations(vn)
        val existingIds = unified.map { it.id }
        val existingUris = unified.map { it.streamUrl }

        // 1. Metadata-only refresh (identical IDs & URLs) -> keeps existing 12-item queue untouched
        val noRebuildPlan = RadioQueuePlanner.planMetadataSync(
            currentQueueIds = existingIds,
            currentQueueUris = existingUris,
            currentStationId = "fm999mhz",
            vnStations = vn
        )
        assertEquals(RadioQueueSyncMode.NO_REBUILD_NEEDED, noRebuildPlan.mode)
        assertEquals(12, noRebuildPlan.unifiedStations.size)

        // 2. Regression guard: if queue somehow only had 6 VN items, rebuild MUST restore all 12 items!
        val staleSixOnlyIds = vn.map { it.id }
        val staleSixOnlyUris = vn.map { it.streamUrl }
        val repairPlan = RadioQueuePlanner.planMetadataSync(
            currentQueueIds = staleSixOnlyIds,
            currentQueueUris = staleSixOnlyUris,
            currentStationId = "fm999mhz",
            vnStations = vn
        )
        assertEquals(RadioQueueSyncMode.REBUILD_UNIFIED_QUEUE, repairPlan.mode)
        assertEquals(12, repairPlan.unifiedStations.size)
        assertEquals(5, repairPlan.targetIndex)
        assertEquals("intl_bbc", repairPlan.unifiedStations[6].id)

        // 3. URL update while listening to an International station -> rebuild preserves all 12 & current index
        val updatedVn = vn.map { if (it.id == "fm999mhz") it.copy(streamUrl = "https://vn/999_new") else it }
        val intlActivePlan = RadioQueuePlanner.planMetadataSync(
            currentQueueIds = existingIds,
            currentQueueUris = existingUris,
            currentStationId = "intl_swissjazz",
            vnStations = updatedVn
        )
        assertEquals(RadioQueueSyncMode.REBUILD_UNIFIED_QUEUE, intlActivePlan.mode)
        assertEquals(12, intlActivePlan.unifiedStations.size)
        assertEquals(7, intlActivePlan.targetIndex)
    }
}
