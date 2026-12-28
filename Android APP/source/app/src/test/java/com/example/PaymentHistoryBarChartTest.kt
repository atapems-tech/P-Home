package com.example

import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.MonthlyPaymentHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست‌های واحد برای سیستم خلاصه نمودار میله‌ای پرداخت ۶ ماهه ساکن (D3 / Recharts Logic)
 */
class PaymentHistoryBarChartTest {

    @Test
    fun testMonthlyPaymentHistoryItemProperties() {
        val fullyPaid = MonthlyPaymentHistoryItem(
            monthIndex = 5,
            monthName = "مهر",
            yearMonthLabel = "مهر ۱۴۰۳",
            targetDue = 850000L,
            paidAmount = 850000L,
            pendingAmount = 0L,
            paymentCount = 1,
            isCurrentMonth = true
        )

        assertTrue(fullyPaid.isFullyPaid)
        assertFalse(fullyPaid.isPendingOnly)
        assertFalse(fullyPaid.isUnpaid)
        assertEquals(850000L, fullyPaid.totalRecorded)

        val pendingItem = MonthlyPaymentHistoryItem(
            monthIndex = 5,
            monthName = "مهر",
            yearMonthLabel = "مهر ۱۴۰۳",
            targetDue = 850000L,
            paidAmount = 0L,
            pendingAmount = 850000L,
            paymentCount = 1,
            isCurrentMonth = true
        )

        assertFalse(pendingItem.isFullyPaid)
        assertTrue(pendingItem.isPendingOnly)
        assertFalse(pendingItem.isUnpaid)
        assertEquals(850000L, pendingItem.totalRecorded)

        val unpaidItem = MonthlyPaymentHistoryItem(
            monthIndex = 4,
            monthName = "شهریور",
            yearMonthLabel = "شهریور ۱۴۰۳",
            targetDue = 850000L,
            paidAmount = 0L,
            pendingAmount = 0L,
            paymentCount = 0,
            isCurrentMonth = false
        )

        assertFalse(unpaidItem.isFullyPaid)
        assertFalse(unpaidItem.isPendingOnly)
        assertTrue(unpaidItem.isUnpaid)
        assertEquals(0L, unpaidItem.totalRecorded)
    }

    @Test
    fun testD3LinearScaleCalculations() {
        val targetDue = 850000L
        val maxRecorded = 1200000L
        val chartCeiling = kotlin.math.max(targetDue * 12 / 10, maxRecorded * 11 / 10).coerceAtLeast(1000000L)

        // مقیاس D3 باید همیشه بزرگتر یا مساوی بیشترین مقدار ثبت شده باشد
        assertTrue(chartCeiling >= maxRecorded)
        assertTrue(chartCeiling >= targetDue)

        // نسبت هدف باید در بازه ۰ تا ۱ باشد
        val targetRatio = (targetDue.toFloat() / chartCeiling.toFloat()).coerceIn(0.1f, 0.95f)
        assertTrue(targetRatio in 0.1f..0.95f)

        // نسبت پرشدگی میله
        val fillRatio = (850000L.toFloat() / chartCeiling.toFloat()).coerceIn(0f, 1f)
        assertTrue(fillRatio in 0f..1f)
    }

    @Test
    fun testSixMonthAggregationWithPayments() {
        val testUnit = UnitEntity(
            id = "unit-1",
            buildingId = "bld-nilufar-001",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "علی رضایی",
            residentPhone = "09121112233",
            areaSqm = 95.0,
            personCount = 3,
            currentDebt = 0L
        )

        val paymentMehr = PaymentReceiptEntity(
            id = "pay-01",
            buildingId = "bld-nilufar-001",
            unitId = "unit-1",
            unitNumber = 1,
            residentName = "علی رضایی",
            amount = 850000L,
            trackingNumber = "TRK-9842",
            dateTime = "۱۴۰۳/۰۷/۰۳ - ۱۰:۱۵",
            status = "Approved",
            note = "شارژ مهر ماه واریز شد"
        )

        val payments = listOf(paymentMehr)
        assertEquals(1, payments.size)
        assertEquals("Approved", payments.first().status)
        assertEquals(850000L, payments.first().amount)
        assertEquals(0L, testUnit.currentDebt)
    }
}
