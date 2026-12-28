package com.example.util

/**
 * تبدیل اعداد صحیح به حروف فارسی با پسوند تومان برای پیشگیری از خطای کاربر هنگام وارد کردن مبالغ مالی.
 */
object PersianNumberWords {

    private val ones = arrayOf(
        "", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه",
        "ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده"
    )

    private val tens = arrayOf(
        "", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود"
    )

    private val hundreds = arrayOf(
        "", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد"
    )

    private val scales = arrayOf(
        "", "هزار", "میلیون", "میلیارد", "تریلیون", "کادریلیون"
    )

    /**
     * تبدیل عدد صحیح به حروف فارسی (مثال: 1500000 -> «یک میلیون و پانصد هزار»).
     */
    fun toPersianWords(value: Long): String {
        if (value == 0L) return "صفر"
        if (value == Long.MIN_VALUE) return "منفی بسیار زیاد"
        val isNegative = value < 0L
        var remaining = if (isNegative) -value else value

        val parts = mutableListOf<String>()
        var scaleIndex = 0
        while (remaining > 0L && scaleIndex < scales.size) {
            val chunk = (remaining % 1000L).toInt()
            if (chunk > 0) {
                val chunkWords = threeDigitsToWords(chunk)
                val scale = scales[scaleIndex]
                val labeled = if (scale.isNotEmpty()) "$chunkWords $scale" else chunkWords
                parts.add(labeled)
            }
            remaining /= 1000L
            scaleIndex++
        }

        val joined = parts.reversed().joinToString(" و ")
        return if (isNegative) "منفی $joined" else joined
    }

    /**
     * تبدیل مبلغ به حروف فارسی همراه با واحد «تومان» (مثال: 250000 -> «دویست و پنجاه هزار تومان»).
     */
    fun toTomanWords(amount: Long): String = "${toPersianWords(amount)} تومان"

    /**
     * استخراج فقط ارقام لاتین (و علامت منفی اختیاری در ابتدا) از ورودی کاربر.
     */
    fun sanitizeAmountInput(input: String, allowNegative: Boolean = false, maxDigits: Int = 15): String {
        val latin = PersianDateUtil.toLatinDigits(input)
        val trimmed = latin.trim()
        val hasLeadingMinus = allowNegative && trimmed.startsWith("-")
        val digits = trimmed.filter { it in '0'..'9' }.take(maxDigits)
        return if (hasLeadingMinus) "-$digits" else digits
    }

    /**
     * جداکردن سه‌رقمی ارقام با کاما و تبدیل اختیاری به ارقام فارسی.
     */
    fun formatGroupedDigits(raw: String, usePersianDigits: Boolean = true): String {
        if (raw.isEmpty()) return ""
        val isNegative = raw.startsWith("-")
        val digits = if (isNegative) raw.drop(1) else raw
        if (digits.isEmpty()) return if (isNegative) "-" else ""
        val sb = StringBuilder(digits.length + digits.length / 3 + 1)
        if (isNegative) sb.append('-')
        val len = digits.length
        for (i in 0 until len) {
            sb.append(digits[i])
            val remaining = len - i - 1
            if (remaining > 0 && remaining % 3 == 0) {
                sb.append(',')
            }
        }
        val grouped = sb.toString()
        return if (usePersianDigits) PersianDateUtil.toPersianDigits(grouped) else grouped
    }

    private fun threeDigitsToWords(num: Int): String {
        val h = num / 100
        val rem = num % 100
        val parts = mutableListOf<String>()
        if (h > 0) parts.add(hundreds[h])
        when {
            rem in 1..19 -> parts.add(ones[rem])
            rem >= 20 -> {
                val t = rem / 10
                val o = rem % 10
                parts.add(tens[t])
                if (o > 0) parts.add(ones[o])
            }
        }
        return parts.joinToString(" و ")
    }
}
