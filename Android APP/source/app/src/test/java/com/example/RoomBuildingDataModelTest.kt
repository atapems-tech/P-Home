package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.dao.ManagerDao
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.ManagerEntity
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class RoomBuildingDataModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var syncScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var dao: BuildingDao
    private lateinit var managerDao: ManagerDao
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
        dao = database.buildingDao()
        managerDao = database.managerDao()
        val relay = StoreAndForwardRelay()
        repository = BuildingRepository(
            dao = dao,
            relay = relay,
            authPreferences = AuthPreferences(context),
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
    fun `relational room model queries building with managers units and residents`() = runTest {
        val buildingId = "bld-model-101"
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = buildingId,
                name = "برج پارس",
                address = "تهران، نیاوران",
                totalUnits = 2,
                totalFloors = 2,
                managerName = "مهندس حیدری",
                managerPhone = "09121002030"
            )
        )

        val primaryManager = ManagerEntity(
            id = "mgr-1",
            buildingId = buildingId,
            fullName = "مهندس حیدری",
            phoneNumber = "09121002030",
            roleTitle = "مدیر ساختمان",
            isPrimaryManager = true
        )
        val boardMember = ManagerEntity(
            id = "mgr-2",
            buildingId = buildingId,
            fullName = "خانم مرادی",
            phoneNumber = "09121002040",
            roleTitle = "نایب مدیر",
            isPrimaryManager = false
        )
        managerDao.insertManagers(listOf(primaryManager, boardMember))

        val unit1 = UnitEntity(
            id = "unit-1",
            buildingId = buildingId,
            unitNumber = 1,
            residentName = "علی کریمی",
            residentPhone = "09123334455",
            areaSqm = 120.0,
            personCount = 3
        )
        val unit2 = UnitEntity(
            id = "unit-2",
            buildingId = buildingId,
            unitNumber = 2,
            residentName = "مریم شریفی",
            residentPhone = "09124445566",
            areaSqm = 95.0,
            personCount = 2
        )
        dao.insertUnits(listOf(unit1, unit2))

        val resident1a = ResidentInfoEntity(
            id = "res-1a",
            buildingId = buildingId,
            unitId = "unit-1",
            unitNumber = 1,
            fullName = "علی کریمی",
            phoneNumber = "09123334455",
            residencyType = "OWNER",
            isPrimaryContact = true
        )
        val resident1b = ResidentInfoEntity(
            id = "res-1b",
            buildingId = buildingId,
            unitId = "unit-1",
            unitNumber = 1,
            fullName = "سهراب کریمی",
            phoneNumber = "09123334499",
            residencyType = "OWNER",
            isPrimaryContact = false
        )
        val resident2a = ResidentInfoEntity(
            id = "res-2a",
            buildingId = buildingId,
            unitId = "unit-2",
            unitNumber = 2,
            fullName = "مریم شریفی",
            phoneNumber = "09124445566",
            residencyType = "TENANT",
            isPrimaryContact = true
        )
        dao.insertResidentsInfo(listOf(resident1a, resident1b, resident2a))

        val details = dao.getBuildingWithDetails(buildingId)
        assertNotNull(details)
        assertEquals("برج پارس", details!!.building.name)
        assertEquals(2, details.managers.size)
        assertEquals("مهندس حیدری", details.primaryManager?.fullName)
        assertEquals(2, details.units.size)
        assertEquals(3, details.allResidents.size)
        assertEquals(2, details.occupiedUnitCount)

        val unit1Details = dao.getUnitWithResidents("unit-1")
        assertNotNull(unit1Details)
        assertEquals(2, unit1Details!!.residents.size)
        assertEquals("علی کریمی", unit1Details.primaryResident?.fullName)
        assertEquals(2, unit1Details.activeResidentCount)

        val reactiveUnits = dao.getUnitsWithResidentsFlow(buildingId).first()
        assertEquals(listOf(1, 2), reactiveUnits.map { it.unit.unitNumber })
    }

    @Test
    fun `setPrimaryManager transaction demotes previous primary manager cleanly`() = runTest {
        val buildingId = "bld-mgr-switch"
        val m1 = ManagerEntity(
            id = "mgr-a",
            buildingId = buildingId,
            fullName = "مدیر اول",
            phoneNumber = "09121111111",
            isPrimaryManager = true
        )
        val m2 = ManagerEntity(
            id = "mgr-b",
            buildingId = buildingId,
            fullName = "مدیر دوم",
            phoneNumber = "09122222222",
            isPrimaryManager = false
        )
        managerDao.insertManagers(listOf(m1, m2))

        managerDao.setPrimaryManager(m2)

        val stored1 = managerDao.getManagerById("mgr-a")!!
        val stored2 = managerDao.getManagerById("mgr-b")!!
        assertFalse(stored1.isPrimaryManager)
        assertTrue(stored2.isPrimaryManager)
        assertEquals("mgr-b", managerDao.getPrimaryManagerForBuilding(buildingId)?.id)
    }

    @Test
    fun `initial building setup creates persistent manager unit and relational hierarchy`() = runTest {
        val viewModel = BuildingViewModel(repository)
        viewModel.completeInitialBuildingSetup(
            InitialBuildingSetupInput(
                buildingName = "ساختمان الوند",
                managerName = "خانم تهرانی",
                managerPhone = "09125556677",
                address = "تهران، جردن",
                totalFloors = 4,
                totalUnits = 2,
                totalAreaSqm = 240.0,
                latitude = 35.76,
                longitude = 51.41,
                calculationFormula = "BY_AREA",
                baseAmount = 200000L,
                ratePerSqm = 7000L,
                ratePerPerson = 0L,
                billingCycle = "ماهانه",
                periodName = "دی ۱۴۰۵",
                rules = "",
                autoCreateMissingUnits = true
            )
        )
        testScheduler.advanceUntilIdle()

        val details = dao.getPrimaryBuildingWithDetailsFlow().first()
        assertNotNull(details)
        assertEquals("ساختمان الوند", details!!.building.name)
        assertEquals(2, details.units.size)
        assertEquals("خانم تهرانی", details.primaryManager?.fullName)
        assertEquals("09125556677", details.primaryManager?.phoneNumber)
    }
}
