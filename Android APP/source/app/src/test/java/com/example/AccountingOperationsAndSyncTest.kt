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
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.AccountingEnhancementsStore
import com.example.data.repository.BuildingOperationsStore
import com.example.data.repository.CommunityHubStore
import com.example.data.repository.DirectMessageItem
import com.example.data.repository.UnitDebtSplit
import com.example.data.repository.UnitHandoverRecord
import com.example.data.security.BuildingFinancePolicy
import com.example.data.security.BuildingFinancePolicyStore
import com.example.ui.components.EmergencyContactsDialog
import com.example.ui.components.RecurringExpensesDialog
import com.example.ui.components.UnitHandoverChecklistDialog
import com.example.ui.components.UnitStatementDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.CommunityNotificationHelper
import com.example.util.PersianDateUtil
import com.example.util.UnitStatementExporter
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
@Config(sdk = [36])
class AccountingOperationsAndSyncTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun persianDateUtil_formatsDigitsCurrencyAndMonthKey() {
        assertEquals("۱,۲۵۰,۰۰۰", PersianDateUtil.formatNumber(1_250_000L))
        assertEquals("۱۲", PersianDateUtil.formatInt(12))
        assertEquals("۰ تومان", PersianDateUtil.formatCurrencyToman(0L))
        assertEquals("۵۰۰,۰۰۰ تومان", PersianDateUtil.formatCurrencyToman(500_000L))
        val monthKey = PersianDateUtil.currentJalaliMonthKey()
        assertTrue(monthKey.matches(Regex("\\d{4}-\\d{2}")))
    }

    @Test
    fun financePolicyStore_applyRemotePolicyHonorsUpdatedAt() {
        val store = BuildingFinancePolicyStore(context)
        val bldId = "bld_sync_policy_test"
        store.savePolicy(
            bldId,
            BuildingFinancePolicy(
                bankName = "بانک ملت",
                cardNumber = "6104337700001111",
                iban = "IR110120000000000000111111",
                updatedAt = 2_000L
            )
        )

        val ignored = store.applyRemotePolicy(
            bldId,
            BuildingFinancePolicy(
                bankName = "بانک قدیمی",
                cardNumber = "6037991100002222",
                updatedAt = 1_000L
            )
        )
        assertFalse(ignored)
        assertEquals("بانک ملت", store.getPolicy(bldId).bankName)

        val applied = store.applyRemotePolicy(
            bldId,
            BuildingFinancePolicy(
                bankName = "بانک سامان",
                cardNumber = "6219861000003333",
                iban = "IR220560000000000000333333",
                updatedAt = 5_000L
            )
        )
        assertTrue(applied)
        assertEquals("بانک سامان", store.getPolicy(bldId).bankName)
        assertEquals(5_000L, store.getPolicy(bldId).updatedAt)
    }

    @Test
    fun communityHubStore_mergesRemotePollsAndMessagesSafely() {
        val store = CommunityHubStore(context)
        val bldId = "bld_sync_hub_test"
        store.loadForBuilding(bldId)

        val poll = store.createPoll(
            buildingId = bldId,
            title = "نصب ژنراتور",
            description = "خرید ژنراتور اضطراری",
            optionLabels = listOf("موافق", "مخالف"),
            deadlineDate = "1405/11/01"
        )
        val opt1 = poll.options[0].id
        val opt2 = poll.options[1].id
        assertTrue(store.castVote(bldId, poll.id, "unit_1", opt1))

        val remotePoll = poll.copy(
            votesByUnitId = mapOf("unit_2" to opt2),
            isClosed = true
        )
        store.mergeRemotePolls(bldId, listOf(remotePoll))
        val mergedPoll = store.polls.value.first { it.id == poll.id }
        assertEquals(2, mergedPoll.totalVotes)
        assertEquals(opt1, mergedPoll.selectedOptionForUnit("unit_1"))
        assertEquals(opt2, mergedPoll.selectedOptionForUnit("unit_2"))
        assertTrue(mergedPoll.isClosed)

        val localMsg = store.sendMessage(
            buildingId = bldId,
            unitId = "unit_1",
            unitNumber = 1,
            residentName = "آقای نوری",
            senderRole = "RESIDENT",
            body = "لطفاً صورت‌حساب ارسال شود"
        )
        assertNotNull(localMsg)
        store.markThreadRead(bldId, "unit_1", "MANAGER")

        val remoteMsgCopy = localMsg!!.copy(isReadByManager = false, isReadByResident = true)
        val brandNewRemoteMsg = DirectMessageItem(
            id = "remote_msg_new_1",
            buildingId = bldId,
            unitId = "unit_1",
            unitNumber = 1,
            residentName = "آقای نوری",
            senderRole = "MANAGER",
            body = "صورت‌حساب ارسال شد",
            createdTimestamp = localMsg.createdTimestamp + 1000L,
            isReadByManager = true,
            isReadByResident = false
        )
        store.mergeRemoteMessages(bldId, listOf(remoteMsgCopy, brandNewRemoteMsg))
        val mergedLocal = store.messages.value.first { it.id == localMsg.id }
        assertTrue(mergedLocal.isReadByManager)
        assertTrue(mergedLocal.isReadByResident)
        assertTrue(store.messages.value.any { it.id == "remote_msg_new_1" })
    }

    @Test
    fun communityNotificationHelper_evaluatesDueReminderWindowCorrectly() {
        val policy = BuildingFinancePolicy(paymentDueDayOfMonth = 10)
        assertTrue(CommunityNotificationHelper.shouldTriggerDueReminder(policy, currentDebt = 500_000L, currentJalaliDay = 10))
        assertTrue(CommunityNotificationHelper.shouldTriggerDueReminder(policy, currentDebt = 500_000L, currentJalaliDay = 7))
        assertFalse(CommunityNotificationHelper.shouldTriggerDueReminder(policy, currentDebt = 500_000L, currentJalaliDay = 6))
        assertFalse(CommunityNotificationHelper.shouldTriggerDueReminder(policy, currentDebt = 500_000L, currentJalaliDay = 11))
        assertFalse(CommunityNotificationHelper.shouldTriggerDueReminder(policy, currentDebt = 0L, currentJalaliDay = 9))
        assertEquals("u1|1405-09", CommunityNotificationHelper.buildDueReminderKey("u1", "1405-09"))
    }

    @Test
    fun accountingStore_managesRecurringTemplatesAndDebtSplits() {
        val store = AccountingEnhancementsStore(context)
        val bldId = "bld_acct_test"
        store.loadForBuilding(bldId)

        val tpl = store.addTemplate(
            buildingId = bldId,
            title = "سرویس ماهانه آسانسور",
            category = "ELEVATOR",
            defaultAmount = 2_500_000L,
            vendorName = "شرکت آریا آسانسور"
        )
        assertNotNull(tpl)
        assertFalse(tpl!!.isIssuedForMonth("1405-09"))

        store.markTemplateIssued(bldId, tpl.id, "1405-09")
        assertTrue(store.templates.value.first { it.id == tpl.id }.isIssuedForMonth("1405-09"))

        store.saveDebtSplit(
            bldId,
            UnitDebtSplit(
                unitId = "u_split_1",
                ownerDebt = 1_000_000L,
                tenantDebt = 500_000L,
                ownerName = "آقای مالک",
                tenantName = "آقای مستاجر"
            )
        )
        store.loadForBuilding(bldId)
        val reloadedSplit = store.getDebtSplit(bldId, "u_split_1")
        assertNotNull(reloadedSplit)
        assertEquals(1_500_000L, reloadedSplit!!.totalSplitDebt)
        assertEquals("آقای مالک", reloadedSplit.ownerName)

        store.deleteTemplate(bldId, tpl.id)
        assertTrue(store.templates.value.none { it.id == tpl.id })
    }

    @Test
    fun unitStatementExporter_buildsCompletePersianLedgerText() {
        val unit = UnitEntity(
            id = "u_stmt",
            buildingId = "b1",
            unitNumber = 5,
            residentName = "خانم تهرانی",
            residentPhone = "09120000005",
            areaSqm = 110.0,
            currentDebt = 1_200_000L
        )
        val split = UnitDebtSplit(
            unitId = unit.id,
            ownerDebt = 400_000L,
            tenantDebt = 800_000L,
            ownerName = "مهندس رحیمی",
            tenantName = "خانم تهرانی"
        )
        val policy = BuildingFinancePolicy(
            cardNumber = "6104337799998888",
            iban = "IR550120000000000000999999",
            paymentDueDayOfMonth = 5,
            lateFeeEnabled = true,
            lateFeePercent = 5.0,
            lateFeeGraceDays = 0
        )
        val receipt = PaymentReceiptEntity(
            buildingId = "b1",
            unitId = unit.id,
            unitNumber = 5,
            residentName = "خانم تهرانی",
            amount = 600_000L,
            trackingNumber = "TRK-505",
            paymentDate = "1405/09/02",
            status = "APPROVED"
        )

        val text = UnitStatementExporter.buildStatementText(
            buildingName = "برج پارمیس",
            unit = unit,
            monthlyChargeAmount = 600_000L,
            debtSplit = split,
            payments = listOf(receipt),
            policy = policy
        )
        assertTrue(text.contains("برج پارمیس"))
        assertTrue(text.contains("واحد ۵"))
        assertTrue(text.contains("مهندس رحیمی"))
        assertTrue(text.contains("TRK-505"))
        assertTrue(text.contains("6104-3377-9999-8888"))
        assertTrue(text.contains("IR55"))
    }

    @Test
    fun buildingOperationsStore_hasIranDefaultsCustomContactsAndHandoverSummary() {
        val store = BuildingOperationsStore(context)
        val bldId = "bld_ops_test"
        store.loadForBuilding(bldId)

        val phones = store.contacts.value.map { it.phoneNumber }
        assertTrue(phones.containsAll(listOf("110", "115", "125", "122", "121", "194")))

        val custom = store.addCustomContact(
            buildingId = bldId,
            title = "تعمیرکار پکیج",
            category = "TECHNICIAN",
            phoneNumber = "09123334455",
            note = "شبانه روزی"
        )
        assertNotNull(custom)
        assertTrue(store.contacts.value.any { it.phoneNumber == "09123334455" })

        store.deleteCustomContact(bldId, custom!!.id)
        assertFalse(store.contacts.value.any { it.id == custom.id })

        val record = UnitHandoverRecord(
            unitId = "u_move_1",
            handoverType = UnitHandoverRecord.TYPE_MOVE_OUT,
            waterMeter = "1204",
            electricityMeter = "8850",
            gasMeter = "3410",
            keysCount = 4,
            remotesCount = 2,
            debtCleared = true,
            notes = "سالم تحویل گرفته شد"
        )
        store.saveHandover(bldId, record)
        store.loadForBuilding(bldId)
        val reloaded = store.getHandover(bldId, "u_move_1")
        assertEquals(UnitHandoverRecord.TYPE_MOVE_OUT, reloaded.handoverType)
        assertEquals("1204", reloaded.waterMeter)
        assertTrue(reloaded.debtCleared)

        val summary = store.buildHandoverSummaryText(unitNumber = 7, residentName = "آقای امینی", record = reloaded)
        assertTrue(summary.contains("تخلیه / خروج واحد"))
        assertTrue(summary.contains("واحد ۷"))
        assertTrue(summary.contains("1204"))
        assertTrue(summary.contains("تسویه شده"))
    }

    @Test
    fun unitStatementAndRecurringDialogs_renderAndHandleActions() {
        val unit = UnitEntity(
            id = "u_d1",
            buildingId = "b1",
            unitNumber = 2,
            residentName = "آقای کاظمی",
            residentPhone = "0912",
            areaSqm = 90.0,
            currentDebt = 900_000L
        )
        var pdfExported = false
        var textShared = false

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UnitStatementDialog(
                        unit = unit,
                        monthlyChargeAmount = 450_000L,
                        debtSplit = UnitDebtSplit(unitId = unit.id, ownerDebt = 300_000L, tenantDebt = 600_000L),
                        payments = emptyList(),
                        policy = BuildingFinancePolicy(),
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        isManagerMode = true,
                        onEditDebtSplit = {},
                        onExportPdf = { pdfExported = true },
                        onShareText = { textShared = true },
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unit_statement_debt_split_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_export_unit_statement_pdf").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_share_unit_statement_text").performScrollTo().performClick()
        assertTrue(pdfExported)
        assertTrue(textShared)
    }

    @Test
    fun recurringExpensesDialog_rendersAndIssuesTemplate() {
        val store = AccountingEnhancementsStore(context)
        store.loadForBuilding("bld_rec_dialog")
        val tpl = store.addTemplate("bld_rec_dialog", "نظافت راه‌پله", "CLEANING", 800_000L)!!
        var issuedId = ""

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RecurringExpensesDialog(
                        templates = listOf(tpl),
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onAddTemplate = { _, _, _, _, _ -> },
                        onIssueTemplate = { issuedId = it.id },
                        onDeleteTemplate = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurring_template_card_${tpl.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_issue_recurring_${tpl.id}").performScrollTo().performClick()
        assertEquals(tpl.id, issuedId)
    }

    @Test
    fun emergencyContactsDialog_rendersAndShowsDialAction() {
        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EmergencyContactsDialog(
                        contacts = BuildingOperationsStore.defaultIranEmergencyContacts(),
                        isManager = true,
                        onAddContact = { _, _, _, _ -> },
                        onDeleteContact = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_toggle_add_emergency_contact").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_dial_110").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun unitHandoverChecklistDialog_savesRecordCleanly() {
        val unit = UnitEntity(
            id = "u_h2",
            buildingId = "b1",
            unitNumber = 4,
            residentName = "خانم صادقی",
            residentPhone = "0912",
            areaSqm = 120.0
        )
        var savedRecord: UnitHandoverRecord? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UnitHandoverChecklistDialog(
                        unit = unit,
                        initialRecord = UnitHandoverRecord(unitId = unit.id),
                        onSave = { savedRecord = it },
                        onShareText = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_handover_move_out").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_save_handover_checklist").performClick()
        assertNotNull(savedRecord)
        assertEquals(UnitHandoverRecord.TYPE_MOVE_OUT, savedRecord!!.handoverType)
    }
}
