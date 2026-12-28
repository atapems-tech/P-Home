package com.example.util

import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.util.PersianDateUtil.JalaliDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class ShamsiRangePreset(val label: String) {
    ALL("همه"),
    THIS_MONTH("ماه جاری"),
    LAST_MONTH("ماه قبل"),
    LAST_3_MONTHS("۳ ماه اخیر"),
    LAST_6_MONTHS("۶ ماه اخیر"),
    THIS_YEAR("امسال"),
    CUSTOM("بازه دلخواه")
}

data class ShamsiDateRange(
    val preset: ShamsiRangePreset,
    val startDate: JalaliDate?,
    val endDate: JalaliDate?
) {
    val isUnbounded: Boolean get() = startDate == null || endDate == null

    fun displayLabel(): String = when {
        preset == ShamsiRangePreset.ALL || startDate == null || endDate == null -> "همه تاریخ‌ها"
        else -> "از ${PersianDateUtil.formatJalaliDate(startDate)} تا ${PersianDateUtil.formatJalaliDate(endDate)}"
    }

    fun shortLabel(): String = when (preset) {
        ShamsiRangePreset.CUSTOM -> displayLabel()
        ShamsiRangePreset.ALL -> "همه تاریخ‌ها"
        else -> "${preset.label} (${displayLabel()})"
    }

    fun contains(date: JalaliDate): Boolean {
        val s = startDate ?: return true
        val e = endDate ?: return true
        val key = date.toSortKey()
        return key in s.toSortKey()..e.toSortKey()
    }

    companion object {
        fun forPreset(
            preset: ShamsiRangePreset,
            today: JalaliDate = PersianDateUtil.currentJalaliDate(),
            customStart: JalaliDate? = null,
            customEnd: JalaliDate? = null
        ): ShamsiDateRange {
            return when (preset) {
                ShamsiRangePreset.ALL -> ShamsiDateRange(ShamsiRangePreset.ALL, null, null)
                ShamsiRangePreset.THIS_MONTH -> {
                    val start = JalaliDate(today.year, today.month, 1)
                    val end = JalaliDate(today.year, today.month, PersianDateUtil.daysInJalaliMonth(today.year, today.month))
                    ShamsiDateRange(preset, start, end)
                }
                ShamsiRangePreset.LAST_MONTH -> {
                    val prev = shiftJalaliMonth(today.year, today.month, -1)
                    val start = JalaliDate(prev.first, prev.second, 1)
                    val end = JalaliDate(prev.first, prev.second, PersianDateUtil.daysInJalaliMonth(prev.first, prev.second))
                    ShamsiDateRange(preset, start, end)
                }
                ShamsiRangePreset.LAST_3_MONTHS -> {
                    val startYm = shiftJalaliMonth(today.year, today.month, -2)
                    val start = JalaliDate(startYm.first, startYm.second, 1)
                    val end = JalaliDate(today.year, today.month, PersianDateUtil.daysInJalaliMonth(today.year, today.month))
                    ShamsiDateRange(preset, start, end)
                }
                ShamsiRangePreset.LAST_6_MONTHS -> {
                    val startYm = shiftJalaliMonth(today.year, today.month, -5)
                    val start = JalaliDate(startYm.first, startYm.second, 1)
                    val end = JalaliDate(today.year, today.month, PersianDateUtil.daysInJalaliMonth(today.year, today.month))
                    ShamsiDateRange(preset, start, end)
                }
                ShamsiRangePreset.THIS_YEAR -> {
                    val start = JalaliDate(today.year, 1, 1)
                    val end = JalaliDate(today.year, 12, PersianDateUtil.daysInJalaliMonth(today.year, 12))
                    ShamsiDateRange(preset, start, end)
                }
                ShamsiRangePreset.CUSTOM -> {
                    val rawStart = customStart ?: JalaliDate(today.year, today.month, 1)
                    val rawEnd = customEnd ?: today
                    val (orderedStart, orderedEnd) = if (rawStart.toSortKey() <= rawEnd.toSortKey()) {
                        rawStart to rawEnd
                    } else {
                        rawEnd to rawStart
                    }
                    ShamsiDateRange(ShamsiRangePreset.CUSTOM, orderedStart, orderedEnd)
                }
            }
        }
    }
}

