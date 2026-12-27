package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationLayoutPolicyTest {

    @Test
    fun samsungS23UltraLandscapeUsesZeroOverlapCompactHorizontalVnTilesAndFitsIntlAboveFold() {
        // Samsung S23 Ultra Landscape (~840x384dp): left pane ~400dp -> 3 cols -> ~123dp cell width
        val vnH = StationLayoutPolicy.computePhoneVnTileHeightDp(
            mode = UiPostureMode.PHONE_LANDSCAPE,
            cellWidthDp = 123,
            isWide = true
        )
        assertEquals(60, vnH)

        val vnMetrics = StationLayoutPolicy.computeVnTileMetrics(vnH, carLandscape = false)
        assertEquals(VnTileStyle.HORIZONTAL_COMPACT, vnMetrics.style)
        assertFalse(vnMetrics.showSubtitle)
        assertTrue(
            "VN tile content (${vnMetrics.requiredMinHeightDp}dp) must fit inside ${vnH}dp with margin",
            vnMetrics.requiredMinHeightDp <= vnH - 10
        )

        val intlMetrics = StationLayoutPolicy.computeIntlTileMetrics(
            carLandscape = false,
            carCardHeightDp = 0,
            phoneLandscape = true
        )
        assertEquals(92, intlMetrics.heightDp)
        assertFalse(intlMetrics.showGenre)

        // Header(44) + VN heading(22) + VN 2 rows(2*60 + 14) + Intl heading(22) + Intl(92) + padding(24) <= 384dp
        val totalAboveFoldDp = 44 + 22 + (vnH * 2 + 14) + 22 + intlMetrics.heightDp + 24
        assertTrue("Expected total <= 384dp on S23 Ultra landscape, got $totalAboveFoldDp", totalAboveFoldDp <= 384)
    }

    @Test
    fun allSixDeviceProfilesHaveStrictlyNonOverlappingVnTileGeometry() {
        data class Case(val name: String, val heightDp: Int, val carLand: Boolean, val expected: VnTileStyle)
        val cases = listOf(
            Case("Phone Portrait 390dp", 98, false, VnTileStyle.VERTICAL_CARD),
            Case("Compact Phone Portrait 360dp", 96, false, VnTileStyle.VERTICAL_CARD),
            Case("S23 Ultra Phone Landscape", 60, false, VnTileStyle.HORIZONTAL_COMPACT),
            Case("Galaxy Z Fold Dual-Pane", 92, false, VnTileStyle.VERTICAL_CARD),
            Case("Car Head-Unit Wide Spacious 6x1", 96, true, VnTileStyle.VERTICAL_CARD),
            Case("Car Head-Unit Wide Compact 6x1", 72, true, VnTileStyle.HORIZONTAL_COMPACT),
            Case("Car Head-Unit Split-Screen 3x2", 56, true, VnTileStyle.HORIZONTAL_COMPACT)
        )
        for (c in cases) {
            val m = StationLayoutPolicy.computeVnTileMetrics(c.heightDp, c.carLand)
            assertEquals("Wrong style for ${c.name}", c.expected, m.style)
            assertTrue(
                "${c.name}: requiredMinHeightDp=${m.requiredMinHeightDp} > heightDp=${c.heightDp}",
                m.requiredMinHeightDp <= c.heightDp - 4
            )
        }
    }

    @Test
    fun phonePortraitAndFoldableDualPaneKeepSpaciousVerticalInternationalTwinCards() {
        val portraitH = StationLayoutPolicy.computePhoneVnTileHeightDp(UiPostureMode.PHONE_PORTRAIT, 112, false)
        assertEquals(102, portraitH)
        assertEquals(VnTileStyle.VERTICAL_CARD, StationLayoutPolicy.computeVnTileMetrics(portraitH, false).style)

        val foldH = StationLayoutPolicy.computePhoneVnTileHeightDp(UiPostureMode.FOLDABLE_DUAL_PANE, 108, true)
        assertEquals(96, foldH)
        assertEquals(VnTileStyle.VERTICAL_CARD, StationLayoutPolicy.computeVnTileMetrics(foldH, false).style)
    }
}
