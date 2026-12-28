package com.example.util

import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.security.BuildingFinancePolicy

enum class UnitChargePaymentStatus(val persianLabel: String) {
    SETTLED("تسویه شده"),
    PENDING_VERIFICATION("در انتظار تأیید فیش"),
    OVERDUE("بدهکار")
}

enum class PaymentMethodOption(val code: String, val persianLabel: String) {
    CARD_TO_CARD("CARD_TO_CARD", "کارت‌به‌کارت"),
    SHABA_PAYA("SHABA_PAYA", "پایا / ساتنا (شبا)"),
    POS_GATEWAY("POS_GATEWAY", "درگاه / کارتخوان"),
    BANK_DEPOSIT("BANK_DEPOSIT", "فیش بانکی / نقدی");

    companion object {
        fun labelFor(code: String): String {
            val normalized = code.trim().uppercase()
            return entries.firstOrNull { it.code == normalized }?.persianLabel ?: "کارت‌به‌کارت"
        }
    }
}

data class UnitMonthlyPaymentSummary(
    val unit: UnitEntity,
    val monthlyChargeAmount: Long,
    val approvedCount: Int,
    val approvedTotal: Long,
    val pendingCount: Int,
    val pendingTotal: Long,
    val rejectedCount: Int,
    val latestPayment: PaymentReceiptEntity?,
    val status: UnitChargePaymentStatus,
    val lateFeeAmount: Long = 0L,
    val totalPayableWithLateFee: Long = unit.currentDebt.coerceAtLeast(0L)
)

data class BuildingChargeCollectionOverview(
    val totalActiveUnits: Int,
    val settledUnitsCount: Int,
    val pendingReviewUnitsCount: Int,
    val unpaidUnitsCount: Int,
    val collectionProgress: Float,
    val totalApprovedCollected: Long,
    val totalPendingAmount: Long,
    val totalOutstandingDebt: Long
)

object MonthlyChargePaymentTracker {

    fun buildUnitPaymentSummaries(
        units: List<UnitEntity>,
        payments: List<PaymentReceiptEntity>,
        monthlyChargeCalculator: (UnitEntity) -> Long,
        financePolicy: BuildingFinancePolicy? = null,
        currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day
    ): List<UnitMonthlyPaymentSummary> {
        val paymentsByUnit = payments.groupBy { it.unitId }
        val paymentsByNumber = payments.groupBy { it.unitNumber }

        return units
            .sortedBy { it.unitNumber }
            .map { unit ->
                val unitPayments = (paymentsByUnit[unit.id].orEmpty() +
                    paymentsByNumber[unit.unitNumber].orEmpty().filter { it.unitId != unit.id })
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdTimestamp }

                val approved = unitPayments.filter { it.status.uppercase().contains("APPROV") }
                val pending = unitPayments.filter { it.status.uppercase().contains("PENDING") }
                val rejected = unitPayments.filter { it.status.uppercase().contains("REJECT") }

                val status = when {
                    pending.isNotEmpty() -> UnitChargePaymentStatus.PENDING_VERIFICATION
                    unit.currentDebt > 0L -> UnitChargePaymentStatus.OVERDUE
                    else -> UnitChargePaymentStatus.SETTLED
                }

                val baseDebt = unit.currentDebt.coerceAtLeast(0L)
                val lateFee = if (status == UnitChargePaymentStatus.OVERDUE && financePolicy != null) {
                    financePolicy.calculateLateFee(baseDebt, currentJalaliDay)
                } else {
                    0L
                }

                UnitMonthlyPaymentSummary(
                    unit = unit,
                    monthlyChargeAmount = monthlyChargeCalculator(unit),
                    approvedCount = approved.size,
                    approvedTotal = approved.sumOf { it.amount },
                    pendingCount = pending.size,
                    pendingTotal = pending.sumOf { it.amount },
                    rejectedCount = rejected.size,
                    latestPayment = unitPayments.firstOrNull(),
                    status = status,
                    lateFeeAmount = lateFee,
                    totalPayableWithLateFee = baseDebt + lateFee
                )
            }
    }

    fun buildOverview(summaries: List<UnitMonthlyPaymentSummary>): BuildingChargeCollectionOverview {
        val activeSummaries = summaries.filter {
            val s = it.unit.membershipStatus.uppercase()
            s == "ACTIVE" || s == "APPROVED" || s.isBlank()
        }.ifEmpty { summaries }

        val totalActive = activeSummaries.size
        val settled = activeSummaries.count { it.status == UnitChargePaymentStatus.SETTLED }
        val pendingReview = activeSummaries.count { it.status == UnitChargePaymentStatus.PENDING_VERIFICATION }
        val unpaid = activeSummaries.count { it.status == UnitChargePaymentStatus.OVERDUE }
        val progress = if (totalActive > 0) settled.toFloat() / totalActive.toFloat() else 0f

        return BuildingChargeCollectionOverview(
            totalActiveUnits = totalActive,
            settledUnitsCount = settled,
            pendingReviewUnitsCount = pendingReview,
            unpaidUnitsCount = unpaid,
            collectionProgress = progress.coerceIn(0f, 1f),
            totalApprovedCollected = summaries.sumOf { it.approvedTotal },
            totalPendingAmount = summaries.sumOf { it.pendingTotal },
            totalOutstandingDebt = summaries.sumOf { it.unit.currentDebt.coerceAtLeast(0L) }
        )
    }
}