data class ComparativePeriodBucket(
    val key: String,
    val shortLabel: String,
    val fullLabel: String,
    val expectedCharge: Long,
    val collectedCharge: Long,
    val pendingCharge: Long,
    val expenseAmount: Long,
    val approvedPaymentsCount: Int,
    val expensesCount: Int
) {
    val netBalance: Long get() = collectedCharge - expenseAmount
    val collectionRatePercent: Float
        get() = if (expectedCharge > 0L) (collectedCharge.toFloat() / expectedCharge.toFloat() * 100f).coerceIn(0f, 150f) else 0f
}

data class CategoryComparisonItem(
    val categoryCode: String,
    val categoryLabel: String,
    val currentAmount: Long,
    val previousAmount: Long,
    val sharePercent: Float,
    val itemCount: Int
) {
    val deltaAmount: Long get() = currentAmount - previousAmount
    val deltaPercent: Float?
        get() = when {
            previousAmount > 0L -> ((currentAmount - previousAmount).toFloat() / previousAmount.toFloat()) * 100f
            currentAmount > 0L -> 100f
            else -> null
        }
}

data class RangeFinancialMetrics(
    val monthsCovered: Int,
    val approvedIncome: Long,
    val pendingIncome: Long,
    val rejectedIncome: Long,
    val totalExpenses: Long,
    val expectedChargeTotal: Long,
    val totalOutstandingDebt: Long,
    val previousApprovedIncome: Long?,
    val previousTotalExpenses: Long?,
    val approvedCount: Int,
    val pendingCount: Int,
    val rejectedCount: Int,
    val expenseCount: Int,
    val settledUnitsCount: Int,
    val debtorUnitsCount: Int,
    val topExpenseCategoryLabel: String
) {
    val netBalance: Long get() = approvedIncome - totalExpenses
    val unpaidChargeGap: Long get() = (expectedChargeTotal - approvedIncome - pendingIncome).coerceAtLeast(0L)
    val collectionRatePercent: Float
        get() = if (expectedChargeTotal > 0L) (approvedIncome.toFloat() / expectedChargeTotal.toFloat() * 100f).coerceIn(0f, 999f) else 0f
    val averageExpense: Long get() = if (expenseCount > 0) totalExpenses / expenseCount else 0L
    val incomeDeltaPercent: Float?
        get() = previousApprovedIncome?.let { prev ->
            if (prev > 0L) ((approvedIncome - prev).toFloat() / prev.toFloat()) * 100f else null
        }
    val expenseDeltaPercent: Float?
        get() = previousTotalExpenses?.let { prev ->
            if (prev > 0L) ((totalExpenses - prev).toFloat() / prev.toFloat()) * 100f else null
        }
}

data class UnitRangeReportRow(
    val unit: UnitEntity,
    val expectedChargeInRange: Long,
    val paidInRange: Long,
    val pendingInRange: Long,
    val remainingInRange: Long
)

fun JalaliDate.toSortKey(): Int = year * 10000 + month * 100 + day

fun shiftJalaliMonth(year: Int, month: Int, deltaMonths: Int): Pair<Int, Int> {
    val totalMonths = year * 12 + (month - 1) + deltaMonths
    val newYear = totalMonths / 12
    val newMonth = (totalMonths % 12) + 1
    return if (newMonth <= 0) (newYear - 1) to (newMonth + 12) else newYear to newMonth
}

object FinancialRangeAnalytics {

    fun resolveExpenseDate(expense: ExpenseEntity): JalaliDate {
        return PersianDateUtil.parseJalaliDate(expense.date)
            ?: PersianDateUtil.currentJalaliDate(expense.createdTimestamp)
    }

    fun resolvePaymentDate(payment: PaymentReceiptEntity): JalaliDate {
        val raw = payment.paymentDate.ifBlank { payment.dateTime }
        return PersianDateUtil.parseJalaliDate(raw)
            ?: PersianDateUtil.parseJalaliDate(payment.dateTime)
            ?: PersianDateUtil.currentJalaliDate(payment.createdTimestamp)
    }

