package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.CommunityHubStore
import com.example.data.security.BuildingFinancePolicy
import com.example.data.security.BuildingFinancePolicyStore
import com.example.ui.components.AuthErrorBanner
import com.example.ui.components.DirectMessagesPanel
import com.example.ui.components.PollsBoardPanel
import com.example.ui.components.ResidentManagerBankInfoCard
import com.example.ui.components.sanitizeAuthErrorMessage
import com.example.ui.screens.ManagerDashboardScreen
import com.example.ui.screens.ResidentDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.DebtReminderHelper
import com.example.util.FinancialReportExporter
import com.example.util.MonthlyChargePaymentTracker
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
class CommunityFinanceAndUxTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun sanitizeAuthErrorMessage_stripsRawHtml403Dump() {
        val rawHtml = """
            An internal error has occurred. [ Json conversion failed! Failed to parse error for string [<!DOCTYPE html>
            <html lang=en><title>Error 403 (Forbidden)!!1</title><body>Your client does not have permission to get URL /identitytoolkit/v3/relyingparty/verifyAssertion</body></html>] ]
        """.trimIndent()

        val sanitized = sanitizeAuthErrorMessage(rawHtml)
        assertFalse(sanitized.contains("<!DOCTYPE", ignoreCase = true))
        assertFalse(sanitized.contains("<html", ignoreCase = true))
        assertTrue(sanitized.contains("۴۰۳"))
    }

    @Test
    fun financePolicyStore_persistsFormatsAndCalculatesLateFee() {
        val store = BuildingFinancePolicyStore(context)
        val saved = store.savePolicy(
            buildingId = "bld_test_1",
            policy = BuildingFinancePolicy(
                bankName = "بانک ملت",
                accountHolderName = "صندوق پارمیس",
                cardNumber = "6104-3377-1234-5678",
                iban = "ir120120000000001234567890",
                paymentDueDayOfMonth = 10,
                lateFeeEnabled = true,
                lateFeePercent = 5.0,
                lateFeeGraceDays = 3
            )
        )

        val reloaded = store.loadForBuilding("bld_test_1")
        assertEquals("6104-3377-1234-5678", reloaded.formattedCardNumber())
        assertTrue(reloaded.formattedIban().startsWith("IR12"))
        assertEquals(0L, saved.calculateLateFee(debtAmount = 1_000_000L, currentJalaliDay = 10))
        assertEquals(0L, saved.calculateLateFee(debtAmount = 1_000_000L, currentJalaliDay = 13))
        assertEquals(50_000L, saved.calculateLateFee(debtAmount = 1_000_000L, currentJalaliDay = 14))
    }

    @Test
    fun monthlyTracker_appliesLateFeeOnlyWhenTriggered() {
        val unit = UnitEntity(
            id = "u_late",
            buildingId = "b1",
            unitNumber = 4,
            residentName = "آقای رضایی",
            residentPhone = "09120000004",
            areaSqm = 100.0,
            currentDebt = 2_000_000L,
            membershipStatus = "Active"
        )
        val policy = BuildingFinancePolicy(
            paymentDueDayOfMonth = 10,
            lateFeeEnabled = true,
            lateFeePercent = 2.0,
            lateFeeGraceDays = 2
        )

        val onTime = MonthlyChargePaymentTracker.buildUnitPaymentSummaries(
            units = listOf(unit),
            payments = emptyList(),
            monthlyChargeCalculator = { 500_000L },
            financePolicy = policy,
            currentJalaliDay = 12
        ).first()
        assertEquals(0L, onTime.lateFeeAmount)
        assertEquals(2_000_000L, onTime.totalPayableWithLateFee)

        val overdue = MonthlyChargePaymentTracker.buildUnitPaymentSummaries(
            units = listOf(unit),
            payments = emptyList(),
            monthlyChargeCalculator = { 500_000L },
            financePolicy = policy,
            currentJalaliDay = 15
        ).first()
        assertEquals(40_000L, overdue.lateFeeAmount)
        assertEquals(2_040_000L, overdue.totalPayableWithLateFee)
    }

    @Test
    fun csvExporterAndDebtReminder_includePersianBomAndBankInfo() {
        val summary = FinancialSummary(
            totalApprovedIncome = 5_000_000L,
            totalExpenses = 1_200_000L,
            totalBalance = 3_800_000L,
            totalOutstandingDebt = 1_000_000L,
            pendingPaymentsCount = 1
        )
        val unit = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 2,
            residentName = "خانم کریمی",
            residentPhone = "09121112233",
            areaSqm = 95.0,
            currentDebt = 1_000_000L
        )
        val csv = FinancialReportExporter.generateCsvContent(
            buildingName = "مجتمع پارمیس",
            periodName = "آذر ۱۴۰۵",
            summary = summary,
            expenses = listOf(ExpenseEntity(buildingId = "b1", title = "سرویس آسانسور", category = "ELEVATOR", amount = 1_200_000L, date = "1405/09/10")),
            payments = listOf(PaymentReceiptEntity(buildingId = "b1", unitId = "u1", unitNumber = 2, residentName = "خانم کریمی", amount = 500_000L, trackingNumber = "TRK-99")),
            units = listOf(unit)
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("مجتمع پارمیس"))
        assertTrue(csv.contains("سرویس آسانسور"))

        val policy = BuildingFinancePolicy(
            bankName = "بانک سامان",
            accountHolderName = "صندوق ساختمان",
            cardNumber = "6219861012345678",
            iban = "IR990560000000001234567890",
            paymentDueDayOfMonth = 10
        )
        val reminder = DebtReminderHelper.buildReminderMessage(
            buildingName = "مجتمع پارمیس",
            unit = unit,
            policy = policy,
            formatCurrency = { "$it تومان" }
        )
        assertTrue(reminder.contains("واحد 2"))
        assertTrue(reminder.contains("6219-8610-1234-5678"))
        assertTrue(reminder.contains("IR99"))
    }

    @Test
    fun communityHubStore_handlesPollsVotingAndDirectMessages() {
        val store = CommunityHubStore(context)
        store.loadForBuilding("bld_hub_test")

        val poll = store.createPoll(
            buildingId = "bld_hub_test",
            title = "نصب دوربین پارکینگ",
            description = "پیشنهاد نصب ۴ دوربین جدید",
            optionLabels = listOf("موافقم", "مخالفم"),
            deadlineDate = "1405/10/01"
        )
        val yesOpt = poll.options.first()
        assertTrue(store.castVote("bld_hub_test", poll.id, "unit_1", yesOpt.id))
        val afterVote = store.polls.value.first { it.id == poll.id }
        assertEquals(1, afterVote.totalVotes)
        assertEquals(1, afterVote.voteCountForOption(yesOpt.id))

        store.setPollClosed("bld_hub_test", poll.id, true)
        assertFalse(store.castVote("bld_hub_test", poll.id, "unit_2", yesOpt.id))

        val msg = store.sendMessage(
            buildingId = "bld_hub_test",
            unitId = "unit_1",
            unitNumber = 1,
            residentName = "آقای احمدی",
            senderRole = "RESIDENT",
            body = "سلام، لطفاً رسید شارژ را بررسی کنید."
        )
        assertTrue(msg != null)
        val summaries = store.buildThreadSummaries(store.messages.value)
        assertEquals(1, summaries.size)
        assertEquals(1, summaries.first().unreadForManager)

        store.markThreadRead("bld_hub_test", "unit_1", "MANAGER")
        val updatedSummaries = store.buildThreadSummaries(store.messages.value)
        assertEquals(0, updatedSummaries.first().unreadForManager)
    }

    @Test
    fun authErrorBanner_showsChecklistFor403Error() {
        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AuthErrorBanner(
                        message = "<!DOCTYPE html><title>Error 403 (Forbidden)</title>",
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("auth_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_error_403_checklist").assertIsDisplayed()
    }

    @Test
    fun managerAndResidentDashboards_switchSegmentedTabsCleanly() {
        val building = BuildingEntity(
            id = "b1",
            name = "برج پارمیس",
            address = "تهران",
            totalUnits = 4,
            managerPhone = "09120000000"
        )
        val unit = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            residentName = "ساکن ۱",
            residentPhone = "09121234567",
            areaSqm = 100.0,
            currentDebt = 500_000L
        )
        val policy = BuildingFinancePolicy(
            bankName = "بانک ملی",
            cardNumber = "6037991122334455",
            iban = "IR110170000000001234567890"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerDashboardScreen(
                        building = building,
                        summary = FinancialSummary(1_000_000L, 400_000L, 600_000L, 500_000L, 0),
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
                        formatCurrency = { "$it ت" },
                        units = listOf(unit),
                        financePolicy = policy
                    )
                }
            }
        }
        composeTestRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("manager_dashboard_tab_overview"))
        composeTestRule.onNodeWithTag("manager_dashboard_tab_overview").assertIsDisplayed()
        composeTestRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("btn_manager_open_polls"))
        composeTestRule.onNodeWithTag("btn_manager_open_polls").assertIsDisplayed()
        composeTestRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("manager_dashboard_tab_finance"))
        composeTestRule.onNodeWithTag("manager_dashboard_tab_finance").performClick()
        composeTestRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("manager_finance_policy_summary_row"))
        composeTestRule.onNodeWithTag("manager_finance_policy_summary_row").assertIsDisplayed()
        composeTestRule.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("manager_dashboard_tab_operations"))
        composeTestRule.onNodeWithTag("manager_dashboard_tab_operations").performClick()
        composeTestRule.onNodeWithTag("manager_dashboard_tab_operations").assertIsDisplayed()
    }

    @Test
    fun bankCardAndCommunityPanels_renderCorrectly() {
        val policy = BuildingFinancePolicy(
            bankName = "بانک ملت",
            accountHolderName = "صندوق",
            cardNumber = "6104337711223344",
            iban = "IR220120000000001122334455"
        )
        val store = CommunityHubStore(context)
        store.loadForBuilding("bld_ui_panel")
        val poll = store.createPoll("bld_ui_panel", "رنگ‌آمیزی لابی", "انتخاب رنگ", listOf("سفید", "کرم"), "1405/10/10")
        val unit = UnitEntity(id = "u_ui", buildingId = "bld_ui_panel", unitNumber = 3, residentName = "خانم محمدی", residentPhone = "0912", areaSqm = 80.0)
        var votedOption = ""

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        ResidentManagerBankInfoCard(policy = policy)
                        PollsBoardPanel(
                            polls = listOf(poll),
                            isManager = false,
                            currentUnitId = unit.id,
                            onCreatePollClick = {},
                            onVote = { _, optId -> votedOption = optId },
                            onToggleClosed = { _, _ -> },
                            onDeletePoll = {}
                        )
                        DirectMessagesPanel(
                            messages = emptyList(),
                            threadSummaries = emptyList(),
                            isManager = false,
                            units = listOf(unit),
                            currentUnit = unit,
                            onMarkThreadRead = {},
                            onSendMessage = { _, _, _, _ -> }
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithTag("btn_copy_manager_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_copy_manager_iban").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("رنگ‌آمیزی لابی").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("poll_option_${poll.id}_${poll.options.first().id}").performScrollTo().performClick()
        assertEquals(poll.options.first().id, votedOption)
        composeTestRule.onNodeWithTag("direct_message_input").performScrollTo().assertIsDisplayed()
    }
}
