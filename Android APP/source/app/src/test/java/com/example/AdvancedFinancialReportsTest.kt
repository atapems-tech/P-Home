package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.AdvancedFinanceExportDialog
import com.example.ui.screens.ManagerFinanceScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AdvancedExportOptions
import com.example.util.AdvancedFinancialReportExporter
import com.example.util.FinancialRangeAnalytics
import com.example.util.PersianDateUtil
import com.example.util.PersianDateUtil.JalaliDate
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AdvancedFinancialReportsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val refToday = JalaliDate(1405, 9, 20)

    private val sampleUnits = listOf(
        UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "سارا احمدی",
            residentPhone = "09120000001",
            areaSqm = 100.0,
            currentDebt = 0L
        ),
        UnitEntity(
            id = "u2",
            buildingId = "b1",
            unitNumber = 2,
            floorNumber = 1,
            residentName = "علی رضایی",
            residentPhone = "09120000002",
            areaSqm = 120.0,
            currentDebt = 500_000L
        )
    )

    private val sampleExpenses = listOf(
        ExpenseEntity(id = "e1", buildingId = "b1", title = "سرویس آسانسور", category = "ELEVATOR", amount = 600_000L, date = "۱۴۰۵/۰۹/۱۰"),
        ExpenseEntity(id = "e2", buildingId = "b1", title = "نظافت پله‌ها", category = "CLEANING", amount = 250_000L, date = "1405/09/05"),
        ExpenseEntity(id = "e3", buildingId = "b1", title = "سرویس آسانسور ماه قبل", category = "ELEVATOR", amount = 400_000L, date = "1405/08/12"),
        ExpenseEntity(id = "e4", buildingId = "b1", title = "قبض برق قدیمی", category = "UTILITIES", amount = 300_000L, date = "1405/05/18")
    )

    private val samplePayments = listOf(
        PaymentReceiptEntity(id = "p1", buildingId = "b1", unitId = "u1", unitNumber = 1, residentName = "سارا احمدی", amount = 1_000_000L, trackingNumber = "T-1", paymentDate = "1405/09/03", dateTime = "1405/09/03", status = "Approved"),
        PaymentReceiptEntity(id = "p2", buildingId = "b1", unitId = "u2", unitNumber = 2, residentName = "علی رضایی", amount = 400_000L, trackingNumber = "T-2", paymentDate = "1405/09/15", dateTime = "1405/09/15", status = "Pending"),
        PaymentReceiptEntity(id = "p3", buildingId = "b1", unitId = "u2", unitNumber = 2, residentName = "علی رضایی", amount = 800_000L, trackingNumber = "T-3", paymentDate = "1405/08/10", dateTime = "1405/08/10", status = "Approved"),
        PaymentReceiptEntity(id = "p4", buildingId = "b1", unitId = "u1", unitNumber = 1, residentName = "سارا احمدی", amount = 700_000L, trackingNumber = "T-4", paymentDate = "1405/05/22", dateTime = "1405/05/22", status = "Approved")
    )

    @Test
    fun analyticsEngine_filtersShamsiRangeAndComputesComparativeDeltas() {
        val thisMonth = ShamsiDateRange.forPreset(ShamsiRangePreset.THIS_MONTH, today = refToday)
        val filteredExp = FinancialRangeAnalytics.filterExpenses(sampleExpenses, thisMonth)
        val filteredPay = FinancialRangeAnalytics.filterPayments(samplePayments, thisMonth)
        assertEquals(2, filteredExp.size)
        assertEquals(2, filteredPay.size)

        val metrics = FinancialRangeAnalytics.computeMetrics(
            allExpenses = sampleExpenses,
            allPayments = samplePayments,
            units = sampleUnits,
            range = thisMonth,
            monthlyExpectedChargeTotal = 1_600_000L,
            today = refToday
        )
        assertEquals(1_000_000L, metrics.approvedIncome)
        assertEquals(400_000L, metrics.pendingIncome)
        assertEquals(850_000L, metrics.totalExpenses)
        assertEquals(150_000L, metrics.netBalance)
        assertEquals(800_000L, metrics.previousApprovedIncome)
        assertEquals(400_000L, metrics.previousTotalExpenses)
        assertEquals(62.5f, metrics.collectionRatePercent, 0.2f)

        // Single-month range builds weekly buckets
        val weekly = FinancialRangeAnalytics.buildComparativeBuckets(
            sampleExpenses, samplePayments, thisMonth, 1_600_000L, refToday
        )
        assertEquals(4, weekly.size)
        assertEquals(1_000_000L, weekly[0].collectedCharge)
        assertEquals(250_000L, weekly[0].expenseAmount)
        assertEquals(600_000L, weekly[1].expenseAmount)

        // Category comparison compares Azar vs Aban
        val catComp = FinancialRangeAnalytics.buildCategoryComparisons(sampleExpenses, thisMonth)
        val elevator = catComp.first { it.categoryCode == "ELEVATOR" }
        assertEquals(600_000L, elevator.currentAmount)
        assertEquals(400_000L, elevator.previousAmount)
        assertEquals(50f, elevator.deltaPercent!!, 0.2f)
    }

    @Test
    fun advancedExporter_buildsUtf8BomCsvAndRespectsSectionToggles() {
        val range = ShamsiDateRange.forPreset(ShamsiRangePreset.LAST_3_MONTHS, today = refToday)
        val filteredExp = FinancialRangeAnalytics.filterExpenses(sampleExpenses, range)
        val filteredPay = FinancialRangeAnalytics.filterPayments(samplePayments, range)
        val metrics = FinancialRangeAnalytics.computeMetrics(sampleExpenses, samplePayments, sampleUnits, range, 1_500_000L, refToday)
        val buckets = FinancialRangeAnalytics.buildComparativeBuckets(sampleExpenses, samplePayments, range, 1_500_000L, refToday)
        val catComp = FinancialRangeAnalytics.buildCategoryComparisons(sampleExpenses, range)
        val unitRows = FinancialRangeAnalytics.buildUnitRangeRows(sampleUnits, filteredPay, { 750_000L }, metrics.monthsCovered)

        val csv = AdvancedFinancialReportExporter.buildAdvancedCsvContent(
            buildingName = "برج پارمیس",
            range = range,
            metrics = metrics,
            buckets = buckets,
            categoryComparisons = catComp,
            expenses = filteredExp,
            payments = filteredPay,
            unitRows = unitRows,
            options = AdvancedExportOptions(includeChartsAndSummary = true, includeExpenses = true, includePayments = false, includeUnitsStatus = false)
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("مقایسه دوره‌ای هزینه‌ها و شارژها"))
        assertTrue(csv.contains("ریز هزینه‌های بازه انتخاب‌شده"))
        assertFalse(csv.contains("ریز فیش‌های پرداختی بازه انتخاب‌شده"))
        assertFalse(csv.contains("وضعیت شارژ و بدهی واحدها در بازه"))

        val textSummary = AdvancedFinancialReportExporter.buildAdvancedTextSummary(
            building = BuildingEntity(id = "b1", name = "برج پارمیس", address = "تهران", totalUnits = 2, managerPhone = "0912"),
            currentPeriod = null,
            range = range,
            metrics = metrics,
            categoryComparisons = catComp,
            policy = null,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        assertTrue(textSummary.contains("برج پارمیس"))
        assertTrue(textSummary.contains("نرخ وصول شارژ"))
        assertTrue(textSummary.contains("آسانسور"))
    }

    @Test
    fun advancedFinanceExportDialog_togglesSectionsAndReturnsSelectedRange() {
        var exportedRange: ShamsiDateRange? = null
        var exportedOptions: AdvancedExportOptions? = null

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AdvancedFinanceExportDialog(
                        initialRange = ShamsiDateRange.forPreset(ShamsiRangePreset.ALL, refToday),
                        expenses = sampleExpenses,
                        payments = samplePayments,
                        units = sampleUnits,
                        monthlyExpectedChargeTotal = 1_500_000L,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onExportPdf = { r, o ->
                            exportedRange = r
                            exportedOptions = o
                        },
                        onExportCsv = { _, _ -> },
                        onShareText = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("advanced_finance_export_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("export_range_preset_last_3_months").performScrollTo().performClick()
        composeRule.onNodeWithTag("export_toggle_payments").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_export_finance_pdf").performScrollTo().performClick()

        assertNotNull(exportedRange)
        assertEquals(ShamsiRangePreset.LAST_3_MONTHS, exportedRange?.preset)
        assertEquals(false, exportedOptions?.includePayments)
        assertEquals(true, exportedOptions?.includeChartsAndSummary)
    }

    @Test
    fun managerFinanceScreen_chartsTabFiltersRangeSwitchesChartModesAndOpensExport() {
        var sharedRange: ShamsiDateRange? = null

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerFinanceScreen(
                        expenses = sampleExpenses,
                        payments = samplePayments,
                        onAddExpenseClick = {},
                        onDeleteExpense = {},
                        onApprovePayment = {},
                        onReviewPayment = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        units = sampleUnits,
                        calculateMonthlyCharge = { 750_000L },
                        onShareReportWithRange = { sharedRange = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tab_manager_charts").performClick()
        composeRule.onNodeWithTag("shamsi_range_filter_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("range_preset_last_6_months").performScrollTo().performClick()

        composeRule.onNodeWithTag("manager_charts_tab_list")
            .performScrollToNode(hasTestTag("comparative_charge_expense_chart_card"))
        composeRule.onNodeWithTag("comparative_charge_expense_chart_card").assertIsDisplayed()
        composeRule.onNodeWithTag("chart_mode_trend_line").performClick()
        composeRule.onNodeWithTag("comparative_trend_line_canvas").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_charts_tab_list")
            .performScrollToNode(hasTestTag("charge_collection_progress_card"))
        composeRule.onNodeWithTag("charge_collection_progress_card").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_charts_tab_list")
            .performScrollToNode(hasTestTag("category_expense_comparison_card"))
        composeRule.onNodeWithTag("category_expense_comparison_card").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_charts_tab_list")
            .performScrollToNode(hasTestTag("btn_open_advanced_export_from_charts"))
        composeRule.onNodeWithTag("btn_open_advanced_export_from_charts").performClick()

        assertEquals(ShamsiRangePreset.LAST_6_MONTHS, sharedRange?.preset)
    }
}
