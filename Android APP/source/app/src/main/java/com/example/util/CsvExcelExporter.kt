package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.UnitDebtSplit
import java.io.File

/**
 * خروجی اکسل / CSV سازگار با Microsoft Excel و Google Sheets (همراه با UTF-8 BOM برای پشتیبانی کامل فارسی).
 */
object CsvExcelExporter {

    private const val UTF8_BOM = "\uFEFF"

    private fun escapeCell(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        val safe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '@', '\t')) {
            "'$cleaned"
        } else cleaned
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun row(vararg cells: Any?): String =
        cells.joinToString(",") { cell -> escapeCell(cell?.toString().orEmpty()) }

    fun buildUnitsCsv(
        units: List<UnitEntity>,
        debtSplits: Map<String, UnitDebtSplit> = emptyMap()
    ): String = buildString {
        append(UTF8_BOM)
        appendLine(
            row(
                "شماره واحد",
                "طبقه",
                "متراژ (متر مربع)",
                "تعداد نفرات",
                "پارکینگ",
                "انباری",
                "وضعیت سکونت",
                "نام ساکن فعلی",
                "تلفن ساکن",
                "نام مالک",
                "موبایل مالک",
                "کد ملی مالک",
                "سهم مالکیت (درصد)",
                "نام مستاجر",
                "موبایل مستاجر",
                "وضعیت عضویت",
                "مانده حساب کل (تومان)",
                "بدهی مالک (تومان)",
                "بدهی مستاجر (تومان)",
                "توضیحات"
            )
        )
        units.sortedBy { it.unitNumber }.forEach { unit ->
            val split = debtSplits[unit.id]
            val occLabel = when (split?.occupancyType) {
                UnitDebtSplit.OCCUPANCY_TENANT -> "اجاره‌ای (مستاجر)"
                UnitDebtSplit.OCCUPANCY_VACANT -> "تخلیه / خالی"
                else -> "مالک ساکن"
            }
            val membershipLabel = when (unit.membershipStatus.uppercase()) {
                "ACTIVE", "APPROVED" -> "فعال"
                "PENDING" -> "در انتظار تأیید"
                else -> "معلق"
            }
            appendLine(
                row(
                    unit.unitNumber,
                    unit.floorNumber,
                    unit.areaSqm,
                    unit.personCount,
                    split?.parkingCount ?: 0,
                    split?.storageUnitNumber.orEmpty(),
                    occLabel,
                    unit.residentName,
                    unit.residentPhone,
                    split?.ownerName.orEmpty(),
                    split?.ownerPhone.orEmpty(),
                    split?.ownerNationalId.orEmpty(),
                    split?.ownershipSharePercent ?: 100.0,
                    split?.tenantName.orEmpty(),
                    split?.tenantPhone.orEmpty(),
                    membershipLabel,
                    unit.currentDebt,
                    split?.ownerDebt ?: 0L,
                    split?.tenantDebt ?: 0L,
                    split?.notes.orEmpty()
                )
            )
        }
    }

    fun buildExpensesCsv(expenses: List<ExpenseEntity>): String = buildString {
        append(UTF8_BOM)
        appendLine(row("تاریخ", "عنوان هزینه", "دسته‌بندی", "مبلغ (تومان)", "پیمانکار / فروشنده", "توضیحات"))
        expenses.sortedByDescending { it.createdTimestamp }.forEach { exp ->
            appendLine(
                row(
                    exp.date,
                    exp.title,
                    exp.category,
                    exp.amount,
                    exp.vendorName,
                    exp.description
                )
            )
        }
    }

    fun buildPaymentsCsv(
        payments: List<PaymentReceiptEntity>,
        units: List<UnitEntity> = emptyList()
    ): String = buildString {
        val unitMap = units.associateBy { it.id }
        append(UTF8_BOM)
        appendLine(row("تاریخ", "شماره واحد", "نام پرداخت‌کننده", "مبلغ (تومان)", "کد پیگیری", "روش پرداخت", "وضعیت", "توضیحات"))
        payments.sortedByDescending { it.createdTimestamp }.forEach { pay ->
            val unitNumber = unitMap[pay.unitId]?.unitNumber ?: pay.unitNumber
            val statusLabel = when {
                pay.status.uppercase().contains("APPROV") -> "تأیید شده"
                pay.status.uppercase().contains("REJECT") -> "رد شده"
                else -> "در انتظار بررسی"
            }
            appendLine(
                row(
                    pay.dateTime,
                    unitNumber,
                    pay.residentName,
                    pay.amount,
                    pay.trackingNumber,
                    pay.paymentMethod,
                    statusLabel,
                    pay.note
                )
            )
        }
    }

    fun exportAndShareCsv(
        context: Context,
        fileNamePrefix: String,
        title: String,
        csvContent: String
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(exportDir, "${safePrefix}_${System.currentTimeMillis()}.csv")
        file.writeText(csvContent, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        file
    }
}
