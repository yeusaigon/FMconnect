package vn.personal.vohradio.data

/**
 * Pure helper planning the unified Radio playback queue:
 * all Vietnam stations followed seamlessly by all International stations,
 * looping back to the first Vietnam station cleanly with REPEAT_MODE_ALL.
 */
enum class RadioQueueSyncMode {
    NO_REBUILD_NEEDED,
    REBUILD_UNIFIED_QUEUE
}

data class RadioQueueSyncPlan(
    val mode: RadioQueueSyncMode,
    val unifiedStations: List<RadioStation>,
    val targetIndex: Int
)

object RadioQueuePlanner {

    fun buildUnifiedStations(
        vnStations: List<RadioStation>,
        intlStations: List<RadioStation> = InternationalCatalog.stations
    ): List<RadioStation> {
        if (vnStations.isEmpty()) return intlStations
        val seen = HashSet<String>(vnStations.size + intlStations.size)
        val merged = ArrayList<RadioStation>(vnStations.size + intlStations.size)
        for (st in vnStations) {
            if (seen.add(st.id)) merged.add(st)
        }
        for (st in intlStations) {
            if (seen.add(st.id)) merged.add(st)
        }
        return merged
    }

    /**
     * Plans how a live metadata/URL sync affects the active Radio playback queue.
     * Guarantees International stations are NEVER dropped after refreshMetadataAsync(),
     * while avoiding disruptive player resets when stream IDs and URLs are unchanged.
     */
    fun planMetadataSync(
        currentQueueIds: List<String>,
        currentQueueUris: List<String>,
        currentStationId: String?,
        vnStations: List<RadioStation>,
        intlStations: List<RadioStation> = InternationalCatalog.stations
    ): RadioQueueSyncPlan {
        val unified = buildUnifiedStations(vnStations, intlStations)
        val targetIndex = indexOfStation(unified, currentStationId)
        val expectedIds = unified.map { it.id }
        val expectedUris = unified.map { it.streamUrl }
        val matchesExactly = currentQueueIds == expectedIds && currentQueueUris == expectedUris
        return RadioQueueSyncPlan(
            mode = if (matchesExactly) RadioQueueSyncMode.NO_REBUILD_NEEDED else RadioQueueSyncMode.REBUILD_UNIFIED_QUEUE,
            unifiedStations = unified,
            targetIndex = targetIndex
        )
    }

    fun resolveStartupStationId(
        unifiedStations: List<RadioStation>,
        preferredId: String?
    ): String? {
        if (unifiedStations.isEmpty()) return null
        if (!preferredId.isNullOrBlank() && unifiedStations.any { it.id == preferredId }) {
            return preferredId
        }
        return unifiedStations.first().id
    }

    fun indexOfStation(unifiedStations: List<RadioStation>, targetId: String?): Int {
        if (unifiedStations.isEmpty()) return 0
        if (targetId.isNullOrBlank()) return 0
        return unifiedStations.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
    }

    fun nextIndex(currentIndex: Int, totalCount: Int): Int {
        if (totalCount <= 0) return 0
        return (currentIndex.coerceIn(0, totalCount - 1) + 1) % totalCount
    }

    fun prevIndex(currentIndex: Int, totalCount: Int): Int {
        if (totalCount <= 0) return 0
        return (currentIndex.coerceIn(0, totalCount - 1) - 1 + totalCount) % totalCount
    }

    fun didCrossIntoInternational(prevStationId: String?, newStationId: String?): Boolean {
        if (newStationId == null) return false
        return !InternationalCatalog.isInternationalId(prevStationId) &&
            InternationalCatalog.isInternationalId(newStationId)
    }
}
