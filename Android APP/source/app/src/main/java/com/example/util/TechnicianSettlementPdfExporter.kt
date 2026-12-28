package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.TechnicianEntity
import java.io.File
import java.io.FileOutputStream

/**
 * خروجی PDF صورت‌حساب و تسویه مالی تکنسین‌ها با سربرگ رسمی P-Home
 * (پالت سرمه‌ای #141A26 و نوار نارنجی #F28327 هماهنگ با گزارش جامع مالی).
 */
object TechnicianSettlementPdfExporter {

    private const val REPORTS_DIR = "reports"

    private data class StatementPdfPayload(
        val filePrefix: String,
        val techName: String,
        val companyName: String,
        val phoneNumber: String,
        val buildingName: String,
        val periodLabel: String,
        val totalJobs: Int,
        val totalAmount: Long,
        val paidAmount: Long,
        val pendingAmount: Long,
        val averagePerJob: Long,
        val categoryBreakdown: List<TechnicianCategoryEarning>,
        val orders: List<RepairOrderEntity>,
        val isSettledCheck: (RepairOrderEntity) -> Boolean
    )

    fun exportEarningsPdfFile(
        context: Context,
        technician: TechnicianEntity,
        summary: TechnicianEarningsSummary,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): File = renderPdf(
        context = context,
        payload = StatementPdfPayload(
            filePrefix = "phome_tech_statement_${technician.id.ifBlank { "tech" }}",
            techName = technician.fullName.ifBlank { "متخصص" },
            companyName = technician.companyName,
            phoneNumber = technician.phoneNumber,
            buildingName = buildingName,
            periodLabel = summary.period.persianLabel,
            totalJobs = summary.totalJobs,
            totalAmount = summary.totalAmount,
            paidAmount = summary.paidAmount,
            pendingAmount = summary.pendingSettlementAmount,
            averagePerJob = summary.averagePerJob,
            categoryBreakdown = summary.categoryBreakdown,
            orders = summary.orders,
            isSettledCheck = { it.status == RepairOrderStatus.PAID || it.isPaidFromFund }
        ),
        formatCurrency = formatCurrency
    )

    fun exportSettlementRowPdfFile(
        context: Context,
        row: TechnicianSettlementRow,
        range: ShamsiDateRange,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): File = renderPdf(
        context = context,
        payload = StatementPdfPayload(
            filePrefix = "phome_settlement_${row.key.ifBlank { "tech" }}",
            techName = row.displayName.ifBlank { "متخصص" },
            companyName = row.companyName,
            phoneNumber = row.phoneNumber,
            buildingName = buildingName,
            periodLabel = range.displayLabel(),
            totalJobs = row.completedOrders.size,
            totalAmount = row.totalAmount,
            paidAmount = row.paidAmount,
            pendingAmount = row.pendingAmount,
            averagePerJob = row.averagePerJob,
            categoryBreakdown = row.categoryBreakdown,
            orders = row.completedOrders,
            isSettledCheck = { TechnicianSettlementAnalytics.isOrderSettled(it) }
        ),
        formatCurrency = formatCurrency
    )

    fun shareEarningsPdf(
        context: Context,
        technician: TechnicianEntity,
        summary: TechnicianEarningsSummary,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): Result<File> = runCatching {
        val file = exportEarningsPdfFile(context, technician, summary, buildingName, formatCurrency)
        val ok = FinancialReportExporter.shareFile(
            context = context,
            file = file,
            mimeType = "application/pdf",
            chooserTitle = "اشتراک‌گذاری PDF صورت‌حساب ${technician.fullName}"
        )
        check(ok) { "امکان باز کردن منوی اشتراک‌گذاری PDF وجود ندارد." }
        file
    }

