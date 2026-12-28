package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.UnitDebtSplit
import com.example.data.security.BuildingFinancePolicy
import java.io.File
import java.io.FileOutputStream

/**
 * بازه زمانی قابل انتخاب برای صدور صورت‌حساب و کاردکس ماهانه هر واحد
 */
enum class StatementPeriodFilter(val labelFa: String) {
    CURRENT_MONTH("این ماه"),
    LAST_3_MONTHS("۳ ماه اخیر"),
    ALL("کل سوابق")
}

/**
 * خروجی چندصفحه‌ای صورت‌حساب و کاردکس اختصاصی هر واحد با فونت وزیرمتن (PDF A4)
 */
object UnitStatementExporter {

    internal fun resolvePersianTypeface(context: Context): Typeface = try {
        ResourcesCompat.getFont(context, R.font.vazirmatn) ?: Typeface.DEFAULT
    } catch (_: Throwable) {
        Typeface.DEFAULT
    }

    fun filterPayments(
        payments: List<PaymentReceiptEntity>,
        filter: StatementPeriodFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): List<PaymentReceiptEntity> {
        if (filter == StatementPeriodFilter.ALL || payments.isEmpty()) return payments
        val nowJalali = PersianDateUtil.currentJalaliDate(nowMillis)
        val currentMonthIdx = nowJalali.year * 12 + (nowJalali.month - 1)
        val minMonthIdx = when (filter) {
            StatementPeriodFilter.CURRENT_MONTH -> currentMonthIdx
            StatementPeriodFilter.LAST_3_MONTHS -> currentMonthIdx - 2
            StatementPeriodFilter.ALL -> Int.MIN_VALUE
        }
        return payments.filter { payment ->
            val paymentJalali = PersianDateUtil.parseJalaliDate(payment.paymentDate)
                ?: if (payment.createdTimestamp > 0L) PersianDateUtil.currentJalaliDate(payment.createdTimestamp) else null
            if (paymentJalali == null) {
                false
            } else {
                val monthIdx = paymentJalali.year * 12 + (paymentJalali.month - 1)
                monthIdx in minMonthIdx..currentMonthIdx
            }
        }
    }

    fun buildStatementText(
        buildingName: String,
        unit: UnitEntity,
        monthlyChargeAmount: Long,
        debtSplit: UnitDebtSplit?,
        payments: List<PaymentReceiptEntity>,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        periodLabel: String = StatementPeriodFilter.ALL.labelFa
    ): String {
        val lateFee = if (unit.currentDebt > 0L) policy?.calculateLateFee(unit.currentDebt) ?: 0L else 0L
        val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
        val unitLabel = PersianDateUtil.formatInt(unit.unitNumber)
        val approvedTotal = payments
            .filter { it.status.contains("APPROV", true) }
            .sumOf { it.amount }
        return buildString {
            appendLine("صورت‌حساب و کاردکس واحد $unitLabel - $safeBuilding")
            appendLine("بازه گزارش: $periodLabel")
            appendLine("تاریخ صدور: ${PersianDateUtil.todayJalali()}")
            appendLine("نام ساکن: ${unit.residentName.ifBlank { "ثبت نشده" }}")
            appendLine("────────────────────────")
            appendLine("شارژ ماهانه مصوب: ${formatCurrency(monthlyChargeAmount)}")
            appendLine(
                when {
                    unit.currentDebt > 0L -> "مانده بدهی جاری: ${formatCurrency(unit.currentDebt)}"
                    unit.currentDebt < 0L -> "بستانکاری واحد: ${formatCurrency(-unit.currentDebt)}"
                    else -> "وضعیت حساب: تسویه کامل"
                }
            )
            if (lateFee > 0L) {
                appendLine("جریمه دیرکرد: ${formatCurrency(lateFee)}")
                appendLine("قابل پرداخت با جریمه: ${formatCurrency(unit.currentDebt + lateFee)}")
            }
            if (debtSplit != null && debtSplit.hasSplit()) {
                appendLine("────────────────────────")
                appendLine("تفکیک بدهی مالک و مستاجر:")
                val ownerLabel = debtSplit.ownerName.ifBlank { "مالک" }
                val tenantLabel = debtSplit.tenantName.ifBlank { "مستاجر" }
                appendLine("• سهم $ownerLabel: ${formatCurrency(debtSplit.ownerDebt)}")
                appendLine("• سهم $tenantLabel: ${formatCurrency(debtSplit.tenantDebt)}")
            }
            appendLine("────────────────────────")
            appendLine("سوابق رسیدهای بانکی ($periodLabel • ${PersianDateUtil.formatInt(payments.size)} مورد):")
            if (payments.isEmpty()) {
                appendLine("رسیدی در این بازه زمانی برای این واحد ثبت نشده است.")
            } else {
                appendLine("جمع پرداختی‌های تأییدشده دوره: ${formatCurrency(approvedTotal)}")
                payments.sortedByDescending { it.createdTimestamp }.forEach { p ->
                    val statusFa = when {
                        p.status.contains("APPROV", true) -> "تأیید شده"
                        p.status.contains("REJECT", true) -> "رد شده"
                        else -> "در انتظار تأیید"
                    }
                    appendLine("• ${p.paymentDate} | ${formatCurrency(p.amount)} | پیگیری: ${p.trackingNumber.ifBlank { "-" }} | $statusFa")
                }
            }
            if (policy != null && policy.hasBankInfo()) {
                appendLine("────────────────────────")
                if (policy.cardNumber.isNotBlank()) appendLine("شماره کارت مدیر: ${policy.formattedCardNumber()}")
                if (policy.iban.isNotBlank()) appendLine("شماره شبا مدیر: ${policy.formattedIban()}")
            }
            appendLine("────────────────────────")
            appendLine("صادرشده از سامانه مدیریت ساختمان P-Home")
        }.trimEnd()
    }

