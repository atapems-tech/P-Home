package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.components.FinancialPeriodSettingsTab
import com.example.ui.components.PersianDatePickerField
import com.example.ui.components.ShamsiDatePresets
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PersianDateUtil
import com.example.util.PersianDateUtil.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class PersianDatePickerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun jalaliHelpers_leapYearsAndRoundTripAndParsingWork() {
        assertTrue(PersianDateUtil.isJalaliLeapYear(1403))
        assertEquals(30, PersianDateUtil.daysInJalaliMonth(1403, 12))
        assertFalse(PersianDateUtil.isJalaliLeapYear(1404))
        assertEquals(29, PersianDateUtil.daysInJalaliMonth(1404, 12))
        assertEquals(31, PersianDateUtil.daysInJalaliMonth(1405, 1))
        assertEquals(30, PersianDateUtil.daysInJalaliMonth(1405, 9))

        val parsedPersian = PersianDateUtil.parseJalaliDate("۱۴۰۵/۰۹/۰۱")
        assertEquals(JalaliDate(1405, 9, 1), parsedPersian)
        assertEquals(JalaliDate(1405, 9, 1), PersianDateUtil.parseJalaliDate("1405/9/1"))
        assertNull(PersianDateUtil.parseJalaliDate("1404/12/30"))

        val nextDay = PersianDateUtil.addDaysToJalali(JalaliDate(1403, 12, 30), 1)
        assertEquals(JalaliDate(1404, 1, 1), nextDay)

        val (gy, gm, gd) = PersianDateUtil.jalaliToGregorian(1405, 9, 29)
        assertEquals(JalaliDate(1405, 9, 29), PersianDateUtil.gregorianToJalali(gy, gm, gd))
        assertNotNull(PersianDateUtil.formatJalaliReadable(JalaliDate(1405, 9, 29)))
    }

    @Test
    fun persianDatePickerField_selectsDateViaDialogWithoutFreeText() {
        var selected by mutableStateOf("۱۴۰۵/۰۹/۱۰")
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    PersianDatePickerField(
                        label = "تاریخ سند *",
                        value = selected,
                        onDateSelected = { selected = it },
                        presets = ShamsiDatePresets.standard,
                        modifier = Modifier.testTag("test_date_field")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_date_field").performClick()
        composeRule.onNodeWithTag("shamsi_date_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("shamsi_day_15").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_confirm_shamsi_date").performClick()

        assertEquals("۱۴۰۵/۰۹/۱۵", selected)
    }

    @Test
    fun persianDatePickerField_monthYearSelectorJumpsToChosenMonth() {
        var selected by mutableStateOf("۱۴۰۵/۰۹/۰۵")
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    PersianDatePickerField(
                        label = "مهلت",
                        value = selected,
                        onDateSelected = { selected = it },
                        presets = ShamsiDatePresets.future,
                        modifier = Modifier.testTag("test_deadline_field")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_deadline_field").performClick()
        composeRule.onNodeWithTag("shamsi_month_year_toggle").performClick()
        composeRule.onNodeWithTag("shamsi_month_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("shamsi_day_20").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_confirm_shamsi_date").performClick()

        assertEquals("۱۴۰۵/۰۱/۲۰", selected)
    }

    @Test
    fun financialPeriodSettingsTab_quickPresetPopulatesCurrentMonthDates() {
        var name = ""
        var start = ""
        var end = ""
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    Column {
                        FinancialPeriodSettingsTab(
                            periodName = name,
                            onPeriodNameChange = { name = it },
                            periodStartDate = start,
                            onPeriodStartDateChange = { start = it },
                            periodEndDate = end,
                            onPeriodEndDateChange = { end = it },
                            periodStatus = "Open",
                            onPeriodStatusChange = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("settings_period_quick_current_month").performClick()
        val today = PersianDateUtil.currentJalaliDate()
        val expectedStart = PersianDateUtil.formatJalaliDate(JalaliDate(today.year, today.month, 1))
        val expectedEnd = PersianDateUtil.formatJalaliDate(
            JalaliDate(today.year, today.month, PersianDateUtil.daysInJalaliMonth(today.year, today.month))
        )
        assertEquals(expectedStart, start)
        assertEquals(expectedEnd, end)
        assertTrue(name.isNotBlank())
    }
}
