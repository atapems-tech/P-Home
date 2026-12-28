package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.database.AppDatabase
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianLiveLocationEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreRealtimeObserversHelper
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.ui.components.RepairOrdersBoard
import com.example.ui.components.ScheduledServicesBoard
import com.example.ui.components.TechniciansDirectorySection
import com.example.ui.theme.MyApplicationTheme
import com.example.util.TicketingIntelligenceEngine
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class TechnicianScalabilityPhaseThreeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
    private lateinit var repository: BuildingRepository

    private val stubFirestoreSync = object : RoomFirestoreSyncService {
        override suspend fun performFullSync(buildingId: String): FirestoreSyncSummary =
            FirestoreSyncSummary(buildingId = buildingId)

        override suspend fun syncResidents(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncVisitorLogs(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncUnits(buildingId: String): Int = 0
        override suspend fun syncPayments(buildingId: String): Int = 0
        override suspend fun syncExpenses(buildingId: String): Int = 0
        override suspend fun syncTickets(buildingId: String): Int = 0
        override suspend fun syncAnnouncements(buildingId: String): Int = 0
        override suspend fun syncRepairOrders(buildingId: String): Int = 0
        override suspend fun syncTechnicians(buildingId: String): Int = 0
        override suspend fun syncBuildingInfo(buildingId: String): Boolean = true
        override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> = emptyFlow()
        override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> = emptyFlow()
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId("parmis-test-project")
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric000")
                    .build()
            )
        }
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
        repository = BuildingRepository(
            dao = buildingDao,
            relay = StoreAndForwardRelay(),
            authPreferences = AuthPreferences(context),
            firestoreSyncService = stubFirestoreSync
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun triggerAllOverdueScheduledServices_convertsOnlyOverdueActiveWithoutOpenOrder_andIsIdempotent(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val oneDay = TicketingIntelligenceEngine.ONE_DAY_MILLIS

        val tech = TechnicianEntity(
            id = "tech_elev_1",
            buildingId = "bld-p3",
            fullName = "سعید کریمی",
            phoneNumber = "09123334455",
            specialtiesCsv = RepairServiceCategory.ELEVATOR,
            isOnline = true,
            isVerified = true
        )
        buildingDao.insertTechnician(tech)

        val overdue1 = ScheduledServiceEntity(
            id = "svc_overdue_1",
            buildingId = "bld-p3",
            title = "سرویس ماهانه آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            intervalDays = 30,
            nextDueTimestamp = now - (3 * oneDay),
            isActive = true
        )
        val overdue2 = ScheduledServiceEntity(
            id = "svc_overdue_2",
            buildingId = "bld-p3",
            title = "چک موتورخانه",
            serviceCategory = RepairServiceCategory.HVAC,
            intervalDays = 60,
            nextDueTimestamp = now - oneDay,
            isActive = true
        )
        val upToDate = ScheduledServiceEntity(
            id = "svc_fresh",
            buildingId = "bld-p3",
            title = "بازبینی جک پارکینگ",
            serviceCategory = RepairServiceCategory.PARKING_GATE,
            intervalDays = 90,
            nextDueTimestamp = now + (20 * oneDay),
            isActive = true
        )
        val inactiveOverdue = ScheduledServiceEntity(
            id = "svc_inactive",
            buildingId = "bld-p3",
            title = "سرویس غیرفعال",
            serviceCategory = RepairServiceCategory.PLUMBING,
            intervalDays = 30,
            nextDueTimestamp = now - (10 * oneDay),
            isActive = false
        )
        val existingOpenOrder = RepairOrderEntity(
            id = "ord_already_open",
            buildingId = "bld-p3",
            orderCode = "PM-9001",
            unitId = "common-area",
            unitNumber = 1,
            requestedByName = "مدیر ساختمان",
            requestedByRole = "MANAGER",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.ELECTRICAL,
            title = "سرویس برق",
            status = RepairOrderStatus.DISPATCHED
        )
        buildingDao.insertRepairOrder(existingOpenOrder)
        val overdueWithOpenOrder = ScheduledServiceEntity(
            id = "svc_has_order",
            buildingId = "bld-p3",
            title = "بررسی تابلو برق",
            serviceCategory = RepairServiceCategory.ELECTRICAL,
            intervalDays = 30,
            nextDueTimestamp = now - (5 * oneDay),
            activeOrderId = existingOpenOrder.id,
            isActive = true
        )
        buildingDao.insertScheduledServices(listOf(overdue1, overdue2, upToDate, inactiveOverdue, overdueWithOpenOrder))

        val firstRun = repository.triggerAllOverdueScheduledServices(performedBy = "مدیر آزمایشی")
        assertEquals(2, firstRun.size)
        assertTrue(firstRun.all { it.urgency == RepairUrgency.HIGH })

        val refreshed1 = buildingDao.getScheduledServiceById("svc_overdue_1")
        val refreshed2 = buildingDao.getScheduledServiceById("svc_overdue_2")
        assertNotNull(refreshed1?.activeOrderId)
        assertNotNull(refreshed2?.activeOrderId)
        assertNull(buildingDao.getScheduledServiceById("svc_fresh")?.activeOrderId)
        assertNull(buildingDao.getScheduledServiceById("svc_inactive")?.activeOrderId)

        // Second call must be idempotent
        val secondRun = repository.triggerAllOverdueScheduledServices(performedBy = "مدیر آزمایشی")
        assertTrue(secondRun.isEmpty())

        // Audit log records batch trigger
        val auditLogs = buildingDao.getAuditLogsFlow().first()
        assertTrue(auditLogs.any { it.actionType == "SCHEDULED_OVERDUE_BATCH_TRIGGERED" })
    }

    @Test
    fun cacheRemoteLiveLocations_separatesLiveCoordsFromProfile_andListenerCapIsBounded(): Unit = runBlocking {
        assertEquals(25, FirestoreRealtimeObserversHelper.MAX_LIVE_LOCATION_LISTENERS)

        val profile = TechnicianEntity(
            id = "tech_map_1",
            buildingId = "bld-p3",
            fullName = "حسین نوری",
            phoneNumber = "09120001122",
            specialtiesCsv = RepairServiceCategory.PLUMBING,
            latitude = null,
            longitude = null,
            isOnline = true
        )
        buildingDao.insertTechnician(profile)

        val remoteLoc = TechnicianLiveLocationEntity(
            technicianId = "tech_map_1",
            buildingId = "bld-p3",
            latitude = 35.7152,
            longitude = 51.4043,
            currentZone = "میدان ونک",
            updatedAt = System.currentTimeMillis()
        )
        repository.cacheRemoteLiveLocations(listOf(remoteLoc))

        val storedLoc = buildingDao.getLiveLocationByTechId("tech_map_1")
        assertNotNull(storedLoc)
        assertEquals(35.7152, storedLoc!!.latitude ?: 0.0, 0.0001)
        assertEquals("میدان ونک", storedLoc.currentZone)

        val storedProfile = buildingDao.getTechnicianById("tech_map_1")
        assertNotNull(storedProfile)
        assertNull(storedProfile?.latitude)
        assertNull(storedProfile?.longitude)
    }

    @Test
    fun repairOrdersBoard_paginatesAt25_loadsMore_andResetsOnFilterChange() {
        val orders = (1..32).map { idx ->
            RepairOrderEntity(
                id = "ord_$idx",
                buildingId = "bld-p3",
                orderCode = "RO-${1000 + idx}",
                unitId = "u1",
                unitNumber = 1,
                requestedByName = "ساکن ۱",
                requestedByRole = "RESIDENT",
                scope = RepairOrderScope.PRIVATE_UNIT,
                serviceCategory = RepairServiceCategory.PLUMBING,
                title = "سفارش تعمیر $idx",
                status = if (idx <= 28) RepairOrderStatus.REQUESTED else RepairOrderStatus.COMPLETED
            )
        }

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RepairOrdersBoard(
                        orders = orders,
                        isManagerMode = true,
                        formatCurrency = { "$it تومان" },
                        onCreateOrderClick = {},
                        onOrderActionClick = {}
                    )
                }
            }
        }

        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("repair_orders_load_more_button"))
        composeRule.onNodeWithTag("repair_orders_load_more_button").assertExists()
        composeRule.onNodeWithText("نمایش بیشتر (۷ سفارش دیگر)").assertExists()
        composeRule.onNodeWithTag("repair_orders_load_more_button").performClick()

        // After expanding, all 32 fit so load-more disappears
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("repair_orders_load_more_button").fetchSemanticsNodes().isEmpty())

        // Switch filter to OPEN (28 orders) -> page resets to 25, load-more reappears for remaining 3
        composeRule.onNodeWithTag("filter_orders_OPEN").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("repair_orders_load_more_button"))
        composeRule.onNodeWithText("نمایش بیشتر (۳ سفارش دیگر)").assertExists()
    }

    @Test
    fun techniciansDirectorySection_dbPagedMode_emitsNormalizedQuery_andUsesCountOverrides() {
        val capturedCalls = mutableListOf<Triple<String, String, Int>>()
        val samplePage = (1..2).map { idx ->
            TechnicianEntity(
                id = "t_page_$idx",
                buildingId = "bld-p3",
                fullName = "متخصص صفحه $idx",
                phoneNumber = "0912000000$idx",
                specialtiesCsv = RepairServiceCategory.ELEVATOR,
                isOnline = idx == 1,
                isVerified = true,
                ratingAverage = 4.8
            )
        }

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechniciansDirectorySection(
                        technicians = samplePage,
                        isManagerMode = true,
                        onOpenTechnicianProfile = {},
                        onRateTechnicianClick = {},
                        totalFilteredCountOverride = 40,
                        totalTechniciansCountOverride = 120,
                        totalOnlineCountOverride = 35,
                        onQueryParamsChanged = { q, cat, lim ->
                            capturedCalls.add(Triple(q, cat, lim))
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(capturedCalls.any { it.first == "" && it.second == "ALL" && it.third == 25 })
        // Remaining count uses override: 40 - 2 = 38
        composeRule.onNodeWithText("نمایش بیشتر (۳۸ متخصص دیگر)").assertExists()
        composeRule.onNodeWithText("۱۲۰ نفر").assertExists()

        // Search with Persian digits -> normalized to Latin digits in callback
        composeRule.onNodeWithTag("technicians_directory_search_input").performTextInput("۰۹۱۲")
        composeRule.waitForIdle()
        assertTrue(capturedCalls.any { it.first == "0912" && it.second == "ALL" && it.third == 25 })
    }

    @Test
    fun scheduledServicesBoard_showsOverdueAlertBanner_andTriggersBatchConversion() {
        val now = System.currentTimeMillis()
        val services = listOf(
            ScheduledServiceEntity(
                id = "svc_alert_1",
                buildingId = "bld-p3",
                title = "سرویس فوری آسانسور",
                serviceCategory = RepairServiceCategory.ELEVATOR,
                intervalDays = 30,
                nextDueTimestamp = now - (2 * TicketingIntelligenceEngine.ONE_DAY_MILLIS),
                isActive = true
            )
        )
        var triggeredCount = 0

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ScheduledServicesBoard(
                        services = services,
                        isManagerMode = true,
                        formatCurrency = { "$it تومان" },
                        onTriggerAllOverdueClick = { triggeredCount++ }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("overdue_services_alert_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("trigger_all_overdue_services_button").performClick()
        assertEquals(1, triggeredCount)
    }
}
