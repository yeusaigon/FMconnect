package vn.personal.vohradio.data

/**
 * Pure helper planning the unified Radio playback queue:
 * all Vietnam stations followed seamlessly by all International stations,
 * looping back to the first Vietnam station cleanly with REPEAT_MODE_ALL.
 */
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
