package com.example.util

import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.util.PersianDateUtil.JalaliDate

enum class TechnicianSettlementFilter(val persianLabel: String) {
    ALL("همه"),
    PENDING("در انتظار تسویه"),
    SETTLED("تسویه‌شده")
}

data class TechnicianMonthlyPoint(
    val monthKey: String,
    val shortLabel: String,
    val fullLabel: String,
    val year: Int,
    val month: Int,
    val totalAmount: Long,
    val paidAmount: Long,
    val pendingAmount: Long,
    val jobsCount: Int
)

data class TechnicianSettlementRow(
    val key: String,
    val technician: TechnicianEntity?,
    val displayName: String,
    val companyName: String,
    val phoneNumber: String,
    val completedOrders: List<RepairOrderEntity>,
    val paidOrders: List<RepairOrderEntity>,
    val pendingOrders: List<RepairOrderEntity>,
    val totalAmount: Long,
    val paidAmount: Long,
    val pendingAmount: Long,
    val averagePerJob: Long,
    val categoryBreakdown: List<TechnicianCategoryEarning>,
    val monthlyBreakdown: List<TechnicianMonthlyPoint>,
    val lastJobDateJalali: String
) {
    val isFullySettled: Boolean get() = completedOrders.isNotEmpty() && pendingAmount == 0L
    val settlementRatePercent: Float
        get() = if (totalAmount > 0L) (paidAmount.toFloat() / totalAmount.toFloat() * 100f).coerceIn(0f, 100f) else 0f
}

data class TechnicianSettlementReport(
    val range: ShamsiDateRange,
    val rows: List<TechnicianSettlementRow>,
    val monthlySeries: List<TechnicianMonthlyPoint>,
    val totalAmount: Long,
    val totalPaidAmount: Long,
    val totalPendingAmount: Long,
    val totalJobsCount: Int,
    val pendingOrdersCount: Int,
    val settledTechniciansCount: Int,
    val pendingTechniciansCount: Int,
    val topEarner: TechnicianSettlementRow?
) {
    val settlementRatePercent: Float
        get() = if (totalAmount > 0L) (totalPaidAmount.toFloat() / totalAmount.toFloat() * 100f).coerceIn(0f, 100f) else 0f
}

/**
 * موتور محاسبه و گزارش‌گیری درآمد ماهانه و صورت‌حساب تسویه مالی تکنسین‌ها و سرویس‌کاران
 * بر اساس بازه زمانی شمسی برای بخش حسابداری مدیریت.
 */
object TechnicianSettlementAnalytics {

    private const val UTF8_BOM = "\uFEFF"

    fun effectiveOrderAmount(order: RepairOrderEntity): Long =
        if (order.finalCost > 0L) order.finalCost else order.estimatedCost

    fun isOrderSettled(order: RepairOrderEntity): Boolean =
        order.status == RepairOrderStatus.PAID || order.isPaidFromFund || order.expenseId != null

    fun resolveOrderJalaliDate(
        order: RepairOrderEntity,
        today: JalaliDate = PersianDateUtil.currentJalaliDate()
    ): JalaliDate {
        PersianDateUtil.parseJalaliDate(order.scheduledDate)?.let { return it }
        val ts = order.completedTimestamp?.takeIf { it > 0L }
            ?: order.updatedTimestamp.takeIf { it > 0L }
            ?: order.updatedAt.takeIf { it > 0L }
            ?: order.createdTimestamp.takeIf { it > 0L }
        return if (ts != null) PersianDateUtil.currentJalaliDate(ts) else today
    }

    fun buildReport(
        technicians: List<TechnicianEntity>,
        allOrders: List<RepairOrderEntity>,
        range: ShamsiDateRange,
        filter: TechnicianSettlementFilter = TechnicianSettlementFilter.ALL,
        searchQuery: String = "",
        today: JalaliDate = PersianDateUtil.currentJalaliDate()
    ): TechnicianSettlementReport {
        val eligibleOrders = allOrders.filter { order ->
            order.status in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID) &&
                range.contains(resolveOrderJalaliDate(order, today))
        }

        val grouped = linkedMapOf<String, Pair<TechnicianEntity?, MutableList<RepairOrderEntity>>>()
        val techById = mutableMapOf<String, TechnicianEntity>()
        val techByPhone = mutableMapOf<String, TechnicianEntity>()
        val techByName = mutableMapOf<String, TechnicianEntity>()
        technicians.forEach { tech ->
            if (tech.id.isNotBlank()) techById[tech.id] = tech
            val phone = cleanPhone(tech.phoneNumber)
            if (phone.length >= 8) techByPhone[phone] = tech
            if (tech.fullName.isNotBlank()) techByName[tech.fullName.trim().lowercase()] = tech
        }

