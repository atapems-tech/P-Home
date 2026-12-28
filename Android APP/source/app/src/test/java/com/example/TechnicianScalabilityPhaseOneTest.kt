package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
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
import com.example.data.model.TechnicianEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.repository.TechnicianRepositoryDelegate
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.ui.components.TechnicianLoginSelectorCard
import com.example.ui.components.TechnicianRosterDialog
import com.example.ui.components.TechniciansDirectorySection
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class TechnicianScalabilityPhaseOneTest {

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

    private fun sampleTech(index: Int, category: String = RepairServiceCategory.ELEVATOR): TechnicianEntity =
        TechnicianEntity(
            id = "tech_$index",
            buildingId = "bld-scale-001",
            fullName = "متخصص شماره $index",
            phoneNumber = "0912000%04d".format(index),
            companyName = "شرکت $index",
            specialtiesCsv = category,
            isOnline = true,
            isVerified = true,
            ratingAverage = 5.0 - (index * 0.05).coerceAtMost(2.0),
            completedJobsCount = 100 - index,
            createdTimestamp = 1_000_000L + index
        )

    @Test
    fun waveDispatch_capsAtTenPerWaveAndTruncatesAuditLog(): Unit = runBlocking {
        val delegate = TechnicianRepositoryDelegate(buildingDao)
        (1..25).forEach { i ->
            buildingDao.insertTechnician(sampleTech(i))
        }

        val order = RepairOrderEntity(
            id = "ord_wave_1",
            buildingId = "bld-scale-001",
            orderCode = "ORD-7701",
            unitId = "unit-1",
            unitNumber = 1,
            requestedByName = "مدیر ساختمان",
            requestedByRole = "MANAGER",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.ELEVATOR,
            title = "سرویس اضطراری آسانسور",
            urgency = RepairUrgency.EMERGENCY,
            status = RepairOrderStatus.REQUESTED
        )
        buildingDao.insertRepairOrder(order)

        // Wave 1: top 10 ranked specialists
        val wave1 = delegate.dispatchSpecialtyNotificationsForOrder(order)
        assertEquals(10, wave1.size)
        assertEquals((1..10).map { "tech_$it" }.toSet(), wave1.map { it.first.id }.toSet())

        // Audit log caps details to 5 names + remainder count
        val broadcastLog = buildingDao.getAuditLogsFlow().first()
            .first { it.actionType == "REPAIR_ORDER_BROADCAST" }
        assertTrue(broadcastLog.details.contains("و 5 نفر دیگر"))

        // Wave 2: next 10 unnotified specialists
        val wave2 = delegate.reBroadcastOpenOrder(order.id)
        assertEquals(10, wave2.size)
        assertEquals((11..20).map { "tech_$it" }.toSet(), wave2.map { it.first.id }.toSet())

        // Wave 3: remaining 5 unnotified specialists
        val wave3 = delegate.reBroadcastOpenOrder(order.id)
        assertEquals(5, wave3.size)
        assertEquals((21..25).map { "tech_$it" }.toSet(), wave3.map { it.first.id }.toSet())

        // Total unique notifications == 25
        val total = buildingDao.getNotificationsForOrder(order.id)
        assertEquals(25, total.map { it.technicianId }.toSet().size)
    }

    @Test
    fun backfillOpenOrders_capsAtTwentyMostRecent(): Unit = runBlocking {
        val delegate = TechnicianRepositoryDelegate(buildingDao)
        val tech = sampleTech(1)
        buildingDao.insertTechnician(tech)

        (1..25).forEach { i ->
            buildingDao.insertRepairOrder(
                RepairOrderEntity(
                    id = "open_ord_$i",
                    buildingId = "bld-scale-001",
                    orderCode = "ORD-80$i",
                    unitId = "u-$i",
                    unitNumber = i,
                    requestedByName = "مدیر",
                    serviceCategory = RepairServiceCategory.ELEVATOR,
                    title = "سفارش باز $i",
                    status = RepairOrderStatus.REQUESTED,
                    updatedTimestamp = 1_000L + i
                )
            )
        }

        val backfilled = delegate.backfillOpenOrdersForTechnician(tech)
        assertEquals(20, backfilled.size)
        assertTrue(backfilled.any { it.orderId == "open_ord_25" })
        assertFalse(backfilled.any { it.orderId == "open_ord_1" })
    }

    @Test
    fun loginSelectorCard_doesNotRenderPublicListOfTechnicianNames() {
        val techs = (1..40).map { sampleTech(it) }

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianLoginSelectorCard(
                        technicians = techs,
                        selectedTechnicianId = "",
                        onSelectTechnician = {},
                        onOpenRegisterDialog = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("login_technician_selector_card").assertIsDisplayed()
        composeRule.onNodeWithTag("login_register_technician_button").assertIsDisplayed()
        composeRule.onNodeWithText("متخصص شماره 1").assertDoesNotExist()
        composeRule.onNodeWithText("متخصص شماره 40").assertDoesNotExist()
    }

    @Test
    fun rosterDialog_paginatesAndSearchesBeyondFirstPage() {
        val techs = (1..32).map { sampleTech(it) }

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianRosterDialog(
                        technicians = techs,
                        onDismiss = {},
                        onAddTechnicianClick = {},
                        onEditTechnicianClick = {},
                        onToggleVerifyTechnician = { _, _ -> },
                        onSwitchToTechnicianView = {},
                        allowUserSwitching = false
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("technician_roster_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_roster_lazy_list")
            .performScrollToNode(hasTestTag("roster_load_more_button"))
        composeRule.onNodeWithTag("roster_load_more_button").assertIsDisplayed()
        composeRule.onNodeWithTag("roster_load_more_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tech_roster_lazy_list")
            .performScrollToNode(hasTestTag("roster_tech_card_tech_32"))
        composeRule.onNodeWithTag("roster_tech_card_tech_32").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("roster_load_more_button").fetchSemanticsNodes().isEmpty())

        // Reset via search for a specific technician beyond initial page
        composeRule.onNodeWithTag("tech_roster_search_input").performTextInput("متخصص شماره 31")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("roster_tech_card_tech_31").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("roster_tech_card_tech_1").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun directorySection_paginatesAndFiltersByBuildingHistory() {
        val techs = (1..30).map { sampleTech(it) }
        val orders = listOf(
            RepairOrderEntity(
                id = "bld_ord_1",
                buildingId = "bld-scale-001",
                orderCode = "ORD-901",
                unitId = "u-1",
                unitNumber = 1,
                requestedByName = "مدیر",
                serviceCategory = RepairServiceCategory.ELEVATOR,
                title = "تعمیر موتور آسانسور",
                status = RepairOrderStatus.COMPLETED,
                technicianName = techs[28].fullName,
                technicianPhone = techs[28].phoneNumber
            ),
            RepairOrderEntity(
                id = "bld_ord_2",
                buildingId = "bld-scale-001",
                orderCode = "ORD-902",
                unitId = "u-2",
                unitNumber = 2,
                requestedByName = "مدیر",
                serviceCategory = RepairServiceCategory.ELEVATOR,
                title = "سرویس درب کابین",
                status = RepairOrderStatus.PAID,
                technicianName = techs[29].fullName,
                technicianPhone = techs[29].phoneNumber
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechniciansDirectorySection(
                        technicians = techs,
                        repairOrders = orders,
                        isManagerMode = true,
                        onOpenTechnicianProfile = {},
                        onRateTechnicianClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Scroll the vertical LazyColumn to find load-more button
        composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        ).performScrollToIndex(25)
        composeRule.onNodeWithTag("tech_dir_load_more_button").assertIsDisplayed()

        // Filter to building-experienced technicians only (tech_29 and tech_30)
        composeRule.onNodeWithTag("tech_dir_filter_BUILDING").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tech_dir_card_tech_29").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_dir_card_tech_30").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("tech_dir_card_tech_1").fetchSemanticsNodes().isEmpty())
    }
}
