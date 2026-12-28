package com.example.util

import android.content.Context
import android.content.Intent
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity

enum class TechnicianEarningsPeriod(val persianLabel: String) {
    THIS_MONTH("این ماه"),
    LAST_3_MONTHS("۳ ماه اخیر"),
    THIS_YEAR("امسال"),
    ALL("همه")
}

data class TechnicianCategoryEarning(
    val category: String,
    val label: String,
    val amount: Long,
    val count: Int
)

data class TechnicianEarningsSummary(
    val period: TechnicianEarningsPeriod,
    val orders: List<RepairOrderEntity>,
    val totalJobs: Int,
    val totalAmount: Long,
    val paidAmount: Long,
    val pendingSettlementAmount: Long,
    val averagePerJob: Long,
    val categoryBreakdown: List<TechnicianCategoryEarning>
)

object TechnicianEarningsAnalytics {

    fun matchesTechnician(tech: TechnicianEntity, order: RepairOrderEntity): Boolean {
        if (tech.id.isNotBlank() && order.technicianId.isNotBlank()) {
            return order.technicianId == tech.id
        }
        val cleanTechPhone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }
        val cleanOrderPhone = PersianDateUtil.toLatinDigits(order.technicianPhone).filter { it.isDigit() }
        if (cleanTechPhone.length >= 8 && cleanOrderPhone == cleanTechPhone) return true
        return tech.fullName.isNotBlank() && order.technicianName.trim().equals(tech.fullName.trim(), ignoreCase = true)
    }

    fun computeSummary(
        technician: TechnicianEntity,
        allOrders: List<RepairOrderEntity>,
        period: TechnicianEarningsPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): TechnicianEarningsSummary {
        val today = PersianDateUtil.currentJalaliDate(nowMillis)
        val completedOrders = allOrders.filter { order ->
            matchesTechnician(technician, order) &&
                order.status in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID) &&
                matchesPeriod(order, period, today)
        }.sortedByDescending { it.updatedAt }

        val amountOf: (RepairOrderEntity) -> Long = { if (it.finalCost > 0L) it.finalCost else it.estimatedCost }
        val total = completedOrders.sumOf(amountOf)
        val paid = completedOrders
            .filter { it.status == RepairOrderStatus.PAID || it.isPaidFromFund }
            .sumOf(amountOf)
        val pending = (total - paid).coerceAtLeast(0L)
        val avg = if (completedOrders.isNotEmpty()) total / completedOrders.size else 0L

        val breakdown = completedOrders
            .groupBy { it.serviceCategory.ifBlank { RepairServiceCategory.GENERAL } }
            .map { (cat, list) ->
                TechnicianCategoryEarning(
                    category = cat,
                    label = RepairServiceCategory.persianLabel(cat),
                    amount = list.sumOf(amountOf),
                    count = list.size
                )
            }
            .sortedByDescending { it.amount }

        return TechnicianEarningsSummary(
            period = period,
            orders = completedOrders,
            totalJobs = completedOrders.size,
            totalAmount = total,
            paidAmount = paid,
            pendingSettlementAmount = pending,
            averagePerJob = avg,
            categoryBreakdown = breakdown
        )
    }

    private fun matchesPeriod(
        order: RepairOrderEntity,
        period: TechnicianEarningsPeriod,
        today: com.example.util.PersianDateUtil.JalaliDate
    ): Boolean {
        if (period == TechnicianEarningsPeriod.ALL) return true
        val parsed = PersianDateUtil.parseJalaliDate(order.scheduledDate)
            ?: PersianDateUtil.currentJalaliDate(order.updatedAt.takeIf { it > 0L } ?: order.createdTimestamp)
        val todayMonths = today.year * 12 + (today.month - 1)
        val orderMonths = parsed.year * 12 + (parsed.month - 1)
        val diff = todayMonths - orderMonths
        return when (period) {
            TechnicianEarningsPeriod.THIS_MONTH -> parsed.year == today.year && parsed.month == today.month
            TechnicianEarningsPeriod.LAST_3_MONTHS -> diff in 0..2
            TechnicianEarningsPeriod.THIS_YEAR -> parsed.year == today.year
            TechnicianEarningsPeriod.ALL -> true
        }
    }

    fun buildTextStatement(
        technician: TechnicianEntity,
        summary: TechnicianEarningsSummary,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("صورت‌حساب و گزارش درآمد سرویس‌کار — P-Home")
        if (buildingName.isNotBlank()) sb.appendLine("ساختمان: $buildingName")
        sb.appendLine("نام متخصص: ${technician.fullName}")
        if (technician.companyName.isNotBlank()) sb.appendLine("شرکت / کارگاه: ${technician.companyName}")
        sb.appendLine("بازه گزارش: ${summary.period.persianLabel} (تا ${PersianDateUtil.toPersianDigits(PersianDateUtil.todayJalali())})")
        sb.appendLine("────────────────────")
        sb.appendLine("تعداد کار تکمیل‌شده: ${PersianDateUtil.formatInt(summary.totalJobs)} مورد")
        sb.appendLine("مجموع درآمد ثبت‌شده: ${formatCurrency(summary.totalAmount)}")
        sb.appendLine("تسویه‌شده: ${formatCurrency(summary.paidAmount)}")
        sb.appendLine("در انتظار تسویه: ${formatCurrency(summary.pendingSettlementAmount)}")
        if (summary.orders.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("ریز سفارش‌ها:")
            summary.orders.take(20).forEach { order ->
                val amount = if (order.finalCost > 0L) order.finalCost else order.estimatedCost
                val statusText = if (order.status == RepairOrderStatus.PAID || order.isPaidFromFund) "تسویه‌شده" else "در انتظار تسویه"
                val dateText = order.scheduledDate.ifBlank { PersianDateUtil.todayJalali() }
                sb.appendLine("• ${order.orderCode} | ${order.title} | واحد ${PersianDateUtil.formatInt(order.unitNumber)} | ${PersianDateUtil.toPersianDigits(dateText)} | ${formatCurrency(amount)} ($statusText)")
            }
        }
        return sb.toString().trim()
    }

    fun buildCsv(
        technician: TechnicianEntity,
        summary: TechnicianEarningsSummary
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("کد سفارش,عنوان,حیطه کاری,واحد,تاریخ,وضعیت,مبلغ (تومان),قطعات")
        summary.orders.forEach { order ->
            val amount = if (order.finalCost > 0L) order.finalCost else order.estimatedCost
            val statusText = if (order.status == RepairOrderStatus.PAID || order.isPaidFromFund) "تسویه‌شده" else "در انتظار تسویه"
            val parts = order.partsSummary.replace(",", "،").replace("\n", " ")
            val title = order.title.replace(",", "،")
            val dateText = order.scheduledDate.ifBlank { PersianDateUtil.todayJalali() }
            sb.appendLine(
                listOf(
                    order.orderCode,
                    title,
                    RepairServiceCategory.persianLabel(order.serviceCategory),
                    order.unitNumber.toString(),
                    dateText,
                    statusText,
                    amount.toString(),
                    parts
                ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
            )
        }
        sb.appendLine("\"جمع کل\",\"${technician.fullName}\",\"${summary.period.persianLabel}\",\"${summary.totalJobs}\",\"\",\"\",\"${summary.totalAmount}\",\"\"")
        return sb.toString()
    }

    fun shareTextStatement(context: Context, text: String, title: String = "صورت‌حساب سرویس‌کار"): Result<Unit> {
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
