package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ExpenseEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.CommunityHubStore
import com.example.data.repository.OverdueReminderRule
import com.example.data.repository.OverdueReminderStore
import com.example.data.repository.ReminderChannel
import com.example.data.repository.ReminderDispatchStatus
import com.example.data.repository.ReminderLogEntry
import com.example.data.repository.ReminderTriggerType
import com.example.data.repository.UnitDebtSplit
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.OverdueReminderAutomationCard
import com.example.ui.components.OverdueReminderDispatchDialog
import com.example.ui.components.OverdueReminderHistoryDialog
import com.example.ui.components.OverdueReminderSettingsDialog
import com.example.ui.components.ResidentOverdueReminderBanner
import com.example.ui.theme.MyApplicationTheme
import com.example.util.OverdueExpenseHighlight
import com.example.util.OverdueReminderEngine
import com.example.util.PersianDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class OverdueReminderSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var reminderStore: OverdueReminderStore
    private lateinit var communityStore: CommunityHubStore

    private val bldId = "test_bld_reminders"
    private val policy = BuildingFinancePolicy(
        bankName = "بانک ملت",
        accountHolderName = "صندوق برج پارمیس",
        cardNumber = "6104337712345678",
        iban = "IR120120000000001234567890",
        paymentDueDayOfMonth = 10,
        lateFeeEnabled = true,
        lateFeePercent = 5.0,
        lateFeeGraceDays = 2
    )

    private val sampleUnits = listOf(
        UnitEntity(
            id = "u1", buildingId = bldId, unitNumber = 1,
            residentName = "علی رضایی", residentPhone = "09121111111",
            areaSqm = 100.0, currentDebt = 1_200_000L
        ),
        UnitEntity(
            id = "u2", buildingId = bldId, unitNumber = 2,
            residentName = "سارا احمدی", residentPhone = "09122222222",
            areaSqm = 85.0, currentDebt = 50_000L // below default threshold
        ),
        UnitEntity(
            id = "u3", buildingId = bldId, unitNumber = 3,
            residentName = "محمد کریمی", residentPhone = "09123333333",
            areaSqm = 120.0, currentDebt = 0L // paid
        )
    )

    private val sampleExpenses = listOf(
        ExpenseEntity(
            id = "e1", buildingId = bldId, title = "سرویس آسانسور",
            category = "ELEVATOR", amount = 3_000_000L, date = PersianDateUtil.todayJalali(),
            description = "سرویس ماهانه"
        ),
        ExpenseEntity(
            id = "e2", buildingId = bldId, title = "نظافت مشاعات",
            category = "CLEANING", amount = 1_500_000L, date = PersianDateUtil.todayJalali(),
            description = "نظافت هفتگی"
        )
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("parmis_overdue_reminder_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("parmis_community_hub_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        reminderStore = OverdueReminderStore(context)
        reminderStore.loadForBuilding(bldId)
        communityStore = CommunityHubStore(context)
        communityStore.loadForBuilding(bldId)
    }

    @Test
    fun store_persistsRuleAndLogsAndTracksCooldown() {
        val customRule = OverdueReminderRule(
            enabled = true,
            sendInAppMessage = true,
            sendLocalNotification = false,
            enableSmsQueue = true,
            minDebtThreshold = 250_000L,
            repeatIntervalDays = 14,
            startDaysAfterDue = 2,
            includeRecentBuildingExpenses = true,
            customNote = "لطفاً تا پایان هفته تسویه شود."
        )
        reminderStore.saveRule(bldId, customRule)

        val reloaded = OverdueReminderStore(context).apply { loadForBuilding(bldId) }
        assertEquals(250_000L, reloaded.rule.value.minDebtThreshold)
        assertEquals(14, reloaded.rule.value.repeatIntervalDays)
        assertEquals(2, reloaded.rule.value.startDaysAfterDue)
        assertFalse(reloaded.rule.value.sendLocalNotification)
        assertEquals("لطفاً تا پایان هفته تسویه شود.", reloaded.rule.value.customNote)

        val now = 1_750_000_000_000L
        reloaded.recordLog(
            bldId,
            ReminderLogEntry(
                buildingId = bldId,
                unitId = "u1",
                unitNumber = 1,
                recipientName = "علی رضایی",
                recipientPhone = "09121111111",
                channel = ReminderChannel.IN_APP_MESSAGE,
                amountDue = 1_200_000L,
                messagePreview = "تست",
                triggerType = ReminderTriggerType.AUTO,
                status = ReminderDispatchStatus.SENT,
                timestamp = now
            )
        )
        assertTrue(reloaded.isUnitInCooldown(bldId, "u1", intervalDays = 7, nowMs = now + 2 * 86_400_000L))
        assertFalse(reloaded.isUnitInCooldown(bldId, "u1", intervalDays = 7, nowMs = now + 8 * 86_400_000L))

        reloaded.clearLogs(bldId)
        assertTrue(reloaded.getLogs(bldId).isEmpty())
    }

    @Test
    fun engine_filtersThresholdRespectsDueWindowSplitsOwnerTenantAndIncludesExpenses() {
        val rule = OverdueReminderRule(
            enabled = true,
            minDebtThreshold = 100_000L,
            repeatIntervalDays = 7,
            startDaysAfterDue = 2,
            includeLateFeeEstimate = true,
            includeRecentBuildingExpenses = true,
            includeBankInfo = true,
            targetSplitOwnerAndTenant = true,
            customNote = "با تشکر از همکاری شما"
        )
        val splits = mapOf(
            "u1" to UnitDebtSplit(
                unitId = "u1",
                ownerDebt = 500_000L,
                tenantDebt = 700_000L,
                ownerName = "حسین رضایی",
                ownerPhone = "09129998888",
                tenantName = "علی رضایی",
                tenantPhone = "09121111111"
            )
        )

        // Before trigger day (due 10 + delay 2 = 12)
        val beforeWindow = OverdueReminderEngine.evaluateCandidates(
            buildingId = bldId,
            buildingName = "برج پارمیس",
            units = sampleUnits,
            expenses = sampleExpenses,
            policy = policy,
            rule = rule,
            debtSplits = splits,
            store = reminderStore,
            currentJalaliDay = 11
        )
        assertEquals(1, beforeWindow.size)
        assertFalse(beforeWindow.first().isPastDueWindow)
        assertFalse(beforeWindow.first().isEligibleForAuto)

        // After grace days (day 15 > due 10 + grace 2 = 12) -> late fee triggered
        val afterWindow = OverdueReminderEngine.evaluateCandidates(
            buildingId = bldId,
            buildingName = "برج پارمیس",
            units = sampleUnits,
            expenses = sampleExpenses,
            policy = policy,
            rule = rule,
            debtSplits = splits,
            store = reminderStore,
            currentJalaliDay = 15
        )
        assertEquals(1, afterWindow.size)
        val cand = afterWindow.first()
        assertTrue(cand.isEligibleForAuto)
        assertEquals(60_000L, cand.lateFee) // 5% of 1,200,000
        assertEquals(1_260_000L, cand.totalPayable)
        assertEquals(2, cand.recipients.size)
        assertTrue(cand.hasSplitRecipients)
        assertEquals(2, cand.expenseHighlights.size)
        assertTrue(cand.messageText.contains("سرویس آسانسور"))
        assertTrue(cand.messageText.contains("بانک ملت"))
        assertTrue(cand.messageText.contains("با تشکر از همکاری شما"))
    }

    @Test
    fun engine_autoDispatchSendsInAppRespectsCooldownAndLogs() {
        val rule = OverdueReminderRule(
            enabled = true,
            sendInAppMessage = true,
            sendLocalNotification = false,
            enableSmsQueue = true,
            minDebtThreshold = 100_000L,
            repeatIntervalDays = 7
        )
        val now = 1_750_000_000_000L
        val candidates = OverdueReminderEngine.evaluateCandidates(
            buildingId = bldId,
            buildingName = "برج پارمیس",
            units = sampleUnits,
            expenses = sampleExpenses,
            policy = policy,
            rule = rule,
            store = reminderStore,
            currentJalaliDay = 15,
            nowMs = now
        )

        val firstRun = OverdueReminderEngine.dispatchReminders(
            context = context,
            buildingId = bldId,
            buildingName = "برج پارمیس",
            candidates = candidates,
            rule = rule,
            triggerType = ReminderTriggerType.AUTO,
            store = reminderStore,
            communityHubStore = communityStore,
            respectCooldown = true,
            nowMs = now
        )
        assertEquals(1, firstRun.inAppSentCount)
        assertEquals(1, communityStore.messages.value.size)
        assertEquals(1, reminderStore.logs.value.size)
        assertEquals(now, reminderStore.rule.value.lastAutoRunTimestamp)

        // Second AUTO run within cooldown should skip
        val secondRun = OverdueReminderEngine.dispatchReminders(
            context = context,
            buildingId = bldId,
            buildingName = "برج پارمیس",
            candidates = candidates,
            rule = rule,
            triggerType = ReminderTriggerType.AUTO,
            store = reminderStore,
            communityHubStore = communityStore,
            respectCooldown = true,
            nowMs = now + 86_400_000L
        )
        assertEquals(0, secondRun.inAppSentCount)
        assertEquals(1, secondRun.skippedCooldownCount)
        assertEquals(1, communityStore.messages.value.size)

        // Manual run ignoring cooldown should send
        val manualRun = OverdueReminderEngine.dispatchReminders(
            context = context,
            buildingId = bldId,
            buildingName = "برج پارمیس",
            candidates = candidates,
            rule = rule,
            triggerType = ReminderTriggerType.MANUAL,
            store = reminderStore,
            communityHubStore = communityStore,
            respectCooldown = false,
            nowMs = now + 86_400_000L
        )
        assertEquals(1, manualRun.inAppSentCount)
        assertEquals(2, communityStore.messages.value.size)
    }

    @Test
    fun automationCard_displaysStatsAndTriggersActions() {
        var settingsClicked = false
        var dispatchClicked = false
        var historyClicked = false
        var bulkSmsClicked = false
        val rule = OverdueReminderRule(enabled = true)
        val candidates = OverdueReminderEngine.evaluateCandidates(
            buildingId = bldId,
            buildingName = "برج پارمیس",
            units = sampleUnits,
            expenses = sampleExpenses,
            policy = policy,
            rule = rule,
            store = reminderStore,
            currentJalaliDay = 15
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OverdueReminderAutomationCard(
                        rule = rule,
                        candidates = candidates,
                        recentLogsCount = 4,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onOpenSettings = { settingsClicked = true },
                        onOpenDispatch = { dispatchClicked = true },
                        onOpenHistory = { historyClicked = true },
                        onQuickBulkSms = { bulkSmsClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("overdue_reminder_automation_card").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_dispatch_overdue_reminders").performClick()
        composeRule.onNodeWithTag("btn_open_overdue_sms_queue").performClick()
        composeRule.onNodeWithTag("btn_open_overdue_reminder_settings").performClick()
        composeRule.onNodeWithTag("btn_open_overdue_reminder_history").performClick()

        assertTrue(dispatchClicked)
        assertTrue(bulkSmsClicked)
        assertTrue(settingsClicked)
        assertTrue(historyClicked)
    }

    @Test
    fun settingsDialog_updatesIntervalAndSaves() {
        var saved: OverdueReminderRule? = null
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OverdueReminderSettingsDialog(
                        initialRule = OverdueReminderRule(enabled = true, repeatIntervalDays = 7),
                        buildingName = "برج پارمیس",
                        policy = policy,
                        sampleUnit = sampleUnits.first(),
                        recentExpenses = sampleExpenses,
                        totalUnitsCount = 3,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onSave = { saved = it },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dialog_overdue_reminder_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_repeat_days_14").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_save_overdue_reminder_settings").performClick()

        assertEquals(14, saved?.repeatIntervalDays)
    }

    @Test
    fun dispatchDialog_triggersInAppSingleAndBulkSms() {
        var inAppCount = 0
        var singleSmsUnit = -1
        var bulkSmsCount = 0
        val rule = OverdueReminderRule(enabled = true)
        val candidates = OverdueReminderEngine.evaluateCandidates(
            buildingId = bldId,
            buildingName = "برج پارمیس",
            units = sampleUnits,
            expenses = sampleExpenses,
            policy = policy,
            rule = rule,
            store = reminderStore,
            currentJalaliDay = 15
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OverdueReminderDispatchDialog(
                        candidates = candidates,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onDispatchInApp = { inAppCount = it.size },
                        onSendSingleSms = { singleSmsUnit = it.unit.unitNumber },
                        onSendBulkSms = { bulkSmsCount = it.size },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("reminder_candidate_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_single_sms_unit_1").performClick()
        composeRule.onNodeWithTag("btn_confirm_send_in_app_reminders").performClick()
        composeRule.onNodeWithTag("btn_confirm_send_bulk_sms_reminders").performClick()

        assertEquals(1, singleSmsUnit)
        assertEquals(1, inAppCount)
        assertEquals(1, bulkSmsCount)
    }

    @Test
    fun historyDialog_filtersAndClearsLogs() {
        var cleared = false
        val logs = listOf(
            ReminderLogEntry(
                id = "l1", buildingId = bldId, unitId = "u1", unitNumber = 1,
                recipientName = "علی رضایی", channel = ReminderChannel.IN_APP_MESSAGE,
                amountDue = 1_200_000L, messagePreview = "پیام درون‌برنامه‌ای",
                triggerType = ReminderTriggerType.AUTO, status = ReminderDispatchStatus.SENT
            ),
            ReminderLogEntry(
                id = "l2", buildingId = bldId, unitId = "u1", unitNumber = 1,
                recipientName = "علی رضایی", channel = ReminderChannel.SMS_INTENT,
                amountDue = 1_200_000L, messagePreview = "پیامک",
                triggerType = ReminderTriggerType.MANUAL, status = ReminderDispatchStatus.QUEUED_SMS
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    OverdueReminderHistoryDialog(
                        logs = logs,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onClearLogs = { cleared = true },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("reminder_log_item_l1").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_log_item_l2").assertIsDisplayed()

        composeRule.onNodeWithTag("filter_log_sms").performClick()
        composeRule.onNodeWithTag("reminder_log_item_l2").assertIsDisplayed()
        composeRule.onNodeWithTag("reminder_log_item_l1").assertDoesNotExist()

        composeRule.onNodeWithTag("btn_clear_reminder_logs").performClick()
        composeRule.onNodeWithTag("btn_confirm_clear_reminder_logs").performScrollTo().performClick()
        assertTrue(cleared)
    }

    @Test
    fun residentBanner_showsOverdueDetailsAndTriggersPayAndDismiss() {
        var paid = false
        var dismissed = false
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ResidentOverdueReminderBanner(
                        unitNumber = 1,
                        baseDebt = 1_200_000L,
                        lateFee = 60_000L,
                        daysOverdue = 5,
                        expenseHighlights = listOf(
                            OverdueExpenseHighlight("سرویس آسانسور", 3_000_000L, "1405/09/10", 1_000_000L)
                        ),
                        policy = policy,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onPayNowClick = { paid = true },
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("resident_overdue_reminder_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_pay_from_overdue_banner").performClick()
        composeRule.onNodeWithTag("btn_dismiss_resident_overdue_banner").performClick()

        assertTrue(paid)
        assertTrue(dismissed)
    }
}
