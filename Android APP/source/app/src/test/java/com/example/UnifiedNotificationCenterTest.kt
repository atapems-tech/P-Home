package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AnnouncementEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.repository.NotificationReadStateStore
import com.example.data.repository.PartWarrantyRecord
import com.example.ui.components.BuildingTopBar
import com.example.ui.components.NotificationTargetAction
import com.example.ui.components.UnifiedNotificationAggregator
import com.example.ui.components.UnifiedNotificationCenterDialog
import com.example.ui.components.UnifiedNotificationItem
import com.example.ui.components.isReadIn
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import com.example.util.TicketingIntelligenceEngine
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
class UnifiedNotificationCenterTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var readStore: NotificationReadStateStore
    private val bldId = "bld_notif_test"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("parmis_notification_center_state", Context.MODE_PRIVATE)
            .edit().clear().commit()
        readStore = NotificationReadStateStore(context)
        readStore.loadForScope(bldId, UserRole.MANAGER.name)
    }

    @Test
    fun readStateStore_persistsMarkReadResurfacesOnFingerprintChangeAndResets() {
        readStore.markRead("pending_payments", "pending_payments|1 فیش")
        assertTrue(readStore.isRead("pending_payments", "pending_payments|1 فیش"))
        // Resurfaces automatically as unread when content fingerprint changes
        assertFalse(readStore.isRead("pending_payments", "pending_payments|2 فیش"))

        val reloaded = NotificationReadStateStore(context).also {
            it.loadForScope(bldId, UserRole.MANAGER.name)
        }
        assertTrue(reloaded.isRead("pending_payments", "pending_payments|1 فیش"))

        reloaded.clearAllRead()
        assertFalse(reloaded.isRead("pending_payments", "pending_payments|1 فیش"))
    }

    @Test
    fun aggregator_assignsDeepLinksAndHonorsLeadDaysAndUnreadAnnouncements() {
        val now = System.currentTimeMillis()
        val tenDaysLater = now + 10L * TicketingIntelligenceEngine.ONE_DAY_MILLIS
        val dueService = ScheduledServiceEntity(
            id = "srv_1",
            buildingId = bldId,
            title = "سرویس آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            intervalDays = 30,
            nextDueTimestamp = tenDaysLater
        )
        val expiringDate = PersianDateUtil.currentJalaliDate(tenDaysLater).let {
            "%04d/%02d/%02d".format(java.util.Locale.US, it.year, it.month, it.day)
        }
        val warranty = PartWarrantyRecord(
            id = "w_1",
            buildingId = bldId,
            partName = "اینورتر آسانسور",
            vendorOrTechName = "البرز",
            startDateJalali = PersianDateUtil.todayJalali(),
            expiryDateJalali = expiringDate
        )
        val quotedOrder = RepairOrderEntity(
            id = "ro_1",
            buildingId = bldId,
            unitId = "u1",
            unitNumber = 1,
            requestedByName = "علی",
            orderCode = "RO-90",
            title = "تعمیر درب",
            status = RepairOrderStatus.QUOTED
        )
        val ann = AnnouncementEntity(
            id = "a1",
            buildingId = bldId,
            title = "جلسه ساختمان",
            content = "ساعت ۱۸ در لابی",
            publishDate = "1405/01/10"
        )

        val defaultLeadItems = UnifiedNotificationAggregator.buildItems(
            role = UserRole.RESIDENT,
            pendingUnits = emptyList(),
            pendingPayments = emptyList(),
            debtorUnitsCount = 0,
            residentUnitDebt = 0L,
            tickets = emptyList(),
            repairOrders = listOf(quotedOrder),
            scheduledServices = listOf(dueService),
            warranties = listOf(warranty),
            announcements = listOf(ann),
            activePollsCount = 0,
            unreadMessagesCount = 0,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
            serviceReminderDaysBefore = 7,
            warrantyAlertDaysBefore = 5,
            unreadAnnouncementsCount = 2
        )
        assertFalse(defaultLeadItems.any { it.id == "due_services" })
        assertFalse(defaultLeadItems.any { it.id == "expiring_warranties" })
        assertTrue(defaultLeadItems.any { it.id == "unread_announcements" })
        assertEquals(
            NotificationTargetAction.OPEN_REPAIR_ORDERS,
            defaultLeadItems.first { it.id == "quoted_orders" }.targetAction
        )

        val expandedLeadItems = UnifiedNotificationAggregator.buildItems(
            role = UserRole.MANAGER,
            pendingUnits = emptyList(),
            pendingPayments = emptyList(),
            debtorUnitsCount = 0,
            residentUnitDebt = 0L,
            tickets = emptyList(),
            repairOrders = listOf(quotedOrder),
            scheduledServices = listOf(dueService),
            warranties = listOf(warranty),
            announcements = listOf(ann),
            activePollsCount = 0,
            unreadMessagesCount = 0,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
            serviceReminderDaysBefore = 14,
            warrantyAlertDaysBefore = 30
        )
        assertEquals(
            NotificationTargetAction.OPEN_SCHEDULED_SERVICES,
            expandedLeadItems.first { it.id == "due_services" }.targetAction
        )
        assertEquals(
            NotificationTargetAction.OPEN_WARRANTIES,
            expandedLeadItems.first { it.id == "expiring_warranties" }.targetAction
        )
    }

    @Test
    fun dialog_filtersUnreadSearchSeverityAndTriggersMarkReadCallbacks() {
        var markedItem: UnifiedNotificationItem? = null
        var markedAll = false
        var openedAction: NotificationTargetAction? = null

        val items = UnifiedNotificationAggregator.buildItems(
            role = UserRole.MANAGER,
            pendingUnits = emptyList(),
            pendingPayments = emptyList(),
            debtorUnitsCount = 3,
            residentUnitDebt = 0L,
            tickets = emptyList(),
            repairOrders = listOf(
                RepairOrderEntity(
                    id = "ro_2",
                    buildingId = bldId,
                    unitId = "u1",
                    unitNumber = 2,
                    requestedByName = "مریم",
                    orderCode = "RO-12",
                    title = "نشتی موتورخانه",
                    status = RepairOrderStatus.QUOTED
                )
            ),
            scheduledServices = listOf(
                ScheduledServiceEntity(
                    id = "s_overdue",
                    buildingId = bldId,
                    title = "بازبینی آسانسور",
                    serviceCategory = RepairServiceCategory.ELEVATOR,
                    intervalDays = 30,
                    nextDueTimestamp = System.currentTimeMillis() - 2L * TicketingIntelligenceEngine.ONE_DAY_MILLIS
                )
            ),
            warranties = emptyList(),
            announcements = emptyList(),
            activePollsCount = 1,
            unreadMessagesCount = 0,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        val debtorsItem = items.first { it.id == "overdue_debtors" }
        val preRead = mapOf(debtorsItem.id to debtorsItem.fingerprint)
        assertTrue(debtorsItem.isReadIn(preRead))

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UnifiedNotificationCenterDialog(
                        items = items,
                        readFingerprints = preRead,
                        onMarkRead = { markedItem = it },
                        onMarkAllRead = { markedAll = true },
                        onActionClick = { openedAction = it },
                        onDismiss = {},
                        roleLabel = "مدیر ساختمان",
                        buildingName = "برج پارمیس"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("unified_notification_center_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_filter_UNREAD").performClick()
        composeRule.onNodeWithTag("notif_item_overdue_debtors").assertDoesNotExist()
        composeRule.onNodeWithTag("notif_item_due_services").assertIsDisplayed()

        composeRule.onNodeWithTag("notif_severity_high").performClick()
        composeRule.onNodeWithTag("notif_item_due_services").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_item_quoted_orders").assertDoesNotExist()

        composeRule.onNodeWithTag("notif_mark_all_read_button").performClick()
        assertTrue(markedAll)

        composeRule.onNodeWithTag("notif_mark_read_due_services").performClick()
        assertEquals("due_services", markedItem?.id)

        composeRule.onNodeWithTag("notif_severity_high").performClick()
        composeRule.onNodeWithTag("notification_search_input").performTextInput("پیش‌فاکتور")
        composeRule.onNodeWithTag("notif_item_quoted_orders").performClick()
        assertEquals(NotificationTargetAction.OPEN_REPAIR_ORDERS, openedAction)
    }

    @Test
    fun topBar_showsUnifiedUnreadBadgeWithoutDuplicatePendingUnitsBell() {
        var clicked = false
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    BuildingTopBar(
                        buildingName = "برج پارمیس",
                        currentRole = UserRole.MANAGER,
                        isManagerOnline = true,
                        pendingPaymentsCount = 0,
                        pendingUnitsCount = 2,
                        onServerStatusClick = {},
                        onQrActionClick = {},
                        onSecuritySettingsClick = {},
                        onBuildingSettingsClick = {},
                        notificationCount = 5,
                        unreadNotificationCount = 120,
                        hasHighPriorityNotifications = true,
                        onNotificationCenterClick = { clicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("topbar_notification_center_button").assertIsDisplayed()
        composeRule.onNodeWithTag("topbar_pending_units_notification").assertDoesNotExist()
        composeRule.onNodeWithText("۹۹+").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("مرکز اعلان‌ها (۹۹+ خوانده‌نشده، دارای هشدار فوری)").assertIsDisplayed()

        composeRule.onNodeWithTag("topbar_notification_center_button").performClick()
        assertTrue(clicked)
    }
}