        eligibleOrders.forEach { order ->
            val orderPhone = cleanPhone(order.technicianPhone)
            val orderName = order.technicianName.trim()
            val matchedTech = (if (order.technicianId.isNotBlank()) techById[order.technicianId] else null)
                ?: (if (orderPhone.length >= 8) techByPhone[orderPhone] else null)
                ?: (if (orderName.isNotBlank()) techByName[orderName.lowercase()] else null)

            val bucketKey = when {
                matchedTech != null -> "tech_${matchedTech.id}"
                order.technicianId.isNotBlank() -> "ext_id_${order.technicianId}"
                orderPhone.length >= 8 -> "ext_phone_$orderPhone"
                orderName.isNotBlank() -> "ext_name_${orderName.lowercase()}"
                order.vendorCompany.isNotBlank() -> "ext_company_${order.vendorCompany.trim().lowercase()}"
                else -> "ext_unassigned"
            }
            val existing = grouped[bucketKey]
            if (existing == null) {
                grouped[bucketKey] = matchedTech to mutableListOf(order)
            } else {
                existing.second.add(order)
            }
        }

        val allRows = grouped.map { (key, pair) ->
            val (tech, orders) = pair
            val sortedOrders = orders.sortedByDescending { resolveOrderJalaliDate(it, today).toSortKey() }
            val paidOrders = sortedOrders.filter { isOrderSettled(it) }
            val pendingOrders = sortedOrders.filterNot { isOrderSettled(it) }
            val total = sortedOrders.sumOf(::effectiveOrderAmount)
            val paid = paidOrders.sumOf(::effectiveOrderAmount)
            val pending = (total - paid).coerceAtLeast(0L)
            val avg = if (sortedOrders.isNotEmpty()) total / sortedOrders.size else 0L

            val displayName = when {
                tech != null && tech.fullName.isNotBlank() -> tech.fullName
                sortedOrders.firstOrNull { it.technicianName.isNotBlank() } != null ->
                    sortedOrders.first { it.technicianName.isNotBlank() }.technicianName.trim()
                sortedOrders.firstOrNull { it.vendorCompany.isNotBlank() } != null ->
                    sortedOrders.first { it.vendorCompany.isNotBlank() }.vendorCompany.trim()
                else -> "سرویس‌کار نامشخص"
            }
            val companyName = tech?.companyName?.takeIf { it.isNotBlank() }
                ?: sortedOrders.firstOrNull { it.vendorCompany.isNotBlank() }?.vendorCompany.orEmpty()
            val phoneNumber = tech?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: sortedOrders.firstOrNull { it.technicianPhone.isNotBlank() }?.technicianPhone.orEmpty()

            val categories = sortedOrders
                .groupBy { it.serviceCategory.ifBlank { RepairServiceCategory.GENERAL } }
                .map { (cat, list) ->
                    TechnicianCategoryEarning(
                        category = cat,
                        label = RepairServiceCategory.persianLabel(cat),
                        amount = list.sumOf(::effectiveOrderAmount),
                        count = list.size
                    )
                }
                .sortedByDescending { it.amount }

            val monthly = buildMonthlySeries(sortedOrders, range, today)
            val lastDate = sortedOrders.firstOrNull()?.let { order ->
                PersianDateUtil.formatJalaliDate(resolveOrderJalaliDate(order, today))
            }.orEmpty()

            TechnicianSettlementRow(
                key = key,
                technician = tech,
                displayName = displayName,
                companyName = companyName,
                phoneNumber = phoneNumber,
                completedOrders = sortedOrders,
                paidOrders = paidOrders,
                pendingOrders = pendingOrders,
                totalAmount = total,
                paidAmount = paid,
                pendingAmount = pending,
                averagePerJob = avg,
                categoryBreakdown = categories,
                monthlyBreakdown = monthly,
                lastJobDateJalali = lastDate
            )
        }.sortedWith(
            compareByDescending<TechnicianSettlementRow> { it.pendingAmount }
                .thenByDescending { it.totalAmount }
                .thenBy { it.displayName }
        )

