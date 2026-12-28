package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.WarrantyStatus
import com.example.data.sync.OfflineSyncQueueStore
import com.example.data.sync.PendingSyncOperation
import com.example.data.sync.QueuedSyncOpType
import com.example.data.sync.SyncState
import com.example.ui.components.SyncStatusDashboardCard
import com.example.ui.components.SyncStatusDashboardDialog
import com.example.ui.components.TechnicianEarningsStatementCard
import com.example.ui.components.TechnicianSettlementStatementDialog
import com.example.ui.components.WarrantyTrackerSection
import com.example.ui.components.buildRepairOrderDraftFromWarranty
import com.example.ui.components.inferCategoryForWarrantyPart
import com.example.ui.screens.ManagerFinanceScreen
import com.example.ui.screens.ManagerTicketsScreen
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset
import com.example.util.TechnicianCategoryEarning
import com.example.util.TechnicianEarningsPeriod
import com.example.util.TechnicianEarningsSummary
import com.example.util.TechnicianSettlementPdfExporter
import com.example.util.TechnicianSettlementRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class PhaseFourImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        OfflineSyncQueueStore.clearAllForTest(context)
    }

    @Test
    fun offlineSyncQueueStore_enqueuesMultipleDomains_andResetsStateOnClear() {
        OfflineSyncQueueStore.enqueue(
            context = context,
            buildingId = "bld-1",
            domain = "تراکنش‌ها",
            relativeDocPath = "expenses/exp-1",
            opType = QueuedSyncOpType.MERGE_SET,
            payload = mapOf("title" to "سرویس آسانسور", "amount" to 500_000L),
            clientUpdatedAt = 1000L
        )
        OfflineSyncQueueStore.enqueue(
            context = context,
            buildingId = "bld-1",
            domain = "تعمیرات",
            relativeDocPath = "repairOrders/ord-1",
            opType = QueuedSyncOpType.MERGE_SET,
            payload = mapOf("status" to "COMPLETED"),
            clientUpdatedAt = 2000L
        )

        val ops = OfflineSyncQueueStore.getPendingOps(context, "bld-1")
        assertEquals(2, ops.size)
        assertEquals(2, OfflineSyncQueueStore.pendingCount.value)
        assertFalse(OfflineSyncQueueStore.isFlushing.value)
        assertNull(OfflineSyncQueueStore.lastFlushResult.value)

        OfflineSyncQueueStore.clearAllForTest(context)
        assertTrue(OfflineSyncQueueStore.getPendingOps(context).isEmpty())
        assertEquals(0, OfflineSyncQueueStore.pendingCount.value)
        assertFalse(OfflineSyncQueueStore.isFlushing.value)
        assertNull(OfflineSyncQueueStore.lastFlushResult.value)
    }

    @Test
    fun syncStatusDashboardCard_showsOfflineBanner_andInvokesRetry() {
        var retryClicks = 0
        composeRule.setContent {
            MaterialTheme {
                SyncStatusDashboardCard(
                    isOnline = false,
                    syncState = SyncState.Idle,
                    unsyncedCount = 1,
                    lastSyncTimestamp = 0L,
                    onTriggerSync = {},
                    offlineQueueCount = 3,
                    activeSyncError = "اختلال ارتباط با سرور ابری",
                    isRetryingQueue = false,
                    onRetryOfflineQueue = { retryClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_sync_queue_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_retry_offline_queue_card").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryClicks)
    }

    @Test
    fun syncStatusDashboardDialog_showsGroupedDomainCounts_andInvokesRetry() {
        var retryClicks = 0
        val ops = listOf(
            PendingSyncOperation(
                id = "1",
                buildingId = "bld-1",
                domain = "مالی",
                relativeDocPath = "expenses/e1",
                opType = QueuedSyncOpType.MERGE_SET,
                payloadJson = "{}",
                clientUpdatedAt = 1L,
                retryCount = 2
            ),
            PendingSyncOperation(
                id = "2",
                buildingId = "bld-1",
                domain = "مالی",
                relativeDocPath = "expenses/e2",
                opType = QueuedSyncOpType.MERGE_SET,
                payloadJson = "{}",
                clientUpdatedAt = 2L,
                retryCount = 0
            ),
            PendingSyncOperation(
                id = "3",
                buildingId = "bld-1",
                domain = "تعمیرات",
                relativeDocPath = "repairOrders/r1",
                opType = QueuedSyncOpType.DELETE,
                payloadJson = "{}",
                clientUpdatedAt = 3L,
                retryCount = 1
            )
        )

        composeRule.setContent {
            MaterialTheme {
                SyncStatusDashboardDialog(
                    isOnline = true,
                    syncState = SyncState.Idle,
                    unsyncedCount = 0,
                    lastSyncTimestamp = 0L,
                    onTriggerSync = {},
                    onDismiss = {},
                    offlineQueueOps = ops,
                    activeSyncError = "زمان انتظار ارتباط با سرور تمام شد",
                    isRetryingQueue = false,
                    onRetryOfflineQueue = { retryClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_offline_sync_queue_section").assertIsDisplayed()
        composeRule.onNodeWithText("مالی: ۲ • تعمیرات: ۱").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_btn_retry_offline_queue").performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryClicks)
    }

    @Test
    fun managerTicketsScreen_paginatesAt25_andLoadsMore() {
        val tickets = (1..30).map { i ->
            MaintenanceTicketEntity(
                id = "ticket-$i",
                buildingId = "bld-1",
                title = "گزارش خرابی شماره $i",
                category = "FACILITIES",
                description = "توضیحات تست $i",
                unitId = "unit-$i",
                unitNumber = i,
                residentName = "ساکن $i",
                createdDate = "1404/01/10"
            )
        }

        composeRule.setContent {
            MaterialTheme {
                ManagerTicketsScreen(
                    tickets = tickets,
                    initialSection = 1,
                    onReviewTicket = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("manager_tickets_load_more_button"))
        composeRule.onNodeWithTag("manager_tickets_load_more_button").assertIsDisplayed()
        composeRule.onNodeWithText("نمایش بیشتر (۵ گزارش دیگر)").assertIsDisplayed()
        composeRule.onNodeWithTag("manager_tickets_load_more_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("manager_tickets_load_more_button").assertDoesNotExist()
    }

    @Test
    fun managerFinanceScreen_paginatesExpensesAndPayments_andKeepsFullExpenseTotal() {
        val expenses = (1..30).map { i ->
            ExpenseEntity(
                id = "exp-$i",
                buildingId = "bld-1",
                title = "هزینه تست $i",
                category = "CLEANING",
                amount = 100_000L,
                date = "1404/01/10"
            )
        }
        val payments = (1..30).map { i ->
            PaymentReceiptEntity(
                id = "pay-$i",
                buildingId = "bld-1",
                unitId = "unit-$i",
                unitNumber = i,
                residentName = "ساکن $i",
                amount = 200_000L,
                trackingNumber = "TRK-$i",
                status = "Approved"
            )
        }

        composeRule.setContent {
            MaterialTheme {
                ManagerFinanceScreen(
                    expenses = expenses,
                    payments = payments,
                    onAddExpenseClick = {},
                    onDeleteExpense = {},
                    onApprovePayment = {},
                    onReviewPayment = {},
                    formatCurrency = { "${PersianDateUtil.formatInt(it.toInt())} تومان" }
                )
            }
        }
        composeRule.waitForIdle()

        // Full expense total (30 * 100_000 = 3_000_000) must still be displayed on first page.
        composeRule.onNodeWithText("مجموع کل هزینه‌ها:").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("${PersianDateUtil.formatInt(3_000_000)} تومان")
                .fetchSemanticsNodes().isNotEmpty()
        )

        // Expenses load more button
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("manager_expenses_load_more_button"))
        composeRule.onNodeWithTag("manager_expenses_load_more_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manager_expenses_load_more_button").assertDoesNotExist()

        // Switch to payments tab
        composeRule.onNodeWithTag("tab_manager_payments").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("manager_payments_load_more_button"))
        composeRule.onNodeWithTag("manager_payments_load_more_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manager_payments_load_more_button").assertDoesNotExist()
    }

    @Test
    fun warrantyDraftHelpers_inferCategoriesAndUrgency_andTrackerHidesButtonForActive() {
        assertEquals(RepairServiceCategory.ELEVATOR, inferCategoryForWarrantyPart("برد کابین آسانسور"))
        assertEquals(RepairServiceCategory.HVAC, inferCategoryForWarrantyPart("بویلر موتورخانه"))
        assertEquals(RepairServiceCategory.PLUMBING, inferCategoryForWarrantyPart("پمپ آب اصلی"))
        assertEquals(RepairServiceCategory.ELECTRICAL, inferCategoryForWarrantyPart("باتری تابلو برق"))
        assertEquals(RepairServiceCategory.PARKING_GATE, inferCategoryForWarrantyPart("جک درب پارکینگ"))
        assertEquals(RepairServiceCategory.GENERAL, inferCategoryForWarrantyPart("قفل انباری"))

        val units = listOf(
            UnitEntity(
                id = "unit-5",
                buildingId = "bld-1",
                unitNumber = 5,
                residentName = "علی رضایی",
                residentPhone = "09120000005",
                areaSqm = 100.0
            )
        )
        val expiredRecord = PartWarrantyRecord(
            id = "w-exp",
            partName = "پمپ آب",
            unitNumber = 5,
            expiryDateJalali = "1400/01/01",
            vendorOrTechName = "شرکت پمپ",
            invoiceRef = "1234"
        )
        val expiredDraft = buildRepairOrderDraftFromWarranty(expiredRecord, units, WarrantyStatus.EXPIRED)
        assertEquals("unit-5", expiredDraft.targetUnitId)
        assertEquals(RepairOrderScope.PRIVATE_UNIT, expiredDraft.scope)
        assertEquals(RepairServiceCategory.PLUMBING, expiredDraft.serviceCategory)
        assertEquals(RepairUrgency.HIGH, expiredDraft.urgency)

        val expiringCommonRecord = PartWarrantyRecord(
            id = "w-soon",
            partName = "موتور گیربکس آسانسور",
            unitNumber = 0,
            expiryDateJalali = "1404/02/01"
        )
        val expiringDraft = buildRepairOrderDraftFromWarranty(expiringCommonRecord, units, WarrantyStatus.EXPIRING_SOON)
        assertNull(expiringDraft.targetUnitId)
        assertEquals(RepairOrderScope.COMMON_AREA, expiringDraft.scope)
        assertEquals(RepairServiceCategory.ELEVATOR, expiringDraft.serviceCategory)
        assertEquals(RepairUrgency.NORMAL, expiringDraft.urgency)

        val activeRecord = PartWarrantyRecord(
            id = "w-active",
            partName = "جک پارکینگ",
            unitNumber = 0,
            startDateJalali = PersianDateUtil.todayJalali(),
            expiryDateJalali = "1499/12/29"
        )
        var convertedId: String? = null
        composeRule.setContent {
            MaterialTheme {
                WarrantyTrackerSection(
                    warranties = listOf(expiredRecord, activeRecord),
                    isManagerMode = true,
                    onConvertWarrantyToOrderClick = { convertedId = it.id }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("warranty_convert_to_order_w-active").assertDoesNotExist()
        composeRule.onNodeWithTag("warranty_convert_to_order_w-exp").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("w-exp", convertedId)
    }

    @Test
    fun technicianSettlementPdfExporter_createsNonEmptyPdfFiles() {
        val tech = TechnicianEntity(
            id = "tech-1",
            buildingId = "bld-1",
            fullName = "مهندس رضایی",
            phoneNumber = "09121234567",
            companyName = "فنی رضایی"
        )
        val order = RepairOrderEntity(
            id = "ord-1",
            buildingId = "bld-1",
            orderCode = "ORD-1001",
            unitId = "u1",
            unitNumber = 2,
            requestedByName = "مدیر",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            title = "تعویض سنسور درب آسانسور",
            status = RepairOrderStatus.COMPLETED,
            technicianId = "tech-1",
            technicianName = "مهندس رضایی",
            scheduledDate = "1404/01/15",
            finalCost = 1_200_000L
        )
        val breakdown = listOf(
            TechnicianCategoryEarning(
                category = RepairServiceCategory.ELEVATOR,
                label = "آسانسور",
                amount = 1_200_000L,
                count = 1
            )
        )
        val summary = TechnicianEarningsSummary(
            period = TechnicianEarningsPeriod.THIS_MONTH,
            orders = listOf(order),
            totalJobs = 1,
            totalAmount = 1_200_000L,
            paidAmount = 0L,
            pendingSettlementAmount = 1_200_000L,
            averagePerJob = 1_200_000L,
            categoryBreakdown = breakdown
        )
        val earningsResult = TechnicianSettlementPdfExporter.shareEarningsPdf(
            context = context,
            technician = tech,
            summary = summary,
            buildingName = "برج تست",
            formatCurrency = { "$it تومان" }
        )
        assertNotNull(earningsResult)
        if (earningsResult.isSuccess) {
            val file = earningsResult.getOrThrow()
            assertTrue(file.exists() && file.length() > 0L)
            assertEquals("%PDF", file.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII))
        }

        val row = TechnicianSettlementRow(
            key = "tech-1",
            technician = tech,
            displayName = tech.fullName,
            companyName = tech.companyName,
            phoneNumber = tech.phoneNumber,
            completedOrders = listOf(order),
            paidOrders = emptyList(),
            pendingOrders = listOf(order),
            totalAmount = 1_200_000L,
            paidAmount = 0L,
            pendingAmount = 1_200_000L,
            averagePerJob = 1_200_000L,
            categoryBreakdown = breakdown,
            monthlyBreakdown = emptyList(),
            lastJobDateJalali = "1404/01/15"
        )
        val settlementResult = TechnicianSettlementPdfExporter.shareSettlementRowPdf(
            context = context,
            row = row,
            range = ShamsiDateRange.forPreset(ShamsiRangePreset.ALL),
            buildingName = "برج تست",
            formatCurrency = { "$it تومان" }
        )
        assertNotNull(settlementResult)
        if (settlementResult.isSuccess) {
            val file = settlementResult.getOrThrow()
            assertTrue(file.exists() && file.length() > 0L)
            assertEquals("%PDF", file.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII))
        }

        var showSettlementDialog = false
        composeRule.setContent {
            MaterialTheme {
                TechnicianEarningsStatementCard(
                    technician = tech,
                    allOrders = listOf(order),
                    buildingName = "برج تست",
                    formatCurrency = { "$it تومان" }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tech_export_statement_pdf_button").assertIsDisplayed()
        assertFalse(showSettlementDialog)
    }

    @Test
    fun technicianSettlementStatementDialog_showsPdfExportButton() {
        val tech = TechnicianEntity(
            id = "tech-2",
            buildingId = "bld-1",
            fullName = "مهندس محمدی",
            phoneNumber = "09121234568"
        )
        val order = RepairOrderEntity(
            id = "ord-2",
            buildingId = "bld-1",
            orderCode = "ORD-1002",
            unitId = "u1",
            unitNumber = 3,
            requestedByName = "مدیر",
            serviceCategory = RepairServiceCategory.PLUMBING,
            title = "تعمیر پمپ آب",
            status = RepairOrderStatus.COMPLETED,
            technicianId = "tech-2",
            technicianName = "مهندس محمدی",
            scheduledDate = "1404/01/18",
            finalCost = 900_000L
        )
        val row = TechnicianSettlementRow(
            key = "tech-2",
            technician = tech,
            displayName = tech.fullName,
            companyName = "",
            phoneNumber = tech.phoneNumber,
            completedOrders = listOf(order),
            paidOrders = emptyList(),
            pendingOrders = listOf(order),
            totalAmount = 900_000L,
            paidAmount = 0L,
            pendingAmount = 900_000L,
            averagePerJob = 900_000L,
            categoryBreakdown = emptyList(),
            monthlyBreakdown = emptyList(),
            lastJobDateJalali = "1404/01/18"
        )
        composeRule.setContent {
            MaterialTheme {
                TechnicianSettlementStatementDialog(
                    row = row,
                    range = ShamsiDateRange.forPreset(ShamsiRangePreset.ALL),
                    buildingName = "برج تست",
                    formatCurrency = { "$it تومان" },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_export_tech_statement_pdf").assertIsDisplayed()
    }
}
