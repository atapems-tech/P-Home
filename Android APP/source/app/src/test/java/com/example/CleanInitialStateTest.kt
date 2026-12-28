package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.InitialBuildingSetupInput
import com.example.ui.viewmodel.UserRole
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
class CleanInitialStateTest {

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
    fun `fresh database cloud relay and auth preferences start completely clean`() = runTest {
        val dao = database.buildingDao()
        AppDatabase.populateInitialBuildingData(dao)

        assertNull(dao.getPrimaryBuilding())
        assertNull(dao.getBuildingConfig())
        assertTrue(dao.getAllUnits().isEmpty())
        assertTrue(dao.getAllExpensesFlow().first().isEmpty())
        assertTrue(dao.getAllPaymentsFlow().first().isEmpty())
        assertTrue(dao.getAllTicketsFlow().first().isEmpty())
        assertTrue(dao.getAllAnnouncementsFlow().first().isEmpty())
        assertTrue(dao.getAuditLogsFlow().first().isEmpty())
        assertTrue(database.residentDao().getAllCachedResidentsFlow().first().isEmpty())
        assertTrue(database.visitorLogDao().getAllVisitorLogsFlow().first().isEmpty())
        assertTrue(database.repairOrderDao().getAllRepairOrdersFlow().first().isEmpty())
        assertTrue(database.technicianDao().getAllTechniciansFlow().first().isEmpty())
        assertTrue(database.technicianDao().getAllTechnicianNotificationsFlow().first().isEmpty())
        assertTrue(database.managerDao().getAllManagersFlow().first().isEmpty())
        assertTrue(database.scheduledServiceDao().getAllScheduledServicesFlow().first().isEmpty())
        assertTrue(database.serviceOfferDao().getAllServiceOffersFlow().first().isEmpty())

        val relay = StoreAndForwardRelay()
        val cloudService = DefaultCloudBuildingService(relay)
        assertTrue(cloudService.fetchServerResidents("any-building").isEmpty())
        assertTrue(cloudService.fetchServerUnits("any-building").isEmpty())
        assertTrue(cloudService.fetchServerVisitorLogs("any-building").isEmpty())

        assertFalse(authPreferences.isLoggedIn())
        assertFalse(authPreferences.isBuildingSetupCompleted())
        assertEquals("", authPreferences.getLoggedInUnitId())
        assertEquals("", authPreferences.getLoggedInTechnicianId())
    }

    @Test
    fun `stale auth preferences are reset automatically when room database has no building`() = runTest {
        authPreferences.saveSession(
            role = UserRole.RESIDENT,
            unitId = "unit-2",
            technicianId = "tech-01",
            authMode = AuthPreferences.AUTH_MODE_LOCAL
        )
        authPreferences.setBuildingSetupCompleted(true)

        val viewModel = BuildingViewModel(repository)
        testScheduler.advanceUntilIdle()

        assertFalse(authPreferences.isBuildingSetupCompleted())
        assertFalse(authPreferences.isLoggedIn())
        assertEquals("", authPreferences.getLoggedInUnitId())
        assertEquals("", authPreferences.getLoggedInTechnicianId())
        assertEquals(AuthUiState.LoggedOut, viewModel.authState.value)
        assertFalse(viewModel.isBuildingSetupCompleted.value)
        assertEquals("", viewModel.selectedResidentUnitId.value)
        assertEquals("", viewModel.selectedTechnicianId.value)
    }

    @Test
    fun `clean initial building setup from empty db creates domain building units and invite qr`() = runTest {
        val viewModel = BuildingViewModel(repository)
        testScheduler.advanceUntilIdle()

        viewModel.completeInitialBuildingSetup(
            InitialBuildingSetupInput(
                buildingName = "برج سپهر",
                managerName = "مهندس کریمی",
                managerPhone = "09120001122",
                address = "تهران، سعادت‌آباد",
                totalFloors = 6,
                totalUnits = 3,
                totalAreaSqm = 360.0,
                latitude = 35.781,
                longitude = 51.375,
                calculationFormula = "BY_AREA",
                baseAmount = 100000L,
                ratePerSqm = 8000L,
                ratePerPerson = 0L,
                billingCycle = "ماهانه",
                periodName = "فروردین ۱۴۰۵",
                rules = "رعایت آرامش",
                autoCreateMissingUnits = true
            )
        )
        testScheduler.advanceUntilIdle()

        val dao = database.buildingDao()
        val savedBuilding = dao.getPrimaryBuilding()
        val savedConfig = dao.getBuildingConfig()
        assertNotNull(savedBuilding)
        assertNotNull(savedConfig)
        assertTrue(savedBuilding!!.id.startsWith("bld-"))
        assertFalse(savedBuilding.id.contains("nilufar"))
        assertEquals(savedBuilding.id, savedConfig!!.domainBuildingId)
        assertEquals("برج سپهر", savedBuilding.name)
        assertNotNull(savedConfig.activeQrPayload)

        val units = dao.getAllUnits()
        assertEquals(3, units.size)
        assertTrue(units.all { it.buildingId == savedBuilding.id })
        assertNotNull(dao.getChargeRuleForBuilding(savedBuilding.id))
        assertEquals("فروردین ۱۴۰۵", dao.getLatestFinancialPeriod()?.periodName)
    }

