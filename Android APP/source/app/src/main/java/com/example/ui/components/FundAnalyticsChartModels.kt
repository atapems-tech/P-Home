package com.example.ui.components

import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.PersianDateUtil
import java.util.Calendar
import java.util.TimeZone

enum class FundPieColorToken {
    INCOME,
    EXPENSE,
    PENDING,
    CATEGORY_ELEVATOR,
    CATEGORY_CLEANING,
    CATEGORY_UTILITIES,
    CATEGORY_FACILITIES,
    CATEGORY_SECURITY,
    CATEGORY_OTHER
}

data class FundPieSlice(
    val key: String,
    val label: String,
    val amount: Long,
    val percentage: Float,
    val colorToken: FundPieColorToken
)

data class MonthlyFundComparisonItem(
    val monthIndex: Int,
    val monthName: String,
    val yearMonthLabel: String,
    val incomeAmount: Long,
    val expenseAmount: Long,
    val pendingIncomeAmount: Long,
    val isCurrentMonth: Boolean
) {
    val netBalance: Long get() = incomeAmount - expenseAmount
}

object FundAnalyticsAggregator {

    private val jalaliMonthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun currentJalaliDate(): PersianDateUtil.JalaliDate {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"))
        return PersianDateUtil.gregorianToJalali(
            gy = cal.get(Calendar.YEAR),
            gm = cal.get(Calendar.MONTH) + 1,
            gd = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun buildCashflowPieSlices(
        summary: FinancialSummary,
        payments: List<PaymentReceiptEntity>
    ): List<FundPieSlice> {
        val approvedIncome = summary.totalApprovedIncome.coerceAtLeast(0L)
        val totalExpenses = summary.totalExpenses.coerceAtLeast(0L)
        val pendingIncome = payments
            .filter { it.status.uppercase().contains("PENDING") }
            .sumOf { it.amount.coerceAtLeast(0L) }

        val raw = buildList {
            if (approvedIncome > 0L) {
                add(Triple("INCOME", "درآمد تأییدشده", approvedIncome to FundPieColorToken.INCOME))
            }
            if (totalExpenses > 0L) {
                add(Triple("EXPENSE", "هزینه‌های ثبت‌شده", totalExpenses to FundPieColorToken.EXPENSE))
            }
            if (pendingIncome > 0L) {
                add(Triple("PENDING", "در انتظار تأیید", pendingIncome to FundPieColorToken.PENDING))
            }
        }

        val total = raw.sumOf { it.third.first }
        if (total <= 0L) return emptyList()

        return raw.map { (key, label, valuePair) ->
            val (amount, token) = valuePair
            FundPieSlice(
                key = key,
                label = label,
                amount = amount,
                percentage = (amount.toFloat() / total.toFloat()) * 100f,
                colorToken = token
            )
        }
    }

    fun buildExpenseCategoryPieSlices(expenses: List<ExpenseEntity>): List<FundPieSlice> {
        val grouped = expenses
            .filter { it.amount > 0L }
            .groupBy { normalizeCategory(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }

        val total = grouped.sumOf { it.value }
        if (total <= 0L) return emptyList()

        return grouped.map { (catKey, amount) ->
            FundPieSlice(
                key = catKey,
                label = expenseCategoryPersianLabel(catKey),
                amount = amount,
                percentage = (amount.toFloat() / total.toFloat()) * 100f,
                colorToken = categoryColorToken(catKey)
            )
        }
    }

    fun buildMonthlyIncomeVsExpense(
        payments: List<PaymentReceiptEntity>,
        expenses: List<ExpenseEntity>,
        referenceJalali: PersianDateUtil.JalaliDate = currentJalaliDate()
    ): List<MonthlyFundComparisonItem> {
        data class MonthSlot(
            val index: Int,
            val year: Int,
            val month: Int,
            val name: String,
            val label: String,
            val isCurrent: Boolean
        )

        val slots = (5 downTo 0).mapIndexed { slotIndex, offset ->
            var jm = referenceJalali.month - offset
            var jy = referenceJalali.year
            while (jm <= 0) {
                jm += 12
                jy -= 1
            }
            val name = jalaliMonthNames[jm - 1]
            val yearStr = PersianDateUtil.toPersianDigits(jy.toString())
            val isCurrent = (offset == 0)
            val label = if (isCurrent) "$name $yearStr (جاری)" else "$name $yearStr"
            MonthSlot(slotIndex, jy, jm, name, label, isCurrent)
        }

        val slotByYearMonth = slots.associateBy { it.year to it.month }
        val fallbackMonth = slots.last()

        val incomeBySlot = LongArray(slots.size)
        val pendingBySlot = LongArray(slots.size)
        val expenseBySlot = LongArray(slots.size)

        payments.forEach { p ->
            val rawDate = p.paymentDate.ifBlank { p.dateTime }
            val parsed = parseJalaliYearMonth(rawDate)
            val targetSlot = when {
                parsed != null -> slotByYearMonth[parsed]
                else -> slots.firstOrNull { !it.isCurrent && p.note.contains(it.name) } ?: fallbackMonth
            } ?: return@forEach

            val statusUpper = p.status.uppercase()
            when {
                statusUpper.contains("APPROV") -> incomeBySlot[targetSlot.index] += p.amount.coerceAtLeast(0L)
                statusUpper.contains("PENDING") -> pendingBySlot[targetSlot.index] += p.amount.coerceAtLeast(0L)
            }
        }

        expenses.forEach { exp ->
            val parsed = parseJalaliYearMonth(exp.date)
            val targetSlot = when {
                parsed != null -> slotByYearMonth[parsed]
                else -> slots.firstOrNull { !it.isCurrent && exp.title.contains(it.name) } ?: fallbackMonth
            } ?: return@forEach

            expenseBySlot[targetSlot.index] += exp.amount.coerceAtLeast(0L)
        }

        return slots.map { slot ->
            MonthlyFundComparisonItem(
                monthIndex = slot.index,
                monthName = slot.name,
                yearMonthLabel = slot.label,
                incomeAmount = incomeBySlot[slot.index],
                expenseAmount = expenseBySlot[slot.index],
                pendingIncomeAmount = pendingBySlot[slot.index],
                isCurrentMonth = slot.isCurrent
            )
        }
    }

    internal fun parseJalaliYearMonth(rawDate: String): Pair<Int, Int>? {
        val ascii = toAsciiDigits(rawDate).trim()
        if (ascii.isBlank()) return null
        val match = Regex("""(\d{4})[/-](\d{1,2})""").find(ascii) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return year to month
    }

    private fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun normalizeCategory(category: String): String = when (category.trim().uppercase()) {
        "ELEVATOR" -> "ELEVATOR"
        "CLEANING" -> "CLEANING"
        "UTILITIES" -> "UTILITIES"
        "FACILITIES" -> "FACILITIES"
        "SECURITY" -> "SECURITY"
        else -> "OTHER"
    }

    private fun expenseCategoryPersianLabel(category: String): String = when (category) {
        "ELEVATOR" -> "آسانسور"
        "CLEANING" -> "نظافت"
        "UTILITIES" -> "قبوض"
        "FACILITIES" -> "تأسیسات"
        "SECURITY" -> "حفاظت"
        else -> "سایر"
    }

    private fun categoryColorToken(category: String): FundPieColorToken = when (category) {
        "ELEVATOR" -> FundPieColorToken.CATEGORY_ELEVATOR
        "CLEANING" -> FundPieColorToken.CATEGORY_CLEANING
        "UTILITIES" -> FundPieColorToken.CATEGORY_UTILITIES
        "FACILITIES" -> FundPieColorToken.CATEGORY_FACILITIES
        "SECURITY" -> FundPieColorToken.CATEGORY_SECURITY
        else -> FundPieColorToken.CATEGORY_OTHER
    }
}
