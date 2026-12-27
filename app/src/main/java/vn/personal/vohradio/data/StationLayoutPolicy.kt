package vn.personal.vohradio.data

/**
 * Pure layout geometry policy for Vietnam (1B Hero-Type Squircle) & International (1A Glyph Squircle)
 * radio icons across Phone Portrait, Phone Landscape (e.g. Samsung S23 Ultra), Foldable Dual-Pane,
 * Tablet (e.g. Galaxy Tab S5e), Car Wide Head-Unit (6x1), and Car Narrow/Split-Screen Head-Unit (3x2).
 * Every tile displays strictly ONE clean text label beneath/beside the squircle (zero description).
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
            val padH = 4
            val padV = if (spacious) 5 else 4
            // Larger iconic iOS squircle now that redundant subtitle line is removed!
            val logo = (safeH - padV * 2 - 24).coerceIn(56, if (carLandscape) 104 else 78)
            // Required vertical height = padV*2 + logo + gap(6) + singleLabel(14)
            val reqH = padV * 2 + logo + 6 + 14
            VnTileMetrics(
                style = VnTileStyle.VERTICAL_CARD,
                paddingHdp = padH,
                paddingVdp = padV,
                logoDp = logo,
                iconDp = logo,
                freqSp = if (spacious) 12.5f else 11.5f,
                showBandPill = false,
                showSubtitle = false,
                requiredMinHeightDp = reqH
            )
        } else {
            val ultraCompact = safeH < 64
            val padH = if (ultraCompact) 6 else 8
            val padV = 4
            val logo = (safeH - padV * 2 - 10).coerceIn(36, 48)
            // Required horizontal height = padV*2 + logo
            val reqH = padV * 2 + logo
            VnTileMetrics(
                style = VnTileStyle.HORIZONTAL_COMPACT,
                paddingHdp = padH,
                paddingVdp = padV,
                logoDp = logo,
                iconDp = logo,
                freqSp = if (ultraCompact) 12f else 13f,
                showBandPill = false,
                showSubtitle = false,
                requiredMinHeightDp = reqH
            )
        }
    }

    fun computePhoneVnTileHeightDp(mode: UiPostureMode, cellWidthDp: Int, isWide: Boolean): Int {
        val maxH = when (mode) {
            UiPostureMode.PHONE_LANDSCAPE -> 60
            UiPostureMode.FOLDABLE_DUAL_PANE -> 96
            else -> if (isWide) 108 else 102
        }
        val minH = if (mode == UiPostureMode.PHONE_LANDSCAPE) 56 else 92
        return cellWidthDp.coerceIn(minH, maxH)
    }

    fun computeIntlTileMetrics(
        carLandscape: Boolean,
        carCardHeightDp: Int,
        phoneLandscape: Boolean
    ): IntlTileMetrics {
        if (carLandscape) {
            val targetH = if (carCardHeightDp > 0) carCardHeightDp else 106
            val pad = if (targetH >= 108) 6 else 4
            val logo = (targetH - pad * 2 - 22).coerceIn(42, 104)
            return IntlTileMetrics(
                widthDp = 0,
                heightDp = targetH,
                paddingDp = pad,
                logoDp = logo,
                iconDp = logo,
                titleSp = if (targetH >= 108) 12f else 11f,
                genreSp = 0f,
                showGenre = false
            )
        }
        if (phoneLandscape) {
            return IntlTileMetrics(
                widthDp = 82,
                heightDp = 92,
                paddingDp = 4,
                logoDp = 62,
                iconDp = 62,
                titleSp = 11f,
                genreSp = 0f,
                showGenre = false
            )
        }
        return IntlTileMetrics(
            widthDp = 88,
            heightDp = 104,
            paddingDp = 4,
            logoDp = 68,
            iconDp = 68,
            titleSp = 11.5f,
            genreSp = 0f,
            showGenre = false
        )
    }
}
