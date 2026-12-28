package com.example.util

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Kotlin Jalali (Persian) calendar utility.
 * Produces real current dates/times from system clock with Persian digits.
 */
object PersianDateUtil {

    private val iranTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Tehran")
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    data class JalaliDate(val year: Int, val month: Int, val day: Int)

    val jalaliMonthNames: List<String> = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    val persianWeekdayShortNames: List<String> = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    val persianWeekdayFullNames: List<String> = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
    )

    fun toLatinDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(persianDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy1 = jy + 1595
        var days = -355668 + (365 * jy1) + ((jy1 / 33) * 8) + (((jy1 % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31,
            if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun isJalaliLeapYear(year: Int): Boolean {
        val (gy, gm, gd) = jalaliToGregorian(year, 12, 30)
        val roundTrip = gregorianToJalali(gy, gm, gd)
        return roundTrip.year == year && roundTrip.month == 12 && roundTrip.day == 30
    }

    fun daysInJalaliMonth(year: Int, month: Int): Int {
        return when (month) {
            in 1..6 -> 31
            in 7..11 -> 30
            12 -> if (isJalaliLeapYear(year)) 30 else 29
            else -> 30
        }
    }

    fun formatJalaliDate(date: JalaliDate): String {
        val safeMonth = date.month.coerceIn(1, 12)
        val safeDay = date.day.coerceIn(1, daysInJalaliMonth(date.year, safeMonth))
        val raw = "%04d/%02d/%02d".format(java.util.Locale.US, date.year, safeMonth, safeDay)
        return toPersianDigits(raw)
    }

    fun formatJalaliReadable(date: JalaliDate): String {
        val safeMonth = date.month.coerceIn(1, 12)
        val safeDay = date.day.coerceIn(1, daysInJalaliMonth(date.year, safeMonth))
        val weekday = persianWeekdayFullNames[weekdayIndexSaturdayStart(JalaliDate(date.year, safeMonth, safeDay))]
        val monthName = jalaliMonthNames[safeMonth - 1]
        return "$weekday، ${formatInt(safeDay)} $monthName ${formatInt(date.year)}"
    }

    fun parseJalaliDate(input: String): JalaliDate? {
        val normalized = toLatinDigits(input).trim().replace('-', '/').replace('.', '/')
        val match = Regex("""(\d{4})/(\d{1,2})/(\d{1,2})""").find(normalized) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (y !in 1300..1500 || m !in 1..12) return null
        val maxDay = daysInJalaliMonth(y, m)
        if (d !in 1..maxDay) return null
        return JalaliDate(y, m, d)
    }

    /** Returns 0 for شنبه (Saturday) through 6 for جمعه (Friday). */
    fun weekdayIndexSaturdayStart(date: JalaliDate): Int {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        val cal = Calendar.getInstance(iranTimeZone).apply {
            clear()
            set(gy, gm - 1, gd, 12, 0, 0)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    fun addDaysToJalali(date: JalaliDate, days: Int): JalaliDate {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        val cal = Calendar.getInstance(iranTimeZone).apply {
            clear()
            set(gy, gm - 1, gd, 12, 0, 0)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return gregorianToJalali(
            gy = cal.get(Calendar.YEAR),
            gm = cal.get(Calendar.MONTH) + 1,
            gd = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun jalaliMonthName(month: Int): String = jalaliMonthNames[(month.coerceIn(1, 12)) - 1]

    fun formatJalaliDate(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(iranTimeZone).apply { timeInMillis = millis }
        val jalali = gregorianToJalali(
            gy = cal.get(Calendar.YEAR),
            gm = cal.get(Calendar.MONTH) + 1,
            gd = cal.get(Calendar.DAY_OF_MONTH)
        )
        return formatJalaliDate(jalali)
    }

    fun formatJalaliDateTime(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(iranTimeZone).apply { timeInMillis = millis }
        val date = formatJalaliDate(millis)
        val time = "%02d:%02d".format(java.util.Locale.US, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        return "$date - ${toPersianDigits(time)}"
    }

    fun currentJalaliDate(millis: Long = System.currentTimeMillis()): JalaliDate {
        val cal = Calendar.getInstance(iranTimeZone).apply { timeInMillis = millis }
        return gregorianToJalali(
            gy = cal.get(Calendar.YEAR),
            gm = cal.get(Calendar.MONTH) + 1,
            gd = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatNumber(value: Long): String =
        toPersianDigits("%,d".format(java.util.Locale.US, value))

    fun formatInt(value: Int): String =
        toPersianDigits(value.toString())

    fun formatCurrencyToman(amount: Long): String =
        "${formatNumber(amount)} تومان"

    fun currentJalaliMonthKey(millis: Long = System.currentTimeMillis()): String {
        val j = currentJalaliDate(millis)
        return "%04d-%02d".format(java.util.Locale.US, j.year, j.month)
    }

    fun todayJalali(): String = formatJalaliDate()

    fun nowJalaliDateTime(): String = formatJalaliDateTime()
}
