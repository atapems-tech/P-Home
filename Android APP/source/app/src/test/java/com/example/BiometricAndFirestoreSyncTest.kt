package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.dao.ResidentDao
import com.example.data.dao.VisitorLogDao
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.security.AuthPreferences
import com.example.data.security.BiometricAuthManager
import com.example.data.security.BiometricStatus
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class BiometricAndFirestoreSyncTest {

    private lateinit var context: Context
    private lateinit var authPreferences: AuthPreferences
    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
    private lateinit var residentDao: ResidentDao
    private lateinit var visitorLogDao: VisitorLogDao

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        authPreferences = AuthPreferences(context)
        context.getSharedPreferences("building_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
        residentDao = database.residentDao()
        visitorLogDao = database.visitorLogDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testBiometricStatusDescriptions() {
        val availableDesc = BiometricAuthManager.getStatusDescription(BiometricStatus.AVAILABLE)
        assertTrue(availableDesc.contains("آماده") || availableDesc.contains("فعال"))

        val noHardwareDesc = BiometricAuthManager.getStatusDescription(BiometricStatus.NO_HARDWARE)
        assertTrue(noHardwareDesc.contains("حسگر") || noHardwareDesc.contains("سخت‌افزار"))

        val notEnrolledDesc = BiometricAuthManager.getStatusDescription(BiometricStatus.NOT_ENROLLED)
        assertTrue(notEnrolledDesc.contains("ثبت نشده") || notEnrolledDesc.contains("تعریف نشده"))

        val unavailableDesc = BiometricAuthManager.getStatusDescription(BiometricStatus.UNAVAILABLE)
        assertTrue(unavailableDesc.contains("دسترس"))
    }

    @Test
    fun testAuthPreferencesBiometricDashboardLock() {
        // Defaults to true for security protection
        assertTrue(authPreferences.isBiometricDashboardLockEnabled())
        assertTrue(authPreferences.isBiometricEnabled())

        // Toggle to false
        authPreferences.setBiometricDashboardLockEnabled(false)
        assertFalse(authPreferences.isBiometricDashboardLockEnabled())

        authPreferences.setBiometricEnabled(false)
        assertFalse(authPreferences.isBiometricEnabled())

        // Toggle back to true
        authPreferences.setBiometricDashboardLockEnabled(true)
        assertTrue(authPreferences.isBiometricDashboardLockEnabled())

        authPreferences.setBiometricEnabled(true)
        assertTrue(authPreferences.isBiometricEnabled())

        // Record last auth time
        val before = System.currentTimeMillis()
        authPreferences.setLastBiometricAuthTime()
        val recorded = authPreferences.getLastBiometricAuthTime()
        assertTrue(recorded >= before)
    }

    @Test
    fun testRoomEntitiesCachingBeforeFirestoreSync() = runTest {
        val building = BuildingEntity(
            id = "bld-nilufar-001",
            name = "مجتمع مسکونی نیلوفر",
            address = "تهران، خیابان شریعتی، کوچه بهار، پلاک ۱۲",
            managerName = "مهندس صابر احمدی",
            managerPhone = "09121112233",
            totalUnits = 8
        )
        buildingDao.insertOrUpdateBuilding(building)

        val resident = ResidentInfoEntity(
            id = "res-unit-3",
            unitId = "unit-3",
            buildingId = "bld-nilufar-001",
            unitNumber = 3,
            fullName = "علیرضا نادری",
            phoneNumber = "09123334455",
            residencyType = "OWNER",
            occupantCount = 3,
            vehiclePlate = "12 ب 345 - ایران 66",
            lastCachedTimestamp = System.currentTimeMillis(),
            isOfflineAvailable = true
        )
        residentDao.insertResidentInfo(resident)

        val visitor = VisitorLogEntity(
            id = "vis-001",
            buildingId = "bld-nilufar-001",
            unitId = "unit-3",
            unitNumber = 3,
            visitorName = "محمد کریمی",
            visitorPhone = "09127778899",
            vehiclePlate = "55 ج 789 - ایران 22",
            visitPurpose = "مهمان خانوادگی",
            entryTimestamp = System.currentTimeMillis(),
            hostResidentName = "علیرضا نادری",
            entryMethod = "QR_PASS",
            visitorPassCode = "EXP-9876",
            status = "INSIDE",
            isLocallyCached = true,
            isSyncedWithServer = false
        )
        visitorLogDao.insertVisitorLog(visitor)

        val cachedResidents = residentDao.getAllCachedResidents()
        assertEquals(1, cachedResidents.size)
        assertEquals("علیرضا نادری", cachedResidents[0].fullName)

        val cachedVisitors = visitorLogDao.getAllVisitorLogs()
        assertEquals(1, cachedVisitors.size)
        assertEquals("محمد کریمی", cachedVisitors[0].visitorName)
        assertFalse(cachedVisitors[0].isSyncedWithServer)
    }

    @Test
    fun testFirestoreSyncSummaryMetrics() {
        val summary = FirestoreSyncSummary(
            buildingId = "bld-nilufar-001",
            residentsUploaded = 6,
            visitorLogsUploaded = 6,
            residentsDownloaded = 5,
            visitorLogsDownloaded = 3,
            syncDurationMs = 245L,
            errors = emptyList()
        )

        assertEquals("bld-nilufar-001", summary.buildingId)
        assertEquals(12, summary.uploadedCount)
        assertEquals(8, summary.downloadedCount)
        assertEquals(245L, summary.syncDurationMs)
        assertTrue(summary.errors.isEmpty())
    }

    @Test
    fun testRoomFirestoreSyncServiceInterfaceContract() = runTest {
        val fakeSyncService = object : RoomFirestoreSyncService {
            override suspend fun performFullSync(buildingId: String): FirestoreSyncSummary {
                return FirestoreSyncSummary(
                    buildingId = buildingId,
                    residentsUploaded = 3,
                    visitorLogsUploaded = 2,
                    residentsDownloaded = 2,
                    visitorLogsDownloaded = 1,
                    syncDurationMs = 120L
                )
            }

            override suspend fun syncResidents(buildingId: String): Pair<Int, Int> = Pair(4, 2)
            override suspend fun syncVisitorLogs(buildingId: String): Pair<Int, Int> = Pair(2, 1)
            override suspend fun syncUnits(buildingId: String): Int = 8
            override suspend fun syncPayments(buildingId: String): Int = 3
            override suspend fun syncExpenses(buildingId: String): Int = 2
            override suspend fun syncTickets(buildingId: String): Int = 1
            override suspend fun syncAnnouncements(buildingId: String): Int = 1
            override suspend fun syncBuildingInfo(buildingId: String): Boolean = true

            override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> {
                return flowOf(
                    listOf(
                        ResidentInfoEntity(
                            id = "res-1",
                            unitId = "unit-1",
                            buildingId = buildingId,
                            unitNumber = 1,
                            fullName = "سهراب سپهری",
                            phoneNumber = "09121111111",
                            residencyType = "OWNER"
                        )
                    )
                )
            }

            override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> {
                return flowOf(emptyList())
            }
        }

        val summary = fakeSyncService.performFullSync("bld-nilufar-001")
        assertEquals(5, summary.uploadedCount)
        assertEquals(3, summary.downloadedCount)
        assertEquals(120L, summary.syncDurationMs)

        val (syncedResUp, syncedResDown) = fakeSyncService.syncResidents("bld-nilufar-001")
        assertEquals(4, syncedResUp)
        assertEquals(2, syncedResDown)

        val buildingSyncOk = fakeSyncService.syncBuildingInfo("bld-nilufar-001")
        assertTrue(buildingSyncOk)
    }
}
