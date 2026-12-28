package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.ui.components.MaintenanceReminderAutomationCard
import com.example.ui.components.MaintenanceReminderSettingsDialog
import com.example.ui.components.ManagerMaintenanceCalendarQuickCard
import com.example.ui.components.ShamsiScheduledServicesCalendarCard
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PersianDateUtil
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class MaintenanceCalendarAndReminderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var store: MaintenanceEnhancementsStore
    private val bldId = "bld_cal_test"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("parmis_maintenance_enhancements", Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = MaintenanceEnhancementsStore(context)
        store.loadForBuilding(bldId)
    }

    @Test
    fun settings_persistServiceReminderLeadDaysAndBannerToggle() {
        val custom = MaintenanceAutomationSettings(
            enableServiceDueNotifications = true,
            enableInAppMaintenanceBanner = false,
            serviceReminderDaysBefore = 14
        )
        store.saveSettings(bldId, custom)

        val reloaded = MaintenanceEnhancementsStore(context).also { it.loadForBuilding(bldId) }
        assertEquals(14, reloaded.settings.value.serviceReminderDaysBefore)
        assertTrue(reloaded.settings.value.enableServiceDueNotifications)
        assertFalse(reloaded.settings.value.enableInAppMaintenanceBanner)
    }

    @Test
    fun engine_honorsCustomDueSoonDaysAndFormatsPersianDigits() {
        val now = 1_750_000_000_000L
        val tenDaysLater = now + 10L * TicketingIntelligenceEngine.ONE_DAY_MILLIS
        val elevator = ScheduledServiceEntity(
            id = "s_elev",
            buildingId = bldId,
            title = "سرویس ماهانه آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            intervalDays = 30,
            nextDueTimestamp = tenDaysLater
        )

        assertEquals(
            ScheduledServiceStatus.UP_TO_DATE,
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(elevator, now = now, dueSoonDays = 7)
        )
        assertEquals(
            ScheduledServiceStatus.DUE_SOON,
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(elevator, now = now, dueSoonDays = 14)
        )

        val label = TicketingIntelligenceEngine.formatRemainingOrOverdueLabel(elevator, now = now)
        assertTrue("Expected Persian digits in: $label", label.contains("۱۰"))
        assertFalse("Expected no Latin digits in: $label", label.contains("10"))
    }

    @Test
    fun engine_projectsRecurringCyclesIntoFutureJalaliMonths() {
        val now = System.currentTimeMillis()
        val today = PersianDateUtil.currentJalaliDate(now)
        val nextMonth = if (today.month == 12) today.year + 1 to 1 else today.year to today.month + 1
        val elevator = ScheduledServiceEntity(
            id = "s_proj",
            buildingId = bldId,
            title = "بازبینی آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            intervalDays = 30,
            nextDueTimestamp = now
        )

        val nextMonthOccurrences = TicketingIntelligenceEngine.projectServiceOccurrencesForJalaliMonth(
            services = listOf(elevator),
            targetYear = nextMonth.first,
            targetMonth = nextMonth.second,
            now = now
        )

        assertTrue("Expected at least one projected occurrence next month", nextMonthOccurrences.isNotEmpty())
        val firstOcc = nextMonthOccurrences.values.flatten().first()
        assertTrue(firstOcc.isProjected)
        assertEquals(elevator.id, firstOcc.service.id)
    }

    @Test
    fun calendarCard_filtersElevatorBoilerAndFacilities() {
        val now = System.currentTimeMillis()
        val services = listOf(
            ScheduledServiceEntity(
                id = "s_e",
                buildingId = bldId,
                title = "سرویس آسانسور",
                serviceCategory = RepairServiceCategory.ELEVATOR,
                intervalDays = 30,
                nextDueTimestamp = now
            ),
            ScheduledServiceEntity(
                id = "s_h",
                buildingId = bldId,
                title = "سرویس موتورخانه",
                serviceCategory = RepairServiceCategory.HVAC,
                intervalDays = 90,
                nextDueTimestamp = now
            ),
            ScheduledServiceEntity(
                id = "s_p",
                buildingId = bldId,
                title = "بوسترپمپ آب",
                serviceCategory = RepairServiceCategory.PLUMBING,
                intervalDays = 180,
                nextDueTimestamp = now
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ShamsiScheduledServicesCalendarCard(
                        services = services,
                        dueSoonDays = 7
                    )
                }
            }
        }

        composeRule.onNodeWithTag("shamsi_services_calendar_card").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_occurrence_s_e").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_occurrence_s_h").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_occurrence_s_p").assertIsDisplayed()

        composeRule.onNodeWithTag("calendar_cat_elevator").performClick()
        composeRule.onNodeWithTag("calendar_occurrence_s_e").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_occurrence_s_h").assertDoesNotExist()

        composeRule.onNodeWithTag("calendar_cat_hvac").performClick()
        composeRule.onNodeWithTag("calendar_occurrence_s_h").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_occurrence_s_e").assertDoesNotExist()

        composeRule.onNodeWithTag("calendar_cat_facilities").performClick()
        composeRule.onNodeWithTag("calendar_occurrence_s_p").assertIsDisplayed()
    }

    @Test
    fun reminderSettingsDialog_savesLeadDaysAndToggles() {
        var saved: MaintenanceAutomationSettings? = null
        val now = System.currentTimeMillis()
        val services = listOf(
            ScheduledServiceEntity(
                id = "s_1",
                buildingId = bldId,
                title = "سرویس ماهانه آسانسور",
                serviceCategory = RepairServiceCategory.ELEVATOR,
                intervalDays = 30,
                nextDueTimestamp = now + 10L * TicketingIntelligenceEngine.ONE_DAY_MILLIS
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MaintenanceReminderSettingsDialog(
                        currentSettings = MaintenanceAutomationSettings(serviceReminderDaysBefore = 7),
                        services = services,
                        onSave = { saved = it },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("maintenance_reminder_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_lead_days_14").performClick()
        composeRule.onNodeWithTag("switch_service_banner_reminder").performClick()
        composeRule.onNodeWithTag("save_maintenance_reminder_settings_button").performClick()

        assertNotNull(saved)
        assertEquals(14, saved?.serviceReminderDaysBefore)
        assertFalse(saved?.enableInAppMaintenanceBanner ?: true)
    }

    @Test
    fun automationAndQuickCards_triggerExpectedCallbacks() {
        var openedCalendar = false
        var openedSettings = false
        var sentReminder = false
        val now = System.currentTimeMillis()
        val services = listOf(
            ScheduledServiceEntity(
                id = "s_e",
                buildingId = bldId,
                title = "سرویس آسانسور",
                serviceCategory = RepairServiceCategory.ELEVATOR,
                intervalDays = 30,
                nextDueTimestamp = now - TicketingIntelligenceEngine.ONE_DAY_MILLIS
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    androidx.compose.foundation.layout.Column {
                        MaintenanceReminderAutomationCard(
                            services = services,
                            settings = MaintenanceAutomationSettings(serviceReminderDaysBefore = 7),
                            onOpenSettings = { openedSettings = true },
                            onCheckAndSendNow = { sentReminder = true }
                        )
                        ManagerMaintenanceCalendarQuickCard(
                            services = services,
                            settings = MaintenanceAutomationSettings(serviceReminderDaysBefore = 7),
                            onOpenCalendar = { openedCalendar = true },
                            onOpenReminderSettings = { openedSettings = true }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("maintenance_reminder_automation_card").assertIsDisplayed()
        composeRule.onNodeWithTag("manager_maintenance_calendar_quick_card").assertIsDisplayed()
        composeRule.onNodeWithText("تقویم شمسی سرویس‌های دوره‌ای").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_open_shamsi_maintenance_calendar").performClick()
        composeRule.onNodeWithTag("btn_check_send_maintenance_reminder").performClick()
        composeRule.onNodeWithTag("btn_dashboard_reminder_settings").performClick()

        assertTrue(openedCalendar)
        assertTrue(sentReminder)
        assertTrue(openedSettings)
    }
}