    fun shareSettlementRowPdf(
        context: Context,
        row: TechnicianSettlementRow,
        range: ShamsiDateRange,
        buildingName: String,
        formatCurrency: (Long) -> String
    ): Result<File> = runCatching {
        val file = exportSettlementRowPdfFile(context, row, range, buildingName, formatCurrency)
        val ok = FinancialReportExporter.shareFile(
            context = context,
            file = file,
            mimeType = "application/pdf",
            chooserTitle = "اشتراک‌گذاری PDF صورت‌حساب تسویه ${row.displayName}"
        )
        check(ok) { "امکان باز کردن منوی اشتراک‌گذاری PDF وجود ندارد." }
        file
    }

    private fun renderPdf(
        context: Context,
        payload: StatementPdfPayload,
        formatCurrency: (Long) -> String
    ): File {
        val dir = File(context.cacheDir, REPORTS_DIR).apply { mkdirs() }
        val file = File(dir, "${payload.filePrefix}_${System.currentTimeMillis()}.pdf")

        val baseTypeface = UnitStatementExporter.resolvePersianTypeface(context)
        val pdf = PdfDocument()
        try {
            val pageWidth = 595 // A4 pt
            val pageHeight = 842 // A4 pt
            val rightMargin = pageWidth - 36f
            val leftMargin = 36f

            val headerBgPaint = Paint().apply { color = Color.parseColor("#141A26") }
            val accentBarPaint = Paint().apply { color = Color.parseColor("#F28327") }
            val brandTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7CE2FA")
                textSize = 9.5f
                typeface = baseTypeface
                isFakeBoldText = true
                textAlign = Paint.Align.LEFT
            }
            val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 16.5f
                typeface = baseTypeface
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 10f
                typeface = baseTypeface
                textAlign = Paint.Align.RIGHT
            }
            val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141A26")
                textSize = 12f
                typeface = baseTypeface
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.5f
                typeface = baseTypeface
                textAlign = Paint.Align.RIGHT
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 8.8f
                typeface = baseTypeface
                textAlign = Paint.Align.RIGHT
            }
            val successPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#15803D")
                textSize = 9f
                typeface = baseTypeface
                isFakeBoldText = true
                textAlign = Paint.Align.LEFT
            }
            val warningPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B45309")
                textSize = 9f
                typeface = baseTypeface
                isFakeBoldText = true
                textAlign = Paint.Align.LEFT
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 8.8f
                typeface = baseTypeface
                textAlign = Paint.Align.CENTER
            }
            val boxPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
            val rowAltPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 0.8f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            fun drawFooter() {
                canvas.drawLine(leftMargin, pageHeight - 36f, rightMargin, pageHeight - 36f, linePaint)
                canvas.drawText(
                    "صفحه ${PersianDateUtil.formatInt(pageNumber)} • صورت‌حساب رسمی P-Home",
                    pageWidth / 2f,
                    pageHeight - 20f,
                    footerPaint
                )
            }

            fun drawTopBanner(isContinuation: Boolean = false) {
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBgPaint)
                canvas.drawRect(0f, 88f, pageWidth.toFloat(), 92f, accentBarPaint)
                canvas.drawText("P-Home", leftMargin, 36f, brandTagPaint)
                val titleText = if (isContinuation) {
                    "ادامه ریز سفارش‌های ${payload.techName}"
                } else {
                    "صورت‌حساب تسویه سرویس‌کار • ${payload.techName}"
                }
                canvas.drawText(titleText, rightMargin, 38f, headerTextPaint)
                val bName = payload.buildingName.ifBlank { "مجتمع مسکونی P-Home" }
                val subText = "ساختمان: $bName • بازه: ${payload.periodLabel} • صدور: ${PersianDateUtil.toPersianDigits(PersianDateUtil.todayJalali())}"
                canvas.drawText(subText, rightMargin, 62f, subHeaderPaint)
            }

            drawTopBanner(isContinuation = false)
            var y = 114f

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 52f) {
                    drawFooter()
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    drawTopBanner(isContinuation = true)
                    y = 114f
                }
            }

            // Metadata line
            val metaParts = buildList {
                if (payload.companyName.isNotBlank()) add("شرکت / کارگاه: ${payload.companyName}")
                if (payload.phoneNumber.isNotBlank()) add("تلفن تماس: ${PersianDateUtil.toPersianDigits(payload.phoneNumber)}")
            }
            if (metaParts.isNotEmpty()) {
                canvas.drawText(metaParts.joinToString("   |   "), rightMargin, y, mutedPaint)
                y += 20f
            }

            // Summary box
            canvas.drawRoundRect(leftMargin, y, rightMargin, y + 76f, 8f, 8f, boxPaint)
            canvas.drawText("خلاصه مالی و وضعیت تسویه", rightMargin - 12f, y + 20f, sectionTitlePaint)
            canvas.drawText(
                "تعداد سفارش تکمیل‌شده: ${PersianDateUtil.formatInt(payload.totalJobs)} مورد   |   میانگین هر کار: ${formatCurrency(payload.averagePerJob)}",
                rightMargin - 12f,
                y + 42f,
                bodyPaint
            )
            canvas.drawText(
                "مجموع کل: ${formatCurrency(payload.totalAmount)}   |   تسویه‌شده: ${formatCurrency(payload.paidAmount)}   |   مانده تسویه: ${formatCurrency(payload.pendingAmount)}",
                rightMargin - 12f,
                y + 62f,
                bodyPaint
            )
            y += 96f

            // Category breakdown
            if (payload.categoryBreakdown.isNotEmpty()) {
                ensureSpace(36f + payload.categoryBreakdown.size * 18f)
                canvas.drawText("تفکیک درآمد بر اساس تخصص", rightMargin, y, sectionTitlePaint)
                y += 8f
                canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
                y += 16f
                payload.categoryBreakdown.forEach { cat ->
                    ensureSpace(20f)
                    canvas.drawText(
                        "• ${cat.label} (${PersianDateUtil.formatInt(cat.count)} سفارش)",
                        rightMargin,
                        y,
                        bodyPaint
                    )
                    val amtPaint = Paint(bodyPaint).apply {
                        textAlign = Paint.Align.LEFT
                        isFakeBoldText = true
                    }
                    canvas.drawText(formatCurrency(cat.amount), leftMargin, y, amtPaint)
                    y += 18f
                }
                y += 10f
            }

            // Orders table
            ensureSpace(40f)
            canvas.drawText("ریز سفارش‌های تکمیل‌شده", rightMargin, y, sectionTitlePaint)
            y += 8f
            canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
            y += 16f

            if (payload.orders.isEmpty()) {
                canvas.drawText("در این بازه زمانی سفارشی ثبت نشده است.", rightMargin, y, mutedPaint)
            } else {
                payload.orders.forEachIndexed { idx, order ->
                    ensureSpace(42f)
                    if (idx % 2 == 0) {
                        canvas.drawRect(leftMargin, y - 12f, rightMargin, y + 22f, rowAltPaint)
                    }
                    val settled = payload.isSettledCheck(order)
                    val amount = TechnicianSettlementAnalytics.effectiveOrderAmount(order)
                    val dateText = order.scheduledDate.ifBlank { PersianDateUtil.todayJalali() }
                    val headline = "${order.orderCode} • ${order.title.take(42)}"
                    canvas.drawText(headline, rightMargin - 6f, y, bodyPaint)
                    canvas.drawText(
                        if (settled) "تسویه‌شده • ${formatCurrency(amount)}" else "در انتظار تسویه • ${formatCurrency(amount)}",
                        leftMargin + 6f,
                        y,
                        if (settled) successPaint else warningPaint
                    )
                    val detail = "واحد ${PersianDateUtil.formatInt(order.unitNumber)} • تاریخ: ${PersianDateUtil.toPersianDigits(dateText)}" +
                        order.partsSummary.takeIf { it.isNotBlank() }?.let { " • قطعات: ${it.take(36)}" }.orEmpty()
                    canvas.drawText(detail, rightMargin - 6f, y + 14f, mutedPaint)
                    y += 38f
                }
            }

            drawFooter()
            pdf.finishPage(page)

            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
            return file
        } finally {
            pdf.close()
        }
    }
}
