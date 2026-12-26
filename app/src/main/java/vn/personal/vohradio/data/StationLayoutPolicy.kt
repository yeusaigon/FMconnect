package vn.personal.vohradio.data

/**
 * Pure layout geometry policy for Vietnam & International radio cards across
 * Phone Portrait, Phone Landscape (e.g. Samsung S23 Ultra), Foldable Dual-Pane,
 * Car Wide Head-Unit (6x1), and Car Narrow/Split-Screen Head-Unit (3x2).
 */
enum class VnTileStyle {
    VERTICAL_CARD,
    HORIZONTAL_COMPACT
}

data class VnTileMetrics(
    val style: VnTileStyle,
    val paddingHdp: Int,
    val paddingVdp: Int,
    val logoDp: Int,
    val iconDp: Int,
    val freqSp: Float,
    val showBandPill: Boolean,
    val showSubtitle: Boolean,
    val requiredMinHeightDp: Int
)

data class IntlTileMetrics(
    val widthDp: Int, // 0 = MATCH_PARENT (grid)
    val heightDp: Int,
    val paddingDp: Int,
    val logoDp: Int,
    val iconDp: Int,
    val titleSp: Float,
    val genreSp: Float,
    val showGenre: Boolean
)

object StationLayoutPolicy {

    const val VERTICAL_THRESHOLD_DP = 86

    fun computeVnTileMetrics(tileHeightDp: Int, carLandscape: Boolean): VnTileMetrics {
        val safeH = tileHeightDp.coerceAtLeast(52)
        return if (safeH >= VERTICAL_THRESHOLD_DP) {
            val spacious = safeH >= 100
            val padH = if (spacious) 10 else 9
            val padV = if (spacious) 9 else 8
            val logo = if (spacious) 36 else 32
            // Required vertical height = padV*2 + logo + gap(4) + freqLine(22) + subLine(14)
            val reqH = padV * 2 + logo + 4 + 22 + 14
            VnTileMetrics(
                style = VnTileStyle.VERTICAL_CARD,
                paddingHdp = padH,
                paddingVdp = padV,
                logoDp = logo,
                iconDp = if (spacious) 19 else 17,
                freqSp = if (spacious) 20f else 18.5f,
                showBandPill = !carLandscape || spacious,
                showSubtitle = true,
                requiredMinHeightDp = reqH
            )
        } else {
            val ultraCompact = safeH < 60
            val padH = if (ultraCompact) 7 else 9
            val padV = if (ultraCompact) 5 else 6
            val logo = if (ultraCompact) 28 else 32
            // Required horizontal height = padV*2 + max(logo, freqLine(20) + subLine(13))
            val reqH = padV * 2 + maxOf(logo, 33)
            VnTileMetrics(
                style = VnTileStyle.HORIZONTAL_COMPACT,
                paddingHdp = padH,
                paddingVdp = padV,
                logoDp = logo,
                iconDp = if (ultraCompact) 15 else 17,
                freqSp = if (ultraCompact) 16.5f else 18f,
                showBandPill = false,
                showSubtitle = true,
                requiredMinHeightDp = reqH
            )
        }
    }

    fun computePhoneVnTileHeightDp(mode: UiPostureMode, cellWidthDp: Int, isWide: Boolean): Int {
        val maxH = when (mode) {
            UiPostureMode.PHONE_LANDSCAPE -> 60
            UiPostureMode.FOLDABLE_DUAL_PANE -> 92
            else -> if (isWide) 108 else 98
        }
        val minH = if (mode == UiPostureMode.PHONE_LANDSCAPE) 56 else 88
        return cellWidthDp.coerceIn(minH, maxH)
    }

    fun computeIntlTileMetrics(
        carLandscape: Boolean,
        carCardHeightDp: Int,
        phoneLandscape: Boolean
    ): IntlTileMetrics {
        if (carLandscape) {
            val targetH = if (carCardHeightDp > 0) carCardHeightDp else 116
            val spacious = targetH >= 112
            val ultraCompact = targetH < 78
            return IntlTileMetrics(
                widthDp = 0,
                heightDp = targetH,
                paddingDp = when {
                    spacious -> 11
                    ultraCompact -> 6
                    else -> 7
                },
                logoDp = when {
                    spacious -> 44
                    ultraCompact -> 26
                    else -> 34
                },
                iconDp = when {
                    spacious -> 24
                    ultraCompact -> 16
                    else -> 20
                },
                titleSp = when {
                    spacious -> 13.5f
                    ultraCompact -> 11.5f
                    else -> 12f
                },
                genreSp = if (spacious) 11.5f else 10f,
                showGenre = !ultraCompact
            )
        }
        if (phoneLandscape) {
            return IntlTileMetrics(
                widthDp = 104,
                heightDp = 92,
                paddingDp = 8,
                logoDp = 34,
                iconDp = 18,
                titleSp = 11.5f,
                genreSp = 10f,
                showGenre = true
            )
        }
        return IntlTileMetrics(
            widthDp = 112,
            heightDp = 114,
            paddingDp = 11,
            logoDp = 40,
            iconDp = 21,
            titleSp = 12.5f,
            genreSp = 10.5f,
            showGenre = true
        )
    }
}