    @Test
    fun `resident onboarding with valid invite bootstraps clean device and blank local login fails`() = runTest {
        val viewModel = BuildingViewModel(repository)
        testScheduler.advanceUntilIdle()

        // Blank resident login fails cleanly on unconfigured device
        viewModel.loginLocally(UserRole.RESIDENT, "", AuthPreferences.DEFAULT_INITIAL_PASSWORD)
        assertFalse(viewModel.isLocallyAuthenticated.value)
        assertNotNull(viewModel.authErrorMessage.value)

        // Valid external invite link from manager on another device
        val relay = StoreAndForwardRelay()
        val token = relay.generateUniqueInviteToken("bld-remote-99")
        val inviteUrl = relay.buildShareableInviteUrl(
            buildingId = "bld-remote-99",
            buildingName = "برج آسمان",
            token = token,
            generatedAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + StoreAndForwardRelay.ONE_DAY_MILLIS
        )

        viewModel.processResidentFirstLoginWithQr(
            qrContent = inviteUrl,
            unitNumber = 4,
            residentName = "سارا محمدی",
            phone = "09127778899"
        )
        testScheduler.advanceUntilIdle()

        val dao = database.buildingDao()
        val bootstrappedBuilding = dao.getPrimaryBuilding()
        assertNotNull(bootstrappedBuilding)
        assertEquals("bld-remote-99", bootstrappedBuilding!!.id)
        assertEquals("برج آسمان", bootstrappedBuilding.name)

        val activatedUnit = dao.getUnitByNumber(4)
        assertNotNull(activatedUnit)
        assertEquals("bld-remote-99", activatedUnit!!.buildingId)
        assertEquals("سارا محمدی", activatedUnit.residentName)
        assertEquals(UserRole.RESIDENT, viewModel.currentRole.value)
        assertEquals(activatedUnit.id, viewModel.selectedResidentUnitId.value)
    }

    @Test
    fun `production mode blocks user and role switching while development mode permits it`() = runTest {
        // Seed operational non-default credentials (manager/resident/tech) after first-login setup
        authPreferences.setManagerPassword("MgrPass99")
        authPreferences.setResidentPassword("u-101", "ResPass99")
        authPreferences.setTechnicianPassword("TechPass99")

        val prodViewModel = BuildingViewModel(repository, allowUserSwitchingInSession = false)
        assertFalse(prodViewModel.isUserSwitchingAllowed)

        // Manager logs in
        prodViewModel.loginLocally(UserRole.MANAGER, "", "MgrPass99")
        assertEquals(UserRole.MANAGER, prodViewModel.currentRole.value)

        // Production blocks role switching
        prodViewModel.switchRole(UserRole.RESIDENT)
        assertEquals(UserRole.MANAGER, prodViewModel.currentRole.value)
        assertNotNull(prodViewModel.userMessage.value)

        // Production blocks cross-role deep link while logged in as Manager
        prodViewModel.handleTechnicianOfferDeepLink(orderId = "ord-9", technicianId = "tech-a")
        assertEquals(UserRole.MANAGER, prodViewModel.currentRole.value)
        val relay = StoreAndForwardRelay()
        val now = System.currentTimeMillis()
        val signedLink = relay.buildInviteDeepLink("bld-x", "Test", "TK", now, now + 60000L)
        prodViewModel.handleInviteDeepLink(signedLink)
        assertEquals(UserRole.MANAGER, prodViewModel.currentRole.value)

        // Resident logs in to unit u-101 -> cannot switch to u-102 in production
        prodViewModel.logout()
        prodViewModel.loginLocally(UserRole.RESIDENT, "u-101", "ResPass99")
        assertEquals(UserRole.RESIDENT, prodViewModel.currentRole.value)
        assertEquals("u-101", prodViewModel.selectedResidentUnitId.value)
        prodViewModel.selectResidentUnit("u-102")
        assertEquals("u-101", prodViewModel.selectedResidentUnitId.value)

        // Technician logs in as tech-a -> cannot switch to tech-b in production
        prodViewModel.logout()
        prodViewModel.selectTechnician("tech-a")
        prodViewModel.loginLocally(UserRole.TECHNICIAN, "", "TechPass99")
        assertEquals("tech-a", prodViewModel.selectedTechnicianId.value)
        prodViewModel.selectTechnician("tech-b")
        assertEquals("tech-a", prodViewModel.selectedTechnicianId.value)

        // Development mode permits switching for testing/preview
        val devViewModel = BuildingViewModel(repository, allowUserSwitchingInSession = true)
        assertTrue(devViewModel.isUserSwitchingAllowed)
        devViewModel.loginLocally(UserRole.MANAGER, "", "MgrPass99")
        devViewModel.switchRole(UserRole.RESIDENT)
        assertEquals(UserRole.RESIDENT, devViewModel.currentRole.value)
        devViewModel.selectResidentUnit("u-101")
        devViewModel.selectResidentUnit("u-102")
        assertEquals("u-102", devViewModel.selectedResidentUnitId.value)
        devViewModel.switchRole(UserRole.TECHNICIAN)
        devViewModel.selectTechnician("tech-b")
        assertEquals("tech-b", devViewModel.selectedTechnicianId.value)
    }
}
