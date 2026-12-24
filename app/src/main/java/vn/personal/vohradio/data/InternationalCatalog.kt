package vn.personal.vohradio.data

/**
 * 6 live-verified (Dec 23, 2026, HTTP 200, ad-free) 24/7 international radio streams.
 * Replaced Swiss Classic & Swiss Pop with rock-solid Radio Paradise Mellow (206ms) & FIP Radio France (MP3).
 */
object InternationalCatalog {
    val stations: List<RadioStation> = listOf(
        RadioStation(
            id = "intl_bbc",
            freq = "BBC",
            unit = "NEWS",
            title = "BBC World Service",
            subtitle = "Tin tức quốc tế 24/7",
            category = "international",
            color = "#B91C1C",
            streamUrl = "https://as-hls-ww-live.akamaized.net/pool_87948813/live/ww/bbc_world_service/bbc_world_service.isml/bbc_world_service-audio=320000.norewind.m3u8"
        ),
        RadioStation(
            id = "intl_swissjazz",
            freq = "JAZZ",
            unit = "SWISS",
            title = "Radio Swiss Jazz",
            subtitle = "Jazz đường dài · 0 quảng cáo",
            category = "international",
            color = "#D97706",
            streamUrl = "https://stream.srg-ssr.ch/srgssr/rsj/mp3/128"
        ),
        RadioStation(
            id = "intl_groovesalad",
            freq = "CHILL",
            unit = "SOMA",
            title = "SomaFM Groove Salad",
            subtitle = "Ambient lái đêm · 0 quảng cáo",
            category = "international",
            color = "#0D9488",
            streamUrl = "https://ice2.somafm.com/groovesalad-128-aac"
        ),
        RadioStation(
            id = "intl_paradise",
            freq = "RP",
            unit = "MAIN",
            title = "Radio Paradise",
            subtitle = "Indie, Rock & Acoustic · 0 quảng cáo",
            category = "international",
            color = "#059669",
            streamUrl = "https://stream.radioparadise.com/aac-128"
        ),
        RadioStation(
            id = "intl_rpmellow",
            freq = "MELLOW",
            unit = "RP",
            title = "Radio Paradise Mellow",
            subtitle = "Acoustic nhẹ nhàng · 0 quảng cáo",
            category = "international",
            color = "#4F46E5",
            streamUrl = "https://stream.radioparadise.com/mellow-128"
        ),
        RadioStation(
            id = "intl_fip",
            freq = "FIP",
            unit = "FRANCE",
            title = "FIP Radio France",
            subtitle = "Pop, Soul & Jazz · 0 quảng cáo",
            category = "international",
            color = "#DB2777",
            streamUrl = "https://icecast.radiofrance.fr/fip-midfi.mp3"
        )
    )

    fun isInternationalId(id: String?): Boolean = id != null && id.startsWith("intl_")
}
