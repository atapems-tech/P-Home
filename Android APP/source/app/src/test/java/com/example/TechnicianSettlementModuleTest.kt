package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.ui.components.ManagerTechnicianSettlementTabPane
import com.example.ui.components.TechnicianSettlementStatementDialog
import com.example.ui.screens.ManagerFinanceScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PersianDateUtil
import com.example.util.PersianDateUtil.JalaliDate
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset
import com.example.util.TechnicianSettlementAnalytics
import com.example.util.TechnicianSettlementFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class TechnicianSettlementModuleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val bldId = "bld_settlement_test"
    private val fixedToday = JalaliDate(1405, 10, 2)

    private val registeredTech = TechnicianEntity(
        id = "tech_1",
        buildingId = bldId,
        fullName = "مهندس رضا کریمی",
        phoneNumber = "09121112233",
        companyName = "فنی‌پرداز آسانسور",
        specialtiesCsv = RepairServiceCategory.ELEVATOR,
        isVerified = true
    )

    private val paidOrderThisMonth = RepairOrderEntity(
        id = "ord_1",
        buildingId = bldId,
        orderCode = "RO-901",
        unitId = "u1",
        unitNumber = 2,
        requestedByName = "مدیر",
        title = "سرویس تابلو فرمان آسانسور",
        serviceCategory = RepairServiceCategory.ELEVATOR,
        status = RepairOrderStatus.PAID,
        isPaidFromFund = true,
        technicianName = registeredTech.fullName,
        technicianPhone = registeredTech.phoneNumber,
        scheduledDate = "1405/10/01",
        finalCost = 3_000_000L,
        partsSummary = "کنتاکتور اصلی"
    )

    private val pendingOrderThisMonth = RepairOrderEntity(
        id = "ord_2",
        buildingId = bldId,
        orderCode = "RO-902",
        unitId = "u2",
        unitNumber = 4,
        requestedByName = "ساکن",
        title = "تعمیر موتورخانه مرکزی",
        serviceCategory = RepairServiceCategory.HVAC,
        status = RepairOrderStatus.COMPLETED,
        technicianName = registeredTech.fullName,
        technicianPhone = registeredTech.phoneNumber,
        scheduledDate = "1405/10/02",
        finalCost = 2_000_000L
    )

    private val unlistedOrderLastMonth = RepairOrderEntity(
        id = "ord_3",
        buildingId = bldId,
        orderCode = "RO-903",
        unitId = "u3",
        unitNumber = 1,
        requestedByName = "مدیر",
        title = "=تعمیر جک پارکینگ",
        serviceCategory = RepairServiceCategory.PARKING_GATE,
        status = RepairOrderStatus.COMPLETED,
        technicianName = "حسین ناصری",
        technicianPhone = "09193334455",
        vendorCompany = "درب اتوماتیک ناصری",
        scheduledDate = "1405/09/15",
        finalCost = 1_500_000L
    )

    private val activeOrderIgnored = RepairOrderEntity(
        id = "ord_4",
        buildingId = bldId,
        orderCode = "RO-904",
        unitId = "u1",
        unitNumber = 2,
        requestedByName = "مدیر",
        title = "سفارش در حال انجام",
        serviceCategory = RepairServiceCategory.ELECTRICAL,
        status = RepairOrderStatus.IN_PROGRESS,
        technicianName = registeredTech.fullName,
        technicianPhone = registeredTech.phoneNumber,
        scheduledDate = "1405/10/02",
        estimatedCost = 999_000L
    )

    @Test
    fun buildReport_aggregatesRegisteredAndUnlistedContractorsWithShamsiFilter() {
        val thisMonthRange = ShamsiDateRange.forPreset(ShamsiRangePreset.THIS_MONTH, today = fixedToday)
        val allOrders = listOf(paidOrderThisMonth, pendingOrderThisMonth, unlistedOrderLastMonth, activeOrderIgnored)

        val monthReport = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(registeredTech),
            allOrders = allOrders,
            range = thisMonthRange,
            today = fixedToday
        )
        assertEquals(1, monthReport.rows.size)
        assertEquals(2, monthReport.totalJobsCount)
        assertEquals(5_000_000L, monthReport.totalAmount)
        assertEquals(3_000_000L, monthReport.totalPaidAmount)
        assertEquals(2_000_000L, monthReport.totalPendingAmount)
        assertEquals(60, monthReport.settlementRatePercent.toInt())

        val allRange = ShamsiDateRange.forPreset(ShamsiRangePreset.ALL, today = fixedToday)
        val allReport = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(registeredTech),
            allOrders = allOrders,
            range = allRange,
            today = fixedToday
        )
        assertEquals(2, allReport.rows.size)
        assertEquals(3, allReport.totalJobsCount)
        assertEquals(6_500_000L, allReport.totalAmount)
        assertEquals(2, allReport.monthlySeries.size)
        assertEquals(1_500_000L, allReport.monthlySeries.first().totalAmount)
        assertEquals(5_000_000L, allReport.monthlySeries.last().totalAmount)

        val settledOnly = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(registeredTech),
            allOrders = allOrders,
            range = allRange,
            filter = TechnicianSettlementFilter.SETTLED,
            today = fixedToday
        )
        assertTrue(settledOnly.rows.isEmpty())

        val searched = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(registeredTech),
            allOrders = allOrders,
            range = allRange,
            searchQuery = "ناصری",
            today = fixedToday
        )
        assertEquals(1, searched.rows.size)
        assertEquals("حسین ناصری", searched.rows.first().displayName)
    }

    @Test
    fun buildCsvAndTextStatements_includeBomShamsiDatesAndNeutralizeFormulas() {
        val allRange = ShamsiDateRange.forPreset(ShamsiRangePreset.ALL, today = fixedToday)
        val report = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(registeredTech),
            allOrders = listOf(paidOrderThisMonth, pendingOrderThisMonth, unlistedOrderLastMonth),
            range = allRange,
            today = fixedToday
        )

        val summaryCsv = TechnicianSettlementAnalytics.buildSummaryCsv(report, "برج پارمیس")
        assertTrue(summaryCsv.startsWith("\uFEFF"))
        assertTrue(summaryCsv.contains("مهندس رضا کریمی"))
        assertTrue(summaryCsv.contains("حسین ناصری"))
        assertTrue(summaryCsv.contains("6500000"))

        val detailedCsv = TechnicianSettlementAnalytics.buildDetailedOrdersCsv(report, "برج پارمیس")
        assertTrue(detailedCsv.startsWith("\uFEFF"))
        assertTrue(detailedCsv.contains("RO-901"))
        assertTrue(detailedCsv.contains("'=تعمیر جک پارکینگ"))

        val techRow = report.rows.firstOrNull { it.key == "tech_tech_1" }
        assertNotNull(techRow)
        val techCsv = TechnicianSettlementAnalytics.buildTechnicianStatementCsv(techRow!!, allRange)
        assertTrue(techCsv.startsWith("\uFEFF"))
        assertTrue(techCsv.contains("RO-902"))

        val techText = TechnicianSettlementAnalytics.buildTechnicianStatementText(
            row = techRow,
            range = allRange,
            buildingName = "برج پارمیس",
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        assertTrue(techText.contains("برج پارمیس"))
        assertTrue(techText.contains("مهندس رضا کریمی"))
        assertTrue(techText.contains("۱۴۰۵/۱۰/۰۱"))

        val overallText = TechnicianSettlementAnalytics.buildOverallReportText(
            report = report,
            buildingName = "برج پارمیس",
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        assertTrue(overallText.contains("گزارش درآمد و تسویه مالی"))
        assertTrue(overallText.contains("حسین ناصری"))
    }

    @Test
    fun settlementTab_filtersByStatusSearchAndOpensStatementDialog() {
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerTechnicianSettlementTabPane(
                        technicians = listOf(registeredTech),
                        repairOrders = listOf(paidOrderThisMonth, pendingOrderThisMonth, unlistedOrderLastMonth),
                        buildingName = "برج پارمیس",
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("manager_tech_settlement_list")
            .performScrollToNode(hasTestTag("tech_settlement_hero_card"))
        composeRule.onNodeWithTag("tech_settlement_hero_card").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_tech_settlement_list")
            .performScrollToNode(hasTestTag("range_preset_all"))
        composeRule.onNodeWithTag("range_preset_all").performClick()

        composeRule.onNodeWithTag("manager_tech_settlement_list")
            .performScrollToNode(hasTestTag("tech_settlement_monthly_chart_card"))
        composeRule.onNodeWithTag("tech_settlement_monthly_chart_card").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_tech_settlement_list")
            .performScrollToNode(hasTestTag("tech_settlement_search_input"))
        composeRule.onNodeWithTag("tech_settlement_search_input").performTextInput("کریمی")

        composeRule.onNodeWithTag("manager_tech_settlement_list")
            .performScrollToNode(hasTestTag("btn_open_tech_statement_tech_tech_1"))
        composeRule.onNodeWithTag("btn_open_tech_statement_tech_tech_1").performClick()

        composeRule.onNodeWithTag("tech_settlement_statement_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("صورت‌حساب مهندس رضا کریمی").assertIsDisplayed()
    }

    @Test
    fun statementDialog_triggersBatchSettlementConfirmationAndSingleOrderCallback() {
        val allRange = ShamsiDateRange.forPreset(ShamsiRangePreset.ALL, today = fixedToday)
        val row = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(registeredTech),
            allOrders = listOf(paidOrderThisMonth, pendingOrderThisMonth),
            range = allRange,
            today = fixedToday
        ).rows.first()

        var singleSettledOrderId: String? = null
        var singleSettledDate: String? = null
        var batchSettledIds: List<String> = emptyList()
        var batchSettledName: String? = null
        var batchSettledDate: String? = null

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianSettlementStatementDialog(
                        row = row,
                        range = allRange,
                        buildingName = "برج پارمیس",
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onDismiss = {},
                        onSettleSingleOrder = { id, date ->
                            singleSettledOrderId = id
                            singleSettledDate = date
                        },
                        onSettleAllPending = { ids, name, date ->
                            batchSettledIds = ids
                            batchSettledName = name
                            batchSettledDate = date
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tech_statement_dialog_list")
            .performScrollToNode(hasTestTag("btn_settle_single_order_RO-902"))
        composeRule.onNodeWithTag("btn_settle_single_order_RO-902").performClick()
        assertEquals("ord_2", singleSettledOrderId)
        assertNotNull(PersianDateUtil.parseJalaliDate(singleSettledDate.orEmpty()))

        composeRule.onNodeWithTag("btn_batch_settle_tech_statement").performClick()
        composeRule.onNodeWithTag("btn_confirm_batch_settle_tech").performClick()
        assertEquals(listOf("ord_2"), batchSettledIds)
        assertEquals("مهندس رضا کریمی", batchSettledName)
        assertNotNull(PersianDateUtil.parseJalaliDate(batchSettledDate.orEmpty()))
    }

    @Test
    fun managerFinanceScreen_showsTechSettlementTabWithPendingBadge() {
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerFinanceScreen(
                        expenses = emptyList(),
                        payments = emptyList(),
                        onAddExpenseClick = {},
                        onDeleteExpense = {},
                        onApprovePayment = {},
                        onReviewPayment = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        repairOrders = listOf(paidOrderThisMonth, pendingOrderThisMonth, unlistedOrderLastMonth),
                        technicians = listOf(registeredTech),
                        buildingName = "برج پارمیس"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tab_manager_tech_settlement")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("manager_tech_settlement_list").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_manager_tech_settlement")
            .assertContentDescriptionEquals("تسویه فنی (۲)")
        composeRule.onNodeWithText("تسویه فنی", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("۲", useUnmergedTree = true).assertIsDisplayed()
    }
}
