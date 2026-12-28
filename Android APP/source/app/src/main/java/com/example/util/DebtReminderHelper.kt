package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.UnitEntity
import com.example.data.security.BuildingFinancePolicy

object DebtReminderHelper {

    fun buildReminderMessage(
        buildingName: String,
        unit: UnitEntity,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String
    ): String {
        val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
        val residentTitle = unit.residentName.ifBlank { "همسایه گرامی" }
        val baseDebt = unit.currentDebt.coerceAtLeast(0L)
        val lateFee = policy?.calculateLateFee(baseDebt) ?: 0L
        val totalPayable = baseDebt + lateFee

        return buildString {
            appendLine("$residentTitle، ساکن محترم واحد ${unit.unitNumber} ($safeBuilding)")
            appendLine("یادآوری پرداخت شارژ معوقه:")
            appendLine("• مانده بدهی: ${formatCurrency(baseDebt)}")
            if (lateFee > 0L && policy != null) {
                appendLine("• جریمه دیرکرد (${policy.lateFeePercent}%): ${formatCurrency(lateFee)}")
                appendLine("• مبلغ قابل پرداخت: ${formatCurrency(totalPayable)}")
            }
            if (policy != null) {
                appendLine("• مهلت پرداخت ماهانه: روز ${policy.paymentDueDayOfMonth} هر ماه")
                if (policy.hasBankInfo()) {
                    appendLine("— اطلاعات واریز —")
                    if (policy.bankName.isNotBlank()) appendLine("بانک: ${policy.bankName}")
                    if (policy.accountHolderName.isNotBlank()) appendLine("صاحب حساب: ${policy.accountHolderName}")
                    if (policy.cardNumber.isNotBlank()) appendLine("شماره کارت: ${policy.formattedCardNumber()}")
                    if (policy.iban.isNotBlank()) appendLine("شماره شبا: ${policy.formattedIban()}")
                }
            }
            appendLine("لطفاً پس از واریز، رسید بانکی را در سامانه P-Home ثبت نمایید. با سپاس.")
        }.trim()
    }

    fun openSmsReminder(
        context: Context,
        phoneNumber: String,
        message: String
    ): Boolean {
        val digits = phoneNumber.filter { it.isDigit() || it == '+' }
        return try {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$digits")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(smsIntent)
            true
        } catch (_: Throwable) {
            shareReminderText(context, message)
        }
    }

    fun buildBulkOverdueMessage(
        buildingName: String,
        debtorUnits: List<UnitEntity>,
        policy: BuildingFinancePolicy?,
        formatCurrency: (Long) -> String
    ): String {
        val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
        val totalDebt = debtorUnits.sumOf { it.currentDebt.coerceAtLeast(0L) }
        return buildString {
            appendLine("یادآوری پرداخت شارژ معوقه - $safeBuilding")
            appendLine("تعداد واحدهای بدهکار: ${PersianDateUtil.formatInt(debtorUnits.size)} | جمع بدهی: ${formatCurrency(totalDebt)}")
            if (policy != null) {
                appendLine("مهلت پرداخت: روز ${PersianDateUtil.formatInt(policy.paymentDueDayOfMonth)} هر ماه")
                if (policy.hasBankInfo()) {
                    if (policy.cardNumber.isNotBlank()) appendLine("کارت: ${policy.formattedCardNumber()}")
                    if (policy.iban.isNotBlank()) appendLine("شبا: ${policy.formattedIban()}")
                }
            }
            appendLine("لطفاً پس از واریز، رسید را در سامانه P-Home ثبت نمایید. با سپاس.")
        }.trim()
    }

    fun openBulkSmsReminder(
        context: Context,
        debtorUnits: List<UnitEntity>,
        message: String
    ): Boolean {
        val recipients = debtorUnits
            .map { unit -> unit.residentPhone.filter { it.isDigit() || it == '+' } }
            .filter { it.length >= 7 }
            .distinct()
        if (recipients.isEmpty()) return shareReminderText(context, message)
        return try {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${recipients.joinToString(";")}")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(smsIntent)
            true
        } catch (_: Throwable) {
            shareReminderText(context, message)
        }
    }

    fun shareReminderText(
        context: Context,
        message: String
    ): Boolean {
        return try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "ارسال یادآوری شارژ معوقه").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Throwable) {
            false
        }
    }
}