    /**
     * ساخت خلاصه قابل اشتراک‌گذاری واحدهای بدهکار جهت یادآوری گروهی مدیر
     */
    fun buildDebtorsSummaryText(
        buildingName: String,
        units: List<UnitEntity>,
        debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) }
    ): String {
        val debtors = units
            .filter { it.currentDebt > 0L }
            .sortedByDescending { it.currentDebt }
        val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
        val totalDebt = debtors.sumOf { it.currentDebt }
        return buildString {
            appendLine("گزارش یادآوری بدهی شارژ - $safeBuilding")
            appendLine("تاریخ صدور: ${PersianDateUtil.todayJalali()}")
            appendLine("────────────────────────")
            if (debtors.isEmpty()) {
                appendLine("در حال حاضر هیچ واحد بدهکاری در ساختمان وجود ندارد.")
            } else {
                appendLine("تعداد واحدهای بدهکار: ${PersianDateUtil.formatInt(debtors.size)} واحد")
                appendLine("مجموع بدهی جاری: ${formatCurrency(totalDebt)}")
                appendLine("────────────────────────")
                debtors.forEach { unit ->
                    val split = debtSplits[unit.id]
                    val name = unit.residentName.ifBlank { split?.ownerName.orEmpty() }.ifBlank { "ساکن ثبت نشده" }
                    val unitNum = PersianDateUtil.formatInt(unit.unitNumber)
                    val splitNote = if (split != null && split.hasSplit()) {
                        " (مالک: ${formatCurrency(split.ownerDebt)} | مستاجر: ${formatCurrency(split.tenantDebt)})"
                    } else ""
                    appendLine("• واحد $unitNum ($name): ${formatCurrency(unit.currentDebt)}$splitNote")
                }
            }
            appendLine("────────────────────────")
            appendLine("لطفاً پس از واریز، رسید بانکی را در سامانه P-Home ثبت نمایید.")
            appendLine("صادرشده از سامانه مدیریت ساختمان P-Home")
        }.trimEnd()
    }

    fun exportStatementPdfFile(
        context: Context,
        buildingName: String,
        unit: UnitEntity,
        monthlyChargeAmount: Long,
        debtSplit: UnitDebtSplit?,
        payments: List<PaymentReceiptEntity>,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        periodLabel: String = StatementPeriodFilter.ALL.labelFa
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, "unit_${unit.unitNumber}_statement_${System.currentTimeMillis()}.pdf")

        val baseTypeface = resolvePersianTypeface(context)
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val rightX = 555f
        val leftX = 40f

        val headerBgPaint = Paint().apply { color = Color.rgb(20, 26, 38) }
        val accentBarPaint = Paint().apply { color = Color.rgb(242, 131, 39) }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(124, 226, 250)
            textSize = 9.5f
            typeface = baseTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.LEFT
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        val text = buildStatementText(
            buildingName = buildingName,
            unit = unit,
            monthlyChargeAmount = monthlyChargeAmount,
            debtSplit = debtSplit,
            payments = payments,
            policy = policy,
            formatCurrency = formatCurrency,
            periodLabel = periodLabel
        )
        val lines = text.lines()

        try {
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            fun drawFooter() {
                canvas.drawLine(leftX, pageHeight - 36f, rightX, pageHeight - 36f, linePaint)
                canvas.drawText(
                    "صفحه ${PersianDateUtil.formatInt(pageNumber)} • سامانه مدیریت ساختمان P-Home",
                    pageWidth / 2f,
                    pageHeight - 20f,
                    footerPaint
                )
            }

            // Page 1 header banner (P-Home Obsidian Navy + Brand Orange accent bar)
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 66f, headerBgPaint)
            canvas.drawRect(0f, 66f, pageWidth.toFloat(), 70f, accentBarPaint)
            canvas.drawText("P-Home", leftX, 39f, subtitlePaint)
            canvas.drawText(lines.firstOrNull().orEmpty(), rightX, 40f, titlePaint)
            var y = 96f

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

            lines.drop(1).forEach { line ->
                when {
                    line.startsWith("───") -> {
                        ensureSpace(18f)
                        canvas.drawLine(leftX, y - 6f, rightX, y - 6f, linePaint)
                        y += 14f
                    }
                    else -> {
                        ensureSpace(22f)
                        canvas.drawText(line, rightX, y, bodyPaint)
                        y += 20f
                    }
                }
            }

            drawFooter()
            pdf.finishPage(page)
            FileOutputStream(file).use { out -> pdf.writeTo(out) }
            return file
        } finally {
            runCatching { pdf.close() }
        }
    }
}
