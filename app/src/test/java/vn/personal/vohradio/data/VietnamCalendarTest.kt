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
}
