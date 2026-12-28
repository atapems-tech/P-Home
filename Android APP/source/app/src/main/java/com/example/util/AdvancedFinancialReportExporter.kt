package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.security.BuildingFinancePolicy
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class AdvancedExportOptions(
    val includeChartsAndSummary: Boolean = true,
    val includeExpenses: Boolean = true,
    val includePayments: Boolean = true,
    val includeUnitsStatus: Boolean = true
)

/**
 * صادرکننده گزارش‌های پیشرفته مالی بر اساس بازه زمانی شمسی (PDF با نمودار برداری، CSV/اکسل چندبخشی و خلاصه متنی).
 */
object AdvancedFinancialReportExporter {

    private const val REPORTS_DIR = "reports"
    private const val UTF8_BOM = "\uFEFF"

    private fun escapeCell(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        val safe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '@', '\t')) {
            "'$cleaned"
        } else {
            cleaned
        }
        return "\"${safe.replace("\"", "\"\"")}\""
    }

    private fun csvRow(vararg cells: Any?): String =
        cells.joinToString(",") { escapeCell(it?.toString().orEmpty()) }

    fun buildAdvancedTextSummary(
        building: BuildingEntity?,
        currentPeriod: FinancialPeriodEntity?,
        range: ShamsiDateRange,
        metrics: RangeFinancialMetrics,
        categoryComparisons: List<CategoryComparisonItem>,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String
    ): String = buildString {
        val bName = building?.name?.ifBlank { "مجتمع مسکونی" } ?: "مجتمع مسکونی"
        appendLine("گزارش تحلیلی مالی $bName")
        appendLine("بازه گزارش: ${range.shortLabel()}")
        currentPeriod?.let {
            appendLine("دوره فعال: ${it.periodName}")
        }
        appendLine("تاریخ صدور: ${PersianDateUtil.todayJalali()}")
        appendLine("— — —")
        appendLine("درآمد شارژ وصول‌شده: ${formatCurrency(metrics.approvedIncome)} (${PersianDateUtil.formatInt(metrics.approvedCount)} فیش)")
        if (metrics.pendingIncome > 0L) {
            appendLine("فیش‌های در انتظار تأیید: ${formatCurrency(metrics.pendingIncome)} (${PersianDateUtil.formatInt(metrics.pendingCount)} فیش)")
        }
        appendLine("کل هزینه‌های بازه: ${formatCurrency(metrics.totalExpenses)} (${PersianDateUtil.formatInt(metrics.expenseCount)} مورد)")
        appendLine("تراز خالص بازه: ${formatCurrency(metrics.netBalance)}")
        if (metrics.expectedChargeTotal > 0L) {
            appendLine("شارژ مورد انتظار بازه: ${formatCurrency(metrics.expectedChargeTotal)}")
            appendLine("نرخ وصول شارژ: ${FinancialRangeAnalytics.formatPercentPersian(metrics.collectionRatePercent)}")
        }
        appendLine("کل بدهی فعلی واحدها: ${formatCurrency(metrics.totalOutstandingDebt)} (${PersianDateUtil.formatInt(metrics.debtorUnitsCount)} واحد بدهکار)")

        val topCats = categoryComparisons.filter { it.currentAmount > 0L }.take(3)
        if (topCats.isNotEmpty()) {
            appendLine("— — —")
            appendLine("بیشترین سرفصل‌های هزینه:")
            topCats.forEach { cat ->
                val delta = cat.deltaPercent?.let { " | تغییر: ${FinancialRangeAnalytics.formatSignedDeltaPercent(it)}" }.orEmpty()
                appendLine("• ${cat.categoryLabel}: ${formatCurrency(cat.currentAmount)} (${FinancialRangeAnalytics.formatPercentPersian(cat.sharePercent)})$delta")
            }
        }

        if (policy != null && policy.hasBankInfo()) {
            appendLine("— — —")
            if (policy.bankName.isNotBlank()) appendLine("بانک: ${policy.bankName}")
            if (policy.accountHolderName.isNotBlank()) appendLine("به نام: ${policy.accountHolderName}")
            if (policy.cardNumber.isNotBlank()) appendLine("کارت: ${policy.formattedCardNumber()}")
            if (policy.iban.isNotBlank()) appendLine("شبا: ${policy.formattedIban()}")
        }
    }.trim()

    fun buildAdvancedCsvContent(
        buildingName: String,
        range: ShamsiDateRange,
        metrics: RangeFinancialMetrics,
        buckets: List<ComparativePeriodBucket>,
        categoryComparisons: List<CategoryComparisonItem>,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        unitRows: List<UnitRangeReportRow>,
        options: AdvancedExportOptions = AdvancedExportOptions()
    ): String = buildString {
        append(UTF8_BOM)
        appendLine(csvRow("گزارش جامع مالی", buildingName, "بازه شمسی", range.shortLabel(), "تاریخ صدور", PersianDateUtil.todayJalali()))
        appendLine()

        if (options.includeChartsAndSummary) {
            appendLine(csvRow("خلاصه شاخص‌ها", "مقدار (تومان / عدد)", "توضیحات"))
            appendLine(csvRow("درآمد وصول‌شده (تأییدشده)", metrics.approvedIncome, "${metrics.approvedCount} فیش"))
            appendLine(csvRow("فیش‌های در انتظار تأیید", metrics.pendingIncome, "${metrics.pendingCount} فیش"))
            appendLine(csvRow("کل هزینه‌های بازه", metrics.totalExpenses, "${metrics.expenseCount} هزینه"))
            appendLine(csvRow("تراز خالص بازه", metrics.netBalance, "درآمد تأییدشده منهای هزینه"))
            appendLine(csvRow("شارژ مورد انتظار بازه", metrics.expectedChargeTotal, "${metrics.monthsCovered} ماه"))
            appendLine(csvRow("نرخ وصول شارژ (درصد)", "%.1f".format(metrics.collectionRatePercent), "وصول‌شده به مورد انتظار"))
            appendLine(csvRow("بدهی کل فعلی واحدها", metrics.totalOutstandingDebt, "${metrics.debtorUnitsCount} واحد بدهکار"))
            appendLine()

            if (buckets.isNotEmpty()) {
                appendLine(csvRow("مقایسه دوره‌ای هزینه‌ها و شارژها"))
                appendLine(csvRow("بازه", "شارژ مورد انتظار (تومان)", "وصول‌شده تأییدشده (تومان)", "در انتظار تأیید (تومان)", "کل هزینه‌ها (تومان)", "تراز خالص (تومان)", "نرخ وصول (درصد)"))
                buckets.forEach { b ->
                    appendLine(
                        csvRow(
                            b.fullLabel,
                            b.expectedCharge,
                            b.collectedCharge,
                            b.pendingCharge,
                            b.expenseAmount,
                            b.netBalance,
                            "%.1f".format(b.collectionRatePercent)
                        )
                    )
                }
                appendLine()
            }

            if (categoryComparisons.isNotEmpty()) {
                appendLine(csvRow("مقایسه سرفصل‌های هزینه با دوره قبل"))
                appendLine(csvRow("دسته‌بندی", "مبلغ بازه جاری (تومان)", "مبلغ بازه قبل (تومان)", "اختلاف (تومان)", "درصد سهم", "تغییر (درصد)", "تعداد"))
                categoryComparisons.forEach { cat ->
                    appendLine(
                        csvRow(
                            cat.categoryLabel,
                            cat.currentAmount,
                            cat.previousAmount,
                            cat.deltaAmount,
                            "%.1f".format(cat.sharePercent),
                            cat.deltaPercent?.let { "%.1f".format(it) } ?: "-",
                            cat.itemCount
                        )
                    )
                }
                appendLine()
            }
        }

        if (options.includeExpenses) {
            appendLine(csvRow("ریز هزینه‌های بازه انتخاب‌شده"))
            appendLine(csvRow("تاریخ", "عنوان", "دسته‌بندی", "مبلغ (تومان)", "دریافت‌کننده", "شماره فاکتور", "توضیحات"))
            expenses.sortedByDescending { FinancialRangeAnalytics.resolveExpenseDate(it).toSortKey() }.forEach { exp ->
                appendLine(
                    csvRow(
                        exp.date,
                        exp.title,
                        FinancialRangeAnalytics.expenseCategoryLabel(exp.category),
                        exp.amount,
                        exp.vendorName,
                        exp.receiptNumber,
                        exp.description
                    )
                )
            }
            appendLine()
        }

        if (options.includePayments) {
            appendLine(csvRow("ریز فیش‌های پرداختی بازه انتخاب‌شده"))
            appendLine(csvRow("تاریخ", "واحد", "پرداخت‌کننده", "روش پرداخت", "مبلغ (تومان)", "کد پیگیری", "وضعیت", "یادداشت"))
            payments.sortedByDescending { FinancialRangeAnalytics.resolvePaymentDate(it).toSortKey() }.forEach { p ->
                val statusLabel = when {
                    p.status.uppercase().contains("APPROV") -> "تأیید شده"
                    p.status.uppercase().contains("REJECT") -> "رد شده"
                    else -> "در انتظار بررسی"
                }
                appendLine(
                    csvRow(
                        p.paymentDate.ifBlank { p.dateTime },
                        p.unitNumber,
                        p.residentName,
                        PaymentMethodOption.labelFor(p.paymentMethod),
                        p.amount,
                        p.trackingNumber,
                        statusLabel,
                        p.note
                    )
                )
            }
            appendLine()
        }

        if (options.includeUnitsStatus) {
            appendLine(csvRow("وضعیت شارژ و بدهی واحدها در بازه"))
            appendLine(csvRow("واحد", "طبقه", "نام ساکن", "شارژ مورد انتظار بازه (تومان)", "پرداخت تأییدشده بازه (تومان)", "در انتظار تأیید (تومان)", "مانده بازه (تومان)", "بدهی کل فعلی (تومان)"))
            unitRows.forEach { r ->
                appendLine(
                    csvRow(
                        r.unit.unitNumber,
                        r.unit.floorNumber,
                        r.unit.residentName,
                        r.expectedChargeInRange,
                        r.paidInRange,
                        r.pendingInRange,
                        r.remainingInRange,
                        r.unit.currentDebt
                    )
                )
            }
        }
    }

    fun exportAdvancedCsvFile(
        context: Context,
        buildingName: String,
        range: ShamsiDateRange,
        metrics: RangeFinancialMetrics,
        buckets: List<ComparativePeriodBucket>,
        categoryComparisons: List<CategoryComparisonItem>,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        unitRows: List<UnitRangeReportRow>,
        options: AdvancedExportOptions = AdvancedExportOptions()
    ): File {
        val dir = File(context.cacheDir, REPORTS_DIR).apply { mkdirs() }
        val file = File(dir, "parmis_advanced_report_${System.currentTimeMillis()}.csv")
        val content = buildAdvancedCsvContent(
            buildingName = buildingName,
            range = range,
            metrics = metrics,
            buckets = buckets,
            categoryComparisons = categoryComparisons,
            expenses = expenses,
            payments = payments,
            unitRows = unitRows,
            options = options
        )
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun exportAdvancedPdfFile(
        context: Context,
        building: BuildingEntity?,
        range: ShamsiDateRange,
        metrics: RangeFinancialMetrics,
        buckets: List<ComparativePeriodBucket>,
        categoryComparisons: List<CategoryComparisonItem>,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        unitRows: List<UnitRangeReportRow>,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String,
        options: AdvancedExportOptions = AdvancedExportOptions()
    ): File {
        val dir = File(context.cacheDir, REPORTS_DIR).apply { mkdirs() }
        val file = File(dir, "parmis_advanced_report_${System.currentTimeMillis()}.pdf")

        val baseTypeface = UnitStatementExporter.resolvePersianTypeface(context)
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val leftMargin = 34f
        val rightMargin = pageWidth - 34f
        val contentWidth = rightMargin - leftMargin

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.parseColor("#141A26") }
        val accentPurplePaint = Paint().apply { color = Color.parseColor("#F28327") }
        val emeraldPaint = Paint().apply { color = Color.parseColor("#10B981") }
        val redPaint = Paint().apply { color = Color.parseColor("#EF4444") }
        val indigoPaint = Paint().apply { color = Color.parseColor("#0B7FA3") }
        val brandTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7CE2FA")
            textSize = 9.5f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.LEFT
        }
        val lightBoxPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val cardBorderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val gridPaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.7f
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
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 12f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.6f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.2f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.4f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val chartLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 7.8f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }

        fun drawFooter() {
            canvas.drawLine(leftMargin, pageHeight - 36f, rightMargin, pageHeight - 36f, gridPaint)
            canvas.drawText(
                "صفحه ${PersianDateUtil.formatInt(pageNumber)} • گزارش تحلیلی مالی P-Home • ${PersianDateUtil.todayJalali()}",
                pageWidth / 2f,
                pageHeight - 20f,
                footerPaint
            )
        }

        var y = 0f

        fun startNewPage() {
            drawFooter()
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 44f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 52f) {
                startNewPage()
            }
        }

        // Branded Header Banner (P-Home Obsidian Navy + Brand Orange accent bar)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 92f, headerBgPaint)
        canvas.drawRect(0f, 88f, pageWidth.toFloat(), 92f, accentPurplePaint)
        canvas.drawText("P-Home", leftMargin, 36f, brandTagPaint)
        val bName = building?.name?.ifBlank { "مجتمع مسکونی P-Home" } ?: "مجتمع مسکونی P-Home"
        canvas.drawText("گزارش تحلیلی و مقایسه‌ای مالی • $bName", rightMargin, 36f, headerTextPaint)
        canvas.drawText("بازه زمانی شمسی: ${range.shortLabel()}", rightMargin, 58f, subHeaderPaint)
        canvas.drawText(
            "تاریخ صدور: ${PersianDateUtil.todayJalali()}   •   مدت بازه: ${PersianDateUtil.formatInt(metrics.monthsCovered)} ماه",
            rightMargin,
            75f,
            subHeaderPaint
        )
        y = 112f

        if (options.includeChartsAndSummary) {
            // 4 KPI Cards Row
            val gap = 8f
            val cardW = (contentWidth - gap * 3f) / 4f
            val kpis = listOf(
                Triple("درآمد وصول‌شده", formatCurrency(metrics.approvedIncome), Color.parseColor("#065F46")),
                Triple("کل هزینه‌های بازه", formatCurrency(metrics.totalExpenses), Color.parseColor("#B91C1C")),
                Triple("تراز خالص بازه", formatCurrency(metrics.netBalance), if (metrics.netBalance >= 0L) Color.parseColor("#065F46") else Color.parseColor("#B91C1C")),
                Triple("نرخ وصول شارژ", FinancialRangeAnalytics.formatPercentPersian(metrics.collectionRatePercent), Color.parseColor("#D96B0F"))
            )
            kpis.forEachIndexed { idx, (label, value, colorInt) ->
                val xLeft = rightMargin - (idx + 1) * cardW - idx * gap
                val rect = RectF(xLeft, y, xLeft + cardW, y + 52f)
                canvas.drawRoundRect(rect, 8f, 8f, lightBoxPaint)
                canvas.drawRoundRect(rect, 8f, 8f, cardBorderPaint)
                val barPaint = Paint().apply { color = colorInt }
                canvas.drawRoundRect(RectF(xLeft + 10f, y, xLeft + cardW - 10f, y + 3.5f), 2f, 2f, barPaint)
                canvas.drawText(label, xLeft + cardW / 2f, y + 20f, kpiLabelPaint)
                kpiValuePaint.color = colorInt
                canvas.drawText(value, xLeft + cardW / 2f, y + 39f, kpiValuePaint)
            }
            kpiValuePaint.color = Color.parseColor("#0F172A")
            y += 70f

            // Comparative Vector Bar Chart
            if (buckets.isNotEmpty()) {
                ensureSpace(175f)
                canvas.drawText("نمودار مقایسه‌ای شارژ مورد انتظار، وصول‌شده و هزینه‌ها", rightMargin, y, sectionPaint)
                y += 10f
                val chartBox = RectF(leftMargin, y, rightMargin, y + 148f)
                canvas.drawRoundRect(chartBox, 10f, 10f, lightBoxPaint)
                canvas.drawRoundRect(chartBox, 10f, 10f, cardBorderPaint)

                val plotLeft = leftMargin + 18f
                val plotRight = rightMargin - 18f
                val plotTop = y + 26f
                val plotBottom = y + 122f
                val plotHeight = plotBottom - plotTop

                // Legend inside top of chart
                val legendY = y + 14f
                canvas.drawRect(rightMargin - 28f, legendY - 7f, rightMargin - 20f, legendY + 1f, indigoPaint)
                canvas.drawText("شارژ مورد انتظار", rightMargin - 33f, legendY, mutedPaint)
                canvas.drawRect(rightMargin - 122f, legendY - 7f, rightMargin - 114f, legendY + 1f, emeraldPaint)
                canvas.drawText("وصول‌شده", rightMargin - 127f, legendY, mutedPaint)
                canvas.drawRect(rightMargin - 196f, legendY - 7f, rightMargin - 188f, legendY + 1f, redPaint)
                canvas.drawText("هزینه‌ها", rightMargin - 201f, legendY, mutedPaint)

                // Horizontal grid lines
                for (step in 0..3) {
                    val gy = plotTop + (plotHeight * step / 3f)
                    canvas.drawLine(plotLeft, gy, plotRight, gy, gridPaint)
                }

                val displayBuckets = if (buckets.size > 12) buckets.takeLast(12) else buckets
                val maxVal = max(
                    1L,
                    displayBuckets.maxOf { max(it.expectedCharge, max(it.collectedCharge, it.expenseAmount)) }
                )
                val slotWidth = (plotRight - plotLeft) / displayBuckets.size
                val barW = ((slotWidth * 0.68f) / 3f).coerceIn(4f, 16f)
                val barGap = 2f
                val groupW = barW * 3f + barGap * 2f

                displayBuckets.forEachIndexed { idx, bucket ->
                    val slotRight = plotRight - idx * slotWidth
                    val centerX = slotRight - slotWidth / 2f
                    val startX = centerX - groupW / 2f

                    val expH = (bucket.expectedCharge.toFloat() / maxVal.toFloat()) * plotHeight
                    val colH = (bucket.collectedCharge.toFloat() / maxVal.toFloat()) * plotHeight
                    val costH = (bucket.expenseAmount.toFloat() / maxVal.toFloat()) * plotHeight

                    canvas.drawRect(startX, plotBottom - expH, startX + barW, plotBottom, indigoPaint)
                    canvas.drawRect(startX + barW + barGap, plotBottom - colH, startX + barW * 2 + barGap, plotBottom, emeraldPaint)
                    canvas.drawRect(startX + barW * 2 + barGap * 2, plotBottom - costH, startX + barW * 3 + barGap * 2, plotBottom, redPaint)

                    canvas.drawText(bucket.shortLabel.take(8), centerX, plotBottom + 14f, chartLabelPaint)
                }
                y += 166f
            }

            // Category Comparison Bars
            val activeCategories = categoryComparisons.filter { it.currentAmount > 0L }
            if (activeCategories.isNotEmpty()) {
                ensureSpace(32f + activeCategories.size * 22f)
                canvas.drawText("تفکیک و مقایسه سرفصل‌های هزینه", rightMargin, y, sectionPaint)
                y += 8f
                canvas.drawLine(leftMargin, y, rightMargin, y, gridPaint)
                y += 14f

                val maxCat = activeCategories.maxOf { it.currentAmount }.coerceAtLeast(1L)
                val barTrackRight = rightMargin - 92f
                val barTrackLeft = leftMargin + 150f
                val maxBarW = (barTrackRight - barTrackLeft).coerceAtLeast(60f)

                activeCategories.forEach { cat ->
                    ensureSpace(24f)
                    canvas.drawText(cat.categoryLabel, rightMargin, y, bodyPaint)
                    val trackRect = RectF(barTrackLeft, y - 8f, barTrackRight, y + 2f)
                    val trackBg = Paint().apply { color = Color.parseColor("#E2E8F0") }
                    canvas.drawRoundRect(trackRect, 4f, 4f, trackBg)
                    val fillW = (cat.currentAmount.toFloat() / maxCat.toFloat()) * maxBarW
                    canvas.drawRoundRect(RectF(barTrackRight - fillW, y - 8f, barTrackRight, y + 2f), 4f, 4f, accentPurplePaint)
                    val deltaTxt = cat.deltaPercent?.let { " (${FinancialRangeAnalytics.formatSignedDeltaPercent(it)})" }.orEmpty()
                    canvas.drawText(
                        "${formatCurrency(cat.currentAmount)} • ${FinancialRangeAnalytics.formatPercentPersian(cat.sharePercent)}$deltaTxt",
                        barTrackLeft - 8f,
                        y,
                        mutedPaint
                    )
                    y += 20f
                }
                y += 10f
            }
        }

        if (options.includeExpenses) {
            ensureSpace(44f)
            canvas.drawText("لیست هزینه‌های بازه (${PersianDateUtil.formatInt(expenses.size)} مورد)", rightMargin, y, sectionPaint)
            y += 8f
            canvas.drawLine(leftMargin, y, rightMargin, y, gridPaint)
            y += 15f
            if (expenses.isEmpty()) {
                canvas.drawText("هزینه‌ای در این بازه زمانی ثبت نشده است.", rightMargin, y, mutedPaint)
                y += 18f
            } else {
                expenses.sortedByDescending { FinancialRangeAnalytics.resolveExpenseDate(it).toSortKey() }.forEach { exp ->
                    ensureSpace(17f)
                    val line = "${exp.date}  |  ${exp.title} (${FinancialRangeAnalytics.expenseCategoryLabel(exp.category)})  —  ${formatCurrency(exp.amount)}"
                    canvas.drawText(line.take(96), rightMargin, y, bodyPaint)
                    y += 15.5f
                }
            }
            y += 12f
        }

        if (options.includePayments) {
            ensureSpace(44f)
            canvas.drawText("لیست فیش‌های پرداختی بازه (${PersianDateUtil.formatInt(payments.size)} مورد)", rightMargin, y, sectionPaint)
            y += 8f
            canvas.drawLine(leftMargin, y, rightMargin, y, gridPaint)
            y += 15f
            if (payments.isEmpty()) {
                canvas.drawText("فیش پرداختی در این بازه زمانی ثبت نشده است.", rightMargin, y, mutedPaint)
                y += 18f
            } else {
                payments.sortedByDescending { FinancialRangeAnalytics.resolvePaymentDate(it).toSortKey() }.forEach { p ->
                    ensureSpace(17f)
                    val statusFa = when {
                        p.status.uppercase().contains("APPROV") -> "تأییدشده"
                        p.status.uppercase().contains("REJECT") -> "ردشده"
                        else -> "در انتظار"
                    }
                    val line = "${p.paymentDate.ifBlank { p.dateTime }}  |  واحد ${PersianDateUtil.formatInt(p.unitNumber)} (${p.residentName})  —  ${formatCurrency(p.amount)}  [$statusFa]"
                    canvas.drawText(line.take(96), rightMargin, y, bodyPaint)
                    y += 15.5f
                }
            }
            y += 12f
        }

        if (options.includeUnitsStatus && unitRows.isNotEmpty()) {
            ensureSpace(44f)
            canvas.drawText("وضعیت شارژ و بدهی واحدها (${PersianDateUtil.formatInt(unitRows.size)} واحد)", rightMargin, y, sectionPaint)
            y += 8f
            canvas.drawLine(leftMargin, y, rightMargin, y, gridPaint)
            y += 15f
            unitRows.forEach { r ->
                ensureSpace(17f)
                val debtStr = when {
                    r.unit.currentDebt > 0L -> "بدهکار: ${formatCurrency(r.unit.currentDebt)}"
                    r.unit.currentDebt < 0L -> "بستانکار: ${formatCurrency(-r.unit.currentDebt)}"
                    else -> "تسویه"
                }
                val line = "واحد ${PersianDateUtil.formatInt(r.unit.unitNumber)} (${r.unit.residentName.ifBlank { "بدون نام" }})  |  پرداخت بازه: ${formatCurrency(r.paidInRange)}  |  $debtStr"
                canvas.drawText(line.take(98), rightMargin, y, bodyPaint)
                y += 15.5f
            }
        }

        if (policy != null && policy.hasBankInfo()) {
            ensureSpace(42f)
            y += 8f
            canvas.drawLine(leftMargin, y, rightMargin, y, gridPaint)
            y += 14f
            val bankLine = buildString {
                append("اطلاعات واریز شارژ: ")
                if (policy.bankName.isNotBlank()) append("بانک ${policy.bankName} • ")
                if (policy.accountHolderName.isNotBlank()) append("به نام ${policy.accountHolderName} • ")
                if (policy.cardNumber.isNotBlank()) append("کارت: ${policy.formattedCardNumber()}")
            }
            canvas.drawText(bankLine, rightMargin, y, mutedPaint)
        }

        drawFooter()
        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        return file
    }
}