    fun filterExpenses(expenses: List<ExpenseEntity>, range: ShamsiDateRange): List<ExpenseEntity> {
        if (range.isUnbounded) return expenses
        return expenses.filter { range.contains(resolveExpenseDate(it)) }
    }

    fun filterPayments(payments: List<PaymentReceiptEntity>, range: ShamsiDateRange): List<PaymentReceiptEntity> {
        if (range.isUnbounded) return payments
        return payments.filter { range.contains(resolvePaymentDate(it)) }
    }

    fun previousEquivalentRange(range: ShamsiDateRange): ShamsiDateRange? {
        val s = range.startDate ?: return null
        val e = range.endDate ?: return null
        return when (range.preset) {
            ShamsiRangePreset.ALL -> null
            ShamsiRangePreset.THIS_MONTH,
            ShamsiRangePreset.LAST_MONTH,
            ShamsiRangePreset.LAST_3_MONTHS,
            ShamsiRangePreset.LAST_6_MONTHS,
            ShamsiRangePreset.THIS_YEAR -> {
                val monthSpan = countMonthSpan(s, e)
                val prevStartYm = shiftJalaliMonth(s.year, s.month, -monthSpan)
                val prevEndYm = shiftJalaliMonth(e.year, e.month, -monthSpan)
                ShamsiDateRange(
                    preset = ShamsiRangePreset.CUSTOM,
                    startDate = JalaliDate(prevStartYm.first, prevStartYm.second, 1),
                    endDate = JalaliDate(
                        prevEndYm.first,
                        prevEndYm.second,
                        PersianDateUtil.daysInJalaliMonth(prevEndYm.first, prevEndYm.second)
                    )
                )
            }
            ShamsiRangePreset.CUSTOM -> {
                val days = jalaliDaysBetweenInclusive(s, e).coerceAtLeast(1)
                val prevEnd = PersianDateUtil.addDaysToJalali(s, -1)
                val prevStart = PersianDateUtil.addDaysToJalali(prevEnd, -(days - 1))
                ShamsiDateRange(ShamsiRangePreset.CUSTOM, prevStart, prevEnd)
            }
        }
    }

    fun countMonthsCovered(
        range: ShamsiDateRange,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        today: JalaliDate = PersianDateUtil.currentJalaliDate()
    ): Int {
        val s = range.startDate
        val e = range.endDate
        if (s != null && e != null) {
            return countMonthSpan(s, e).coerceAtLeast(1)
        }
        val allDates = buildList {
            expenses.forEach { add(resolveExpenseDate(it)) }
            payments.forEach { add(resolvePaymentDate(it)) }
        }
        if (allDates.isEmpty()) return 1
        val minDate = allDates.minBy { it.toSortKey() }
        val maxDate = maxOf(allDates.maxBy { it.toSortKey() }, today, compareBy { it.toSortKey() })
        return countMonthSpan(minDate, maxDate).coerceIn(1, 24)
    }

