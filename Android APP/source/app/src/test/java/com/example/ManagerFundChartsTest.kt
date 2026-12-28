package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.FundAnalyticsAggregator
import com.example.ui.components.FundCompositionPieChartCard
import com.example.ui.components.IncomeExpenseMonthlyBarChartCard
import com.example.ui.screens.ManagerFinanceScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.PersianDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ManagerFundChartsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun fundAnalyticsAggregatorComputesPieSlicesAndMonthlyBars() {
        val summary = FinancialSummary(
            totalApprovedIncome = 1_500_000L,
            totalExpenses = 500_000L,
            totalBalance = 1_000_000L,
            totalOutstandingDebt = 250_000L,
            pendingPaymentsCount = 1
        )
        val payments = listOf(
            PaymentReceiptEntity(
                id = "p1",
                buildingId = "b1",
                unitId = "u1",
                unitNumber = 1,
                residentName = "سارا احمدی",
                amount = 900_000L,
                trackingNumber = "TR-1",
                dateTime = "1405/09/10",
                status = "Approved"
            ),
            PaymentReceiptEntity(
                id = "p2",
                buildingId = "b1",
                unitId = "u2",
                unitNumber = 2,
                residentName = "علی رضایی",
                amount = 600_000L,
                trackingNumber = "TR-2",
                dateTime = "1405/08/15",
                status = "Approved"
            ),
            PaymentReceiptEntity(
                id = "p3",
                buildingId = "b1",
                unitId = "u3",
                unitNumber = 3,
                residentName = "نگار کریمی",
                amount = 500_000L,
                trackingNumber = "TR-3",
                dateTime = "۱۴۰۵/۰۹/۲۰",
                status = "Pending"
            )
        )
        val expenses = listOf(
            ExpenseEntity(
                id = "e1",
                buildingId = "b1",
                title = "سرویس آسانسور",
                category = "ELEVATOR",
                amount = 300_000L,
                date = "1405/09/12"
            ),
            ExpenseEntity(
                id = "e2",
                buildingId = "b1",
                title = "نظافت مشاعات",
                category = "CLEANING",
                amount = 200_000L,
                date = "1405/07/05"
            )
        )

        val cashflowSlices = FundAnalyticsAggregator.buildCashflowPieSlices(summary, payments)
        assertEquals(3, cashflowSlices.size)
        assertEquals("INCOME", cashflowSlices[0].key)
        assertEquals(60f, cashflowSlices[0].percentage, 0.2f)
        assertEquals("EXPENSE", cashflowSlices[1].key)
        assertEquals(20f, cashflowSlices[1].percentage, 0.2f)
        assertEquals("PENDING", cashflowSlices[2].key)
        assertEquals(20f, cashflowSlices[2].percentage, 0.2f)

        val categorySlices = FundAnalyticsAggregator.buildExpenseCategoryPieSlices(expenses)
        assertEquals(2, categorySlices.size)
        assertEquals("ELEVATOR", categorySlices[0].key)
        assertEquals(60f, categorySlices[0].percentage, 0.2f)
        assertEquals("CLEANING", categorySlices[1].key)
        assertEquals(40f, categorySlices[1].percentage, 0.2f)

        val monthly = FundAnalyticsAggregator.buildMonthlyIncomeVsExpense(
            payments = payments,
            expenses = expenses,
            referenceJalali = PersianDateUtil.JalaliDate(1405, 9, 25)
        )
        assertEquals(6, monthly.size)
        assertTrue(monthly.last().isCurrentMonth)
        assertEquals(900_000L, monthly[5].incomeAmount)
        assertEquals(300_000L, monthly[5].expenseAmount)
        assertEquals(500_000L, monthly[5].pendingIncomeAmount)
        assertEquals(600_000L, monthly[5].netBalance)
        assertEquals(600_000L, monthly[4].incomeAmount)
        assertEquals(200_000L, monthly[3].expenseAmount)
    }

    @Test
    fun fundPieChartCardSwitchesBetweenCashflowAndExpenseCategories() {
        val summary = FinancialSummary(
            totalApprovedIncome = 2_000_000L,
            totalExpenses = 500_000L,
            totalBalance = 1_500_000L,
            totalOutstandingDebt = 0L,
            pendingPaymentsCount = 0
        )
        val expenses = listOf(
            ExpenseEntity(id = "e1", buildingId = "b1", title = "سرویس آسانسور", category = "ELEVATOR", amount = 350_000L, date = "1405/09/01"),
            ExpenseEntity(id = "e2", buildingId = "b1", title = "برق مشاعات", category = "UTILITIES", amount = 150_000L, date = "1405/09/03")
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        FundCompositionPieChartCard(
                            summary = summary,
                            payments = emptyList(),
                            expenses = expenses,
                            formatCurrency = { "%,d تومان".format(it) }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_fund_pie_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fund_pie_chart_canvas").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pie_slice_legend_INCOME").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pie_slice_legend_EXPENSE").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("pie_mode_expense_categories").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pie_slice_legend_ELEVATOR").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pie_slice_legend_UTILITIES").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun incomeExpenseMonthlyBarChartCardUpdatesTooltipWhenSelectingMonth() {
        val current = FundAnalyticsAggregator.currentJalaliDate()
        var prevMonth = current.month - 1
        var prevYear = current.year
        if (prevMonth <= 0) {
            prevMonth += 12
            prevYear -= 1
        }
        val currDateStr = "%04d/%02d/05".format(current.year, current.month)
        val prevDateStr = "%04d/%02d/08".format(prevYear, prevMonth)

        val payments = listOf(
            PaymentReceiptEntity(
                id = "p1",
                buildingId = "b1",
                unitId = "u1",
                unitNumber = 1,
                residentName = "ساکن ۱",
                amount = 1_200_000L,
                trackingNumber = "101",
                dateTime = currDateStr,
                status = "Approved"
            ),
            PaymentReceiptEntity(
                id = "p2",
                buildingId = "b1",
                unitId = "u2",
                unitNumber = 2,
                residentName = "ساکن ۲",
                amount = 750_000L,
                trackingNumber = "102",
                dateTime = prevDateStr,
                status = "Approved"
            )
        )
        val expenses = listOf(
            ExpenseEntity(
                id = "e1",
                buildingId = "b1",
                title = "تعمیر پمپ",
                category = "FACILITIES",
                amount = 400_000L,
                date = prevDateStr
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        IncomeExpenseMonthlyBarChartCard(
                            payments = payments,
                            expenses = expenses,
                            formatCurrency = { "%,d تومان".format(it) }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_fund_bar_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manager_bar_chart_tooltip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("درآمد: 1,200,000 تومان", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("manager_bar_chart_month_4").performScrollTo().performClick()
        composeTestRule.onNodeWithText("درآمد: 750,000 تومان", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("هزینه: 400,000 تومان", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun managerFinanceScreenChartsTabDisplaysPieAndBarCharts() {
        val summary = FinancialSummary(
            totalApprovedIncome = 1_000_000L,
            totalExpenses = 250_000L,
            totalBalance = 750_000L,
            totalOutstandingDebt = 100_000L,
            pendingPaymentsCount = 0
        )
        val expenses = listOf(
            ExpenseEntity(id = "e1", buildingId = "b1", title = "نظافت", category = "CLEANING", amount = 250_000L, date = "1405/09/10")
        )
        val payments = listOf(
            PaymentReceiptEntity(
                id = "p1",
                buildingId = "b1",
                unitId = "u1",
                unitNumber = 1,
                residentName = "ساکن ۱",
                amount = 1_000_000L,
                trackingNumber = "TR-99",
                status = "Approved"
            )
        )
        val unit = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "ساکن ۱",
            residentPhone = "09120000001",
            areaSqm = 90.0
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerFinanceScreen(
                        expenses = expenses,
                        payments = payments,
                        onAddExpenseClick = {},
                        onDeleteExpense = {},
                        onApprovePayment = {},
                        onReviewPayment = {},
                        formatCurrency = { "%,d تومان".format(it) },
                        summary = summary,
                        units = listOf(unit)
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("tab_manager_charts").performClick()
        composeTestRule.onNodeWithTag("manager_fund_pie_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manager_charts_tab_list")
            .performScrollToNode(hasTestTag("manager_fund_bar_chart_card"))
        composeTestRule.onNodeWithTag("manager_fund_bar_chart_card").assertIsDisplayed()
    }
}
