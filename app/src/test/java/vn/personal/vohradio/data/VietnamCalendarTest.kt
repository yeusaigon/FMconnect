package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class VietnamCalendarTest {

    private fun cal(dayOfWeek: Int, hour: Int, minute: Int): Calendar {
        return Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            // Find exact date matching dayOfWeek in Dec 2026 (Dec 1 = Tuesday, Dec 7 = Monday)
            val dom = when (dayOfWeek) {
                Calendar.MONDAY -> 7
                Calendar.TUESDAY -> 8
                Calendar.WEDNESDAY -> 9
                Calendar.THURSDAY -> 10
                Calendar.FRIDAY -> 11
                Calendar.SATURDAY -> 12
                else -> 13
            }
            set(Calendar.DAY_OF_MONTH, dom)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }
    }

    @Test
    fun isRushHour_matchesWeekdayBoundariesAndRejectsWeekend() {
        assertFalse(VietnamCalendar.isRushHour(cal(Calendar.MONDAY, 6, 29)))
        assertTrue(VietnamCalendar.isRushHour(cal(Calendar.MONDAY, 6, 30)))
        assertTrue(VietnamCalendar.isRushHour(cal(Calendar.WEDNESDAY, 9, 0)))
        assertFalse(VietnamCalendar.isRushHour(cal(Calendar.WEDNESDAY, 9, 1)))
        assertFalse(VietnamCalendar.isRushHour(cal(Calendar.FRIDAY, 16, 29)))
        assertTrue(VietnamCalendar.isRushHour(cal(Calendar.FRIDAY, 16, 30)))
        assertTrue(VietnamCalendar.isRushHour(cal(Calendar.FRIDAY, 19, 0)))
        assertFalse(VietnamCalendar.isRushHour(cal(Calendar.FRIDAY, 19, 1)))

        // Weekends never trigger rush hour
        assertFalse(VietnamCalendar.isRushHour(cal(Calendar.SATURDAY, 7, 30)))
        assertFalse(VietnamCalendar.isRushHour(cal(Calendar.SUNDAY, 17, 30)))
    }

    @Test
    fun normalize_vietnameseDiacriticsHandled() {
        assertEquals("giao thong", VoiceIntentParser.normalize("Giao Thông"))
        assertEquals("dai tieng noi", VoiceIntentParser.normalize("Đài Tiếng Nói"))
    }

    private fun dateCal(year: Int, month1Based: Int, day: Int, hour: Int = 9): Calendar {
        return Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
    }

    @Test
    fun tet2027DinhMuiFirstDayAndCanChiVerified() {
        val cFeb6 = VietnamCalendar.buildInfoForCalendar(dateCal(2027, 2, 6), "Trí")
        val cFeb7 = VietnamCalendar.buildInfoForCalendar(dateCal(2027, 2, 7), "Trí")
        val mung1 = if (cFeb6.lunarMonth == 1 && cFeb6.lunarDay == 1) cFeb6 else cFeb7
        assertEquals(1, mung1.lunarMonth)
        assertEquals(1, mung1.lunarDay)
        assertEquals(2027, mung1.lunarYear)
        assertEquals("Đinh Mùi", VietnamCalendar.canChiYear(2027))
        assertTrue(mung1.isTetWindow)
        assertEquals("tet_newyear.mp3", mung1.tetWishClip)
        assertEquals("l_1_1", mung1.holidayKey)
    }

    @Test
    fun shortTwelfthLunarMonth29TetStillDetectsLunarEve() {
        val info = VietnamCalendar.buildInfoForCalendar(dateCal(2025, 1, 28, 21), "Trí")
        assertEquals(12, info.lunarMonth)
        assertEquals(29, info.lunarDay)
        assertTrue(info.isLunarEve)
        assertTrue(info.isTetWindow)
        assertEquals("l_30_12", info.holidayKey)
        assertEquals("tet_pre.mp3", info.tetWishClip)
    }

    @Test
    fun countdownBeforeTet2027InRange() {
        val dec24 = VietnamCalendar.buildInfoForCalendar(dateCal(2026, 12, 24), "Trí")
        assertFalse(dec24.isTetWindow)
        assertTrue("Expected daysUntilTet in 40..60, was ${dec24.daysUntilTet}", dec24.daysUntilTet in 40..60)
        assertTrue(dec24.tetBadgeLabel.contains("ngày Tết"))
    }
}