    fun computeMetrics(
        allExpenses: List<ExpenseEntity>,
        allPayments: List<PaymentReceiptEntity>,
        units: List<UnitEntity>,
        range: ShamsiDateRange,
        monthlyExpectedChargeTotal: Long,
        today: JalaliDate = PersianDateUtil.currentJalaliDate()
    ): RangeFinancialMetrics {
        val filteredExpenses = filterExpenses(allExpenses, range)
        val filteredPayments = filterPayments(allPayments, range)

        val approved = filteredPayments.filter { it.status.uppercase().contains("APPROV") }
        val pending = filteredPayments.filter { it.status.uppercase().contains("PENDING") }
        val rejected = filteredPayments.filter { it.status.uppercase().contains("REJECT") }

        val approvedIncome = approved.sumOf { it.amount.coerceAtLeast(0L) }
        val pendingIncome = pending.sumOf { it.amount.coerceAtLeast(0L) }
        val rejectedIncome = rejected.sumOf { it.amount.coerceAtLeast(0L) }
        val totalExpenses = filteredExpenses.sumOf { it.amount.coerceAtLeast(0L) }

        val monthsCovered = countMonthsCovered(range, filteredExpenses, filteredPayments, today)
        val expectedChargeTotal = (monthlyExpectedChargeTotal.coerceAtLeast(0L)) * monthsCovered

        val prevRange = previousEquivalentRange(range)
        val prevIncome = prevRange?.let { pr ->
            filterPayments(allPayments, pr)
                .filter { it.status.uppercase().contains("APPROV") }
                .sumOf { it.amount.coerceAtLeast(0L) }
        }
        val prevExpenses = prevRange?.let { pr ->
            filterExpenses(allExpenses, pr).sumOf { it.amount.coerceAtLeast(0L) }
        }

        val topCat = filteredExpenses
            .groupBy { normalizeExpenseCategory(it.category) }
            .maxByOrNull { (_, list) -> list.sumOf { it.amount } }
            ?.key
            ?.let { expenseCategoryLabel(it) }
            ?: "ثبت نشده"

        val debtorCount = units.count { it.currentDebt > 0L }
        val settledCount = units.count { it.currentDebt <= 0L }

        return RangeFinancialMetrics(
            monthsCovered = monthsCovered,
            approvedIncome = approvedIncome,
            pendingIncome = pendingIncome,
            rejectedIncome = rejectedIncome,
            totalExpenses = totalExpenses,
            expectedChargeTotal = expectedChargeTotal,
            totalOutstandingDebt = units.filter { it.currentDebt > 0L }.sumOf { it.currentDebt },
            previousApprovedIncome = prevIncome,
            previousTotalExpenses = prevExpenses,
            approvedCount = approved.size,
            pendingCount = pending.size,
            rejectedCount = rejected.size,
            expenseCount = filteredExpenses.size,
            settledUnitsCount = settledCount,
            debtorUnitsCount = debtorCount,
            topExpenseCategoryLabel = topCat
        )
    }

    fun buildComparativeBuckets(
        allExpenses: List<ExpenseEntity>,
        allPayments: List<PaymentReceiptEntity>,
        range: ShamsiDateRange,
        monthlyExpectedChargeTotal: Long,
        today: JalaliDate = PersianDateUtil.currentJalaliDate()
    ): List<ComparativePeriodBucket> {
        val filteredExpenses = filterExpenses(allExpenses, range)
        val filteredPayments = filterPayments(allPayments, range)

        val effectiveStart = range.startDate
        val effectiveEnd = range.endDate
        if (effectiveStart != null && effectiveEnd != null &&
            effectiveStart.year == effectiveEnd.year && effectiveStart.month == effectiveEnd.month
        ) {
            return buildWeeklyBucketsForMonth(
                year = effectiveStart.year,
                month = effectiveStart.month,
                startDay = effectiveStart.day,
                endDay = effectiveEnd.day,
                expenses = filteredExpenses,
                payments = filteredPayments,
                monthlyExpectedChargeTotal = monthlyExpectedChargeTotal
            )
        }

        val monthPairs = resolveMonthPairs(range, filteredExpenses, filteredPayments, today)
        val expensesByYm = filteredExpenses.groupBy {
            val d = resolveExpenseDate(it)
            d.year to d.month
        }
        val paymentsByYm = filteredPayments.groupBy {
            val d = resolvePaymentDate(it)
            d.year to d.month
        }

        return monthPairs.map { (y, m) ->
            val ymExpenses = expensesByYm[y to m].orEmpty()
            val ymPayments = paymentsByYm[y to m].orEmpty()
            val approved = ymPayments.filter { it.status.uppercase().contains("APPROV") }
            val pending = ymPayments.filter { it.status.uppercase().contains("PENDING") }
            val mName = PersianDateUtil.jalaliMonthName(m)
            val yStr = PersianDateUtil.formatInt(y)
            ComparativePeriodBucket(
                key = "$y-$m",
                shortLabel = mName,
                fullLabel = "$mName $yStr",
                expectedCharge = monthlyExpectedChargeTotal.coerceAtLeast(0L),
                collectedCharge = approved.sumOf { it.amount.coerceAtLeast(0L) },
                pendingCharge = pending.sumOf { it.amount.coerceAtLeast(0L) },
                expenseAmount = ymExpenses.sumOf { it.amount.coerceAtLeast(0L) },
                approvedPaymentsCount = approved.size,
                expensesCount = ymExpenses.size
            )
        }
    }

