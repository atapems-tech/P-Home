package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AnnouncementEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.TechnicianReview
import com.example.data.repository.WarrantyStatus
import com.example.ui.components.AddEditWarrantyDialog
import com.example.ui.components.ManagerSmartStatusCard
import com.example.ui.components.RepairOrderStatusTimeline
import com.example.ui.components.ResidentQuickAccessGridCard
import com.example.ui.components.ShamsiScheduledServicesCalendarCard
import com.example.ui.components.TechnicianReviewDialog
import com.example.ui.components.TicketStatusTimeline
import com.example.ui.components.UnifiedNotificationAggregator
import com.example.ui.components.UnifiedNotificationCenterDialog
import com.example.ui.screens.PaymentStatusBadge
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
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
class MaintenanceAndUxUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var store: MaintenanceEnhancementsStore
    private val bldId = "bld_maint_test"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("parmis_maintenance_enhancements", Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = MaintenanceEnhancementsStore(context)
        store.loadForBuilding(bldId)
    }

    @Test
    fun store_persistsWarrantiesAndEvaluatesStatus() {
        val today = PersianDateUtil.JalaliDate(1405, 6, 15)
        val active = PartWarrantyRecord(
            id = "w_active",
            partName = "پمپ آب اصلی",
            startDateJalali = "۱۴۰۵/۰۱/۰۱",
            expiryDateJalali = "۱۴۰۶/۰۱/۰۱",
            durationMonths = 12
        )
        val expiring = PartWarrantyRecord(
            id = "w_expiring",
            partName = "باتری آسانسور",
            startDateJalali = "۱۴۰۴/۰۷/۰۱",
            expiryDateJalali = "۱۴۰۵/۰۷/۰۱",
            durationMonths = 12
        )
        val expired = PartWarrantyRecord(
            id = "w_expired",
            partName = "برد آیفون",
            startDateJalali = "۱۴۰۴/۰۱/۰۱",
            expiryDateJalali = "۱۴۰۵/۰۵/۰۱",
            durationMonths = 16
        )

        store.addWarranty(bldId, active)
        store.addWarranty(bldId, expiring)
        store.addWarranty(bldId, expired)

        assertEquals(WarrantyStatus.ACTIVE, active.evaluateStatus(today, 30))
        assertEquals(WarrantyStatus.EXPIRING_SOON, expiring.evaluateStatus(today, 30))
        assertEquals(WarrantyStatus.EXPIRED, expired.evaluateStatus(today, 30))
        assertEquals(2, store.getExpiringOrExpiredWarranties(today, 30).size)

        val reloaded = MaintenanceEnhancementsStore(context).also { it.loadForBuilding(bldId) }
        assertEquals(3, reloaded.warranties.value.size)
        reloaded.deleteWarranty(bldId, "w_active")
        assertEquals(2, reloaded.warranties.value.size)
    }

    @Test
    fun store_calculatesTechnicianReviewAverageAndDeduplicatesExpenses() {
        store.addReview(
            bldId,
            TechnicianReview(
                technicianId = "t1",
                technicianName = "رضا محمدی",
                repairOrderId = "o1",
                unitNumber = 2,
                rating = 5,
                comment = "بسیار دقیق"
            )
        )
        store.addReview(
            bldId,
            TechnicianReview(
                technicianId = "t1",
                technicianName = "رضا محمدی",
                repairOrderId = "o2",
                unitNumber = 4,
                rating = 3,
                comment = "کمی با تأخیر"
            )
        )
        assertEquals(4.0, store.averageRatingForTechnician("t1", "رضا محمدی"), 0.01)

        assertFalse(store.isOrderExpensePosted("o1"))
        store.markOrderExpensePosted(bldId, "o1")
        assertTrue(store.isOrderExpensePosted("o1"))
        assertFalse(store.isOrderExpensePosted("o2"))
    }

    @Test
    fun calendarAndTimelines_renderCleanly() {
        val now = System.currentTimeMillis()
        val services = listOf(
            ScheduledServiceEntity(
                id = "s1",
                buildingId = bldId,
                title = "سرویس ماهانه آسانسور",
                serviceCategory = "ELEVATOR",
                intervalDays = 30,
                nextDueTimestamp = now + 2L * 86_400_000L
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ShamsiScheduledServicesCalendarCard(services = services)
                    TicketStatusTimeline(status = "IN_PROGRESS")
                    RepairOrderStatusTimeline(status = RepairOrderStatus.COMPLETED)
                }
            }
        }

        composeRule.onNodeWithTag("shamsi_services_calendar_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ticket_status_timeline").assertIsDisplayed()
        composeRule.onNodeWithTag("repair_order_status_timeline").assertIsDisplayed()
    }

    @Test
    fun warrantyDialog_savesNewWarranty() {
        var saved: PartWarrantyRecord? = null
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AddEditWarrantyDialog(
                        onSave = { saved = it },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("warranty_part_name_input").performTextInput("موتور پمپ آب")
        composeRule.onNodeWithTag("save_warranty_button").performClick()

        assertNotNull(saved)
        assertEquals("موتور پمپ آب", saved?.partName)
    }

    @Test
    fun technicianReviewDialog_submitsRatingAndComment() {
        var submittedRating = 0
        var submittedComment = ""
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianReviewDialog(
                        technicianName = "حسین علوی",
                        orderCode = "RO-101",
                        onSubmit = { r, c, _ ->
                            submittedRating = r
                            submittedComment = c
                        },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("review_star_4").performClick()
        composeRule.onNodeWithTag("review_comment_input").performTextInput("کار عالی و تمیز")
        composeRule.onNodeWithTag("submit_review_button").performClick()

        assertEquals(4, submittedRating)
        assertEquals("کار عالی و تمیز", submittedComment)
    }

    @Test
    fun unifiedNotificationCenter_aggregatesAndRendersItems() {
        val items = UnifiedNotificationAggregator.buildItems(
            role = UserRole.MANAGER,
            pendingUnits = listOf(
                UnitEntity(
                    id = "u_p",
                    buildingId = bldId,
                    unitNumber = 5,
                    residentName = "ساکن جدید",
                    residentPhone = "09120000000",
                    areaSqm = 95.0,
                    membershipStatus = "Pending"
                )
            ),
            pendingPayments = listOf(
                PaymentReceiptEntity(
                    id = "p1",
                    buildingId = bldId,
                    unitId = "u1",
                    unitNumber = 1,
                    residentName = "علی",
                    amount = 500_000L,
                    trackingNumber = "123",
                    dateTime = "1405/01/01",
                    status = "PENDING"
                )
            ),
            debtorUnitsCount = 2,
            residentUnitDebt = 0L,
            tickets = listOf(
                MaintenanceTicketEntity(
                    id = "t1",
                    buildingId = bldId,
                    unitId = "u1",
                    unitNumber = 1,
                    residentName = "علی",
                    title = "نشتی لوله",
                    category = "PLUMBING",
                    description = "نشتی",
                    priority = "URGENT",
                    status = "OPEN",
                    createdDate = "1405/01/01"
                )
            ),
            repairOrders = listOf(
                RepairOrderEntity(
                    id = "o1",
                    buildingId = bldId,
                    orderCode = "RO-1",
                    unitId = "u1",
                    unitNumber = 1,
                    requestedByName = "علی",
                    title = "تعمیر پمپ",
                    status = RepairOrderStatus.QUOTED
                )
            ),
            scheduledServices = emptyList(),
            warranties = emptyList(),
            announcements = listOf(
                AnnouncementEntity(
                    id = "a1",
                    buildingId = bldId,
                    title = "قطع آب",
                    content = "فردا ساعت ۱۰",
                    publishDate = "1405/01/01"
                )
            ),
            activePollsCount = 1,
            unreadMessagesCount = 2,
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )

        assertTrue(items.size >= 6)

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UnifiedNotificationCenterDialog(
                        items = items,
                        onActionClick = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("unified_notification_center_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_item_pending_units").assertIsDisplayed()
    }

    @Test
    fun dashboardSmartCards_andPersianPaymentBadge_displayCleanPersianText() {
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerSmartStatusCard(
                        debtorUnitsCount = 3,
                        totalOverdueDebt = 2_400_000L,
                        openTicketsCount = 2,
                        urgentTicketsCount = 1,
                        dueServicesCount = 1,
                        expiringWarrantiesCount = 1,
                        pendingPaymentsCount = 2,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onOpenFinance = {},
                        onOpenTickets = {}
                    )
                    ResidentQuickAccessGridCard(
                        canPerformUnitActions = true,
                        openTicketsCount = 2,
                        onNewPaymentClick = {},
                        onNewTicketClick = {},
                        onOpenMaintenanceClick = {},
                        onOpenStatementClick = {},
                        onOpenEmergencyContactsClick = {},
                        onOpenMessagesClick = {}
                    )
                    PaymentStatusBadge(status = "PENDING")
                }
            }
        }

        composeRule.onNodeWithTag("manager_smart_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("resident_quick_access_grid_card").assertIsDisplayed()
        composeRule.onNodeWithText("در انتظار تأیید").assertIsDisplayed()
    }
}
