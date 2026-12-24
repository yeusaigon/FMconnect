package vn.personal.vohradio.data

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class TodayGreetingInfo(
    val dayOfWeekIndex: Int, // Calendar.SUNDAY=1 .. SATURDAY=7
    val dayOfWeekLabel: String,
    val day: Int,
    val month: Int,
    val year: Int,
    val timeGreetingKey: String, // greet_morning | greet_afternoon | greet_evening
    val shortHeaderLine: String,
    val holidayKey: String?,     // e.g. "s_22_12" or "l_1_1"
    val holidayBadge: String?,
    val lunarDay: Int = 0,
    val lunarMonth: Int = 0,
    val lunarYear: Int = 0,
    val isLunarEve: Boolean = false,
    val isTetWindow: Boolean = false, // 23 Chạp -> Mùng 5 Tết
    val daysUntilTet: Int = -1,     // 0 during Mùng 1..5 Tết, 1..60 before Tết
    val tetWishClip: String? = null, // "tet_pre.mp3" | "tet_newyear.mp3" | "tet_spring.mp3"
    val tetBadgeLabel: String = "Xuân Đinh Mùi",
    val lunarShortLabel: String = ""
)

object VietnamCalendar {

    private data class LunarDate(val day: Int, val month: Int, val year: Int, val leap: Int)

    private val SOLAR_HOLIDAYS = mapOf(
        "1/1" to ("s_1_1" to "Tết Dương lịch"),
        "3/2" to ("s_3_2" to "Thành lập Đảng"),
        "14/2" to ("s_14_2" to "Valentine 14/2"),
        "27/2" to ("s_27_2" to "Thầy thuốc VN"),
        "8/3" to ("s_8_3" to "Quốc tế Phụ nữ"),
        "26/3" to ("s_26_3" to "Thành lập Đoàn"),
        "30/4" to ("s_30_4" to "Giải phóng miền Nam"),
        "1/5" to ("s_1_5" to "Quốc tế Lao động"),
        "19/5" to ("s_19_5" to "Sinh nhật Bác Hồ"),
        "1/6" to ("s_1_6" to "Quốc tế Thiếu nhi"),
        "21/6" to ("s_21_6" to "Báo chí CMVN"),
        "28/6" to ("s_28_6" to "Gia đình VN"),
        "27/7" to ("s_27_7" to "Thương binh Liệt sĩ"),
        "19/8" to ("s_19_8" to "Cách mạng tháng 8"),
        "2/9" to ("s_2_9" to "Quốc khánh 2/9"),
        "10/10" to ("s_10_10" to "Giải phóng Thủ đô"),
        "13/10" to ("s_13_10" to "Doanh nhân VN"),
        "20/10" to ("s_20_10" to "Phụ nữ Việt Nam"),
        "20/11" to ("s_20_11" to "Nhà giáo Việt Nam"),
        "22/12" to ("s_22_12" to "Quân đội NDVN 22/12"),
        "24/12" to ("s_24_12" to "Đêm Giáng Sinh"),
        "25/12" to ("s_25_12" to "Lễ Giáng Sinh")
    )

    private val LUNAR_HOLIDAYS = mapOf(
        "23/12" to ("l_23_12" to "Ông Công Ông Táo"),
        "30/12" to ("l_30_12" to "Tất niên 30 Tết"),
        "1/1" to ("l_1_1" to "Mùng 1 Tết"),
        "2/1" to ("l_2_1" to "Mùng 2 Tết"),
        "3/1" to ("l_3_1" to "Mùng 3 Tết"),
        "15/1" to ("l_15_1" to "Rằm tháng Giêng"),
        "10/3" to ("l_10_3" to "Giỗ Tổ Hùng Vương"),
        "15/4" to ("l_15_4" to "Phật Đản"),
        "5/5" to ("l_5_5" to "Tết Đoan Ngọ"),
        "15/7" to ("l_15_7" to "Lễ Vu Lan"),
        "15/8" to ("l_15_8" to "Tết Trung Thu")
    )