    private fun buildWeeklyBucketsForMonth(
        year: Int,
        month: Int,
        startDay: Int,
        endDay: Int,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        monthlyExpectedChargeTotal: Long
    ): List<ComparativePeriodBucket> {
        val maxDay = PersianDateUtil.daysInJalaliMonth(year, month)
        val weekRanges = listOf(1..7, 8..14, 15..21, 22..maxDay)
            .filter { it.last >= startDay && it.first <= endDay }
        val activeWeeks = weekRanges.ifEmpty { listOf(startDay..endDay) }
        val monthName = PersianDateUtil.jalaliMonthName(month)
        val weeklyExpected = if (activeWeeks.isNotEmpty()) monthlyExpectedChargeTotal / activeWeeks.size else 0L

        return activeWeeks.mapIndexed { idx, daysRange ->
            val weekExpenses = expenses.filter { resolveExpenseDate(it).day in daysRange }
            val weekPayments = payments.filter { resolvePaymentDate(it).day in daysRange }
            val approved = weekPayments.filter { it.status.uppercase().contains("APPROV") }
            val pending = weekPayments.filter { it.status.uppercase().contains("PENDING") }
            val weekTitle = "هفته ${PersianDateUtil.formatInt(idx + 1)}"
            val fullTitle = "$weekTitle $monthName (${PersianDateUtil.formatInt(daysRange.first)} تا ${PersianDateUtil.formatInt(daysRange.last)})"
            ComparativePeriodBucket(
                key = "$year-$month-w${idx + 1}",
                shortLabel = weekTitle,
                fullLabel = fullTitle,
                expectedCharge = weeklyExpected.coerceAtLeast(0L),
                collectedCharge = approved.sumOf { it.amount.coerceAtLeast(0L) },
                pendingCharge = pending.sumOf { it.amount.coerceAtLeast(0L) },
                expenseAmount = weekExpenses.sumOf { it.amount.coerceAtLeast(0L) },
                approvedPaymentsCount = approved.size,
                expensesCount = weekExpenses.size
            )
        }
    }

    private fun resolveMonthPairs(
        range: ShamsiDateRange,
        filteredExpenses: List<ExpenseEntity>,
        filteredPayments: List<PaymentReceiptEntity>,
        today: JalaliDate
    ): List<Pair<Int, Int>> {
        val start = range.startDate
        val end = range.endDate
        val (sYm, eYm) = if (start != null && end != null) {
            (start.year to start.month) to (end.year to end.month)
        } else {
            val allDates = buildList {
                filteredExpenses.forEach { add(resolveExpenseDate(it)) }
                filteredPayments.forEach { add(resolvePaymentDate(it)) }
            }
            if (allDates.isEmpty()) {
                shiftJalaliMonth(today.year, today.month, -5) to (today.year to today.month)
            } else {
                val minDate = allDates.minBy { it.toSortKey() }
                val maxDate = maxOf(allDates.maxBy { it.toSortKey() }, today, compareBy { it.toSortKey() })
                val span = countMonthSpan(minDate, maxDate)
                if (span < 3) {
                    shiftJalaliMonth(maxDate.year, maxDate.month, -5) to (maxDate.year to maxDate.month)
                } else {
                    (minDate.year to minDate.month) to (maxDate.year to maxDate.month)
                }
            }
        }

        val out = mutableListOf<Pair<Int, Int>>()
        var cur = sYm
        var safety = 0
        while (safety < 24 && (cur.first < eYm.first || (cur.first == eYm.first && cur.second <= eYm.second))) {
            out.add(cur)
            cur = shiftJalaliMonth(cur.first, cur.second, 1)
            safety++
        }
        return if (out.isEmpty()) listOf(today.year to today.month) else out
    }

