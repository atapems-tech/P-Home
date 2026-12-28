package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.dao.ResidentDao
import com.example.data.dao.VisitorLogDao
import com.example.data.database.AppDatabase
import com.example.data.database.converters.EntryMethod
import com.example.data.database.converters.ResidencyType
import com.example.data.database.converters.RoomConverters
import com.example.data.database.converters.SyncStatus
import com.example.data.database.converters.VisitorStatus
import com.example.data.database.converters.VisitPurpose
import com.example.data.model.Resident
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLog
import com.example.data.model.VisitorLogEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class RoomResidentAndVisitorCacheTest {

    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
    private lateinit var residentDao: ResidentDao
    private lateinit var visitorLogDao: VisitorLogDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
        residentDao = database.residentDao()
        visitorLogDao = database.visitorLogDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun testCacheResidentInfoAndQueryOffline() = runBlocking {
        // Use Resident typealias to verify schema compatibility
        val resident1: Resident = ResidentInfoEntity(
            id = "res-unit-1",
            buildingId = "bld-nilufar-001",
            unitId = "unit-1",
            unitNumber = 1,
            fullName = "علیرضا تهرانی",
            phoneNumber = "09121111111",
            nationalId = "0012345678",
            emergencyContact = "09129999991",
            vehiclePlate = "12ب345-ایران22",
            residencyType = "OWNER",
            occupantCount = 3,
            isPrimaryContact = true,
            isOfflineAvailable = true,
            lastCachedTimestamp = System.currentTimeMillis()
        )

        val resident2: Resident = ResidentInfoEntity(
            id = "res-unit-2",
            buildingId = "bld-nilufar-001",
            unitId = "unit-2",
            unitNumber = 2,
            fullName = "سارا مهدوی",
            phoneNumber = "09122222222",
            nationalId = "0022345678",
            emergencyContact = "09129999992",
            vehiclePlate = "44ج789-ایران33",
            residencyType = "TENANT",
            occupantCount = 2,
            isPrimaryContact = true,
            isOfflineAvailable = true,
            lastCachedTimestamp = System.currentTimeMillis()
        )

        // Test insertion through dedicated ResidentDao
        residentDao.insertResidentInfo(resident1)
        residentDao.insertResidentInfo(resident2)

        // Query all cached residents flow
        val allCached = residentDao.getAllCachedResidentsFlow().first()
        assertEquals(2, allCached.size)
        assertEquals("علیرضا تهرانی", allCached[0].fullName)
        assertEquals("مالک", allCached[0].getResidencyTypePersian())
        assertEquals("مستأجر", allCached[1].getResidencyTypePersian())
        assertEquals(ResidencyType.OWNER, allCached[0].residencyTypeEnum)
        assertEquals(ResidencyType.TENANT, allCached[1].residencyTypeEnum)

        // Query by unitId flow via dedicated ResidentDao
        val unit1Residents = residentDao.getCachedResidentsByUnitFlow("unit-1").first()
        assertEquals(1, unit1Residents.size)
        assertEquals("0012345678", unit1Residents.first().nationalId)

        // Search flow by partial name, plate, or phone
        val searchByName = residentDao.searchCachedResidentsFlow("مهدوی").first()
        assertEquals(1, searchByName.size)
        assertEquals("سارا مهدوی", searchByName.first().fullName)

        val searchByPlate = residentDao.searchCachedResidentsFlow("12ب345").first()
        assertEquals(1, searchByPlate.size)
        assertEquals("علیرضا تهرانی", searchByPlate.first().fullName)

        val searchByPhone = residentDao.searchCachedResidentsFlow("0912222").first()
        assertEquals(1, searchByPhone.size)
        assertEquals(2, searchByPhone.first().unitNumber)

        // BuildingDao inherits ResidentDao, verify through buildingDao as well
        val fromInheritedDao = buildingDao.getAllCachedResidentsFlow().first()
        assertEquals(2, fromInheritedDao.size)
    }

    @Test
    fun testLogVisitorEntryAndExitFlowOffline() = runBlocking {
        val entryTime = System.currentTimeMillis()
        // Use VisitorLog typealias to verify schema compatibility
        val visitor: VisitorLog = VisitorLogEntity(
            id = "vis-log-test-1",
            buildingId = "bld-nilufar-001",
            unitId = "unit-3",
            unitNumber = 3,
            visitorName = "مهندس کاظمی (تکنسین آسانسور)",
            visitorPhone = "09127778899",
            vehiclePlate = "55د123-ایران11",
            visitPurpose = "SERVICE",
            entryTimestamp = entryTime,
            status = "INSIDE",
            hostResidentName = "محمد رضایی",
            visitorPassCode = "PASS-9081",
            notes = "سرویس ماهانه پکیج و موتورخانه",
            isLocallyCached = true,
            isSyncedWithServer = false
        )

        // Test insertion via dedicated VisitorLogDao
        visitorLogDao.insertVisitorLog(visitor)

        // Verify active inside visitors flow
        val insideVisitors = visitorLogDao.getActiveInsideVisitorsFlow().first()
        assertEquals(1, insideVisitors.size)
        assertEquals("مهندس کاظمی (تکنسین آسانسور)", insideVisitors.first().visitorName)
        assertEquals("در ساختمان", insideVisitors.first().getStatusPersian())
        assertEquals("تعمیرات و خدمات فنی", insideVisitors.first().getPurposePersian())
        assertEquals(VisitorStatus.INSIDE, insideVisitors.first().visitorStatusEnum)
        assertEquals(VisitPurpose.SERVICE, insideVisitors.first().visitPurposeEnum)
        assertTrue(insideVisitors.first().isInside())

        // Verify unsynced query for offline cache synchronization
        val unsyncedList = visitorLogDao.getUnsyncedVisitorLogs()
        assertEquals(1, unsyncedList.size)
        assertEquals(SyncStatus.PENDING_SYNC, unsyncedList.first().syncStatusEnum)

        // Record visitor exit
        val exitTime = entryTime + 3600000L
        visitorLogDao.recordVisitorExit("vis-log-test-1", exitTime)

        // Verify that visitor is no longer inside
        val insideAfterExit = visitorLogDao.getActiveInsideVisitorsFlow().first()
        assertTrue(insideAfterExit.isEmpty())

        // Verify log shows EXITED and exit timestamp
        val allLogs = visitorLogDao.getAllVisitorLogsFlow().first()
        assertEquals(1, allLogs.size)
        val exitedLog = allLogs.first()
        assertEquals("EXITED", exitedLog.status)
        assertEquals(VisitorStatus.EXITED, exitedLog.visitorStatusEnum)
        assertEquals(exitTime, exitedLog.exitTimestamp)
        assertEquals("خارج شده", exitedLog.getStatusPersian())

        // Verify unit-specific visitor log
        val unit3Logs = visitorLogDao.getVisitorLogsByUnitFlow("unit-3").first()
        assertEquals(1, unit3Logs.size)

        // Mark synced with server
        visitorLogDao.markAllVisitorLogsAsSynced()
        val syncedLogs = visitorLogDao.getAllVisitorLogsFlow().first()
        assertTrue(syncedLogs.first().isSyncedWithServer)
        assertEquals(SyncStatus.SYNCED, syncedLogs.first().syncStatusEnum)
    }

    @Test
    fun testPreRegisteredVisitorPassGeneration() = runBlocking {
        val preRegVisitor = VisitorLogEntity(
            id = "vis-prereg-01",
            buildingId = "bld-nilufar-001",
            unitId = "unit-5",
            unitNumber = 5,
            visitorName = "دکتر شمس",
            visitorPhone = "09125554433",
            vehiclePlate = "88ه432-ایران44",
            visitPurpose = "GUEST",
            entryTimestamp = 0L,
            status = "EXPECTED",
            hostResidentName = "خانواده رحیمی",
            visitorPassCode = "PASS-4412",
            notes = "مهمان خانوادگی",
            isLocallyCached = true,
            isSyncedWithServer = false
        )

        visitorLogDao.insertVisitorLog(preRegVisitor)

        val retrieved = visitorLogDao.getVisitorLogByPassCode("PASS-4412")
        assertNotNull(retrieved)
        assertEquals("EXPECTED", retrieved?.status)
        assertEquals(VisitorStatus.EXPECTED, retrieved?.visitorStatusEnum)
        assertEquals("در انتظار ورود", retrieved?.getStatusPersian())
        assertEquals("PASS-4412", retrieved?.visitorPassCode)
    }

    @Test
    fun testRoomConvertersDirectly() {
        val converters = RoomConverters()

        // ResidencyType
        assertEquals("OWNER", converters.fromResidencyType(ResidencyType.OWNER))
        assertEquals(ResidencyType.TENANT, converters.toResidencyType("TENANT"))

        // VisitorStatus
        assertEquals("INSIDE", converters.fromVisitorStatus(VisitorStatus.INSIDE))
        assertEquals(VisitorStatus.EXITED, converters.toVisitorStatus("EXITED"))

        // VisitPurpose
        assertEquals("SERVICE", converters.fromVisitPurpose(VisitPurpose.SERVICE))
        assertEquals(VisitPurpose.GUEST, converters.toVisitPurpose("GUEST"))

        // EntryMethod
        assertEquals("QR_CODE", converters.fromEntryMethod(EntryMethod.QR_CODE))
        assertEquals(EntryMethod.PRE_REGISTERED, converters.toEntryMethod("PRE_REGISTERED"))

        // SyncStatus
        assertEquals("PENDING_SYNC", converters.fromSyncStatus(SyncStatus.PENDING_SYNC))
        assertEquals(SyncStatus.SYNCED, converters.toSyncStatus("SYNCED"))

        // Date
        val now = Date()
        val timestamp = converters.fromDate(now)
        assertEquals(now.time, timestamp)
        val roundTripDate = converters.toDate(timestamp)
        assertEquals(now, roundTripDate)

        // StringList
        val plates = listOf("12ب345-ایران22", "66ج789-ایران33")
        val serialized = converters.fromStringList(plates)
        val deserialized = converters.toStringList(serialized)
        assertEquals(plates, deserialized)
    }
}
