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
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SyncManagerTest {

    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
    private lateinit var residentDao: ResidentDao
    private lateinit var visitorLogDao: VisitorLogDao
    private lateinit var relay: StoreAndForwardRelay
    private lateinit var cloudService: DefaultCloudBuildingService
    private lateinit var syncManager: SyncManager

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = CoroutineScope(SupervisorJob() + testDispatcher)

    @Before
    fun setup() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
        residentDao = database.residentDao()
        visitorLogDao = database.visitorLogDao()

        relay = StoreAndForwardRelay()
        cloudService = DefaultCloudBuildingService(relay)

        syncManager = SyncManager(
            buildingDao = buildingDao,
            residentDao = residentDao,
            visitorLogDao = visitorLogDao,
            cloudService = cloudService,
            relay = relay,
            scope = testScope,
            ioDispatcher = testDispatcher
        )

        // Seed initial building and units
        buildingDao.insertOrUpdateBuilding(
            BuildingEntity(
                id = "bld-nilufar-001",
                name = "مجتمع مسکونی نیلوفر",
                address = "تهران، شریعتی",
                totalUnits = 4,
                totalFloors = 2,
                totalAreaSqm = 400.0,
                managerName = "مهندس احمدی",
                managerPhone = "09123456789"
            )
        )

        buildingDao.insertUnit(
            UnitEntity(
                id = "unit-1",
                buildingId = "bld-nilufar-001",
                unitNumber = 1,
                floorNumber = 1,
                areaSqm = 95.0,
                residentName = "نام قدیمی",
                residentPhone = "09120000000",
                personCount = 2
            )
        )
    }

    @After
    fun tearDown() {
        (testScope.coroutineContext[kotlinx.coroutines.Job])?.cancel()
        database.close()
    }

    @Test
    fun testBidirectionalSyncUpdatesCachedResidentInfo() = runTest(testDispatcher) {
        // Ensure initial local cache is empty
        val initialCache = residentDao.getAllCachedResidentsFlow().first()
        assertTrue(initialCache.isEmpty())

        // Populate server-side residents to simulate remote records on the cloud service
        listOf(
            ResidentInfoEntity(
                id = "cloud-res-1",
                buildingId = "bld-nilufar-001",
                unitId = "unit-1",
                unitNumber = 1,
                fullName = "علیرضا تهرانی (سرور)",
                phoneNumber = "09121111111",
                occupantCount = 2
            ),
            ResidentInfoEntity(
                id = "cloud-res-2",
                buildingId = "bld-nilufar-001",
                unitId = "unit-2",
                unitNumber = 2,
                fullName = "سارا مهدوی (سرور)",
                phoneNumber = "09122222222",
                occupantCount = 3
            ),
            ResidentInfoEntity(
                id = "cloud-res-3",
                buildingId = "bld-nilufar-001",
                unitId = "unit-3",
                unitNumber = 3,
                fullName = "امیرحسین راد (سرور)",
                phoneNumber = "09123333333",
                occupantCount = 1
            )
        ).forEach { cloudService.updateServerResidentDirectly(it) }

        // Ensure cloud service is online
        relay.setManagerOnline(true)

        // Perform bidirectional sync
        val result = syncManager.performBidirectionalSync("bld-nilufar-001")
        assertTrue(result.success)
        assertTrue(result.residentsDownloaded >= 3)

        // Verify cached residents were written to Room database
        val cached = residentDao.getAllCachedResidentsFlow().first()
        assertEquals(3, cached.size)

        val unit1Cached = cached.find { it.unitNumber == 1 }
        assertNotNull(unit1Cached)
        assertEquals("علیرضا تهرانی (سرور)", unit1Cached?.fullName)
        assertTrue(unit1Cached!!.isOfflineAvailable)
        assertTrue(unit1Cached.lastCachedTimestamp > 0)

        // Verify UnitEntity table residentName was kept synchronized
        val units = buildingDao.getAllUnitsFlow().first()
        val unit1 = units.find { it.unitNumber == 1 }
        assertEquals("علیرضا تهرانی (سرور)", unit1?.residentName)
    }

    @Test
    fun testBidirectionalSyncUploadsUnsyncedVisitorLogs() = runTest(testDispatcher) {
        relay.setManagerOnline(true)

        // Create an offline visitor log in local Room DB
        val offlineLog = VisitorLogEntity(
            id = "vis-offline-101",
            buildingId = "bld-nilufar-001",
            unitId = "unit-1",
            unitNumber = 1,
            visitorName = "سروش راد (پیک محلی)",
            visitorPhone = "09351234567",
            vehiclePlate = "77ب888-ایران10",
            visitPurpose = "DELIVERY",
            entryTimestamp = System.currentTimeMillis(),
            hostResidentName = "علیرضا تهرانی",
            visitorPassCode = "PASS-5544",
            status = "INSIDE",
            isLocallyCached = true,
            isSyncedWithServer = false
        )
        visitorLogDao.insertVisitorLog(offlineLog)

        // Verify before sync it is marked unsynced
        val unsyncedBefore = visitorLogDao.getUnsyncedVisitorLogs()
        assertEquals(1, unsyncedBefore.size)
        assertFalse(unsyncedBefore.first().isSyncedWithServer)

        // Perform bidirectional sync
        val result = syncManager.performBidirectionalSync("bld-nilufar-001")
        assertTrue(result.success)
        assertEquals(1, result.visitorLogsUploaded)

        // Verify after sync the local record is marked as synced
        val unsyncedAfter = visitorLogDao.getUnsyncedVisitorLogs()
        assertTrue(unsyncedAfter.isEmpty())

        val storedLog = visitorLogDao.getVisitorLogById("vis-offline-101")
        assertNotNull(storedLog)
        assertTrue(storedLog!!.isSyncedWithServer)

        // Verify cloud received the visitor log
        val serverLogs = cloudService.fetchServerVisitorLogs("bld-nilufar-001")
        assertEquals(1, serverLogs.size)
        assertEquals("سروش راد (پیک محلی)", serverLogs.first().visitorName)
    }

    @Test
    fun testOfflineBehaviorDoesNotSyncWhenDisconnected() = runTest(testDispatcher) {
        // Disconnect network
        relay.setManagerOnline(false)

        val result = syncManager.performBidirectionalSync("bld-nilufar-001")
        assertFalse(result.success)
        assertTrue(result.message?.contains("عدم برقراری ارتباط") == true)
        assertTrue(syncManager.syncState.value is SyncState.Error)
    }

    @Test
    fun testAutomaticSyncTriggeredWhenConnectionReturns() = runTest(testDispatcher) {
        // Start offline
        relay.setManagerOnline(false)
        testScheduler.advanceUntilIdle()

        // Insert local offline visitor log
        val offlineVisitor = VisitorLogEntity(
            id = "vis-auto-test-1",
            buildingId = "bld-nilufar-001",
            unitId = "unit-2",
            unitNumber = 2,
            visitorName = "تکنسین برق",
            hostResidentName = "سارا مهدوی",
            isSyncedWithServer = false
        )
        visitorLogDao.insertVisitorLog(offlineVisitor)

        // Update a resident directly on the server while client is offline
        cloudService.updateServerResidentDirectly(
            ResidentInfoEntity(
                id = "cloud-res-2",
                buildingId = "bld-nilufar-001",
                unitId = "unit-2",
                unitNumber = 2,
                fullName = "سارا مهدوی (به‌روزرسانی سرور در زمان قطعی)",
                phoneNumber = "09129990000",
                vehiclePlate = "99ج111-ایران55",
                residencyType = "TENANT",
                occupantCount = 3,
                lastCachedTimestamp = System.currentTimeMillis()
            )
        )

        // Now simulate connection returning!
        relay.setManagerOnline(true)
        syncManager.syncState.first { it is SyncState.Success }

        // The listener on isManagerOnline automatically triggers performBidirectionalSync
        val cached = residentDao.getAllCachedResidentsFlow().first()
        val unit2 = cached.find { it.unitNumber == 2 }
        assertNotNull(unit2)
        assertEquals("سارا مهدوی (به‌روزرسانی سرور در زمان قطعی)", unit2?.fullName)
        assertEquals("99ج111-ایران55", unit2?.vehiclePlate)

        // Verify offline visitor was synced
        val storedLog = visitorLogDao.getVisitorLogById("vis-auto-test-1")
        assertNotNull(storedLog)
        assertTrue(storedLog!!.isSyncedWithServer)
    }

    @Test
    fun testVisitorExitRequeuesAndUpsertsExitTimestamp() = runTest(testDispatcher) {
        relay.setManagerOnline(true)
        val entryTime = System.currentTimeMillis() - 60_000L
        val logId = "vis-exit-sync-1"
        val initialLog = VisitorLogEntity(
            id = logId,
            buildingId = "bld-nilufar-001",
            unitId = "unit-1",
            unitNumber = 1,
            visitorName = "مهندس رضایی",
            hostResidentName = "علیرضا تهرانی",
            entryTimestamp = entryTime,
            updatedAt = entryTime,
            status = "INSIDE",
            isSyncedWithServer = true,
            syncStatus = "SYNCED"
        )
        visitorLogDao.insertVisitorLog(initialLog)

        // Recording visitor exit must mark the previously synced log as PENDING_SYNC / unsynced
        val exitTime = entryTime + 30_000L
        visitorLogDao.recordVisitorExit(logId, exitTime)
        val pendingAfterExit = visitorLogDao.getUnsyncedVisitorLogs()
        assertEquals(1, pendingAfterExit.size)
        assertEquals("EXITED", pendingAfterExit.first().status)
        assertEquals("PENDING_SYNC", pendingAfterExit.first().syncStatus)

        // Bidirectional sync uploads the exit timestamp to cloud
        val pushResult = syncManager.performBidirectionalSync("bld-nilufar-001")
        assertTrue(pushResult.success)
        assertEquals(1, pushResult.visitorLogsUploaded)
        val serverLogs = cloudService.fetchServerVisitorLogs("bld-nilufar-001")
        val cloudExited = serverLogs.find { it.id == logId }
        assertNotNull(cloudExited)
        assertEquals("EXITED", cloudExited?.status)
        assertEquals(exitTime, cloudExited?.exitTimestamp)

        // Simulate another device holding stale INSIDE state -> bidirectional sync downloads and upserts EXITED state
        visitorLogDao.insertVisitorLog(
            initialLog.copy(status = "INSIDE", exitTimestamp = null, updatedAt = entryTime, isSyncedWithServer = true, syncStatus = "SYNCED")
        )
        val pullResult = syncManager.performBidirectionalSync("bld-nilufar-001")
        assertTrue(pullResult.success)
        val refreshed = visitorLogDao.getVisitorLogById(logId)
        assertEquals("EXITED", refreshed?.status)
        assertEquals(exitTime, refreshed?.exitTimestamp)
    }
}