    fun buildCategoryComparisons(
        allExpenses: List<ExpenseEntity>,
        range: ShamsiDateRange
    ): List<CategoryComparisonItem> {
        val currentList = filterExpenses(allExpenses, range).filter { it.amount > 0L }
        val prevRange = previousEquivalentRange(range)
        val prevList = prevRange?.let { filterExpenses(allExpenses, it).filter { exp -> exp.amount > 0L } }.orEmpty()

        val curGrouped = currentList.groupBy { normalizeExpenseCategory(it.category) }
        val prevGrouped = prevList.groupBy { normalizeExpenseCategory(it.category) }
        val totalCurrent = currentList.sumOf { it.amount }

        val keys = (curGrouped.keys + prevGrouped.keys).distinct()
        return keys.map { code ->
            val curItems = curGrouped[code].orEmpty()
            val curAmount = curItems.sumOf { it.amount }
            val prevAmount = prevGrouped[code].orEmpty().sumOf { it.amount }
            val share = if (totalCurrent > 0L) (curAmount.toFloat() / totalCurrent.toFloat()) * 100f else 0f
            CategoryComparisonItem(
                categoryCode = code,
                categoryLabel = expenseCategoryLabel(code),
                currentAmount = curAmount,
                previousAmount = prevAmount,
                sharePercent = share,
                itemCount = curItems.size
            )
        }
            .filter { it.currentAmount > 0L || it.previousAmount > 0L }
            .sortedByDescending { it.currentAmount }
    }

    fun buildUnitRangeRows(
        units: List<UnitEntity>,
        filteredPayments: List<PaymentReceiptEntity>,
        calculateMonthlyCharge: (UnitEntity) -> Long,
        monthsCovered: Int
    ): List<UnitRangeReportRow> {
        val safeMonths = monthsCovered.coerceAtLeast(1)
        val payByUnit = filteredPayments.groupBy { it.unitId }
        return units.sortedBy { it.unitNumber }.map { unit ->
            val expected = (calculateMonthlyCharge(unit).coerceAtLeast(0L)) * safeMonths
            val list = payByUnit[unit.id].orEmpty()
            val paid = list.filter { it.status.uppercase().contains("APPROV") }.sumOf { it.amount.coerceAtLeast(0L) }
            val pending = list.filter { it.status.uppercase().contains("PENDING") }.sumOf { it.amount.coerceAtLeast(0L) }
            val remaining = (expected - paid).coerceAtLeast(0L)
            UnitRangeReportRow(
                unit = unit,
                expectedChargeInRange = expected,
                paidInRange = paid,
                pendingInRange = pending,
                remainingInRange = remaining
            )
        }
    }

    fun formatPercentPersian(value: Float): String =
        "${PersianDateUtil.formatInt(value.roundToInt())}٪"

    fun formatSignedDeltaPercent(value: Float): String {
        val rounded = abs(value).roundToInt()
        val prefix = if (value > 0f) "+" else if (value < 0f) "-" else ""
        return PersianDateUtil.toPersianDigits("$prefix$rounded٪")
    }

    fun normalizeExpenseCategory(category: String): String = when (category.trim().uppercase()) {
        "ELEVATOR" -> "ELEVATOR"
        "CLEANING" -> "CLEANING"
        "UTILITIES" -> "UTILITIES"
        "FACILITIES" -> "FACILITIES"
        "SECURITY" -> "SECURITY"
        else -> "OTHER"
    }

    fun expenseCategoryLabel(category: String): String = when (normalizeExpenseCategory(category)) {
        "ELEVATOR" -> "آسانسور"
        "CLEANING" -> "نظافت"
        "UTILITIES" -> "قبوض"
        "FACILITIES" -> "تأسیسات"
        "SECURITY" -> "حفاظت"
        else -> "سایر"
    }

    private fun countMonthSpan(start: JalaliDate, end: JalaliDate): Int {
        val sIdx = start.year * 12 + start.month
        val eIdx = end.year * 12 + end.month
        return max(1, eIdx - sIdx + 1)
    }

    private fun jalaliDaysBetweenInclusive(start: JalaliDate, end: JalaliDate): Int {
        val (sy, sm, sd) = PersianDateUtil.jalaliToGregorian(start.year, start.month, start.day)
        val (ey, em, ed) = PersianDateUtil.jalaliToGregorian(end.year, end.month, end.day)
        val calStart = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tehran")).apply {
            clear(); set(sy, sm - 1, sd, 12, 0, 0)
        }
        val calEnd = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Tehran")).apply {
            clear(); set(ey, em - 1, ed, 12, 0, 0)
        }
        val diffMs = calEnd.timeInMillis - calStart.timeInMillis
        return (diffMs / 86_400_000L).toInt() + 1
    }
}
