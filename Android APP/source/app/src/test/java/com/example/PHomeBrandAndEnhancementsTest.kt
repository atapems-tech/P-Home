package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.OrderChatStore
import com.example.util.PersianDateUtil
import com.example.util.StatementPeriodFilter
import com.example.util.UnitStatementExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PHomeBrandAndEnhancementsTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("phome_order_chat_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun orderChatStore_tracksUnreadCountsPerRoleAndOrder() {
        val store = OrderChatStore(context)
        val buildingId = "bld_unread_test"
        store.loadForBuilding(buildingId)

        // Resident sends two messages on order A and one on order B
        store.sendMessage(
            buildingId = buildingId,
            orderId = "ord_a",
            senderRole = "RESIDENT",
            senderName = "واحد ۳",
            rawBody = "سلام، شیر آشپزخانه نشتی دارد",
            timestamp = 1_000L
        )
        store.sendMessage(
            buildingId = buildingId,
            orderId = "ord_a",
            senderRole = "RESIDENT",
            senderName = "واحد ۳",
            rawBody = "عصر ساعت ۵ منزل هستیم",
            timestamp = 2_000L
        )
        store.sendMessage(
            buildingId = buildingId,
            orderId = "ord_b",
            senderRole = "TECHNICIAN",
            senderName = "تکنسین احمدی",
            rawBody = "قطعه آماده است",
            timestamp = 3_000L
        )

        // Own-role messages never count as unread
        assertEquals(0, store.unreadCountForOrder("ord_a", "RESIDENT"))
        assertEquals(1, store.unreadCountForOrder("ord_b", "RESIDENT"))

        // Manager sees both orders as unread
        assertEquals(2, store.unreadCountForOrder("ord_a", "MANAGER"))
        assertEquals(1, store.unreadCountForOrder("ord_b", "MANAGER"))

        // Marking ord_a read for Manager clears only ord_a for Manager
        store.markOrderRead(buildingId, "ord_a", "MANAGER", upToTimestamp = 2_000L)
        assertEquals(0, store.unreadCountForOrder("ord_a", "MANAGER"))
        assertEquals(1, store.unreadCountForOrder("ord_b", "MANAGER"))
        assertEquals(2, store.unreadCountForOrder("ord_a", "TECHNICIAN"))

        // A new message after read timestamp increments unread again
        store.sendMessage(
            buildingId = buildingId,
            orderId = "ord_a",
            senderRole = "TECHNICIAN",
            senderName = "تکنسین احمدی",
            rawBody = "ساعت ۵ مراجعه می‌کنم",
            timestamp = 4_000L
        )
        assertEquals(1, store.unreadCountForOrder("ord_a", "MANAGER"))
        assertEquals(1, store.unreadCountForOrder("ord_a", "RESIDENT"))
        assertEquals(0, store.unreadCountForOrder("ord_a", "TECHNICIAN"))
    }

    @Test
    fun unitStatementExporter_filtersByShamsiPeriodAndUsesPHomeBrand() {
        val nowMillis = System.currentTimeMillis()
        val nowJalali = PersianDateUtil.currentJalaliDate(nowMillis)

        fun monthsAgo(offset: Int): String {
            var y = nowJalali.year
            var m = nowJalali.month - offset
            while (m <= 0) {
                m += 12
                y -= 1
            }
            return PersianDateUtil.formatJalaliDate(PersianDateUtil.JalaliDate(y, m, 10))
        }

        val currentMonthPayment = PaymentReceiptEntity(
            id = "p1",
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 2,
            residentName = "سارا رضایی",
            amount = 500_000L,
            trackingNumber = "TRK-NOW",
            paymentDate = monthsAgo(0),
            status = "APPROVED"
        )
        val twoMonthsAgoPayment = PaymentReceiptEntity(
            id = "p2",
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 2,
            residentName = "سارا رضایی",
            amount = 400_000L,
            trackingNumber = "TRK-2M",
            paymentDate = monthsAgo(2),
            status = "APPROVED"
        )
        val fiveMonthsAgoPayment = PaymentReceiptEntity(
            id = "p3",
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 2,
            residentName = "سارا رضایی",
            amount = 300_000L,
            trackingNumber = "TRK-5M",
            paymentDate = monthsAgo(5),
            status = "PENDING"
        )
        val allPayments = listOf(currentMonthPayment, twoMonthsAgoPayment, fiveMonthsAgoPayment)

        val currentOnly = UnitStatementExporter.filterPayments(allPayments, StatementPeriodFilter.CURRENT_MONTH, nowMillis)
        assertEquals(listOf("p1"), currentOnly.map { it.id })

        val last3 = UnitStatementExporter.filterPayments(allPayments, StatementPeriodFilter.LAST_3_MONTHS, nowMillis)
        assertEquals(listOf("p1", "p2"), last3.map { it.id })

        val all = UnitStatementExporter.filterPayments(allPayments, StatementPeriodFilter.ALL, nowMillis)
        assertEquals(3, all.size)

        val unit = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 2,
            floorNumber = 1,
            residentName = "سارا رضایی",
            residentPhone = "09120000002",
            areaSqm = 100.0,
            currentDebt = 150_000L
        )
        val statementText = UnitStatementExporter.buildStatementText(
            buildingName = "مجتمع آسمان",
            unit = unit,
            monthlyChargeAmount = 500_000L,
            debtSplit = null,
            payments = last3,
            policy = null,
            periodLabel = StatementPeriodFilter.LAST_3_MONTHS.labelFa
        )
        assertTrue(statementText.contains("P-Home"))
        assertFalse(statementText.contains("پارمیس"))
        assertTrue(statementText.contains("۳ ماه اخیر"))
        assertTrue(statementText.contains("TRK-NOW"))
        assertTrue(statementText.contains("TRK-2M"))
        assertFalse(statementText.contains("TRK-5M"))
        assertTrue(statementText.contains("۹۰۰,۰۰۰"))
    }

    @Test
    fun orderChat_computesLastSenderRoleAndQuickRepliesPerRole() {
        val store = OrderChatStore(context)
        val bld = "bld_await_test"
        store.loadForBuilding(bld)
        store.sendMessage(bld, "o1", "RESIDENT", "واحد ۱", rawBody = "درخواست بررسی", timestamp = 1_000L)
        store.sendMessage(bld, "o1", "TECHNICIAN", "تکنسین", rawBody = "در راهم", timestamp = 2_000L)
        store.sendMessage(bld, "o2", "MANAGER", "مدیر", rawBody = "تأیید شد", timestamp = 1_500L)

        val lastSenders = OrderChatStore.computeLastSenderRoleByOrder(store.messagesFlow.value)
        assertEquals("TECHNICIAN", lastSenders["o1"])
        assertEquals("MANAGER", lastSenders["o2"])

        val managerState = com.example.ui.components.DataGovernanceUiState(
            role = com.example.ui.viewmodel.UserRole.MANAGER,
            orderLastSenderRoles = lastSenders
        )
        assertTrue(managerState.isOrderAwaitingReply("o1"))
        assertFalse(managerState.isOrderAwaitingReply("o2"))

        assertTrue(com.example.ui.components.quickRepliesForRole("MANAGER").isNotEmpty())
        assertTrue(com.example.ui.components.quickRepliesForRole("RESIDENT").isNotEmpty())
        assertTrue(com.example.ui.components.quickRepliesForRole("TECHNICIAN").isNotEmpty())
    }

    @Test
    fun unifiedNotifications_includesUnreadOrderChatItem() {
        val items = com.example.ui.components.UnifiedNotificationAggregator.buildItems(
            role = com.example.ui.viewmodel.UserRole.MANAGER,
            pendingUnits = emptyList(),
            pendingPayments = emptyList(),
            debtorUnitsCount = 0,
            residentUnitDebt = 0L,
            tickets = emptyList(),
            repairOrders = emptyList(),
            scheduledServices = emptyList(),
            warranties = emptyList(),
            announcements = emptyList(),
            activePollsCount = 0,
            unreadMessagesCount = 0,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
            unreadOrderChatCount = 4
        )
        val chatItem = items.firstOrNull { it.id == "unread_order_chat" }
        assertTrue(chatItem != null)
        assertEquals(com.example.ui.components.NotificationTargetAction.OPEN_REPAIR_ORDERS, chatItem?.targetAction)
        assertTrue(chatItem?.title?.contains("۴") == true)
    }

    @Test
    fun unitStatementExporter_buildsSortedDebtorsSummaryWithPHomeBrand() {
        val u1 = UnitEntity(id = "u1", buildingId = "b1", unitNumber = 1, floorNumber = 1, residentName = "علی", residentPhone = "09120000001", areaSqm = 90.0, currentDebt = 200_000L)
        val u2 = UnitEntity(id = "u2", buildingId = "b1", unitNumber = 2, floorNumber = 1, residentName = "رضا", residentPhone = "09120000002", areaSqm = 100.0, currentDebt = 0L)
        val u3 = UnitEntity(id = "u3", buildingId = "b1", unitNumber = 3, floorNumber = 2, residentName = "مریم", residentPhone = "09120000003", areaSqm = 110.0, currentDebt = 800_000L)

        val split = com.example.data.repository.UnitDebtSplit(
            unitId = "u3",
            ownerName = "آقای کاظمی",
            ownerDebt = 500_000L,
            tenantName = "مریم",
            tenantDebt = 300_000L
        )
        val text = UnitStatementExporter.buildDebtorsSummaryText(
            buildingName = "برج سپهر",
            units = listOf(u1, u2, u3),
            debtSplits = mapOf("u3" to split)
        )
        assertTrue(text.contains("P-Home"))
        assertFalse(text.contains("پارمیس"))
        assertTrue(text.contains("۲ واحد"))
        assertTrue(text.contains("۱,۰۰۰,۰۰۰"))
        assertTrue(text.indexOf("واحد ۳") < text.indexOf("واحد ۱"))
        assertFalse(text.contains("واحد ۲"))
        assertTrue(text.contains("۵۰۰,۰۰۰"))
        assertTrue(text.contains("۳۰۰,۰۰۰"))
    }
}
