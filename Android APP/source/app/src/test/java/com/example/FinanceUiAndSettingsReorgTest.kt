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
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.ReserveFundSettings
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.BuildingSettingsDialog
import com.example.ui.screens.ManagerFinanceScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.PersianDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceUiAndSettingsReorgTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buildingSettingsDialog_hostsPeriodAndBankingTabsAndSavesBoth() {
        var savedPeriodName = ""
        var savedPolicy: BuildingFinancePolicy? = null

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    BuildingSettingsDialog(
                        building = null,
                        chargeRule = null,
                        currentPeriod = FinancialPeriodEntity(
                            id = "p1",
                            buildingId = "b1",
                            periodName = "آبان ۱۴۰۵",
                            startDate = "1405/08/01",
                            endDate = "1405/08/30",
                            status = "Open"
                        ),
                        financePolicy = BuildingFinancePolicy(bankName = "بانک ملت"),
                        initialTab = 2,
                        onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _ -> },
                        onSaveFinancialPeriod = { name, _, _, _ -> savedPeriodName = name },
                        onSaveFinancePolicy = { savedPolicy = it },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_tab_period").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_period_name").performTextReplacement("آذر ۱۴۰۵")

        composeRule.onNodeWithTag("settings_tab_bank").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_bank_name").performTextReplacement("بانک سامان")
        composeRule.onNodeWithTag("save_building_settings_button").performClick()

        assertEquals("آذر ۱۴۰۵", savedPeriodName)
        assertNotNull(savedPolicy)
        assertEquals("بانک سامان", savedPolicy?.bankName)
    }

    @Test
    fun managerFinanceScreen_placesAutomationAndRemindersInDedicatedTab() {
        var openedPeriodSettings = false
        var openedBankSettings = false
        var openedRecurring = false
        val debtor = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            residentName = "علی رضایی",
            residentPhone = "09121111111",
            areaSqm = 100.0,
            personCount = 2,
            membershipStatus = "Active",
            floorNumber = 1,
            currentDebt = 500_000L
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerFinanceScreen(
                        expenses = emptyList(),
                        payments = emptyList(),
                        onAddExpenseClick = {},
                        onDeleteExpense = {},
                        onApprovePayment = {},
                        onReviewPayment = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        summary = FinancialSummary(
                            totalApprovedIncome = 2_000_000L,
                            totalExpenses = 500_000L,
                            totalBalance = 1_500_000L,
                            totalOutstandingDebt = 500_000L,
                            pendingPaymentsCount = 0
                        ),
                        activeUnitsCount = 1,
                        units = listOf(debtor),
                        financePolicy = BuildingFinancePolicy(lateFeeEnabled = true, lateFeePercent = 5.0),
                        reserveFund = ReserveFundSettings(allocationPercent = 20.0),
                        onOpenPeriodSettings = { openedPeriodSettings = true },
                        onEditFinancePolicy = { openedBankSettings = true },
                        onOpenRecurringExpenses = { openedRecurring = true },
                        onSendBulkSms = {}
                    )
                }
            }
        }

        // Before switching to Automation tab, reminder card is not stacked above tabs
        composeRule.onNodeWithTag("monthly_automation_reminder_card").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_manager_expenses").assertIsDisplayed()

        // Switch to the new Automation tab
        composeRule.onNodeWithTag("tab_manager_automation").performScrollTo().performClick()
        composeRule.onNodeWithTag("monthly_automation_reminder_card").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_automation_tab_list")
            .performScrollToNode(hasTestTag("reserve_fund_breakdown_card"))
        composeRule.onNodeWithTag("reserve_fund_breakdown_card").assertIsDisplayed()

        composeRule.onNodeWithTag("manager_automation_tab_list")
            .performScrollToNode(hasTestTag("btn_open_recurring_expenses"))
        composeRule.onNodeWithTag("btn_open_recurring_expenses").performClick()
        assertTrue(openedRecurring)

        composeRule.onNodeWithTag("manager_automation_tab_list")
            .performScrollToNode(hasTestTag("btn_open_period_settings"))
        composeRule.onNodeWithTag("btn_open_period_settings").performClick()
        assertTrue(openedPeriodSettings)

        composeRule.onNodeWithTag("btn_open_bank_settings_from_finance").performClick()
        assertTrue(openedBankSettings)
    }

    @Test
    fun managerFinanceScreen_showsAllClearCardWhenNoRemindersPending() {
        val currentMonthKey = PersianDateUtil.currentJalaliMonthKey()
        composeRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerFinanceScreen(
                        expenses = emptyList(),
                        payments = emptyList(),
                        onAddExpenseClick = {},
                        onDeleteExpense = {},
                        onApprovePayment = {},
                        onReviewPayment = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        summary = FinancialSummary(
                            totalApprovedIncome = 1_000_000L,
                            totalExpenses = 0L,
                            totalBalance = 1_000_000L,
                            totalOutstandingDebt = 0L,
                            pendingPaymentsCount = 0
                        ),
                        activeUnitsCount = 1,
                        units = emptyList(),
                        reserveFund = ReserveFundSettings(
                            allocationPercent = 10.0,
                            lastChargeIssuedMonth = currentMonthKey,
                            lastLateFeeAppliedMonth = currentMonthKey
                        )
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tab_manager_automation").performScrollTo().performClick()
        composeRule.onNodeWithTag("automation_all_clear_card").assertIsDisplayed()
    }
}