    fun todayDateKey(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        val y = cal.get(Calendar.YEAR)
        return "$y-$m-$d"
    }

    /** HCMC weekday rush hours (UTC+7): Mon-Fri 06:30-09:00 and 16:30-19:00 */
    fun isRushHourNow(): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        return isRushHour(cal)
    }

    internal fun isRushHour(cal: Calendar): Boolean {
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) return false
        val minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return minutesOfDay in (6 * 60 + 30)..(9 * 60) || minutesOfDay in (16 * 60 + 30)..(19 * 60)
    }

    fun buildTodayInfo(userName: String): TodayGreetingInfo {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        return buildInfoForCalendar(cal, userName)
    }

    internal fun buildInfoForCalendar(cal: Calendar, userName: String): TodayGreetingInfo {
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val greetKey = when {
            hour in 5..11 -> "greet_morning"
            hour in 12..17 -> "greet_afternoon"
            else -> "greet_evening"
        }
        val dowIdx = cal.get(Calendar.DAY_OF_WEEK) // 1..7
        val dowLabel = when (dowIdx) {
            Calendar.SUNDAY -> "Chủ Nhật"
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            else -> "Thứ Bảy"
        }
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = cal.get(Calendar.MONTH) + 1
        val y = cal.get(Calendar.YEAR)

        val lunar = solarToLunar(d, m, y, 7.0)
        val tomorrow = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val nextLunar = solarToLunar(
            tomorrow.get(Calendar.DAY_OF_MONTH),
            tomorrow.get(Calendar.MONTH) + 1,
            tomorrow.get(Calendar.YEAR),
            7.0
        )
        val isLunarEve = lunar.leap == 0 && lunar.month == 12 &&
            nextLunar.leap == 0 && nextLunar.month == 1 && nextLunar.day == 1

        var lPair = if (lunar.leap == 0) LUNAR_HOLIDAYS["${lunar.day}/${lunar.month}"] else null
        if (lPair == null && isLunarEve) {
            lPair = "l_30_12" to "Tất niên ${lunar.day} Tết"
        }
        val sPair = SOLAR_HOLIDAYS["$d/$m"]
        val holiday = lPair ?: sPair

        val isTetWindow = lunar.leap == 0 &&
            ((lunar.month == 12 && lunar.day >= 23) || (lunar.month == 1 && lunar.day in 1..5))

        val tetWishClip = when {
            lunar.leap == 0 && lunar.month == 12 && lunar.day >= 23 -> "tet_pre.mp3"
            lunar.leap == 0 && lunar.month == 1 && lunar.day in 1..3 -> "tet_newyear.mp3"
            lunar.leap == 0 && lunar.month == 1 && lunar.day in 4..10 -> "tet_spring.mp3"
            else -> null
        }

        val daysUntilTet = computeDaysUntilTet(cal, lunar)
        val targetZodiacYear = if (lunar.month == 1) lunar.year else lunar.year + 1
        val zodiacName = canChiYear(targetZodiacYear)

        val tetBadgeLabel = when {
            isLunarEve -> "Tất niên · Giao thừa"
            lunar.leap == 0 && lunar.month == 1 && lunar.day in 1..3 -> "Mùng ${lunar.day} Tết"
            lunar.leap == 0 && lunar.month == 1 && lunar.day in 4..10 -> "Xuân $zodiacName"
            daysUntilTet in 1..60 -> "Còn $daysUntilTet ngày Tết"
            else -> "Xuân $zodiacName"
        }

        val lunarShortLabel = when {
            isLunarEve -> "${lunar.day} Tết"
            lunar.leap == 0 && lunar.month == 1 && lunar.day in 1..5 -> "Mùng ${lunar.day} Tết"
            lunar.leap == 0 && lunar.month == 12 && lunar.day == 23 -> "23 Chạp"
            else -> "${lunar.day}/${lunar.month} ÂL"
        }

        val displayName = userName.trim().ifEmpty { "bạn" }
        val shortLine = "Chào $displayName · $dowLabel, $d/$m"

        return TodayGreetingInfo(
            dayOfWeekIndex = dowIdx,
            dayOfWeekLabel = dowLabel,
            day = d,
            month = m,
            year = y,
            timeGreetingKey = greetKey,
            shortHeaderLine = shortLine,
            holidayKey = holiday?.first,
            holidayBadge = holiday?.second,
            lunarDay = lunar.day,
            lunarMonth = lunar.month,
            lunarYear = lunar.year,
            isLunarEve = isLunarEve,
            isTetWindow = isTetWindow,
            daysUntilTet = daysUntilTet,
            tetWishClip = tetWishClip,
            tetBadgeLabel = tetBadgeLabel,
            lunarShortLabel = lunarShortLabel
        )
    }

    private fun computeDaysUntilTet(cal: Calendar, currentLunar: LunarDate): Int {
        if (currentLunar.leap == 0 && currentLunar.month == 1 && currentLunar.day in 1..10) return 0
        val probe = cal.clone() as Calendar
        for (offset in 1..65) {
            probe.add(Calendar.DAY_OF_YEAR, 1)
            val l = solarToLunar(
                probe.get(Calendar.DAY_OF_MONTH),
                probe.get(Calendar.MONTH) + 1,
                probe.get(Calendar.YEAR),
                7.0
            )
            if (l.leap == 0 && l.month == 1 && l.day == 1) return offset
        }
        return -1
    }

    internal fun canChiYear(lunarYear: Int): String {
        val cans = arrayOf("Canh", "Tân", "Nhâm", "Quý", "Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ")
        val chis = arrayOf("Thân", "Dậu", "Tuất", "Hợi", "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi")
        val c = cans[((lunarYear % 10) + 10) % 10]
        val ch = chis[((lunarYear % 12) + 12) % 12]
        return "$c $ch"
    }

    // Ho Ngoc Duc Vietnamese Lunar Calendar algorithm (offline, exact for UTC+7)
    private fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        return dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 -= 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 += 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 -= 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 -= 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 += 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltat = if (t < -11) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltat
    }

    private fun getNewMoonDay(k: Int, tz: Double): Int = floor(newMoon(k) + 0.5 + tz / 24.0).toInt()

    private fun getSunLongitude(jdn: Int, tz: Double): Int {
        val t = (jdn - 0.5 - tz / 24.0 - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        val dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m) +
            (0.019993 - 0.000101 * t) * sin(dr * 2 * m) +
            0.000290 * sin(dr * 3 * m)
        var l = (l0 + dl) * dr
        l -= PI * 2 * floor(l / (PI * 2))
        return floor(l / PI * 6.0).toInt()
    }

    private fun getLunarMonth11(yy: Int, tz: Double): Int {
        val k = floor((jdFromDate(31, 12, yy) - 2415021) / 29.530588853).toInt()
        var nm = getNewMoonDay(k, tz)
        if (getSunLongitude(nm, tz) >= 9) nm = getNewMoonDay(k - 1, tz)
        return nm
    }

    private fun getLeapMonthOffset(a11: Int, tz: Double): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var last: Int
        var i = 1
        var arc = getSunLongitude(getNewMoonDay(k + i, tz), tz)
        do {
            last = arc
            i++
            arc = getSunLongitude(getNewMoonDay(k + i, tz), tz)
        } while (arc != last && i < 14)
        return i - 1
    }

    private fun solarToLunar(dd: Int, mm: Int, yy: Int, tz: Double): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
        var monthStart = getNewMoonDay(k + 1, tz)
        if (monthStart > dayNumber) monthStart = getNewMoonDay(k, tz)
        var a11 = getLunarMonth11(yy, tz)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, tz)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, tz)
        }
        val lunarDay = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = 0
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapDiff = getLeapMonthOffset(a11, tz)
            if (diff >= leapDiff) {
                lunarMonth = diff + 10
                if (diff == leapDiff) lunarLeap = 1
            }
        }
        if (lunarMonth > 12) lunarMonth -= 12
        if (lunarMonth >= 11 && diff < 4) lunarYear -= 1
        return LunarDate(lunarDay, lunarMonth, lunarYear, lunarLeap)
    }
}
