package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.viewmodel.FinancialSummary
import java.io.File
import java.io.FileOutputStream

object FinancialReportExporter {

    private const val REPORTS_DIR = "reports"

    fun buildPlainTextSummary(
        building: BuildingEntity?,
        currentPeriod: FinancialPeriodEntity?,
        summary: FinancialSummary,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String
    ): String = buildString {
        val bName = building?.name?.ifBlank { "مجتمع مسکونی" } ?: "مجتمع مسکونی"
        appendLine("گزارش مالی $bName")
        currentPeriod?.let {
            appendLine("دوره جاری: ${it.periodName} (${it.startDate} تا ${it.endDate})")
        }
        appendLine("تاریخ صدور: ${PersianDateUtil.todayJalali()}")
        appendLine("— — —")
        appendLine("مانده صندوق: ${formatCurrency(summary.totalBalance)}")
        appendLine("کل درآمد تأییدشده: ${formatCurrency(summary.totalApprovedIncome)}")
        appendLine("کل هزینه‌ها: ${formatCurrency(summary.totalExpenses)}")
        appendLine("کل بدهی واحدها: ${formatCurrency(summary.totalOutstandingDebt)}")
        appendLine("فیش‌های در انتظار تأیید: ${summary.pendingPaymentsCount}")
        if (policy != null && policy.hasBankInfo()) {
            appendLine("— — —")
            if (policy.bankName.isNotBlank()) appendLine("بانک: ${policy.bankName}")
            if (policy.accountHolderName.isNotBlank()) appendLine("به نام: ${policy.accountHolderName}")
            if (policy.cardNumber.isNotBlank()) appendLine("شماره کارت: ${policy.formattedCardNumber()}")
            if (policy.iban.isNotBlank()) appendLine("شماره شبا: ${policy.formattedIban()}")
        }
    }.trim()

    fun generateCsvContent(
        buildingName: String,
        periodName: String,
        summary: FinancialSummary,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        units: List<UnitEntity>
    ): String = buildString {
        // UTF-8 BOM so Persian renders properly in Excel & Google Sheets
        append('\uFEFF')
        appendLine("بخش,عنوان/واحد,جزئیات,دسته‌بندی/روش,مبلغ (تومان),وضعیت,تاریخ")
        appendLine("خلاصه صندوق,${escapeCsv(buildingName)},${escapeCsv(periodName)},مانده صندوق,${summary.totalBalance},-,${PersianDateUtil.todayJalali()}")
        appendLine("خلاصه صندوق,${escapeCsv(buildingName)},${escapeCsv(periodName)},درآمد تأییدشده,${summary.totalApprovedIncome},-,${PersianDateUtil.todayJalali()}")
        appendLine("خلاصه صندوق,${escapeCsv(buildingName)},${escapeCsv(periodName)},کل هزینه‌ها,${summary.totalExpenses},-,${PersianDateUtil.todayJalali()}")
        appendLine("خلاصه صندوق,${escapeCsv(buildingName)},${escapeCsv(periodName)},بدهی واحدها,${summary.totalOutstandingDebt},-,${PersianDateUtil.todayJalali()}")

        expenses.forEach { exp ->
            appendLine(
                listOf(
                    "هزینه",
                    escapeCsv(exp.title),
                    escapeCsv(exp.vendorName.ifBlank { exp.description }),
                    escapeCsv(exp.category),
                    exp.amount.toString(),
                    "ثبت‌شده",
                    escapeCsv(exp.date)
                ).joinToString(",")
            )
        }

        payments.forEach { p ->
            appendLine(
                listOf(
                    "رسید پرداخت",
                    escapeCsv("واحد ${p.unitNumber} - ${p.residentName}"),
                    escapeCsv("پیگیری: ${p.trackingNumber}"),
                    escapeCsv(PaymentMethodOption.labelFor(p.paymentMethod)),
                    p.amount.toString(),
                    escapeCsv(p.status),
                    escapeCsv(p.paymentDate)
                ).joinToString(",")
            )
        }

        units.sortedBy { it.unitNumber }.forEach { u ->
            appendLine(
                listOf(
                    "مانده واحد",
                    escapeCsv("واحد ${u.unitNumber}"),
                    escapeCsv(u.residentName),
                    escapeCsv("طبقه ${u.floorNumber}"),
                    u.currentDebt.toString(),
                    escapeCsv(if (u.currentDebt > 0) "بدهکار" else "تسویه"),
                    escapeCsv(PersianDateUtil.todayJalali())
                ).joinToString(",")
            )
        }
    }

