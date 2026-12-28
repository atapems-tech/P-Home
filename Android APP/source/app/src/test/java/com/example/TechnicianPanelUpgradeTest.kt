package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.components.TechnicianActiveJobCard
import com.example.ui.components.TechnicianEarningsStatementCard
import com.example.ui.components.TechnicianQuickSummaryStrip
import com.example.ui.screens.TechnicianDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.TechnicianTab
import com.example.util.PersianDateUtil
import com.example.util.TechnicianEarningsAnalytics
import com.example.util.TechnicianEarningsPeriod
import com.example.util.TicketingIntelligenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class TechnicianPanelUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var store: MaintenanceEnhancementsStore
    private val bldId = "bld_tech_panel_test"

    private val tech = TechnicianEntity(
        id = "tech_panel_1",
        buildingId = bldId,
        fullName = "مهندس مهدی کاظمی",
        phoneNumber = "09125556677",
        companyName = "فراز آسانسور",
        specialtiesCsv = "${RepairServiceCategory.ELEVATOR},${RepairServiceCategory.ELECTRICAL}",
        isOnline = true,
        isVerified = true,
        ratingAverage = 4.9,
        completedJobsCount = 15
    )

    private val todayJalali = PersianDateUtil.todayJalali()
    private val paidOrder = RepairOrderEntity(
        id = "ord_paid",
        buildingId = bldId,
        orderCode = "RO-501",
        unitId = "u1",
        unitNumber = 2,
        requestedByName = "سارا احمدی",
        title = "تعویض فتوسل آسانسور",
        serviceCategory = RepairServiceCategory.ELEVATOR,
        status = RepairOrderStatus.PAID,
        technicianName = tech.fullName,
        technicianPhone = tech.phoneNumber,
        scheduledDate = todayJalali,
        finalCost = 3_000_000L,
        partsSummary = "فتوسل اصلی"
    )
    private val completedUnpaidOrder = RepairOrderEntity(
        id = "ord_done",
        buildingId = bldId,
        orderCode = "RO-502",
        unitId = "u2",
        unitNumber = 4,
        requestedByName = "رضا نوری",
        title = "رفع اتصالی روشنایی لابی",
        serviceCategory = RepairServiceCategory.ELECTRICAL,
        status = RepairOrderStatus.COMPLETED,
        technicianName = tech.fullName,
        technicianPhone = tech.phoneNumber,
        scheduledDate = todayJalali,
        finalCost = 1_500_000L,
        partsSummary = "کنتاکتور"
    )
    private val activeOrder = RepairOrderEntity(
        id = "ord_active",
        buildingId = bldId,
        orderCode = "RO-503",
        unitId = "u3",
        unitNumber = 1,
        requestedByName = "مدیر ساختمان",
        title = "تنظیم درب طبقه ۳",
        serviceCategory = RepairServiceCategory.ELEVATOR,
        status = RepairOrderStatus.IN_PROGRESS,
        technicianName = tech.fullName,
        technicianPhone = tech.phoneNumber,
        scheduledDate = todayJalali,
        estimatedCost = 900_000L
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("parmis_maintenance_enhancements", Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = MaintenanceEnhancementsStore(context)
        store.loadForBuilding(bldId)
    }

    @Test
    fun jobPhotos_persistSaveAndClearPerOrder() {
        store.saveJobPhoto(bldId, "ord_active", isBefore = true, uriString = "content://photos/before1")
        store.saveJobPhoto(bldId, "ord_active", isBefore = false, uriString = "content://photos/after1")

        val reloaded = MaintenanceEnhancementsStore(context).also { it.loadForBuilding(bldId) }
        val loaded = reloaded.getJobPhotos("ord_active")
        assertNotNull(loaded)
        assertEquals("content://photos/before1", loaded?.beforePhotoUri)
        assertEquals("content://photos/after1", loaded?.afterPhotoUri)

        reloaded.saveJobPhoto(bldId, "ord_active", isBefore = true, uriString = "")
        reloaded.saveJobPhoto(bldId, "ord_active", isBefore = false, uriString = "")
        val cleared = MaintenanceEnhancementsStore(context).also { it.loadForBuilding(bldId) }
        assertNull(cleared.getJobPhotos("ord_active"))
    }

    @Test
    fun earningsAnalytics_computesTotalsPaidPendingBreakdownAndCsv() {
        val summary = TechnicianEarningsAnalytics.computeSummary(
            technician = tech,
            allOrders = listOf(paidOrder, completedUnpaidOrder, activeOrder),
            period = TechnicianEarningsPeriod.THIS_MONTH
        )

        assertEquals(2, summary.totalJobs)
        assertEquals(4_500_000L, summary.totalAmount)
        assertEquals(3_000_000L, summary.paidAmount)
        assertEquals(1_500_000L, summary.pendingSettlementAmount)
        assertEquals(2_250_000L, summary.averagePerJob)
        assertEquals(2, summary.categoryBreakdown.size)

        val csv = TechnicianEarningsAnalytics.buildCsv(tech, summary)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("RO-501"))
        assertTrue(csv.contains("4500000"))

        val statement = TechnicianEarningsAnalytics.buildTextStatement(
            technician = tech,
            summary = summary,
            buildingName = "برج پارمیس",
            formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
        )
        assertTrue(statement.contains("برج پارمیس"))
        assertTrue(statement.contains("مهندس مهدی کاظمی"))
        assertTrue(statement.contains("RO-502"))
    }

    @Test
    fun quickSummaryStrip_triggersProfileNavigationCallbacks() {
        var earningsClicked = false
        var servicesClicked = false
        var reviewsClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianQuickSummaryStrip(
                        monthlyEarningsLabel = "۴,۵۰۰,۰۰۰ تومان",
                        assignedServicesCount = 3,
                        dueServicesCount = 1,
                        averageRating = 4.9,
                        reviewsCount = 6,
                        onOpenEarnings = { earningsClicked = true },
                        onOpenServices = { servicesClicked = true },
                        onOpenReviews = { reviewsClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tech_quick_summary_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_quick_earnings_tile").performClick()
        composeRule.onNodeWithTag("tech_quick_services_tile").performClick()
        composeRule.onNodeWithTag("tech_quick_reviews_tile").performClick()

        assertTrue(earningsClicked)
        assertTrue(servicesClicked)
        assertTrue(reviewsClicked)
    }

    @Test
    fun activeJobCard_displaysPhotoSlotsAndWarrantyCallback() {
        var warrantyClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianActiveJobCard(
                        order = activeOrder,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onStartWork = {},
                        onOpenCompleteInvoice = {},
                        onSaveJobPhoto = { _, _ -> },
                        onAddWarrantyClick = { warrantyClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tech_photo_before_ord_active").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_photo_after_ord_active").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_add_warranty_RO-503").performClick()
        assertTrue(warrantyClicked)
    }

    @Test
    fun earningsStatementCard_switchesPeriodsAndShowsBreakdown() {
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianEarningsStatementCard(
                        technician = tech,
                        allOrders = listOf(paidOrder, completedUnpaidOrder),
                        buildingName = "برج پارمیس",
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tech_earnings_statement_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_earnings_period_ALL").performClick()
        composeRule.onNodeWithTag("tech_share_statement_button").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_export_statement_csv_button").assertIsDisplayed()
    }

    @Test
    fun dashboardProfileTab_showsSelfResumeEarningsAndAssignedServices() {
        var editResumeClicked = false
        val resume = TechnicianResumeProfile(
            technicianId = tech.id,
            buildingId = bldId,
            yearsOfExperience = 10,
            bio = "سرویس‌کار رسمی آسانسورهای کششی",
            certifications = listOf("گواهی فنی و حرفه‌ای")
        )
        val service = ScheduledServiceEntity(
            id = "svc_elev",
            buildingId = bldId,
            title = "سرویس ماهانه آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            vendorName = "فراز آسانسور",
            intervalDays = 30,
            nextDueTimestamp = System.currentTimeMillis() + 3L * TicketingIntelligenceEngine.ONE_DAY_MILLIS
        )
        val review = TechnicianReview(
            id = "rev_1",
            buildingId = bldId,
            technicianId = tech.id,
            technicianName = tech.fullName,
            reviewerName = "ساکن واحد ۲",
            rating = 5,
            comment = "کار فوق‌العاده دقیق"
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianDashboardScreen(
                        technicians = listOf(tech),
                        currentTechnician = tech,
                        pendingOffers = emptyList(),
                        allNotifications = emptyList(),
                        activeOrders = listOf(activeOrder),
                        allRepairOrders = listOf(paidOrder, completedUnpaidOrder, activeOrder),
                        selectedTab = TechnicianTab.PROFILE,
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        onSelectTechnician = {},
                        onToggleOnline = { _, _ -> },
                        onOpenRegisterDialog = {},
                        onOpenEditProfileDialog = {},
                        onAcceptOffer = { _, _, _ -> },
                        onDeclineOffer = { _, _ -> },
                        onStartOrderWork = {},
                        onCompleteOrder = { _, _, _, _, _ -> },
                        onSendTestNotification = { _, _ -> },
                        technicianReviews = listOf(review),
                        scheduledServices = listOf(service),
                        technicianResumes = mapOf(tech.id to resume),
                        onOpenEditResumeDialog = { editResumeClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("technician_dashboard_screen")
            .performScrollToNode(hasTestTag("tech_self_resume_card"))
        composeRule.onNodeWithTag("tech_self_resume_card").assertIsDisplayed()
        composeRule.onNodeWithText("سرویس‌کار رسمی آسانسورهای کششی").assertIsDisplayed()

        composeRule.onNodeWithTag("technician_dashboard_screen")
            .performScrollToNode(hasTestTag("tech_earnings_statement_card"))
        composeRule.onNodeWithTag("tech_earnings_statement_card").assertIsDisplayed()

        composeRule.onNodeWithTag("technician_dashboard_screen")
            .performScrollToNode(hasTestTag("tech_assigned_services_card"))
        composeRule.onNodeWithTag("tech_assigned_services_card").assertIsDisplayed()

        composeRule.onNodeWithTag("technician_dashboard_screen")
            .performScrollToNode(hasTestTag("tech_self_edit_resume_button"))
        composeRule.onNodeWithTag("tech_self_edit_resume_button").performClick()
        assertTrue(editResumeClicked)
    }
}
