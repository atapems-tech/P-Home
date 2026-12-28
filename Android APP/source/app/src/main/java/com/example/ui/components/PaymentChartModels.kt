package com.example.ui.components

import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.util.PersianDateUtil
import java.util.Calendar
import java.util.TimeZone

data class MonthlyPaymentHistoryItem(
    val monthIndex: Int,
    val monthName: String,
    val yearMonthLabel: String,
    val targetDue: Long,
    val paidAmount: Long,
    val pendingAmount: Long,
    val paymentCount: Int,
    val isCurrentMonth: Boolean
) {
    val totalRecorded: Long get() = paidAmount + pendingAmount
    val isFullyPaid: Boolean get() = paidAmount >= targetDue && targetDue > 0L
    val isPartiallyPaid: Boolean get() = paidAmount > 0L && targetDue > 0L && paidAmount < targetDue
    val isPendingOnly: Boolean get() = pendingAmount > 0L && paidAmount == 0L
    val isUnpaid: Boolean get() = paidAmount == 0L && pendingAmount == 0L
}

private val jalaliMonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
)

internal fun buildSixMonthPaymentHistory(
    payments: List<PaymentReceiptEntity>,
    currentUnit: UnitEntity?,
    targetDue: Long
): List<MonthlyPaymentHistoryItem> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"))
    val currentJalali = PersianDateUtil.gregorianToJalali(
        gy = cal.get(Calendar.YEAR),
        gm = cal.get(Calendar.MONTH) + 1,
        gd = cal.get(Calendar.DAY_OF_MONTH)
    )

    val monthSlots = (5 downTo 0).mapIndexed { slotIdx, offset ->
        var jm = currentJalali.month - offset
        var jy = currentJalali.year
        while (jm <= 0) {
            jm += 12
            jy -= 1
        }
        val name = jalaliMonthNames[jm - 1]
        val yearStr = PersianDateUtil.toPersianDigits(jy.toString())
        val isCurrent = (offset == 0)
        val label = if (isCurrent) "$name $yearStr (جاری)" else "$name $yearStr"
        val twoDigitAscii = "%02d".format(jm)
        val twoDigitPersian = PersianDateUtil.toPersianDigits(twoDigitAscii)
        Triple(slotIdx, Triple(name, label, Triple(twoDigitAscii, twoDigitPersian, isCurrent)), jy)
    }

    val otherMonthKeys = monthSlots.dropLast(1).map { it.second.third.first to it.second.first }

    return monthSlots.map { (slotIdx, meta, _) ->
        val (name, label, flags) = meta
        val (monthAscii, monthPersian, isCurrent) = flags
        val matchingPayments = payments.filter { p ->
            val dateStr = p.paymentDate.ifBlank { p.dateTime }
            val noteStr = p.note
            val matchesThisMonth = dateStr.contains("/$monthAscii/") ||
                dateStr.contains("/$monthPersian/") ||
                noteStr.contains(name)
            if (isCurrent) {
                matchesThisMonth || !matchesAnyOtherMonth(p, otherMonthKeys)
            } else {
                matchesThisMonth
            }
        }

        val approvedPaid = matchingPayments
            .filter { it.status.equals("Approved", true) || it.status.equals("APPROVED", true) }
            .sumOf { it.amount }

        val pendingPaid = matchingPayments
            .filter { it.status.contains("Pending", true) || it.status.contains("PENDING", true) }
            .sumOf { it.amount }

        MonthlyPaymentHistoryItem(
            monthIndex = slotIdx,
            monthName = name,
            yearMonthLabel = label,
            targetDue = targetDue,
            paidAmount = approvedPaid,
            pendingAmount = pendingPaid,
            paymentCount = matchingPayments.size,
            isCurrentMonth = isCurrent
        )
    }
}

private fun matchesAnyOtherMonth(
    p: PaymentReceiptEntity,
    otherKeys: List<Pair<String, String>>
): Boolean {
    val text = "${p.paymentDate} ${p.dateTime} ${p.note}"
    return otherKeys.any { (asciiNum, name) ->
        val persianNum = PersianDateUtil.toPersianDigits(asciiNum)
        text.contains("/$asciiNum/") || text.contains("/$persianNum/") || text.contains(name)
    }
}
