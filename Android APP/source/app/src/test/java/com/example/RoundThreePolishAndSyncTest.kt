package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.AccountingEnhancementsStore
import com.example.data.repository.BuildingDocumentItem
import com.example.data.repository.BuildingOperationsStore
import com.example.data.repository.EmergencyContactItem
import com.example.data.repository.RecurringExpenseTemplate
import com.example.data.repository.ReserveFundSettings
import com.example.data.repository.UnitDebtSplit
import com.example.data.repository.UnitHandoverRecord
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.BuildingDocumentsArchiveDialog
import com.example.ui.components.MonthlyAutomationReminderCard
import com.example.ui.components.ReserveFundBreakdownCard
import com.example.ui.screens.ManagerDashboardScreen
import com.example.ui.screens.TechnicianDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.TechnicianTab
import com.example.util.DebtReminderHelper
import com.example.util.PersianDateUtil
import com.example.util.UnitStatementExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoundThreePolishAndSyncTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun reserveFundSettings_calculatesBalancesProgressAndMonthlyFlags() {
        val settings = ReserveFundSettings(
            allocationPercent = 20.0,
            targetAmount = 50_000_000L,
            openingReserveBalance = 5_000_000L,
            manualAdjustment = 1_000_000L,
            lastChargeIssuedMonth = "1404-01",
            lastLateFeeAppliedMonth = "1404-02"
        )
        // 20% of 100M = 20M + 5M + 1M = 26M
        assertEquals(26_000_000L, settings.computeReserveBalance(100_000_000L))
        assertEquals(74_000_000L, settings.computeOperatingBalance(100_000_000L))
        assertEquals(0.52f, settings.reserveProgress(100_000_000L), 0.001f)
        assertFalse(settings.needsMonthlyCharge("1404-01"))
        assertTrue(settings.needsMonthlyCharge("1404-02"))
        assertFalse(settings.needsMonthlyLateFee("1404-02"))
        assertTrue(settings.needsMonthlyLateFee("1404-03"))
    }

    @Test
    fun accountingStore_mergesRemoteReserveFundTemplatesAndDebtSplitsByUpdatedAt() {
        val store = AccountingEnhancementsStore(context)
        val bldId = "r3_bld_acct"
        store.loadForBuilding(bldId)

        val savedLocalReserve = store.saveReserveFund(
            bldId,
            ReserveFundSettings(allocationPercent = 15.0, updatedAt = 1_000L)
        )
        assertFalse(
            store.applyRemoteReserveFund(
                bldId,
                ReserveFundSettings(allocationPercent = 40.0, updatedAt = 500L)
            )
        )
        assertEquals(15.0, store.getReserveFund(bldId).allocationPercent, 0.01)
        assertTrue(
            store.applyRemoteReserveFund(
                bldId,
                ReserveFundSettings(allocationPercent = 30.0, updatedAt = savedLocalReserve.updatedAt + 100L)
            )
        )
        assertEquals(30.0, store.getReserveFund(bldId).allocationPercent, 0.01)

        val localTpl = store.addTemplate(bldId, "برق مشاعات", "UTILITIES", 2_000_000L)!!
        store.mergeRemoteTemplates(
            bldId,
            listOf(
                RecurringExpenseTemplate(
                    id = localTpl.id,
                    buildingId = bldId,
                    title = "برق مشاعات قدیمی",
                    defaultAmount = 1_000_000L,
                    updatedAt = 1L
                ),
                RecurringExpenseTemplate(
                    id = "tpl_remote_1",
                    buildingId = bldId,
                    title = "سرویس آسانسور",
                    defaultAmount = 3_500_000L,
                    updatedAt = System.currentTimeMillis() + 5000L
                )
            )
        )
        val templates = store.templates.value
        assertEquals("برق مشاعات", templates.first { it.id == localTpl.id }.title)
        assertTrue(templates.any { it.id == "tpl_remote_1" && it.defaultAmount == 3_500_000L })

        store.saveDebtSplit(bldId, UnitDebtSplit(unitId = "u1", ownerDebt = 1_000_000L, updatedAt = 2_000L))
        store.mergeRemoteDebtSplits(
            bldId,
            mapOf(
                "u1" to UnitDebtSplit(unitId = "u1", ownerDebt = 999L, updatedAt = 1_000L),
                "u2" to UnitDebtSplit(unitId = "u2", tenantDebt = 750_000L, updatedAt = 3_000L)
            )
        )
        assertEquals(1_000_000L, store.getDebtSplit(bldId, "u1")?.ownerDebt)
        assertEquals(750_000L, store.getDebtSplit(bldId, "u2")?.tenantDebt)
    }

    @Test
    fun operationsStore_managesDocumentsArchiveAndMergesRemoteEntities() {
        val store = BuildingOperationsStore(context)
        val bldId = "r3_bld_ops"
        store.loadForBuilding(bldId)

        val bylaws = store.addOrUpdateDocument(
            buildingId = bldId,
            title = "اساسنامه مجتمع پارمیس",
            category = BuildingDocumentItem.CAT_BYLAWS,
            dateJalali = "1404/01/15",
            summary = "مصوب مجمع عمومی",
            content = "ساعت سکوت ساختمان از ۲۳ تا ۷ صبح است.",
            isPinned = true
        )!!
        val shareText = store.buildDocumentShareText("پارمیس", bylaws)
        assertTrue(shareText.contains("اساسنامه ساختمان پارمیس"))
        assertTrue(shareText.contains("ساعت سکوت"))

        store.mergeRemoteDocuments(
            bldId,
            listOf(
                BuildingDocumentItem(
                    id = "doc_remote",
                    buildingId = bldId,
                    title = "صورت‌جلسه خرداد",
                    category = BuildingDocumentItem.CAT_MINUTES,
                    content = "تصویب نقاشی پارکینگ",
                    updatedAt = bylaws.updatedAt + 50L
                )
            )
        )
        assertEquals(bylaws.id, store.documents.value.first().id) // pinned stays first
        assertTrue(store.documents.value.any { it.id == "doc_remote" })

        store.deleteDocument(bldId, "doc_remote")
        assertFalse(store.documents.value.any { it.id == "doc_remote" })

        store.mergeRemoteCustomContacts(
            bldId,
            listOf(
                EmergencyContactItem(
                    id = "c_remote",
                    buildingId = bldId,
                    title = "تعمیرکار آسانسور شبانه‌روزی",
                    category = "TECHNICIAN",
                    phoneNumber = "09120001122",
                    isBuiltIn = false,
                    updatedAt = 5_000L
                )
            )
        )
        assertTrue(store.contacts.value.any { it.id == "c_remote" && !it.isBuiltIn })

        store.mergeRemoteHandovers(
            bldId,
            mapOf("u_10" to UnitHandoverRecord(unitId = "u_10", keysCount = 4, updatedAt = 9_000L))
        )
        assertEquals(4, store.getHandover(bldId, "u_10").keysCount)
    }

    @Test
    fun debtReminderHelper_buildsBulkOverdueMessageWithCountAndBankDetails() {
        val debtors = listOf(
            UnitEntity(id = "u1", buildingId = "b1", unitNumber = 1, residentName = "علی رضایی", currentDebt = 1_200_000L, residentPhone = "09121112222", areaSqm = 90.0),
            UnitEntity(id = "u2", buildingId = "b1", unitNumber = 2, residentName = "مریم نوری", currentDebt = 800_000L, residentPhone = "09123334444", areaSqm = 85.0)
        )
        val policy = BuildingFinancePolicy(
            cardNumber = "6037997100001111",
            iban = "IR120170000000111122223333",
            paymentDueDayOfMonth = 10
        )
        val message = DebtReminderHelper.buildBulkOverdueMessage(
            buildingName = "برج سپهر",
            debtorUnits = debtors,
            policy = policy,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        assertTrue(message.contains("برج سپهر"))
        assertTrue(message.contains("۲"))
        assertTrue(message.contains("۲,۰۰۰,۰۰۰ تومان"))
        assertTrue(message.contains("6037"))
        assertTrue(message.contains("IR12"))
    }

    @Test
    fun unitStatementExporter_includesAllReceiptsWithoutCapAndResolvesTypeface() {
        val unit = UnitEntity(id = "u_pdf", buildingId = "b1", unitNumber = 7, residentName = "سارا احمدی", residentPhone = "09125556666", areaSqm = 110.0, currentDebt = 500_000L)
        val receipts = (1..35).map { idx ->
            PaymentReceiptEntity(
                id = "p_$idx",
                buildingId = "b1",
                unitId = unit.id,
                unitNumber = 7,
                residentName = "سارا احمدی",
                amount = 1_000_000L,
                trackingNumber = "TRK$idx",
                paymentDate = "1404/01/${idx.coerceAtMost(28).toString().padStart(2, '0')}",
                status = "APPROVED"
            )
        }
        val text = UnitStatementExporter.buildStatementText(
            buildingName = "ساختمان مهر",
            unit = unit,
            monthlyChargeAmount = 1_000_000L,
            debtSplit = null,
            payments = receipts,
            policy = BuildingFinancePolicy(),
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        assertTrue(text.contains("واحد ۷"))
        assertTrue(text.contains("۳۵ مورد"))
        assertTrue(text.contains("TRK1"))
        assertTrue(text.contains("TRK35"))
        // Ensure bundled Vazirmatn typeface resolver succeeds safely
        val tf = UnitStatementExporter.resolvePersianTypeface(context)
        assertTrue(tf.style >= 0)
    }

    @Test
    fun reserveFundAndAutomationCards_renderAndTriggerActions() {
        var editClicked = false
        var issueClicked = false
        var lateFeeClicked = false
        var bulkSmsClicked = false

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    androidx.compose.foundation.layout.Column {
                        ReserveFundBreakdownCard(
                            totalBalance = 20_000_000L,
                            settings = ReserveFundSettings(allocationPercent = 25.0, targetAmount = 10_000_000L),
                            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                            isManager = true,
                            onEditSettings = { editClicked = true }
                        )
                        MonthlyAutomationReminderCard(
                            needsMonthlyCharge = true,
                            eligibleLateFeeCount = 2,
                            estimatedLateFeeTotal = 150_000L,
                            debtorUnitsCount = 3,
                            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                            onIssueMonthlyCharge = { issueClicked = true },
                            onApplyLateFees = { lateFeeClicked = true },
                            onSendBulkSms = { bulkSmsClicked = true }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("reserve_fund_breakdown_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_edit_reserve_fund").performClick()
        assertTrue(editClicked)

        composeTestRule.onNodeWithTag("btn_reminder_issue_monthly_charge").performClick()
        composeTestRule.onNodeWithTag("btn_apply_monthly_late_fees").performClick()
        composeTestRule.onNodeWithTag("btn_bulk_sms_debtors").performClick()
        assertTrue(issueClicked)
        assertTrue(lateFeeClicked)
        assertTrue(bulkSmsClicked)
    }

    @Test
    fun buildingDocumentsArchiveDialog_allowsManagerToAddDocument() {
        var savedTitle = ""
        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    BuildingDocumentsArchiveDialog(
                        documents = listOf(
                            BuildingDocumentItem(
                                id = "d1",
                                title = "اساسنامه اولیه",
                                category = BuildingDocumentItem.CAT_BYLAWS,
                                content = "قوانین پارکینگ",
                                isPinned = true
                            )
                        ),
                        isManager = true,
                        onSaveDocument = { title, _, _, _, _, _, _ -> savedTitle = title },
                        onDeleteDocument = {},
                        onShareDocument = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("building_doc_card_d1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_toggle_add_document").performClick()
        composeTestRule.onNodeWithTag("input_document_title").performScrollTo().performTextInput("صورت‌جلسه جدید")
        composeTestRule.onNodeWithTag("input_document_content").performScrollTo().performTextInput("تصویب بودجه")
        composeTestRule.onNodeWithTag("btn_save_document").performScrollTo().performClick()
        assertEquals("صورت‌جلسه جدید", savedTitle)
    }

    @Test
    fun managerDashboard_showsEmptyBuildingQuickStartCardWhenNoUnits() {
        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerDashboardScreen(
                        building = null,
                        summary = FinancialSummary(
                            totalBalance = 0L,
                            totalApprovedIncome = 0L,
                            totalExpenses = 0L,
                            totalOutstandingDebt = 0L,
                            pendingPaymentsCount = 0
                        ),
                        pendingPayments = emptyList(),
                        recentTickets = emptyList(),
                        auditLogs = emptyList(),
                        onAddExpenseClick = {},
                        onQrInviteClick = {},
                        onNewAnnouncementClick = {},
                        onBuildingSettingsClick = {},
                        onApprovePayment = {},
                        onReviewPayment = {},
                        onReviewTicket = {},
                        onViewAllPayments = {},
                        onViewAllTickets = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        units = emptyList()
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("empty_building_quickstart_card").assertIsDisplayed()
    }

    @Test
    fun technicianDashboard_profileTabShowsCompletedStatsWithPersianDigits() {
        val tech = TechnicianEntity(
            id = "t1",
            buildingId = "b1",
            fullName = "رضا کریمی",
            phoneNumber = "09120000001",
            specialtiesCsv = "PLUMBING",
            isOnline = true
        )
        val completedOrder = RepairOrderEntity(
            id = "o1",
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 1,
            requestedByName = "مدیر ساختمان",
            title = "تعمیر شیر",
            serviceCategory = "PLUMBING",
            status = RepairOrderStatus.COMPLETED,
            technicianName = "رضا کریمی",
            technicianPhone = "09120000001",
            finalCost = 1_500_000L
        )
        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianDashboardScreen(
                        technicians = listOf(tech),
                        currentTechnician = tech,
                        pendingOffers = emptyList(),
                        allNotifications = emptyList(),
                        activeOrders = emptyList(),
                        allRepairOrders = listOf(completedOrder),
                        selectedTab = TechnicianTab.PROFILE,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onSelectTechnician = {},
                        onToggleOnline = { _, _ -> },
                        onOpenRegisterDialog = {},
                        onOpenEditProfileDialog = {},
                        onAcceptOffer = { _, _, _ -> },
                        onDeclineOffer = { _, _ -> },
                        onStartOrderWork = {},
                        onCompleteOrder = { _, _, _, _, _ -> },
                        onSendTestNotification = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("technician_dashboard_screen").performScrollToNode(hasTestTag("tech_profile_stats_row"))
        composeTestRule.onNodeWithTag("tech_profile_stats_row").assertIsDisplayed()
        composeTestRule.onNodeWithText("۱ مورد").assertIsDisplayed()
        composeTestRule.onNodeWithText("۱,۵۰۰,۰۰۰ تومان").assertIsDisplayed()
    }
}
