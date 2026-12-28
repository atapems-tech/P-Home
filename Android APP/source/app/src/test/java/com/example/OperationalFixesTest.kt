package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.DefaultRoomFirestoreSyncService
import com.example.data.sync.FirestoreSyncMappers
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RepairFirestoreSyncMappers
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.TechnicianTab
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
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
class OperationalFixesTest {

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
    fun `persian date util converts gregorian to jalali and formats today`() {
        // 2024-10-16 -> 1403/07/25
        val jalali = PersianDateUtil.gregorianToJalali(2024, 10, 16)
        assertEquals(1403, jalali.year)
        assertEquals(7, jalali.month)
        assertEquals(25, jalali.day)

        val today = PersianDateUtil.todayJalali()
        val nowDateTime = PersianDateUtil.nowJalaliDateTime()
        assertTrue("Expected Jalali format YYYY/MM/DD but got $today", today.matches(Regex("^[۰-۹]{4}/[۰-۹]{2}/[۰-۹]{2}$")))
        assertTrue("Expected Jalali date-time format but got $nowDateTime", nowDateTime.contains(" - "))
    }

    @Test
    fun `firestore mappers normalize ticket and payment statuses cleanly`() {
        assertEquals("Submitted", FirestoreSyncMappers.normalizeTicketStatus("REGISTERED"))
        assertEquals("Submitted", FirestoreSyncMappers.normalizeTicketStatus("Submitted"))
        assertEquals("InProgress", FirestoreSyncMappers.normalizeTicketStatus("IN_PROGRESS"))
        assertEquals("Resolved", FirestoreSyncMappers.normalizeTicketStatus("RESOLVED"))
        assertEquals("Closed", FirestoreSyncMappers.normalizeTicketStatus("CLOSED"))

        assertEquals("Pending", FirestoreSyncMappers.normalizePaymentStatus("PENDING"))
        assertEquals("Approved", FirestoreSyncMappers.normalizePaymentStatus("APPROVED"))
        assertEquals("Rejected", FirestoreSyncMappers.normalizePaymentStatus("REJECTED"))
    }

    @Test
    fun `technician self update map includes gps zone and excludes manager restricted fields`() {
        val tech = TechnicianEntity(
            id = "tech-01",
            buildingId = "bld-nilufar-001",
            userId = "uid-tech-1",
            fullName = "مهندس حیدری",
            phoneNumber = "09120001122",
            companyName = "فراپویش",
            specialtiesCsv = "ELEVATOR,ELECTRICAL",
            isOnline = true,
            isVerified = false,
            ratingAverage = 4.9,
            completedJobsCount = 24,
            latitude = 35.7580,
            longitude = 51.4390,
            currentZone = "لابی همکف",
            locationUpdatedAt = 1_730_000_000_000L
        )

        val selfMap = RepairFirestoreSyncMappers.mapTechnicianToSelfUpdateMap(tech)
        assertEquals(35.7580, selfMap["latitude"])
        assertEquals(51.4390, selfMap["longitude"])
        assertEquals("لابی همکف", selfMap["currentZone"])
        assertEquals(1_730_000_000_000L, selfMap["locationUpdatedAt"])
        assertFalse(selfMap.containsKey("isVerified"))
        assertFalse(selfMap.containsKey("ratingAverage"))
        assertFalse(selfMap.containsKey("completedJobsCount"))
    }

    @Test
    fun `unauthenticated firestore sync returns failure with persian guidance`() = runTest {
        val syncService = DefaultRoomFirestoreSyncService(
            buildingDao = database.buildingDao(),
            residentDao = database.residentDao(),
            visitorLogDao = database.visitorLogDao(),
            authProvider = { null }
        )
        val summary = syncService.performFullSync("bld-nilufar-001")
        assertFalse(summary.success)
        assertTrue(summary.errors.isNotEmpty())
        assertNotNull(summary.message)
        assertTrue(summary.message!!.contains("گوگل"))
    }

    @Test
    fun `hybrid local login logout and auth preferences work offline`() {
        val viewModel = BuildingViewModel(repository)

        assertFalse(viewModel.isLocallyAuthenticated.value)
        assertEquals(AuthUiState.LoggedOut, viewModel.authState.value)

        // Wrong password must be rejected
        viewModel.loginLocally(UserRole.MANAGER, "", "9999")
        assertFalse(viewModel.isLocallyAuthenticated.value)
        assertNotNull(viewModel.authErrorMessage.value)

        // Valid default local password ("1234") on first login forces password change first
        viewModel.loginLocally(UserRole.TECHNICIAN, "", AuthPreferences.DEFAULT_INITIAL_PASSWORD)
        assertTrue(viewModel.authState.value is AuthUiState.ForceChangePassword)
        viewModel.submitFirstTimePasswordChange(UserRole.TECHNICIAN, "", "TechPass12", "TechPass12", enableBiometrics = false)
        assertTrue(viewModel.isLocallyAuthenticated.value)
        assertTrue(authPreferences.isLocalAuthMode())
        assertEquals(UserRole.TECHNICIAN, viewModel.currentRole.value)
        assertNull(viewModel.authErrorMessage.value)

        // Logout clears local session
        viewModel.logout()
        assertFalse(viewModel.isLocallyAuthenticated.value)
        assertFalse(authPreferences.isLoggedIn())
        assertFalse(authPreferences.isLocalAuthMode())
        assertEquals(AuthUiState.LoggedOut, viewModel.authState.value)

        // Technician password can be updated and verified
        authPreferences.setTechnicianPassword("5678")
        assertFalse(authPreferences.verifyTechnicianPassword("1234"))
        assertTrue(authPreferences.verifyTechnicianPassword("5678"))
    }

    @Test
    fun `technician offer deep link queues before login and opens offers tab after local login`() {
        authPreferences.setManagerPassword("MgrPass99")
        val viewModel = BuildingViewModel(repository)

        // Deep link while logged out is queued, not lost
        viewModel.handleTechnicianOfferDeepLink(orderId = "ord-42", technicianId = "tech-02")
        assertFalse(viewModel.isLocallyAuthenticated.value)

        // Once user logs in locally (even initially selecting MANAGER), queued offer deep link routes to TECHNICIAN / OFFERS
        viewModel.loginLocally(UserRole.MANAGER, "", "MgrPass99")
        assertTrue(viewModel.isLocallyAuthenticated.value)
        assertEquals(UserRole.TECHNICIAN, viewModel.currentRole.value)
        assertEquals(TechnicianTab.OFFERS, viewModel.technicianTab.value)
        assertEquals("tech-02", viewModel.selectedTechnicianId.value)
    }

    @Test
    fun `web mercator projection maps tehran coordinates to valid osm tiles`() {
        val zoom = 16
        val tileX = com.example.util.WebMercatorProjection.lngToTileX(51.4380, zoom)
        val tileY = com.example.util.WebMercatorProjection.latToTileY(35.7575, zoom)
        val maxTiles = 1 shl zoom

        assertTrue("Expected tileX within world bounds", tileX in 0.0..maxTiles.toDouble())
        assertTrue("Expected tileY within world bounds", tileY in 0.0..maxTiles.toDouble())
        assertEquals(42132, tileX.toInt())
        assertEquals(25789, tileY.toInt())
        assertTrue(com.example.util.WebMercatorProjection.lngToTileX(51.4480, zoom) > tileX)
        assertTrue(com.example.util.WebMercatorProjection.latToTileY(35.7675, zoom) < tileY)

        val coord = com.example.util.MapTileCoord(zoom, tileX.toInt(), tileY.toInt())
        assertEquals("16_42132_25789", coord.cacheKey)
    }
}
