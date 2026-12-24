package vn.personal.vohradio.data

data class RadioStation(
    val id: String,
    val freq: String,
    val unit: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val color: String,
    val streamUrl: String,
    val liveProgram: String = ""
)

data class RadioConfig(
    val browseStyle: String,
    val autoPlayLastStation: Boolean,
    val stations: List<RadioStation>
)