    fun exportCsvFile(
        context: Context,
        buildingName: String,
        periodName: String,
        summary: FinancialSummary,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        units: List<UnitEntity>
    ): File {
        val dir = File(context.cacheDir, REPORTS_DIR).apply { mkdirs() }
        val file = File(dir, "parmis_financial_report_${System.currentTimeMillis()}.csv")
        val csv = generateCsvContent(buildingName, periodName, summary, expenses, payments, units)
        file.writeText(csv, Charsets.UTF_8)
        return file
    }

    fun exportPdfFile(
        context: Context,
        building: BuildingEntity?,
        currentPeriod: FinancialPeriodEntity?,
        summary: FinancialSummary,
        expenses: List<ExpenseEntity>,
        payments: List<PaymentReceiptEntity>,
        units: List<UnitEntity>,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String
    ): File {
        val dir = File(context.cacheDir, REPORTS_DIR).apply { mkdirs() }
        val file = File(dir, "parmis_financial_report_${System.currentTimeMillis()}.pdf")

        val baseTypeface = UnitStatementExporter.resolvePersianTypeface(context)
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 width in pt
        val pageHeight = 842 // A4 height in pt
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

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
            textSize = 17f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10.5f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 12.5f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.8f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.2f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.8f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val boxPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        fun drawFooter() {
            canvas.drawLine(leftMargin, pageHeight - 36f, rightMargin, pageHeight - 36f, linePaint)
            canvas.drawText(
                "صفحه ${PersianDateUtil.formatInt(pageNumber)} • گزارش رسمی P-Home",
                pageWidth / 2f,
                pageHeight - 20f,
                footerPaint
            )
        }

        // Top Banner (P-Home Obsidian Navy + Orange accent bar)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBgPaint)
        canvas.drawRect(0f, 88f, pageWidth.toFloat(), 92f, accentBarPaint)
        canvas.drawText("P-Home", leftMargin, 38f, brandTagPaint)
        val bName = building?.name?.ifBlank { "مجتمع مسکونی P-Home" } ?: "مجتمع مسکونی P-Home"
        canvas.drawText("گزارش جامع مالی • $bName", rightMargin, 38f, headerTextPaint)
        val periodLabel = currentPeriod?.let { "دوره: ${it.periodName} (${it.startDate} تا ${it.endDate})" }
            ?: "تاریخ صدور: ${PersianDateUtil.todayJalali()}"
        canvas.drawText(periodLabel, rightMargin, 62f, subHeaderPaint)

        var y = 114f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 52f) {
                drawFooter()
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 48f
            }
        }

        // KPI Summary Box
        canvas.drawRoundRect(leftMargin, y - 16f, rightMargin, y + 48f, 8f, 8f, boxPaint)
        canvas.drawText("خلاصه وضعیت صندوق", rightMargin - 12f, y + 2f, sectionTitlePaint)
        canvas.drawText(
            "مانده صندوق: ${formatCurrency(summary.totalBalance)}    |    کل درآمد تأییدشده: ${formatCurrency(summary.totalApprovedIncome)}",
            rightMargin - 12f,
            y + 22f,
            bodyPaint
        )
        canvas.drawText(
            "کل هزینه‌ها: ${formatCurrency(summary.totalExpenses)}    |    کل بدهی واحدها: ${formatCurrency(summary.totalOutstandingDebt)}",
            rightMargin - 12f,
            y + 38f,
            bodyPaint
        )
        y += 72f

        if (policy != null && (policy.hasBankInfo() || policy.lateFeeEnabled)) {
            ensureSpace(50f)
            canvas.drawText("اطلاعات بانکی و مهلت پرداخت", rightMargin, y, sectionTitlePaint)
            y += 16f
            if (policy.hasBankInfo()) {
                val bankSummary = buildString {
                    if (policy.bankName.isNotBlank()) append("بانک ${policy.bankName} • ")
                    if (policy.accountHolderName.isNotBlank()) append("به نام ${policy.accountHolderName} • ")
                    if (policy.cardNumber.isNotBlank()) append("کارت: ${policy.formattedCardNumber()}")
                }
                canvas.drawText(bankSummary, rightMargin, y, bodyPaint)
                y += 14f
                if (policy.iban.isNotBlank()) {
                    canvas.drawText("شماره شبا: ${policy.formattedIban()}", rightMargin, y, mutedPaint)
                    y += 14f
                }
            }
            val deadlineLine = "مهلت پرداخت: روز ${PersianDateUtil.formatInt(policy.paymentDueDayOfMonth)} هر ماه" +
                if (policy.lateFeeEnabled) "  |  جریمه دیرکرد: ${PersianDateUtil.toPersianDigits(policy.lateFeePercent.toString())}% پس از ${PersianDateUtil.formatInt(policy.lateFeeGraceDays)} روز تنفس" else ""
            canvas.drawText(deadlineLine, rightMargin, y, mutedPaint)
            y += 22f
        }

        // Expenses Section
        ensureSpace(40f)
        canvas.drawText("لیست هزینه‌های ثبت‌شده (${PersianDateUtil.formatInt(expenses.size)})", rightMargin, y, sectionTitlePaint)
        y += 8f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 16f

        if (expenses.isEmpty()) {
            canvas.drawText("هیچ هزینه‌ای در این دوره ثبت نشده است.", rightMargin, y, mutedPaint)
            y += 18f
        } else {
            expenses.forEach { exp ->
                ensureSpace(18f)
                val line = "${exp.title} (${exp.category})  —  ${formatCurrency(exp.amount)}  •  ${exp.date}"
                canvas.drawText(line.take(90), rightMargin, y, bodyPaint)
                y += 16f
            }
        }
        y += 14f

        // Payments Section
        ensureSpace(40f)
        canvas.drawText("لیست رسیدهای پرداخت شارژ (${PersianDateUtil.formatInt(payments.size)})", rightMargin, y, sectionTitlePaint)
        y += 8f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 16f

        if (payments.isEmpty()) {
            canvas.drawText("هیچ رسید بانکی ثبت نشده است.", rightMargin, y, mutedPaint)
            y += 18f
        } else {
            payments.forEach { p ->
                ensureSpace(18f)
                val line = "واحد ${PersianDateUtil.formatInt(p.unitNumber)} (${p.residentName})  —  ${formatCurrency(p.amount)}  |  پیگیری: ${p.trackingNumber}  |  ${p.status}"
                canvas.drawText(line.take(95), rightMargin, y, bodyPaint)
                y += 16f
            }
        }
        y += 14f

        // Units Debt Snapshot
        ensureSpace(40f)
        canvas.drawText("وضعیت مانده حساب واحدها (${PersianDateUtil.formatInt(units.size)})", rightMargin, y, sectionTitlePaint)
        y += 8f
        canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
        y += 16f

        units.sortedBy { it.unitNumber }.forEach { u ->
            ensureSpace(18f)
            val statusTxt = when {
                u.currentDebt > 0L -> "بدهکار: ${formatCurrency(u.currentDebt)}"
                u.currentDebt < 0L -> "بستانکار: ${formatCurrency(-u.currentDebt)}"
                else -> "تسویه کامل"
            }
            val line = "واحد ${PersianDateUtil.formatInt(u.unitNumber)} • طبقه ${PersianDateUtil.formatInt(u.floorNumber)} • ${u.residentName.ifBlank { "بدون نام" }}  —  $statusTxt"
            canvas.drawText(line.take(95), rightMargin, y, bodyPaint)
            y += 16f
        }

        drawFooter()
        pdf.finishPage(page)
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun sharePlainText(context: Context, text: String, chooserTitle: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(
                Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }
}
