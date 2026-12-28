package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.InitialBuildingSetupInput
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ManagementSetupAndOpsTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var syncScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var authPreferences: AuthPreferences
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
        override suspend fun syncBuildingInfo(buildingId: String): Boolean = true
        override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> = emptyFlow()
        override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> = emptyFlow()
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        syncScope = CoroutineScope(SupervisorJob() + testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("building_manager_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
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
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        authPreferences = AuthPreferences(context)
        val dao = database.buildingDao()
        val relay = StoreAndForwardRelay()
        repository = BuildingRepository(
            dao = dao,
            relay = relay,
            authPreferences = authPreferences,
            syncManager = SyncManager(
                buildingDao = dao,
                residentDao = dao,
                visitorLogDao = dao,
                cloudService = DefaultCloudBuildingService(relay),
                relay = relay,
                scope = syncScope,
                ioDispatcher = testDispatcher
            ),
            firestoreSyncService = stubFirestoreSync
        )
    }

    @After
    fun tearDown() {
        syncScope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `initial building setup persists building, rule, period, units and completes setup flag`() = runTest {
        val dao = database.buildingDao()
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = "bld-nilufar-001",
                name = "مجتمع پیش‌فرض",
                address = "آدرس اولیه",
                totalUnits = 2,
                managerPhone = "09120000000"
            )
        )
        dao.insertUnit(
            UnitEntity(
                id = "u-1",
                buildingId = "bld-nilufar-001",
                unitNumber = 1,
                floorNumber = 1,
                areaSqm = 100.0,
                personCount = 2,
                residentName = "ساکن ۱",
                residentPhone = "09121111111"
            )
        )

        val viewModel = BuildingViewModel(repository)
        assertFalse(authPreferences.isBuildingSetupCompleted())
        assertFalse(viewModel.isBuildingSetupCompleted.value)

        viewModel.completeInitialBuildingSetup(
            InitialBuildingSetupInput(
                buildingName = "برج یاسمن",
                managerName = "مهندس رضایی",
                managerPhone = "09129998877",
                address = "تهران، ولنجک، خیابان دهم",
                totalFloors = 5,
                totalUnits = 4,
                totalAreaSqm = 480.0,
                latitude = 35.8045,
                longitude = 51.3991,
                calculationFormula = "COMPOSITE",
                baseAmount = 500000L,
                ratePerSqm = 10000L,
                ratePerPerson = 150000L,
                billingCycle = "ماهانه",
                periodName = "آذر ۱۴۰۵",
                rules = "قانون تست ۱",
                autoCreateMissingUnits = true
            )
        )
        testScheduler.advanceUntilIdle()

        assertTrue(authPreferences.isBuildingSetupCompleted())
        assertTrue(viewModel.isBuildingSetupCompleted.value)

        val savedBuilding = dao.getPrimaryBuilding()
        assertNotNull(savedBuilding)
        assertEquals("برج یاسمن", savedBuilding!!.name)
        assertEquals("مهندس رضایی", savedBuilding.managerName)
        assertEquals(5, savedBuilding.totalFloors)
        assertEquals(4, savedBuilding.totalUnits)
        assertEquals(480.0, savedBuilding.totalAreaSqm, 0.01)
        assertEquals(35.8045, savedBuilding.latitude, 0.0001)
        assertEquals(51.3991, savedBuilding.longitude, 0.0001)

        val savedRule = dao.getChargeRuleForBuilding("bld-nilufar-001")
        assertNotNull(savedRule)
        assertEquals("COMPOSITE", savedRule!!.calculationFormula)
        assertEquals(500000L, savedRule.baseAmount)

        val savedPeriod = dao.getLatestFinancialPeriod()
        assertNotNull(savedPeriod)
        assertEquals("آذر ۱۴۰۵", savedPeriod!!.periodName)

        val allUnits = dao.getAllUnits()
        assertEquals(4, allUnits.size)
        assertEquals(listOf(1, 2, 3, 4), allUnits.map { it.unitNumber })

        val logs = dao.getAuditLogsFlow().first()
        assertTrue(logs.any { it.actionType == "BUILDING_INITIAL_SETUP_COMPLETED" })
    }

    @Test
    fun `reopen setup resets flag and saveBuildingSettings preserves gps coordinates`() = runTest {
        val dao = database.buildingDao()
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = "bld-nilufar-001",
                name = "نیلوفر",
                address = "تهران",
                totalUnits = 6,
                managerPhone = "09121112233",
                latitude = 35.7912,
                longitude = 51.4455
            )
        )
        authPreferences.setBuildingSetupCompleted(true)
        val viewModel = BuildingViewModel(repository)

        viewModel.reopenInitialBuildingSetup()
        assertFalse(authPreferences.isBuildingSetupCompleted())
        assertFalse(viewModel.isBuildingSetupCompleted.value)

        viewModel.saveBuildingSettings(
            name = "نیلوفر نوین",
            address = "تهران، جردن",
            totalUnits = 10,
            totalAreaSqm = 1000.0,
            managerPhone = "09123334455",
            rules = "آیین‌نامه جدید",
            calculationFormula = "FIXED",
            baseAmount = 1200000L,
            ratePerSqm = 0L,
            ratePerPerson = 0L,
            billingCycle = "ماهانه",
            managerName = "خانم کریمی",
            totalFloors = 5
        )
        testScheduler.advanceUntilIdle()

        assertTrue(authPreferences.isBuildingSetupCompleted())
        val updatedBuilding = dao.getPrimaryBuilding()!!
        assertEquals("نیلوفر نوین", updatedBuilding.name)
        assertEquals(35.7912, updatedBuilding.latitude, 0.0001)
        assertEquals(51.4455, updatedBuilding.longitude, 0.0001)
    }

    @Test
    fun `unit update delete and cycle charge issuance apply only to active units`() = runTest {
        val dao = database.buildingDao()
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = "bld-nilufar-001",
                name = "مجتمع آزمایشی",
                address = "تهران",
                totalUnits = 3,
                managerPhone = "09120000000",
                chargeCalculationType = "BY_AREA",
                baseCharge = 200000L,
                ratePerSqm = 5000L
            )
        )
        dao.insertOrUpdateChargeRule(
            ChargeRuleEntity(
                id = "rule-1",
                buildingId = "bld-nilufar-001",
                calculationFormula = "BY_AREA",
                baseAmount = 200000L,
                ratePerSqm = 5000L
            )
        )
        val activeUnit1 = UnitEntity(
            id = "u-1",
            buildingId = "bld-nilufar-001",
            unitNumber = 1,
            floorNumber = 1,
            areaSqm = 100.0,
            personCount = 2,
            residentName = "علی",
            residentPhone = "09121",
            currentDebt = 100000L,
            membershipStatus = "Active"
        )
        val pendingUnit2 = UnitEntity(
            id = "u-2",
            buildingId = "bld-nilufar-001",
            unitNumber = 2,
            floorNumber = 1,
            areaSqm = 80.0,
            personCount = 1,
            residentName = "مریم",
            residentPhone = "09122",
            currentDebt = 0L,
            membershipStatus = "Pending"
        )
        val suspendedUnit3 = UnitEntity(
            id = "u-3",
            buildingId = "bld-nilufar-001",
            unitNumber = 3,
            floorNumber = 2,
            areaSqm = 90.0,
            personCount = 2,
            residentName = "رضا",
            residentPhone = "09123",
            currentDebt = 50000L,
            membershipStatus = "Suspended"
        )
        dao.insertUnits(listOf(activeUnit1, pendingUnit2, suspendedUnit3))

        val viewModel = BuildingViewModel(repository)

        // Update unit 1 debt & resident name
        viewModel.updateUnitDetails(activeUnit1.copy(residentName = "علی احمدی", currentDebt = 0L))
        testScheduler.advanceUntilIdle()
        val updated1 = dao.getUnitById("u-1")!!
        assertEquals("علی احمدی", updated1.residentName)
        assertEquals(0L, updated1.currentDebt)

        // Issue cycle charges: BY_AREA = 100 * 5000 = 500_000 for activeUnit1 only
        viewModel.issueCycleCharges("دی ۱۴۰۵")
        testScheduler.advanceUntilIdle()
        assertEquals(500000L, dao.getUnitById("u-1")!!.currentDebt)
        assertEquals(0L, dao.getUnitById("u-2")!!.currentDebt)
        assertEquals(50000L, dao.getUnitById("u-3")!!.currentDebt)

        // Delete suspended unit 3
        viewModel.deleteUnit(suspendedUnit3)
        testScheduler.advanceUntilIdle()
        assertNull(dao.getUnitById("u-3"))
        assertEquals(2, dao.getAllUnits().size)

        val logs = dao.getAuditLogsFlow().first()
        assertTrue(logs.any { it.actionType == "UNIT_UPDATED" })
        assertTrue(logs.any { it.actionType == "CYCLE_CHARGE_ISSUED" })
        assertTrue(logs.any { it.actionType == "UNIT_DELETED" })
    }
}