        val trimmedQuery = searchQuery.trim().lowercase()
        val latinQuery = PersianDateUtil.toLatinDigits(trimmedQuery)
        val filteredRows = allRows.filter { row ->
            val matchesStatus = when (filter) {
                TechnicianSettlementFilter.ALL -> true
                TechnicianSettlementFilter.PENDING -> row.pendingAmount > 0L || row.pendingOrders.isNotEmpty()
                TechnicianSettlementFilter.SETTLED -> row.isFullySettled
            }
            val matchesSearch = if (trimmedQuery.isEmpty()) {
                true
            } else {
                row.displayName.lowercase().contains(trimmedQuery) ||
                    row.companyName.lowercase().contains(trimmedQuery) ||
                    cleanPhone(row.phoneNumber).contains(latinQuery.filter { it.isDigit() }.ifBlank { "___none___" }) ||
                    row.completedOrders.any {
                        it.orderCode.lowercase().contains(trimmedQuery) ||
                            it.title.lowercase().contains(trimmedQuery)
                    }
            }
            matchesStatus && matchesSearch
        }

        val includedOrders = filteredRows.flatMap { it.completedOrders }
        val monthlySeries = buildMonthlySeries(includedOrders, range, today)

        return TechnicianSettlementReport(
            range = range,
            rows = filteredRows,
            monthlySeries = monthlySeries,
            totalAmount = filteredRows.sumOf { it.totalAmount },
            totalPaidAmount = filteredRows.sumOf { it.paidAmount },
            totalPendingAmount = filteredRows.sumOf { it.pendingAmount },
            totalJobsCount = filteredRows.sumOf { it.completedOrders.size },
            pendingOrdersCount = filteredRows.sumOf { it.pendingOrders.size },
            settledTechniciansCount = filteredRows.count { it.isFullySettled },
            pendingTechniciansCount = filteredRows.count { it.pendingOrders.isNotEmpty() },
            topEarner = filteredRows.maxByOrNull { it.totalAmount }?.takeIf { it.totalAmount > 0L }
        )
    }

    private fun buildMonthlySeries(
        orders: List<RepairOrderEntity>,
        range: ShamsiDateRange,
        today: JalaliDate
    ): List<TechnicianMonthlyPoint> {
        val groupedByYm = orders.groupBy { order ->
            val j = resolveOrderJalaliDate(order, today)
            j.year to j.month
        }

        val monthPairs: List<Pair<Int, Int>> = when {
            !range.isUnbounded && range.startDate != null && range.endDate != null -> {
                val startYm = range.startDate.year to range.startDate.month
                val endYm = range.endDate.year to range.endDate.month
                val result = mutableListOf<Pair<Int, Int>>()
                var cur = startYm
                var guard = 0
                while ((cur.first < endYm.first || (cur.first == endYm.first && cur.second <= endYm.second)) && guard < 24) {
                    result.add(cur)
                    cur = shiftMonth(cur.first, cur.second, 1)
                    guard++
                }
                if (result.isEmpty()) groupedByYm.keys.sortedBy { it.first * 12 + it.second } else result
            }
            groupedByYm.isNotEmpty() -> {
                groupedByYm.keys.sortedBy { it.first * 12 + it.second }.takeLast(12)
            }
            else -> emptyList()
        }

        return monthPairs.map { (year, month) ->
            val list = groupedByYm[year to month].orEmpty()
            val total = list.sumOf(::effectiveOrderAmount)
            val paid = list.filter(::isOrderSettled).sumOf(::effectiveOrderAmount)
            val pending = (total - paid).coerceAtLeast(0L)
            val mName = PersianDateUtil.jalaliMonthName(month)
            val monthKey = "%04d/%02d".format(year, month)
            TechnicianMonthlyPoint(
                monthKey = monthKey,
                shortLabel = if (range.preset == ShamsiRangePreset.THIS_YEAR || monthPairs.size > 6) mName.take(3) else mName,
                fullLabel = "$mName ${PersianDateUtil.toPersianDigits(year.toString())}",
                year = year,
                month = month,
                totalAmount = total,
                paidAmount = paid,
                pendingAmount = pending,
                jobsCount = list.size
            )
        }
    }

    private fun cleanPhone(raw: String): String =
        PersianDateUtil.toLatinDigits(raw).filter { it.isDigit() }

    private fun shiftMonth(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val total = year * 12 + (month - 1) + delta
        val newYear = total / 12
        val newMonth = (total % 12) + 1
        return newYear to newMonth
    }

    private fun escapeCsvCell(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        val safe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '@', '\t')) {
            "'$cleaned"
        } else cleaned
        return "\"${safe.replace("\"", "\"\"")}\""
    }

    private fun csvRow(vararg cells: Any?): String =
        cells.joinToString(",") { escapeCsvCell(it?.toString().orEmpty()) }

    fun buildSummaryCsv(
        report: TechnicianSettlementReport,
        buildingName: String
    ): String = buildString {
        append(UTF8_BOM)
        appendLine(
            csvRow(
                "ساختمان",
                "بازه گزارش شمسی",
                "نام تکنسین / سرویس‌کار",
                "شرکت / کارگاه",
                "شماره تماس",
                "تعداد کار تکمیل‌شده",
                "جمع کل (تومان)",
                "تسویه‌شده (تومان)",
                "در انتظار تسویه (تومان)",
                "میانگین هر کار (تومان)",
                "آخرین تاریخ شمسی",
                "وضعیت تسویه"
            )
        )
        val rangeText = report.range.displayLabel()
        report.rows.forEach { row ->
            val status = when {
                row.isFullySettled -> "تسویه‌شده"
                row.paidAmount > 0L -> "تسویه جزئی"
                else -> "در انتظار تسویه"
            }
            appendLine(
                csvRow(
                    buildingName,
                    rangeText,
                    row.displayName,
                    row.companyName,
                    row.phoneNumber,
                    row.completedOrders.size,
                    row.totalAmount,
                    row.paidAmount,
                    row.pendingAmount,
                    row.averagePerJob,
                    row.lastJobDateJalali,
                    status
                )
            )
        }
        appendLine(
            csvRow(
                buildingName,
                rangeText,
                "جمع کل",
                "",
                "",
                report.totalJobsCount,
                report.totalAmount,
                report.totalPaidAmount,
                report.totalPendingAmount,
                if (report.totalJobsCount > 0) report.totalAmount / report.totalJobsCount else 0L,
                PersianDateUtil.todayJalali(),
                "${report.settlementRatePercent.toInt()}% تسویه"
            )
        )
    }

    fun buildDetailedOrdersCsv(
        report: TechnicianSettlementReport,
        buildingName: String
    ): String = buildString {
        append(UTF8_BOM)
        appendLine(
            csvRow(
                "ساختمان",
                "کد سفارش",
                "نام تکنسین / سرویس‌کار",
                "شرکت / کارگاه",
                "عنوان کار",
                "حیطه تخصصی",
                "واحد",
                "تاریخ شمسی",
                "وضعیت تسویه",
                "مبلغ (تومان)",
                "قطعات مصرفی",
                "توضیحات مدیر"
            )
        )
        report.rows.forEach { row ->
            row.completedOrders.forEach { order ->
                val dateText = PersianDateUtil.formatJalaliDate(resolveOrderJalaliDate(order))
                val settledText = if (isOrderSettled(order)) "تسویه‌شده" else "در انتظار تسویه"
                appendLine(
                    csvRow(
                        buildingName,
                        order.orderCode,
                        row.displayName,
                        row.companyName,
                        order.title,
                        RepairServiceCategory.persianLabel(order.serviceCategory),
                        order.unitNumber,
                        dateText,
                        settledText,
                        effectiveOrderAmount(order),
                        order.partsSummary,
                        order.managerNote
                    )
                )
            }
        }
    }

    fun buildTechnicianStatementCsv(
        row: TechnicianSettlementRow,
        range: ShamsiDateRange
    ): String = buildString {
        append(UTF8_BOM)
        appendLine(
            csvRow(
                "بازه گزارش شمسی",
                "کد سفارش",
                "عنوان",
                "حیطه تخصصی",
                "واحد",
                "تاریخ شمسی",
                "وضعیت تسویه",
                "مبلغ (تومان)",
                "قطعات مصرفی"
            )
        )
        val rangeText = range.displayLabel()
        row.completedOrders.forEach { order ->
            appendLine(
                csvRow(
                    rangeText,
                    order.orderCode,
                    order.title,
                    RepairServiceCategory.persianLabel(order.serviceCategory),
                    order.unitNumber,
                    PersianDateUtil.formatJalaliDate(resolveOrderJalaliDate(order)),
                    if (isOrderSettled(order)) "تسویه‌شده" else "در انتظار تسویه",
                    effectiveOrderAmount(order),
                    order.partsSummary
                )
            )
        }
        appendLine(
            csvRow(
                rangeText,
                "جمع کل",
                row.displayName,
                "",
                row.completedOrders.size,
                "",
                "تسویه: ${row.paidAmount} / مانده: ${row.pendingAmount}",
                row.totalAmount,
                ""
            )
        )
    }

    fun buildTechnicianStatementText(
        row: TechnicianSettlementRow,
        range: ShamsiDateRange,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): String = buildString {
        appendLine("صورت‌حساب تسویه مالی سرویس‌کار — P-Home")
        if (buildingName.isNotBlank()) appendLine("ساختمان: $buildingName")
        appendLine("نام تکنسین: ${row.displayName}")
        if (row.companyName.isNotBlank()) appendLine("شرکت / کارگاه: ${row.companyName}")
        if (row.phoneNumber.isNotBlank()) appendLine("تلفن تماس: ${PersianDateUtil.toPersianDigits(row.phoneNumber)}")
        appendLine("بازه گزارش: ${range.displayLabel()}")
        appendLine("تاریخ صدور: ${PersianDateUtil.toPersianDigits(PersianDateUtil.todayJalali())}")
        appendLine("────────────────────")
        appendLine("تعداد سفارش‌های تکمیل‌شده: ${PersianDateUtil.formatInt(row.completedOrders.size)} مورد")
        appendLine("مجموع کارکرد: ${formatCurrency(row.totalAmount)}")
        appendLine("پرداخت/تسویه‌شده: ${formatCurrency(row.paidAmount)}")
        appendLine("مانده قابل پرداخت: ${formatCurrency(row.pendingAmount)}")
        val nonEmptyMonths = row.monthlyBreakdown.filter { it.jobsCount > 0 }
        if (nonEmptyMonths.isNotEmpty()) {
            appendLine()
            appendLine("تفکیک ماهانه (شمسی):")
            nonEmptyMonths.forEach { m ->
                appendLine("• ${m.fullLabel}: ${formatCurrency(m.totalAmount)} (${PersianDateUtil.formatInt(m.jobsCount)} کار | مانده: ${formatCurrency(m.pendingAmount)})")
            }
        }
        if (row.completedOrders.isNotEmpty()) {
            appendLine()
            appendLine("ریز سفارش‌ها:")
            row.completedOrders.forEach { order ->
                val dateText = PersianDateUtil.toPersianDigits(
                    PersianDateUtil.formatJalaliDate(resolveOrderJalaliDate(order))
                )
                val statusLabel = if (isOrderSettled(order)) "تسویه‌شده" else "در انتظار تسویه"
                appendLine("• ${order.orderCode} | ${order.title} | واحد ${PersianDateUtil.formatInt(order.unitNumber)} | $dateText | ${formatCurrency(effectiveOrderAmount(order))} ($statusLabel)")
            }
        }
    }.trim()

    fun buildOverallReportText(
        report: TechnicianSettlementReport,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): String = buildString {
        appendLine("گزارش درآمد و تسویه مالی تکنسین‌ها و سرویس‌کاران — P-Home")
        if (buildingName.isNotBlank()) appendLine("ساختمان: $buildingName")
        appendLine("بازه گزارش: ${report.range.displayLabel()}")
        appendLine("تاریخ صدور: ${PersianDateUtil.toPersianDigits(PersianDateUtil.todayJalali())}")
        appendLine("────────────────────")
        appendLine("تعداد سرویس‌کاران: ${PersianDateUtil.formatInt(report.rows.size)} نفر")
        appendLine("تعداد کل سفارش‌های تکمیل‌شده: ${PersianDateUtil.formatInt(report.totalJobsCount)} مورد")
        appendLine("جمع کل کارکرد: ${formatCurrency(report.totalAmount)}")
        appendLine("جمع تسویه‌شده: ${formatCurrency(report.totalPaidAmount)}")
        appendLine("جمع مانده در انتظار تسویه: ${formatCurrency(report.totalPendingAmount)}")
        appendLine("نرخ تسویه: ${PersianDateUtil.formatInt(report.settlementRatePercent.toInt())}٪")
        if (report.rows.isNotEmpty()) {
            appendLine()
            appendLine("خلاصه به‌تفکیک سرویس‌کار:")
            report.rows.forEach { row ->
                val status = if (row.isFullySettled) "تسویه‌شده" else "مانده: ${formatCurrency(row.pendingAmount)}"
                appendLine("• ${row.displayName}: ${formatCurrency(row.totalAmount)} (${PersianDateUtil.formatInt(row.completedOrders.size)} کار | $status)")
            }
        }
    }.trim()
}
